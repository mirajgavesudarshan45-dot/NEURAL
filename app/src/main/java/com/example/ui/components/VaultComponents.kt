package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.UserProfile
import com.example.data.UserStatus
import com.example.data.VaultConstants
import com.google.firebase.Timestamp
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonContainer
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun courseCoverDrawable(coverKey: String): Int = when (coverKey) {
    "neural" -> R.drawable.img_course_neural_1797774332223
    "security" -> R.drawable.img_course_security_1797774329712
    "systems" -> R.drawable.img_course_systems_1797774331199
    else -> R.drawable.img_vault_hero_1797774331049
}

fun formatVaultTimestamp(timestamp: Timestamp?): String {
    if (timestamp == null) return "Pending"
    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return fmt.format(timestamp.toDate())
}

fun formatEpochTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "Pending"
    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return fmt.format(Date(epochMs))
}

@Composable
fun VaultGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ObsidianBorder,
    containerColor: Color = ObsidianSurfaceContainer,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)
                else Modifier
            ),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        content()
    }
}

@Composable
fun StatusPill(
    label: String,
    textColor: Color,
    backgroundColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .border(1.dp, textColor.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun UserStatusPill(status: String, modifier: Modifier = Modifier) {
    when (status) {
        UserStatus.APPROVED -> StatusPill(
            label = "Approved",
            textColor = StatusEmerald,
            backgroundColor = StatusEmeraldContainer,
            icon = Icons.Outlined.VerifiedUser,
            modifier = modifier
        )
        UserStatus.PENDING -> StatusPill(
            label = "Pending",
            textColor = StatusAmber,
            backgroundColor = StatusAmberContainer,
            icon = Icons.Outlined.Shield,
            modifier = modifier
        )
        UserStatus.SUSPENDED -> StatusPill(
            label = "Suspended",
            textColor = StatusAmber,
            backgroundColor = StatusAmberContainer,
            icon = Icons.Outlined.Lock,
            modifier = modifier
        )
        else -> StatusPill(
            label = "Revoked",
            textColor = StatusCrimson,
            backgroundColor = StatusCrimsonContainer,
            icon = Icons.Outlined.Lock,
            modifier = modifier
        )
    }
}

@Composable
fun VaultSeatMatrix(
    approvedMembers: List<UserProfile>,
    pendingCount: Int,
    onSeatClick: ((UserProfile) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bySeat = approvedMembers.associateBy { it.seatNumber?.toInt() }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "10-SEAT ENCRYPTION MATRIX",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${approvedMembers.size}/${VaultConstants.MAX_APPROVED_USERS} ACTIVE" +
                    if (pendingCount > 0) " • $pendingCount QUEUED" else "",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
        // 2 rows x 5 columns for clean mobile alignment
        for (rowIdx in 0..1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (colIdx in 0..4) {
                    val seatNum = rowIdx * 5 + colIdx + 1
                    val occupant = bySeat[seatNum]
                    val isOccupied = occupant != null
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isOccupied) {
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        )
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        listOf(ObsidianSurfaceHigh, ObsidianSurfaceContainer)
                                    )
                                }
                            )
                            .border(
                                1.dp,
                                if (isOccupied) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                else ObsidianBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .then(
                                if (occupant != null && onSeatClick != null) {
                                    Modifier.clickable { onSeatClick(occupant) }
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isOccupied) StatusEmerald else TextMuted.copy(alpha = 0.5f))
                                )
                                Text(
                                    text = seatNum.toString().padStart(2, '0'),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isOccupied) TextPrimary else TextMuted,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = occupant?.fullName?.substringBefore(" ")?.take(6)?.uppercase() ?: "OPEN",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = if (isOccupied) MaterialTheme.colorScheme.primary else TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricStatTile(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = ObsidianSurfaceContainer,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun ForensicWatermarkOverlay(
    userEmail: String,
    seatLabel: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = -18f },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            repeat(3) {
                Text(
                    text = "PROTECTED • $userEmail • $seatLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.18f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun EmptyVaultState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            ObsidianSurfaceHigh
                        )
                    )
                )
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}

@Composable
fun MemberAvatarBadge(
    fullName: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val initials = fullName.trim().split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "NF" }
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.30f), ObsidianVoid)
                )
            )
            .border(1.5.dp, accent.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = accent
        )
    }
}
