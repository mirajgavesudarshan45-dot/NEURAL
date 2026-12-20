package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object UserRole {
    const val ADMIN = "ADMIN"
    const val MEMBER = "MEMBER"
}

object UserStatus {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val SUSPENDED = "SUSPENDED"
    const val REVOKED = "REVOKED"
}

object VaultConstants {
    const val ROOT_ADMIN_EMAIL = "mirajgavesudarshan45@gmail.com"
    const val MAX_APPROVED_USERS = 10
    const val GENESIS_HASH = "0000000000000000000000000000000000000000000000000000000000000000"
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val role: String = UserRole.MEMBER,
    val status: String = UserStatus.PENDING,
    val seatNumber: Long? = null,
    val clearanceLevel: String = "UNVERIFIED",
    val fingerprint: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val approvedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SeatAllocation(
    @DocumentId val id: String = "",
    val seatNumber: Long = 0L,
    val userId: String = "",
    val memberEmail: String = "",
    val memberName: String = "",
    @ServerTimestamp val assignedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Course(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val category: String = "NEURAL CORE",
    val coverKey: String = "neural",
    val clearanceRequired: String = "LEVEL 1",
    val openToAllApproved: Boolean = false,
    val grantedUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CourseVideo(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val title: String = "",
    val durationLabel: String = "15 min",
    val sourceUrl: String = "",
    val notes: String = "",
    val orderIndex: Long = 0L,
    val openToAllApproved: Boolean = false,
    val grantedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    val courseId: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val target: String = "",
    val details: String = "",
    val prevHash: String = "",
    val entryHash: String = "",
    val eventTimestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecurityConfig(
    @DocumentId val id: String = "",
    val screenshotProtectionEnabled: Boolean = true,
    val watermarkVideos: Boolean = true,
    val autoLockMinutes: Long = 5L,
    val maxSeats: Long = VaultConstants.MAX_APPROVED_USERS.toLong(),
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ChainVerificationResult(
    val isValid: Boolean,
    val totalEntries: Int,
    val brokenAtEntryId: String? = null,
    val verifiedAtMs: Long = System.currentTimeMillis()
)

const val MAX_MEMBER_CREDENTIAL_SLOTS = 9

@Keep
@IgnoreExtraProperties
data class AdminVaultCredential(
    @DocumentId val id: String = "",
    val username: String = "admin",
    val salt: String = "",
    val passwordHash: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VaultSlot(
    @DocumentId val id: String = "",
    val slotNumber: Long = 0L,
    val username: String = "",
    val displayName: String = "",
    val salt: String = "",
    val passwordHash: String = "",
    val active: Boolean = true,
    val clearanceLevel: String = "LEVEL 1",
    val grantedCourseIds: List<String> = emptyList(),
    val fingerprint: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

