package com.example.data

import com.example.security.VaultCrypto
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class VaultRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun isCurrentUserRootAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(VaultConstants.ROOT_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Real-Time Observers ---

    fun observeCurrentUserProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    fun observeAllUsers(uid: String): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<UserProfile>(
                                { if (it.role == UserRole.ADMIN) 0 else 1 },
                                { it.seatNumber ?: 99L },
                                { it.createdAt ?: Timestamp(0, 0) }
                            )
                        )
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeAllSeats(uid: String): Flow<List<SeatAllocation>> = flow {
        val path = "seats"
        emitAll(
            db.collection("seats")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SeatAllocation::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.seatNumber }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeAdminCourses(uid: String): Flow<List<Course>> = flow {
        val path = "courses"
        emitAll(
            db.collection("courses")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Course::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeMemberCourses(uid: String): Flow<List<Course>> = flow {
        val path = "courses"
        val openFlow = db.collection("courses")
            .whereEqualTo("openToAllApproved", true)
            .snapshots()
            .map { it.toObjects(Course::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.LIST, path, uid)

        val grantedFlow = db.collection("courses")
            .whereArrayContains("grantedUids", uid)
            .snapshots()
            .map { it.toObjects(Course::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.LIST, path, uid)

        emitAll(
            combine(openFlow, grantedFlow) { openList, grantedList ->
                (openList + grantedList)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
        )
    }

    fun observeCourseVideos(uid: String, courseId: String, isAdmin: Boolean): Flow<List<CourseVideo>> = flow {
        val path = "courses/$courseId/videos"
        val baseRef = db.collection("courses").document(courseId).collection("videos")
        if (isAdmin) {
            emitAll(
                baseRef.snapshots()
                    .map { snap ->
                        snap.toObjects(CourseVideo::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.orderIndex }
                    }
                    .logFirestoreErrors(OperationType.LIST, path, uid)
            )
        } else {
            val openFlow = baseRef.whereEqualTo("openToAllApproved", true)
                .snapshots()
                .map { it.toObjects(CourseVideo::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
            val grantedFlow = baseRef.whereArrayContains("grantedUids", uid)
                .snapshots()
                .map { it.toObjects(CourseVideo::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
            emitAll(
                combine(openFlow, grantedFlow) { a, b ->
                    (a + b).distinctBy { it.id }.sortedBy { it.orderIndex }
                }
            )
        }
    }

    fun observeUserProgress(uid: String): Flow<Set<String>> = flow {
        val path = "users/$uid/progress"
        emitAll(
            db.collection("users").document(uid).collection("progress")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoProgress::class.java, ServerTimestampBehavior.ESTIMATE)
                        .filter { it.completed }
                        .map { it.videoId }
                        .toSet()
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeAuditLogs(uid: String): Flow<List<AuditLogEntry>> = flow {
        val path = "audit_logs"
        emitAll(
            db.collection("audit_logs")
                .orderBy("eventTimestampMs", Query.Direction.DESCENDING)
                .limit(150)
                .snapshots()
                .map { snap -> snap.toObjects(AuditLogEntry::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeSecurityConfig(uid: String): Flow<SecurityConfig> = flow {
        val path = "config/security"
        emitAll(
            db.collection("config").document("security")
                .snapshots()
                .map { snap ->
                    snap.toObject(SecurityConfig::class.java, ServerTimestampBehavior.ESTIMATE)
                        ?: SecurityConfig()
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    fun observeAdminVaultCredential(uid: String): Flow<AdminVaultCredential?> = flow {
        val path = "config/admin_vault"
        emitAll(
            db.collection("config").document("admin_vault")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(AdminVaultCredential::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    fun observeVaultSlots(uid: String): Flow<List<VaultSlot>> = flow {
        val path = "vault_slots"
        emitAll(
            db.collection("vault_slots")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VaultSlot::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.slotNumber }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    // --- Profile Bootstrap ---

    suspend fun ensureUserProfileExists(): Result<UserProfile> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in with Google."))
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            val existing = snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
            if (existing != null) {
                return Result.success(existing)
            }
            val isRoot = isCurrentUserRootAdmin()
            val email = user.email?.trim()?.lowercase() ?: return Result.failure(IllegalStateException("Verified Google email missing."))
            val fullName = (user.displayName?.trim().takeIf { !it.isNullOrBlank() } ?: email.substringBefore("@")).take(80)
            val fp = VaultCrypto.shortFingerprint("$uid|$email")

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "fullName" to fullName,
                "email" to email,
                "role" to if (isRoot) UserRole.ADMIN else UserRole.MEMBER,
                "status" to if (isRoot) UserStatus.APPROVED else UserStatus.PENDING,
                "clearanceLevel" to if (isRoot) "ROOT ADMIN" else "UNVERIFIED",
                "fingerprint" to fp,
                "note" to if (isRoot) "Vault Owner & Root Administrator" else "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isRoot) {
                payload["approvedAt"] = FieldValue.serverTimestamp()
            }
            docRef.set(payload).await()

            if (isRoot) {
                // Ensure security config and starter curriculum exist
                ensureAdminDefaults(uid, email)
            }

            val created = docRef.get().await().toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(
                    id = uid,
                    userId = uid,
                    fullName = fullName,
                    email = email,
                    role = if (isRoot) UserRole.ADMIN else UserRole.MEMBER,
                    status = if (isRoot) UserStatus.APPROVED else UserStatus.PENDING,
                    clearanceLevel = if (isRoot) "ROOT ADMIN" else "UNVERIFIED",
                    fingerprint = fp
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun ensureAdminDefaults(adminUid: String, adminEmail: String) {
        val configRef = db.collection("config").document("security")
        if (!configRef.get().await().exists()) {
            configRef.set(
                mapOf(
                    "screenshotProtectionEnabled" to true,
                    "watermarkVideos" to true,
                    "autoLockMinutes" to 5L,
                    "maxSeats" to VaultConstants.MAX_APPROVED_USERS.toLong(),
                    "updatedBy" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(adminEmail, "VAULT_INITIALIZED", "config/security", "Root Admin cloud vault provisioned")
        }
        val existingCourses = db.collection("courses").limit(1).get().await()
        if (existingCourses.isEmpty) {
            val c1 = createCourseInternal(
                adminUid, adminEmail,
                "Neural Architecture Foundations",
                "Transformers, sparse attention, and applied reasoning pipelines.",
                "NEURAL CORE", "neural", "LEVEL 1", false
            )
            addVideoInternal(
                c1, adminEmail,
                "01. Attention Geometry & Token Routing", "18 min", "",
                "Core briefing on multi-head routing efficiency, KV cache compression, and practical context budgeting.",
                0L, false, emptyList()
            )
            val c2 = createCourseInternal(
                adminUid, adminEmail,
                "Zero-Trust Security Protocols",
                "Key management, threat modeling, and hardened vault operations.",
                "CRYPTO OPS", "security", "LEVEL 2", false
            )
            addVideoInternal(
                c2, adminEmail,
                "01. Threat Surfaces & Least Privilege", "21 min", "",
                "Mapping trust boundaries across mobile clients, Firestore security rules, and gated media delivery.",
                0L, false, emptyList()
            )
            val c3 = createCourseInternal(
                adminUid, adminEmail,
                "Distributed Compute Systems",
                "Low-latency inference clusters, observability, and scaling playbooks.",
                "SYSTEMS", "systems", "LEVEL 1", true
            )
            addVideoInternal(
                c3, adminEmail,
                "01. High-Throughput Inference Pipelines", "27 min", "",
                "Batching strategies, memory bandwidth constraints, and tail-latency SLAs for focused 10-seat teams.",
                0L, true, emptyList()
            )
        }
    }

    suspend fun updateOwnApplicantNote(note: String): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        pathProvider = { "users/${auth.currentUser?.uid ?: "unauth"}" }
    ) {
        val uid = requireUserId()
        db.collection("users").document(uid).update(
            mapOf(
                "note" to note.trim().take(240),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- Admin Member & 10-Seat Cap Management ---

    suspend fun approveMember(
        adminEmail: String,
        target: UserProfile,
        clearanceLevel: String = "LEVEL 1"
    ): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            require(target.role == UserRole.MEMBER) { "Admin account does not occupy a member seat." }
            val seatsSnap = db.collection("seats").get().await()
            val occupied = seatsSnap.documents.mapNotNull { it.getLong("seatNumber")?.toInt() }.toSet()
            val existingSeat = target.seatNumber?.toInt()
            if (target.status == UserStatus.APPROVED && existingSeat != null) {
                return Result.success(existingSeat)
            }
            check(occupied.size < VaultConstants.MAX_APPROVED_USERS) {
                "Seat cap reached (10/10). Revoke or remove a member first."
            }
            val freeSeat = (1..VaultConstants.MAX_APPROVED_USERS).firstOrNull { it !in occupied }
                ?: error("All 10 vault seats are full.")

            val batch = db.batch()
            batch.set(
                db.collection("seats").document("seat_$freeSeat"),
                mapOf(
                    "seatNumber" to freeSeat.toLong(),
                    "userId" to target.userId,
                    "memberEmail" to target.email,
                    "memberName" to target.fullName,
                    "assignedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(target.userId),
                mapOf(
                    "status" to UserStatus.APPROVED,
                    "seatNumber" to freeSeat.toLong(),
                    "clearanceLevel" to clearanceLevel,
                    "approvedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            appendAuditLog(
                actorEmail = adminEmail,
                action = "USER_APPROVED",
                target = target.email,
                details = "Seat #${freeSeat.toString().padStart(2, '0')}/10 assigned ($clearanceLevel)"
            )
            Result.success(freeSeat)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${target.userId}")
            Result.failure(e)
        }
    }

    suspend fun updateMemberStatus(
        adminEmail: String,
        target: UserProfile,
        newStatus: String
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        pathProvider = { "users/${target.userId}" }
    ) {
        requireUserId()
        require(target.role == UserRole.MEMBER) { "Cannot modify admin role status." }
        val batch = db.batch()
        val oldSeat = target.seatNumber?.toInt()
        val releaseSeat = newStatus == UserStatus.SUSPENDED || newStatus == UserStatus.REVOKED
        if (releaseSeat && oldSeat != null && oldSeat in 1..10) {
            batch.delete(db.collection("seats").document("seat_$oldSeat"))
        }
        val updates = mutableMapOf<String, Any?>(
            "status" to newStatus,
            "updatedAt" to FieldValue.serverTimestamp(),
            "seatNumber" to if (releaseSeat) null else target.seatNumber
        )
        if (newStatus == UserStatus.REVOKED) {
            updates["clearanceLevel"] = "REVOKED"
        }
        batch.update(db.collection("users").document(target.userId), updates)
        batch.commit().await()

        // If revoked, also strip their UID from every course & video grantedUids
        if (newStatus == UserStatus.REVOKED) {
            syncUserCourseGrants(adminEmail, target, target.clearanceLevel, emptySet())
        }
        appendAuditLog(
            actorEmail = adminEmail,
            action = "STATUS_$newStatus",
            target = target.email,
            details = if (releaseSeat) "Seat released and vault access locked" else "Status set to $newStatus"
        )
    }

    suspend fun syncUserCourseGrants(
        adminEmail: String,
        target: UserProfile,
        clearanceLevel: String,
        selectedCourseIds: Set<String>
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        pathProvider = { "users/${target.userId}" }
    ) {
        requireUserId()
        val allCourses = db.collection("courses").get().await()
            .toObjects(Course::class.java, ServerTimestampBehavior.ESTIMATE)

        val batch = db.batch()
        batch.update(
            db.collection("users").document(target.userId),
            mapOf(
                "clearanceLevel" to clearanceLevel,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        for (course in allCourses) {
            val currentlyGranted = target.userId in course.grantedUids
            val shouldBeGranted = course.id in selectedCourseIds
            if (currentlyGranted != shouldBeGranted) {
                val updatedUids = if (shouldBeGranted) {
                    (course.grantedUids + target.userId).distinct().take(VaultConstants.MAX_APPROVED_USERS)
                } else {
                    course.grantedUids.filter { it != target.userId }
                }
                batch.update(
                    db.collection("courses").document(course.id),
                    mapOf(
                        "grantedUids" to updatedUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                // Keep denormalized video grantedUids in sync for flat zero-get rules!
                val videosSnap = db.collection("courses").document(course.id)
                    .collection("videos").get().await()
                for (vidDoc in videosSnap.documents) {
                    batch.update(
                        vidDoc.reference,
                        mapOf(
                            "grantedUids" to updatedUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        }
        batch.commit().await()
        appendAuditLog(
            actorEmail = adminEmail,
            action = "ACCESS_UPDATED",
            target = target.email,
            details = "Clearance=$clearanceLevel • ${selectedCourseIds.size} course grant(s)"
        )
    }

    suspend fun deleteMember(adminEmail: String, target: UserProfile): Result<Unit> =
        runCatchingMutation(
            op = OperationType.DELETE,
            pathProvider = { "users/${target.userId}" }
        ) {
            requireUserId()
            require(target.role == UserRole.MEMBER) { "Root admin cannot be deleted." }
            syncUserCourseGrants(adminEmail, target, "REVOKED", emptySet())
            val batch = db.batch()
            val seat = target.seatNumber?.toInt()
            if (seat != null && seat in 1..10) {
                batch.delete(db.collection("seats").document("seat_$seat"))
            }
            batch.delete(db.collection("users").document(target.userId))
            batch.commit().await()
            appendAuditLog(
                actorEmail = adminEmail,
                action = "MEMBER_PURGED",
                target = target.email,
                details = "Profile deleted and seat released"
            )
        }

    // --- Courses & Videos ---

    private suspend fun createCourseInternal(
        adminUid: String,
        adminEmail: String,
        title: String,
        subtitle: String,
        category: String,
        coverKey: String,
        clearanceRequired: String,
        openToAllApproved: Boolean
    ): String {
        val docRef = db.collection("courses").document()
        docRef.set(
            mapOf(
                "title" to title.trim().take(80),
                "subtitle" to subtitle.trim().take(240),
                "category" to category.trim().uppercase().ifBlank { "NEURAL CORE" }.take(24),
                "coverKey" to coverKey,
                "clearanceRequired" to clearanceRequired,
                "openToAllApproved" to openToAllApproved,
                "grantedUids" to emptyList<String>(),
                "createdBy" to adminUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        appendAuditLog(
            actorEmail = adminEmail,
            action = "COURSE_CREATED",
            target = title.trim().take(80),
            details = if (openToAllApproved) "Open to all approved seats" else "Restricted ($clearanceRequired)"
        )
        return docRef.id
    }

    suspend fun createCourse(
        adminEmail: String,
        title: String,
        subtitle: String,
        category: String,
        coverKey: String,
        clearanceRequired: String,
        openToAllApproved: Boolean
    ): Result<String> = runCatchingMutation(
        op = OperationType.CREATE,
        pathProvider = { "courses" }
    ) {
        val uid = requireUserId()
        require(title.trim().length in 3..80) { "Course title must be 3–80 characters." }
        createCourseInternal(uid, adminEmail, title, subtitle, category, coverKey, clearanceRequired, openToAllApproved)
    }

    suspend fun toggleCourseOpenPolicy(adminEmail: String, course: Course): Result<Unit> =
        runCatchingMutation(
            op = OperationType.UPDATE,
            pathProvider = { "courses/${course.id}" }
        ) {
            requireUserId()
            val next = !course.openToAllApproved
            val batch = db.batch()
            batch.update(
                db.collection("courses").document(course.id),
                mapOf(
                    "openToAllApproved" to next,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val videosSnap = db.collection("courses").document(course.id)
                .collection("videos").get().await()
            for (doc in videosSnap.documents) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "openToAllApproved" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            appendAuditLog(
                actorEmail = adminEmail,
                action = "COURSE_POLICY",
                target = course.title,
                details = if (next) "Changed to All Approved Seats" else "Restricted to explicit grants"
            )
        }

    suspend fun deleteCourse(adminEmail: String, course: Course): Result<Unit> =
        runCatchingMutation(
            op = OperationType.DELETE,
            pathProvider = { "courses/${course.id}" }
        ) {
            requireUserId()
            val videosSnap = db.collection("courses").document(course.id)
                .collection("videos").get().await()
            val batch = db.batch()
            for (doc in videosSnap.documents) {
                batch.delete(doc.reference)
            }
            batch.delete(db.collection("courses").document(course.id))
            batch.commit().await()
            appendAuditLog(
                actorEmail = adminEmail,
                action = "COURSE_DELETED",
                target = course.title,
                details = "Removed course and ${videosSnap.size()} nested video(s)"
            )
        }

    private suspend fun addVideoInternal(
        courseId: String,
        adminEmail: String,
        title: String,
        durationLabel: String,
        sourceUrl: String,
        notes: String,
        orderIndex: Long,
        openToAllApproved: Boolean,
        grantedUids: List<String>
    ): String {
        val vidRef = db.collection("courses").document(courseId).collection("videos").document()
        vidRef.set(
            mapOf(
                "courseId" to courseId,
                "title" to title.trim().take(100),
                "durationLabel" to durationLabel.trim().ifBlank { "15 min" }.take(24),
                "sourceUrl" to sourceUrl.trim().take(1000),
                "notes" to notes.trim().take(1500),
                "orderIndex" to orderIndex,
                "openToAllApproved" to openToAllApproved,
                "grantedUids" to grantedUids.take(VaultConstants.MAX_APPROVED_USERS),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        appendAuditLog(
            actorEmail = adminEmail,
            action = "VIDEO_ADDED",
            target = title.trim().take(100),
            details = if (sourceUrl.isNotBlank()) "Verified HTTPS/content media attached" else "Encrypted briefing added"
        )
        return vidRef.id
    }

    suspend fun addVideo(
        adminEmail: String,
        course: Course,
        title: String,
        durationLabel: String,
        sourceUrl: String,
        notes: String,
        nextOrderIndex: Long
    ): Result<String> = runCatchingMutation(
        op = OperationType.CREATE,
        pathProvider = { "courses/${course.id}/videos" }
    ) {
        requireUserId()
        require(title.trim().length in 3..100) { "Video title must be 3–100 characters." }
        require(VaultCrypto.isSafeVideoSource(sourceUrl.trim())) {
            "Only secure https:// links or picked device videos are allowed."
        }
        addVideoInternal(
            courseId = course.id,
            adminEmail = adminEmail,
            title = title,
            durationLabel = durationLabel,
            sourceUrl = sourceUrl,
            notes = notes,
            orderIndex = nextOrderIndex,
            openToAllApproved = course.openToAllApproved,
            grantedUids = course.grantedUids
        )
    }

    suspend fun updateVideoMedia(
        adminEmail: String,
        video: CourseVideo,
        sourceUrl: String,
        notes: String
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        pathProvider = { "courses/${video.courseId}/videos/${video.id}" }
    ) {
        requireUserId()
        val cleanUrl = sourceUrl.trim()
        require(VaultCrypto.isSafeVideoSource(cleanUrl)) {
            "Only secure https:// links or picked device videos are permitted."
        }
        db.collection("courses").document(video.courseId)
            .collection("videos").document(video.id)
            .update(
                mapOf(
                    "sourceUrl" to cleanUrl.take(1000),
                    "notes" to notes.trim().take(1500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        appendAuditLog(
            actorEmail = adminEmail,
            action = "VIDEO_UPDATED",
            target = video.title,
            details = "Media source and notes updated"
        )
    }

    suspend fun deleteVideo(adminEmail: String, video: CourseVideo): Result<Unit> =
        runCatchingMutation(
            op = OperationType.DELETE,
            pathProvider = { "courses/${video.courseId}/videos/${video.id}" }
        ) {
            requireUserId()
            db.collection("courses").document(video.courseId)
                .collection("videos").document(video.id)
                .delete().await()
            appendAuditLog(
                actorEmail = adminEmail,
                action = "VIDEO_DELETED",
                target = video.title,
                details = "Removed module from course"
            )
        }

    // --- Per-User Progress ---

    suspend fun toggleVideoCompleted(courseId: String, videoId: String, completed: Boolean): Result<Unit> =
        runCatchingMutation(
            op = OperationType.WRITE,
            pathProvider = { "users/${auth.currentUser?.uid ?: "unauth"}/progress/$videoId" }
        ) {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("progress").document(videoId)
            if (completed) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "videoId" to videoId,
                        "courseId" to courseId,
                        "completed" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.delete().await()
            }
        }

    // --- Security Config & Audit Chain ---

    suspend fun updateSecurityConfig(
        adminEmail: String,
        config: SecurityConfig,
        details: String
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.WRITE,
        pathProvider = { "config/security" }
    ) {
        val uid = requireUserId()
        db.collection("config").document("security").set(
            mapOf(
                "screenshotProtectionEnabled" to config.screenshotProtectionEnabled,
                "watermarkVideos" to config.watermarkVideos,
                "autoLockMinutes" to config.autoLockMinutes,
                "maxSeats" to VaultConstants.MAX_APPROVED_USERS.toLong(),
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        appendAuditLog(adminEmail, "SECURITY_POLICY", "config/security", details)
    }

    private suspend fun appendAuditLog(
        actorEmail: String,
        action: String,
        target: String,
        details: String
    ) {
        try {
            val latestSnap = db.collection("audit_logs")
                .orderBy("eventTimestampMs", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()
            val prevHash = latestSnap.documents.firstOrNull()?.getString("entryHash")
                ?: VaultConstants.GENESIS_HASH
            val ts = System.currentTimeMillis()
            val cleanActor = actorEmail.take(120).ifBlank { "system@vault" }
            val cleanAction = action.take(60)
            val cleanTarget = target.take(160).ifBlank { "vault" }
            val cleanDetails = details.take(300)
            val entryHash = VaultCrypto.computeAuditHash(prevHash, ts, cleanActor, cleanAction, cleanTarget, cleanDetails)
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorEmail" to cleanActor,
                    "action" to cleanAction,
                    "target" to cleanTarget,
                    "details" to cleanDetails,
                    "prevHash" to prevHash,
                    "entryHash" to entryHash,
                    "eventTimestampMs" to ts,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "audit_logs")
        }
    }

    suspend fun verifyAuditChain(): Result<ChainVerificationResult> = runCatching {
        val entries = db.collection("audit_logs")
            .orderBy("eventTimestampMs", Query.Direction.ASCENDING)
            .get()
            .await()
            .toObjects(AuditLogEntry::class.java, ServerTimestampBehavior.ESTIMATE)
        var expectedPrev = VaultConstants.GENESIS_HASH
        for (entry in entries) {
            if (entry.prevHash != expectedPrev) {
                return@runCatching ChainVerificationResult(
                    isValid = false,
                    totalEntries = entries.size,
                    brokenAtEntryId = entry.id
                )
            }
            val recomputed = VaultCrypto.computeAuditHash(
                entry.prevHash,
                entry.eventTimestampMs,
                entry.actorEmail,
                entry.action,
                entry.target,
                entry.details
            )
            if (recomputed != entry.entryHash) {
                return@runCatching ChainVerificationResult(
                    isValid = false,
                    totalEntries = entries.size,
                    brokenAtEntryId = entry.id
                )
            }
            expectedPrev = entry.entryHash
        }
        ChainVerificationResult(isValid = true, totalEntries = entries.size)
    }

    // --- 1 Admin + 9 Member Username/Password Vault Credentials (PBKDF2-HMAC-SHA256) ---

    suspend fun saveAdminVaultCredential(
        adminEmail: String,
        rawUsername: String,
        rawPassword: String
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.WRITE,
        pathProvider = { "config/admin_vault" }
    ) {
        val uid = requireUserId()
        val username = normalizeUsername(rawUsername)
        require(isValidVaultUsername(username)) {
            "Admin username must be 3–32 chars (lowercase letters, numbers, '.', '_', '-')."
        }
        require(rawPassword.length >= 6) {
            "Admin password must be at least 6 characters."
        }
        val (salt, hash) = withContext(Dispatchers.Default) {
            val s = VaultCrypto.generateSaltBase64()
            s to VaultCrypto.hashPassword(rawPassword, s)
        }
        db.collection("config").document("admin_vault").set(
            mapOf(
                "username" to username,
                "salt" to salt,
                "passwordHash" to hash,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        appendAuditLog(
            actorEmail = adminEmail,
            action = "ADMIN_VAULT_PW_SET",
            target = "@$username",
            details = "Root Admin vault password updated (PBKDF2-HMAC-SHA256)"
        )
    }

    suspend fun saveVaultSlot(
        adminEmail: String,
        slotNumber: Int,
        rawUsername: String,
        rawDisplayName: String,
        rawPasswordOrBlank: String,
        active: Boolean,
        clearanceLevel: String,
        grantedCourseIds: List<String>,
        existingSlot: VaultSlot?,
        adminUsername: String?
    ): Result<Unit> = runCatchingMutation(
        op = if (existingSlot == null) OperationType.CREATE else OperationType.UPDATE,
        pathProvider = { "vault_slots/slot_$slotNumber" }
    ) {
        requireUserId()
        require(slotNumber in 1..MAX_MEMBER_CREDENTIAL_SLOTS) {
            "Only 9 member credential slots (1–9) are allowed alongside the Admin account."
        }
        val username = normalizeUsername(rawUsername)
        require(isValidVaultUsername(username)) {
            "Username must be 3–32 chars (letters, numbers, '.', '_', '-')."
        }
        require(adminUsername == null || !username.equals(adminUsername, ignoreCase = true)) {
            "Member username cannot match the Admin username."
        }
        val displayName = rawDisplayName.trim().take(60)
        require(displayName.isNotEmpty()) { "Display name is required." }

        // Prevent duplicate usernames across the 9 slots
        val existingSnap = db.collection("vault_slots").get().await()
        val clash = existingSnap.documents.any { doc ->
            doc.id != "slot_$slotNumber" && doc.getString("username").equals(username, ignoreCase = true)
        }
        require(!clash) { "Username '@$username' is already used by another slot." }

        val (salt, hash) = if (rawPasswordOrBlank.isNotEmpty()) {
            require(rawPasswordOrBlank.length >= 6) {
                "Password must be at least 6 characters."
            }
            withContext(Dispatchers.Default) {
                val s = VaultCrypto.generateSaltBase64()
                s to VaultCrypto.hashPassword(rawPasswordOrBlank, s)
            }
        } else {
            requireNotNull(existingSlot) { "Password is required when creating a new member slot." }
            existingSlot.salt to existingSlot.passwordHash
        }

        val fp = VaultCrypto.shortFingerprint("slot_$slotNumber|$username")
        val docRef = db.collection("vault_slots").document("slot_$slotNumber")
        val boundedGrants = grantedCourseIds.distinct().take(50)

        if (existingSlot == null) {
            docRef.set(
                mapOf(
                    "slotNumber" to slotNumber.toLong(),
                    "username" to username,
                    "displayName" to displayName,
                    "salt" to salt,
                    "passwordHash" to hash,
                    "active" to active,
                    "clearanceLevel" to clearanceLevel,
                    "grantedCourseIds" to boundedGrants,
                    "fingerprint" to fp,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.update(
                mapOf(
                    "username" to username,
                    "displayName" to displayName,
                    "salt" to salt,
                    "passwordHash" to hash,
                    "active" to active,
                    "clearanceLevel" to clearanceLevel,
                    "grantedCourseIds" to boundedGrants,
                    "fingerprint" to fp,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        appendAuditLog(
            actorEmail = adminEmail,
            action = if (existingSlot == null) "SLOT_CREATED" else "SLOT_UPDATED",
            target = "SLOT #0$slotNumber (@$username)",
            details = "${if (active) "Active" else "Locked"} • $clearanceLevel • ${boundedGrants.size} course(s)"
        )
    }

    suspend fun toggleVaultSlotActive(adminEmail: String, slot: VaultSlot): Result<Unit> =
        runCatchingMutation(
            op = OperationType.UPDATE,
            pathProvider = { "vault_slots/slot_${slot.slotNumber}" }
        ) {
            requireUserId()
            val nextActive = !slot.active
            db.collection("vault_slots").document("slot_${slot.slotNumber}")
                .update(
                    mapOf(
                        "active" to nextActive,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            appendAuditLog(
                actorEmail = adminEmail,
                action = if (nextActive) "SLOT_ENABLED" else "SLOT_LOCKED",
                target = "SLOT #0${slot.slotNumber} (@${slot.username})",
                details = if (nextActive) "Username/password login re-enabled" else "Login temporarily locked by Admin"
            )
        }

    suspend fun deleteVaultSlot(adminEmail: String, slot: VaultSlot): Result<Unit> =
        runCatchingMutation(
            op = OperationType.DELETE,
            pathProvider = { "vault_slots/slot_${slot.slotNumber}" }
        ) {
            requireUserId()
            db.collection("vault_slots").document("slot_${slot.slotNumber}").delete().await()
            appendAuditLog(
                actorEmail = adminEmail,
                action = "SLOT_CLEARED",
                target = "SLOT #0${slot.slotNumber} (@${slot.username})",
                details = "Credential slot wiped and freed for reassignment"
            )
        }

    suspend fun verifyVaultCredentials(
        rawUsername: String,
        rawPassword: String,
        adminCred: AdminVaultCredential?,
        slots: List<VaultSlot>
    ): VaultLoginOutcome = withContext(Dispatchers.Default) {
        val username = normalizeUsername(rawUsername)
        if (username.isEmpty() || rawPassword.isEmpty()) {
            return@withContext VaultLoginOutcome.InvalidCredentials
        }
        if (adminCred != null && username == adminCred.username.lowercase()) {
            val ok = VaultCrypto.verifyPassword(rawPassword, adminCred.salt, adminCred.passwordHash)
            return@withContext if (ok) VaultLoginOutcome.AdminUnlocked
            else VaultLoginOutcome.InvalidCredentials
        }
        val matchedSlot = slots.firstOrNull { it.username.equals(username, ignoreCase = true) }
            ?: return@withContext VaultLoginOutcome.InvalidCredentials
        val ok = VaultCrypto.verifyPassword(rawPassword, matchedSlot.salt, matchedSlot.passwordHash)
        if (!ok) return@withContext VaultLoginOutcome.InvalidCredentials
        if (!matchedSlot.active) return@withContext VaultLoginOutcome.SlotLocked
        VaultLoginOutcome.MemberUnlocked(matchedSlot)
    }

    private fun normalizeUsername(raw: String): String = raw.trim().lowercase()

    private fun isValidVaultUsername(username: String): Boolean =
        username.length in 3..32 && username.matches(Regex("^[a-z0-9._-]+$"))

    sealed class VaultLoginOutcome {
        data object AdminUnlocked : VaultLoginOutcome()
        data class MemberUnlocked(val slot: VaultSlot) : VaultLoginOutcome()
        data object SlotLocked : VaultLoginOutcome()
        data object InvalidCredentials : VaultLoginOutcome()
    }

    private suspend fun <T> runCatchingMutation(
        op: OperationType,
        pathProvider: () -> String,
        block: suspend () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, pathProvider())
            Result.failure(e)
        }
    }
}
