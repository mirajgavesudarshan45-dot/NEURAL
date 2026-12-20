package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.UserProfile
import com.example.data.VaultConstants
import com.example.ui.AdminTab
import com.example.ui.VaultUiState
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.MetricStatTile
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultGlassCard
import com.example.ui.components.VaultSeatMatrix
import com.example.ui.components.formatEpochTimestamp
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OpticalCyan
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonContainer
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AdminCommandScreen(
    state: VaultUiState,
    onApproveMember: (UserProfile) -> Unit,
    onRejectMember: (UserProfile) -> Unit,
    onNavigateTab: (AdminTab) -> Unit,
    onVerifyChain: () -> Unit,
    onLockVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chainOk = state.chainResult?.isValid ?: true

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = ObsidianSurfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(R.drawable.img_vault_hero_1797774331049),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize().alpha(0.32f)
                    )
                    Box(
                        modifier = Modifier.matchParentSize().background(
                            Brush.horizontalGradient(
                                listOf(ObsidianVoid.copy(alpha = 0.92f), ObsidianVoid.copy(alpha = 0.65f))
                            )
                        )
                    )
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = "Root Admin • Cloud Synced",
                                textColor = MaterialTheme.colorScheme.primary,
                                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                icon = Icons.Outlined.VerifiedUser
                            )
                            IconButton(
                                onClick = onLockVault,
                                modifier = Modifier.testTag("admin_lock_vault_button")
                            ) {
                                Icon(Icons.Outlined.Lock, contentDescription = "Lock vault and sign out", tint = TextSecondary)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Welcome back, ${state.currentUser?.fullName?.substringBefore(" ") ?: "Admin"}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "TEAM NEURAL FORAGE • 1 Admin + ${state.vaultSlots.count { it.active }}/9 Member Logins active",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onNavigateTab(AdminTab.COURSES) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("cmd_manage_courses_btn")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Manage Courses")
                            }
                            OutlinedButton(
                                onClick = onVerifyChain,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (chainOk) StatusEmerald.copy(alpha = 0.5f) else StatusCrimson),
                                modifier = Modifier.testTag("cmd_verify_chain_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = if (chainOk) StatusEmerald else StatusCrimson,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (chainOk) "Chain OK" else "Alert!", color = if (chainOk) StatusEmerald else StatusCrimson)
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricStatTile(
                        label = "Login Slots",
                        value = "${1 + state.vaultSlots.count { it.active }}/${VaultConstants.MAX_APPROVED_USERS}",
                        accent = MaterialTheme.colorScheme.primary,
                        icon = Icons.Outlined.Group,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatTile(
                        label = "Pending Queue",
                        value = state.pendingMembers.size.toString(),
                        accent = if (state.pendingMembers.isNotEmpty()) StatusAmber else StatusEmerald,
                        icon = Icons.Outlined.Shield,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricStatTile(
                        label = "Cloud Courses",
                        value = state.courses.size.toString(),
                        accent = OpticalCyan,
                        icon = Icons.Outlined.School,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStatTile(
                        label = "Audit Events",
                        value = state.auditLogs.size.toString(),
                        accent = StatusEmerald,
                        icon = Icons.Outlined.CloudDone,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            VaultGlassCard(onClick = { onNavigateTab(AdminTab.MEMBERS) }) {
                Column(modifier = Modifier.padding(16.dp)) {
                    VaultSeatMatrix(
                        approvedMembers = state.approvedMembers,
                        pendingCount = state.pendingMembers.size
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Manage 10-seat roster", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pending Approvals", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                if (state.pendingMembers.isNotEmpty()) {
                    StatusPill(
                        label = "${state.pendingMembers.size} waiting",
                        textColor = StatusAmber,
                        backgroundColor = StatusAmberContainer
                    )
                }
            }
        }

        if (state.pendingMembers.isEmpty()) {
            item {
                VaultGlassCard {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(StatusEmeraldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(22.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Approval queue clear", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("When users sign in with Google, they appear here automatically awaiting your approval.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        } else {
            items(state.pendingMembers, key = { "pending_${it.id}" }) { applicant ->
                VaultGlassCard(borderColor = StatusAmber.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MemberAvatarBadge(fullName = applicant.fullName, accent = StatusAmber)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(applicant.fullName, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(applicant.email, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("FP ${applicant.fingerprint}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        IconButton(onClick = { onRejectMember(applicant) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Revoke applicant", tint = StatusCrimson)
                        }
                        IconButton(onClick = { onApproveMember(applicant) }) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = "Approve applicant", tint = StatusEmerald)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Cloud Events", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                TextButton(onClick = { onNavigateTab(AdminTab.SECURITY) }) {
                    Text("Full Audit", color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        items(state.auditLogs.take(4), key = { "cmd_log_${it.id}" }) { log ->
            val isAlert = log.action.contains("REVOKED") || log.action.contains("SUSPENDED") || log.action.contains("PURGED")
            VaultGlassCard {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isAlert) StatusCrimsonContainer else MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isAlert) Icons.Outlined.Lock else Icons.Outlined.History,
                            contentDescription = null,
                            tint = if (isAlert) StatusCrimson else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(log.action.replace("_", " "), style = MaterialTheme.typography.labelMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(log.details, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(formatEpochTimestamp(log.eventTimestampMs), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
    }
}
