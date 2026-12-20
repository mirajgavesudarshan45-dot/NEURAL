package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MAX_MEMBER_CREDENTIAL_SLOTS
import com.example.data.UserProfile
import com.example.data.VaultConstants
import com.example.data.VaultSlot
import com.example.ui.VaultUiState
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.UserStatusPill
import com.example.ui.components.VaultGlassCard
import com.example.ui.components.formatVaultTimestamp
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OpticalCyan
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonContainer
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MemberAccountScreen(
    user: UserProfile,
    state: VaultUiState,
    onLockVault: () -> Unit,
    slotMember: VaultSlot? = null,
    modifier: Modifier = Modifier
) {
    val seatLabel = if (slotMember != null) {
        "SLOT #0${slotMember.slotNumber} / $MAX_MEMBER_CREDENTIAL_SLOTS"
    } else {
        "SEAT #${user.seatNumber?.toString()?.padStart(2, '0') ?: "--"} / ${VaultConstants.MAX_APPROVED_USERS}"
    }
    val shownName = slotMember?.displayName ?: user.fullName
    val shownIdentity = slotMember?.let { "@${it.username}" } ?: user.email
    val shownClearance = slotMember?.clearanceLevel ?: user.clearanceLevel
    val shownFingerprint = slotMember?.fingerprint ?: user.fingerprint

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Member Clearance",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
        }

        item {
            VaultGlassCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        MemberAvatarBadge(fullName = shownName, accent = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = shownName,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = shownIdentity,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserStatusPill(status = if (slotMember != null) "APPROVED" else user.status)
                        StatusPill(
                            label = seatLabel,
                            textColor = OpticalCyan,
                            backgroundColor = ObsidianVoid
                        )
                    }

                    MemberInfoRow("CLEARANCE TIER", shownClearance)
                    MemberInfoRow("FINGERPRINT ID", shownFingerprint, mono = true)
                    if (slotMember == null) {
                        MemberInfoRow("APPROVED ON", formatVaultTimestamp(user.approvedAt), mono = true)
                    }
                    MemberInfoRow("UNLOCKED COURSES", "${state.visibleCourses.size} module set(s)")
                    MemberInfoRow("COMPLETED VIDEOS", "${state.completedVideoIds.size} lesson(s)")
                }
            }
        }

        item {
            VaultGlassCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(20.dp))
                        Text("Active Vault Protections", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    MemberInfoRow(
                        "SCREEN CAPTURE",
                        if (state.securityConfig.screenshotProtectionEnabled) "BLOCKED" else "STANDARD",
                        accent = if (state.securityConfig.screenshotProtectionEnabled) StatusEmerald else TextSecondary
                    )
                    MemberInfoRow(
                        "FORENSIC WATERMARK",
                        if (state.securityConfig.watermarkVideos) "ACTIVE" else "OFF",
                        accent = if (state.securityConfig.watermarkVideos) StatusEmerald else TextSecondary
                    )
                    MemberInfoRow(
                        "INACTIVITY AUTO-LOCK",
                        if (state.securityConfig.autoLockMinutes == 0L) "OFF" else "${state.securityConfig.autoLockMinutes} MIN"
                    )
                }
            }
        }

        item {
            Button(
                onClick = onLockVault,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StatusCrimsonContainer,
                    contentColor = StatusCrimson
                ),
                border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("member_lock_vault_btn")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (slotMember != null) "Lock Vault & Switch User" else "Lock Vault & Sign Out",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                Text(
                    text = "Access is reviewed and controlled exclusively by the Root Admin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun MemberInfoRow(
    label: String,
    value: String,
    mono: Boolean = false,
    accent: androidx.compose.ui.graphics.Color = TextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(
            text = value,
            style = if (mono) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
            color = accent,
            fontWeight = FontWeight.Medium
        )
    }
}
