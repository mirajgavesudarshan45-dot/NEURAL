package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.VaultUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultGlassCard
import com.example.ui.components.formatEpochTimestamp
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OpticalCyan
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonContainer
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SecurityAuditScreen(
    state: VaultUiState,
    onVerifyChain: () -> Unit,
    onToggleScreenshotShield: (Boolean) -> Unit,
    onToggleWatermark: (Boolean) -> Unit,
    onSetAutoLock: (Int) -> Unit,
    onLockVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.securityConfig
    val chain = state.chainResult
    val chainValid = chain?.isValid ?: true

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Security & Audit Vault",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Zero-trust Firestore rules, anti-leak shields, and SHA-256 chained audit verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Tamper-Evident Chain Verifier Card
        item {
            VaultGlassCard(
                borderColor = if (chainValid) StatusEmerald.copy(alpha = 0.45f) else StatusCrimson
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (chainValid) StatusEmeraldContainer else StatusCrimsonContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (chainValid) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = if (chainValid) StatusEmerald else StatusCrimson,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    state.isVerifyingChain -> "Verifying SHA-256 Chain..."
                                    chain == null -> "Audit Chain Ready"
                                    chain.isValid -> "Integrity Verified (${chain.totalEntries} logs)"
                                    else -> "Tamper Detected at #${chain.brokenAtEntryId}"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Every approval, revocation, and login is cryptographically linked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Button(
                        onClick = onVerifyChain,
                        enabled = !state.isVerifyingChain,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("verify_chain_integrity_btn")
                    ) {
                        if (state.isVerifyingChain) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Outlined.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verify Audit Chain Now", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Security Hardening Controls
        item {
            Text("Hardening Controls", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }

        item {
            VaultGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SecurityToggleRow(
                        icon = Icons.Outlined.Screenshot,
                        title = "Screenshot & Capture Shield",
                        subtitle = "Enforces FLAG_SECURE to block screen grabs and recording.",
                        checked = cfg.screenshotProtectionEnabled,
                        onCheckedChange = onToggleScreenshotShield,
                        testTag = "toggle_flag_secure"
                    )
                    SecurityToggleRow(
                        icon = Icons.Outlined.WaterDrop,
                        title = "Forensic Video Watermark",
                        subtitle = "Overlays viewer email & seat ID across lesson streams.",
                        checked = cfg.watermarkVideos,
                        onCheckedChange = onToggleWatermark,
                        testTag = "toggle_watermark"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Timer, contentDescription = null, tint = OpticalCyan, modifier = Modifier.size(18.dp))
                            Text("Inactivity Auto-Lock", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2 to "2m", 5 to "5m", 15 to "15m", 0 to "Off").forEach { (mins, label) ->
                                FilterChip(
                                    selected = cfg.autoLockMinutes.toInt() == mins,
                                    onClick = { onSetAutoLock(mins) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onLockVault,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("security_lock_vault_btn")
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Lock Vault & Wipe Session", color = StatusCrimson)
            }
        }

        // Chained Audit Timeline
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Chained Audit Trail", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                StatusPill(
                    label = "${state.auditLogs.size} events",
                    textColor = OpticalCyan,
                    backgroundColor = ObsidianSurfaceContainer
                )
            }
        }

        items(state.auditLogs, key = { it.id }) { entry ->
            val alert = entry.action.contains("FAIL") || entry.action.contains("LOCKOUT") || entry.action.contains("REVOKED")
            VaultGlassCard(
                borderColor = if (alert) StatusCrimson.copy(alpha = 0.4f) else ObsidianBorder
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (alert) Icons.Outlined.Shield else Icons.Outlined.History,
                                contentDescription = null,
                                tint = if (alert) StatusCrimson else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = entry.action.replace("_", " "),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (alert) StatusCrimson else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = formatEpochTimestamp(entry.eventTimestampMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Text(
                        text = entry.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Actor: ${entry.actorEmail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "SHA ${entry.entryHash.take(10)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusAmber.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else TextMuted,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
