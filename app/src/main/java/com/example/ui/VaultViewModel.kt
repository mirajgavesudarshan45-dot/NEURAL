package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminVaultCredential
import com.example.data.AuditLogEntry
import com.example.data.ChainVerificationResult
import com.example.data.Course
import com.example.data.CourseVideo
import com.example.data.SecurityConfig
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.UserStatus
import com.example.data.VaultConstants
import com.example.data.VaultRepository
import com.example.data.VaultSlot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminTab(val label: String) {
    COMMAND("Command"),
    MEMBERS("Members"),
    COURSES("Courses"),
    SECURITY("Security")
}

enum class MemberTab(val label: String) {
    LIBRARY("Library"),
    CLEARANCE("Clearance")
}

data class VaultFeedback(
    val message: String,
    val isError: Boolean = false,
    val id: Long = System.nanoTime()
)

sealed class VaultSessionMode {
    data object Locked : VaultSessionMode()
    data object AdminUnlocked : VaultSessionMode()
    data class SlotMember(val slot: VaultSlot) : VaultSessionMode()
}

data class VaultUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val currentUser: UserProfile? = null,
    val adminTab: AdminTab = AdminTab.COMMAND,
    val memberTab: MemberTab = MemberTab.LIBRARY,
    val selectedCourseId: String? = null,
    val selectedVideoId: String? = null,
    val feedback: VaultFeedback? = null,
    val chainResult: ChainVerificationResult? = null,
    val isVerifyingChain: Boolean = false,
    val users: List<UserProfile> = emptyList(),
    val courses: List<Course> = emptyList(),
    val activeCourseVideos: List<CourseVideo> = emptyList(),
    val completedVideoIds: Set<String> = emptySet(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val securityConfig: SecurityConfig = SecurityConfig(),
    val autoLockTriggered: Boolean = false,
    val adminVaultCredential: AdminVaultCredential? = null,
    val vaultCredentialLoaded: Boolean = false,
    val vaultSlots: List<VaultSlot> = emptyList(),
    val vaultSession: VaultSessionMode = VaultSessionMode.Locked,
    val vaultLoginInProgress: Boolean = false,
    val vaultLoginError: String? = null,
    val failedVaultAttempts: Int = 0,
    val vaultLockoutUntilMs: Long = 0L
) {
    val isRootAdminAccount: Boolean get() = currentUser?.role == UserRole.ADMIN
    val isAdmin: Boolean get() = isRootAdminAccount && vaultSession is VaultSessionMode.AdminUnlocked
    val activeSlotMember: VaultSlot?
        get() = (vaultSession as? VaultSessionMode.SlotMember)?.let { active ->
            vaultSlots.firstOrNull { it.slotNumber == active.slot.slotNumber } ?: active.slot
        }
    val isApprovedMember: Boolean
        get() = currentUser?.role == UserRole.MEMBER && currentUser?.status == UserStatus.APPROVED
    val approvedMembers: List<UserProfile>
        get() = users.filter { it.role == UserRole.MEMBER && it.status == UserStatus.APPROVED }
    val pendingMembers: List<UserProfile>
        get() = users.filter { it.role == UserRole.MEMBER && it.status == UserStatus.PENDING }
    val lockedMembers: List<UserProfile>
        get() = users.filter {
            it.role == UserRole.MEMBER &&
                (it.status == UserStatus.SUSPENDED || it.status == UserStatus.REVOKED)
        }
    val seatsUsed: Int get() = approvedMembers.size
    val seatsRemaining: Int get() = (VaultConstants.MAX_APPROVED_USERS - seatsUsed).coerceAtLeast(0)

    val visibleCourses: List<Course>
        get() {
            val slot = activeSlotMember
            return if (slot != null) {
                courses.filter { it.openToAllApproved || it.id in slot.grantedCourseIds }
            } else {
                courses
            }
        }

    val selectedCourse: Course?
        get() = selectedCourseId?.let { id -> visibleCourses.firstOrNull { it.id == id } }

    val selectedVideo: CourseVideo?
        get() = selectedVideoId?.let { vid -> activeCourseVideos.firstOrNull { it.id == vid } }

    fun grantedCourseIdsForUser(uid: String): Set<String> =
        courses.filter { uid in it.grantedUids }.map { it.id }.toSet()
}

class VaultViewModel(
    private val repository: VaultRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    private var roleListenersJob: Job? = null
    private var videosListenerJob: Job? = null
    private var activeRoleKey: String? = null
    private var lastActivityMs: Long = System.currentTimeMillis()

    init {
        startBootstrapAndObservers()
        startInactivityWatcher()
    }

    private fun startBootstrapAndObservers() {
        viewModelScope.launch {
            val bootstrapResult = repository.ensureUserProfileExists()
            bootstrapResult.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Failed to initialize cloud vault profile."
                    )
                }
            }
            // Observe current user profile in real time (changes when Admin approves/revokes!)
            repository.observeCurrentUserProfile(currentUserId)
                .map { profile -> profile }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Profile listener error", root)
                    _uiState.update { it.copy(isLoading = false, errorMessage = root.message ?: "Profile sync error") }
                }
                .collect { profile ->
                    if (profile != null) {
                        _uiState.update { it.copy(isLoading = false, currentUser = profile, errorMessage = null) }
                        val roleKey = "${profile.role}_${profile.status}"
                        if (roleKey != activeRoleKey) {
                            activeRoleKey = roleKey
                            attachRoleScopedListeners(profile)
                        }
                    } else {
                        _uiState.update { it.copy(isLoading = false) }
                    }
                }
        }
    }

    private fun attachRoleScopedListeners(profile: UserProfile) {
        roleListenersJob?.cancel()
        videosListenerJob?.cancel()
        roleListenersJob = viewModelScope.launch {
            // Security config is readable by all signed-in users
            launch {
                repository.observeSecurityConfig(currentUserId)
                    .catch { handleStreamError("config", it) }
                    .collect { cfg -> _uiState.update { it.copy(securityConfig = cfg) } }
            }

            when {
                profile.role == UserRole.ADMIN -> {
                    launch {
                        repository.observeAllUsers(currentUserId)
                            .catch { handleStreamError("users", it) }
                            .collect { list -> _uiState.update { it.copy(users = list) } }
                    }
                    launch {
                        repository.observeAdminCourses(currentUserId)
                            .catch { handleStreamError("admin_courses", it) }
                            .collect { list -> _uiState.update { it.copy(courses = list) } }
                    }
                    launch {
                        repository.observeAuditLogs(currentUserId)
                            .catch { handleStreamError("audit_logs", it) }
                            .collect { logs -> _uiState.update { it.copy(auditLogs = logs) } }
                    }
                    launch {
                        repository.observeUserProgress(currentUserId)
                            .catch { handleStreamError("progress", it) }
                            .collect { done -> _uiState.update { it.copy(completedVideoIds = done) } }
                    }
                    launch {
                        repository.observeAdminVaultCredential(currentUserId)
                            .catch { handleStreamError("admin_vault", it) }
                            .collect { cred ->
                                _uiState.update {
                                    it.copy(adminVaultCredential = cred, vaultCredentialLoaded = true)
                                }
                            }
                    }
                    launch {
                        repository.observeVaultSlots(currentUserId)
                            .catch { handleStreamError("vault_slots", it) }
                            .collect { slots ->
                                _uiState.update { state ->
                                    // Immediately lock a live slot member if Admin locks/deletes their slot!
                                    val active = state.vaultSession as? VaultSessionMode.SlotMember
                                    val updatedSlot = active?.let { a -> slots.firstOrNull { it.slotNumber == a.slot.slotNumber } }
                                    val nextSession = if (active != null && (updatedSlot == null || !updatedSlot.active)) {
                                        VaultSessionMode.Locked
                                    } else {
                                        state.vaultSession
                                    }
                                    state.copy(vaultSlots = slots, vaultSession = nextSession)
                                }
                            }
                    }
                    verifyAuditChain()
                }
                profile.status == UserStatus.APPROVED -> {
                    launch {
                        repository.observeMemberCourses(currentUserId)
                            .catch { handleStreamError("member_courses", it) }
                            .collect { list -> _uiState.update { it.copy(courses = list) } }
                    }
                    launch {
                        repository.observeUserProgress(currentUserId)
                            .catch { handleStreamError("progress", it) }
                            .collect { done -> _uiState.update { it.copy(completedVideoIds = done) } }
                    }
                }
                else -> {
                    // Pending / Suspended / Revoked: wipe any cached course data immediately
                    _uiState.update {
                        it.copy(
                            courses = emptyList(),
                            activeCourseVideos = emptyList(),
                            selectedCourseId = null,
                            selectedVideoId = null
                        )
                    }
                }
            }
        }
    }

    private fun handleStreamError(source: String, error: Throwable) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w(TAG, "Stream error on $source", root)
        emitFeedback(root.localizedMessage ?: "Sync error on $source", isError = true)
    }

    private fun startInactivityWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(2000L)
                val state = _uiState.value
                val mins = state.securityConfig.autoLockMinutes.toInt()
                if (mins > 0 && System.currentTimeMillis() - lastActivityMs >= mins * 60_000L) {
                    if (state.isRootAdminAccount && state.vaultSession !is VaultSessionMode.Locked) {
                        lockVaultSession()
                    } else if (!state.isRootAdminAccount) {
                        _uiState.update { it.copy(autoLockTriggered = true) }
                    }
                }
            }
        }
    }

    fun registerUserInteraction() {
        lastActivityMs = System.currentTimeMillis()
    }

    fun dismissFeedback() {
        _uiState.update { it.copy(feedback = null) }
    }

    fun selectAdminTab(tab: AdminTab) {
        registerUserInteraction()
        _uiState.update { it.copy(adminTab = tab, selectedCourseId = null, selectedVideoId = null) }
    }

    fun selectMemberTab(tab: MemberTab) {
        registerUserInteraction()
        _uiState.update { it.copy(memberTab = tab, selectedCourseId = null, selectedVideoId = null) }
    }

    fun openCourse(courseId: String) {
        registerUserInteraction()
        val isCloudAdmin = _uiState.value.isRootAdminAccount
        _uiState.update {
            it.copy(selectedCourseId = courseId, selectedVideoId = null, activeCourseVideos = emptyList())
        }
        videosListenerJob?.cancel()
        videosListenerJob = viewModelScope.launch {
            repository.observeCourseVideos(currentUserId, courseId, isCloudAdmin)
                .catch { handleStreamError("videos", it) }
                .collect { vids -> _uiState.update { it.copy(activeCourseVideos = vids) } }
        }
    }

    fun closeCourse() {
        registerUserInteraction()
        videosListenerJob?.cancel()
        _uiState.update { it.copy(selectedCourseId = null, selectedVideoId = null, activeCourseVideos = emptyList()) }
    }

    fun openVideo(videoId: String) {
        registerUserInteraction()
        _uiState.update { it.copy(selectedVideoId = videoId) }
    }

    fun closeVideo() {
        registerUserInteraction()
        _uiState.update { it.copy(selectedVideoId = null) }
    }

    fun updateApplicantNote(note: String) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateOwnApplicantNote(note)
                .onSuccess { emitFeedback("Request note saved for Admin review.") }
                .onFailure { emitFeedback(it.localizedMessage ?: "Failed to save note.", isError = true) }
        }
    }

    // --- Admin Member Actions ---
    fun approveMember(target: UserProfile, clearanceLevel: String = "LEVEL 1") {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.approveMember(adminEmail, target, clearanceLevel)
                .onSuccess { seat ->
                    emitFeedback("Approved ${target.fullName} • Seat #${seat.toString().padStart(2, '0')}/10.")
                }
                .onFailure { emitFeedback(it.localizedMessage ?: "Approval failed.", isError = true) }
        }
    }

    fun updateMemberStatus(target: UserProfile, newStatus: String) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.updateMemberStatus(adminEmail, target, newStatus)
                .onSuccess { emitFeedback("${target.fullName} marked $newStatus.") }
                .onFailure { emitFeedback(it.localizedMessage ?: "Status update failed.", isError = true) }
        }
    }

    fun saveMemberAccess(
        target: UserProfile,
        clearanceLevel: String,
        selectedCourseIds: Set<String>,
        onSuccess: () -> Unit
    ) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.syncUserCourseGrants(adminEmail, target, clearanceLevel, selectedCourseIds)
                .onSuccess {
                    emitFeedback("Updated clearance & ${selectedCourseIds.size} course grant(s).")
                    onSuccess()
                }
                .onFailure { emitFeedback(it.localizedMessage ?: "Access update failed.", isError = true) }
        }
    }

    fun deleteMember(target: UserProfile) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.deleteMember(adminEmail, target)
                .onSuccess { emitFeedback("Member removed & seat released.") }
                .onFailure { emitFeedback(it.localizedMessage ?: "Deletion failed.", isError = true) }
        }
    }

    // --- Course & Video Actions ---
    fun createCourse(
        title: String,
        subtitle: String,
        category: String,
        coverKey: String,
        clearanceRequired: String,
        openToAllApproved: Boolean,
        onSuccess: () -> Unit
    ) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.createCourse(
                adminEmail, title, subtitle, category, coverKey, clearanceRequired, openToAllApproved
            ).onSuccess {
                emitFeedback("Course published to cloud vault.")
                onSuccess()
            }.onFailure { emitFeedback(it.localizedMessage ?: "Course creation failed.", isError = true) }
        }
    }

    fun toggleCoursePolicy(course: Course) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.toggleCourseOpenPolicy(adminEmail, course)
                .onSuccess {
                    emitFeedback(
                        if (!course.openToAllApproved) "Now open to all approved seats."
                        else "Restricted to explicit member grants."
                    )
                }
                .onFailure { emitFeedback(it.localizedMessage ?: "Update failed.", isError = true) }
        }
    }

    fun deleteCourse(course: Course) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.deleteCourse(adminEmail, course)
                .onSuccess {
                    closeCourse()
                    emitFeedback("Course removed from cloud vault.")
                }
                .onFailure { emitFeedback(it.localizedMessage ?: "Delete failed.", isError = true) }
        }
    }

    fun addVideo(
        course: Course,
        title: String,
        durationLabel: String,
        sourceUrl: String,
        notes: String,
        onSuccess: () -> Unit
    ) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        val nextOrder = (_uiState.value.activeCourseVideos.maxOfOrNull { it.orderIndex } ?: -1L) + 1L
        viewModelScope.launch {
            repository.addVideo(adminEmail, course, title, durationLabel, sourceUrl, notes, nextOrder)
                .onSuccess {
                    emitFeedback("Video module added.")
                    onSuccess()
                }
                .onFailure { emitFeedback(it.localizedMessage ?: "Could not add video.", isError = true) }
        }
    }

    fun updateVideoMedia(
        video: CourseVideo,
        sourceUrl: String,
        notes: String,
        onSuccess: () -> Unit
    ) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.updateVideoMedia(adminEmail, video, sourceUrl, notes)
                .onSuccess {
                    emitFeedback("Video updated in cloud vault.")
                    onSuccess()
                }
                .onFailure { emitFeedback(it.localizedMessage ?: "Update failed.", isError = true) }
        }
    }

    fun deleteVideo(video: CourseVideo) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.deleteVideo(adminEmail, video)
                .onSuccess {
                    if (_uiState.value.selectedVideoId == video.id) closeVideo()
                    emitFeedback("Video deleted.")
                }
                .onFailure { emitFeedback(it.localizedMessage ?: "Delete failed.", isError = true) }
        }
    }

    fun toggleVideoCompleted(courseId: String, videoId: String) {
        registerUserInteraction()
        val next = videoId !in _uiState.value.completedVideoIds
        viewModelScope.launch {
            repository.toggleVideoCompleted(courseId, videoId, next)
                .onFailure { emitFeedback(it.localizedMessage ?: "Progress sync failed.", isError = true) }
        }
    }

    // --- Security Config ---
    fun updateScreenshotProtection(enabled: Boolean) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        val next = _uiState.value.securityConfig.copy(screenshotProtectionEnabled = enabled)
        viewModelScope.launch {
            repository.updateSecurityConfig(
                adminEmail, next, if (enabled) "FLAG_SECURE enabled" else "FLAG_SECURE disabled"
            ).onSuccess {
                emitFeedback(if (enabled) "Screenshot shield enabled." else "Screenshot shield disabled.")
            }
        }
    }

    fun updateWatermarkVideos(enabled: Boolean) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        val next = _uiState.value.securityConfig.copy(watermarkVideos = enabled)
        viewModelScope.launch {
            repository.updateSecurityConfig(
                adminEmail, next, if (enabled) "Forensic watermark enabled" else "Forensic watermark disabled"
            )
        }
    }

    fun updateAutoLockMinutes(minutes: Int) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        val next = _uiState.value.securityConfig.copy(autoLockMinutes = minutes.toLong())
        viewModelScope.launch {
            repository.updateSecurityConfig(
                adminEmail, next, if (minutes == 0) "Auto-lock disabled" else "Auto-lock set to ${minutes}m"
            ).onSuccess {
                emitFeedback(if (minutes == 0) "Auto-lock turned off." else "Auto-lock: ${minutes}m idle.")
            }
        }
    }

    fun verifyAuditChain() {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isVerifyingChain = true) }
            repository.verifyAuditChain()
                .onSuccess { res -> _uiState.update { it.copy(chainResult = res, isVerifyingChain = false) } }
                .onFailure {
                    _uiState.update { it.copy(isVerifyingChain = false) }
                    emitFeedback("Could not verify audit chain.", isError = true)
                }
        }
    }

    // --- 1 Admin + 9 Member Username/Password Vault Actions ---

    fun clearVaultLoginError() {
        _uiState.update { it.copy(vaultLoginError = null) }
    }

    fun lockVaultSession() {
        registerUserInteraction()
        videosListenerJob?.cancel()
        _uiState.update {
            it.copy(
                vaultSession = VaultSessionMode.Locked,
                selectedCourseId = null,
                selectedVideoId = null,
                activeCourseVideos = emptyList(),
                vaultLoginError = null
            )
        }
    }

    fun attemptVaultLogin(username: String, password: String) {
        registerUserInteraction()
        val now = System.currentTimeMillis()
        val current = _uiState.value
        if (current.vaultLockoutUntilMs > now) {
            val secs = ((current.vaultLockoutUntilMs - now) / 1000L).coerceAtLeast(1L)
            _uiState.update { it.copy(vaultLoginError = "Too many failed attempts. Try again in ${secs}s.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(vaultLoginInProgress = true, vaultLoginError = null) }
            val outcome = repository.verifyVaultCredentials(
                rawUsername = username,
                rawPassword = password,
                adminCred = current.adminVaultCredential,
                slots = current.vaultSlots
            )
            when (outcome) {
                is VaultRepository.VaultLoginOutcome.AdminUnlocked -> {
                    _uiState.update {
                        it.copy(
                            vaultSession = VaultSessionMode.AdminUnlocked,
                            vaultLoginInProgress = false,
                            failedVaultAttempts = 0,
                            vaultLockoutUntilMs = 0L,
                            adminTab = AdminTab.COMMAND,
                            selectedCourseId = null,
                            selectedVideoId = null
                        )
                    }
                    emitFeedback("Admin vault unlocked.")
                }
                is VaultRepository.VaultLoginOutcome.MemberUnlocked -> {
                    _uiState.update {
                        it.copy(
                            vaultSession = VaultSessionMode.SlotMember(outcome.slot),
                            vaultLoginInProgress = false,
                            failedVaultAttempts = 0,
                            vaultLockoutUntilMs = 0L,
                            memberTab = MemberTab.LIBRARY,
                            selectedCourseId = null,
                            selectedVideoId = null
                        )
                    }
                    emitFeedback("Welcome, ${outcome.slot.displayName} (Slot #0${outcome.slot.slotNumber}).")
                }
                is VaultRepository.VaultLoginOutcome.SlotLocked -> {
                    _uiState.update {
                        it.copy(
                            vaultLoginInProgress = false,
                            vaultLoginError = "This member slot is currently locked by the Admin."
                        )
                    }
                }
                is VaultRepository.VaultLoginOutcome.InvalidCredentials -> {
                    val attempts = current.failedVaultAttempts + 1
                    val lockoutMs = if (attempts >= 5) System.currentTimeMillis() + 30_000L else 0L
                    _uiState.update {
                        it.copy(
                            vaultLoginInProgress = false,
                            failedVaultAttempts = attempts,
                            vaultLockoutUntilMs = lockoutMs,
                            vaultLoginError = if (lockoutMs > 0L) {
                                "5 failed attempts. Vault login locked for 30s."
                            } else {
                                "Invalid username or password. ($attempts/5)"
                            }
                        )
                    }
                }
            }
        }
    }

    fun saveAdminVaultPassword(
        username: String,
        password: String,
        unlockAfterSave: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isRootAdminAccount) return
        viewModelScope.launch {
            _uiState.update { it.copy(vaultLoginInProgress = true, vaultLoginError = null) }
            repository.saveAdminVaultCredential(adminEmail, username, password)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            vaultLoginInProgress = false,
                            vaultSession = if (unlockAfterSave) VaultSessionMode.AdminUnlocked else it.vaultSession
                        )
                    }
                    emitFeedback("Admin username & password saved (PBKDF2-SHA256).")
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            vaultLoginInProgress = false,
                            vaultLoginError = err.localizedMessage ?: "Failed to save Admin password."
                        )
                    }
                }
        }
    }

    fun saveVaultSlot(
        slotNumber: Int,
        username: String,
        displayName: String,
        passwordOrBlank: String,
        active: Boolean,
        clearanceLevel: String,
        grantedCourseIds: List<String>,
        onSuccess: () -> Unit
    ) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        val existingSlot = _uiState.value.vaultSlots.firstOrNull { it.slotNumber.toInt() == slotNumber }
        val adminUsername = _uiState.value.adminVaultCredential?.username
        viewModelScope.launch {
            repository.saveVaultSlot(
                adminEmail = adminEmail,
                slotNumber = slotNumber,
                rawUsername = username,
                rawDisplayName = displayName,
                rawPasswordOrBlank = passwordOrBlank,
                active = active,
                clearanceLevel = clearanceLevel,
                grantedCourseIds = grantedCourseIds,
                existingSlot = existingSlot,
                adminUsername = adminUsername
            ).onSuccess {
                emitFeedback("Slot #0$slotNumber saved (@${username.trim().lowercase()}).")
                onSuccess()
            }.onFailure { err ->
                emitFeedback(err.localizedMessage ?: "Could not save credential slot.", isError = true)
            }
        }
    }

    fun toggleVaultSlotActive(slot: VaultSlot) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.toggleVaultSlotActive(adminEmail, slot)
                .onSuccess {
                    emitFeedback(
                        if (!slot.active) "Slot #0${slot.slotNumber} unlocked."
                        else "Slot #0${slot.slotNumber} locked."
                    )
                }
                .onFailure { err -> emitFeedback(err.localizedMessage ?: "Update failed.", isError = true) }
        }
    }

    fun deleteVaultSlot(slot: VaultSlot) {
        val adminEmail = _uiState.value.currentUser?.email ?: return
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            repository.deleteVaultSlot(adminEmail, slot)
                .onSuccess { emitFeedback("Slot #0${slot.slotNumber} cleared.") }
                .onFailure { err -> emitFeedback(err.localizedMessage ?: "Delete failed.", isError = true) }
        }
    }

    private fun emitFeedback(message: String, isError: Boolean = false) {
        _uiState.update { it.copy(feedback = VaultFeedback(message = message, isError = isError)) }
    }

    private companion object {
        const val TAG = "VaultVM"
    }
}
