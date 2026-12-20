package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminVaultCredential
import com.example.data.Course
import com.example.data.MAX_MEMBER_CREDENTIAL_SLOTS
import com.example.data.VaultSlot
import com.example.security.VaultCrypto
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultGlassCard
import com.example.ui.components.formatVaultTimestamp
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OpticalCyan
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

fun LazyListScope.vaultCredentialSlotsSection(
    adminCred: AdminVaultCredential?,
    slots: List<VaultSlot>,
    courses: List<Course>,
    onEditAdminPassword: () -> Unit,
    onEditSlot: (Int, VaultSlot?) -> Unit,
    onToggleSlotActive: (VaultSlot) -> Unit,
    onDeleteSlot: (VaultSlot) -> Unit,
    onLockToLoginScreen: () -> Unit
) {
    // Admin Master Credential Card (Seat #00 / Root)
    item(key = "admin_master_cred_card") {
        VaultGlassCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Admin Master Password", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = adminCred?.let { "@${it.username} • Updated ${formatVaultTimestamp(it.updatedAt)}" }
                                    ?: "Not configured yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    StatusPill(
                        label = "Admin",
                        textColor = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onEditAdminPassword,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("edit_admin_password_btn")
                    ) {
                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (adminCred == null) "Set Password" else "Change Password", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onLockToLoginScreen,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ObsidianBorder),
                        modifier = Modifier.height(48.dp).testTag("lock_to_login_screen_btn")
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Switch User", color = TextPrimary, maxLines = 1)
                    }
                }
            }
        }
    }

    item(key = "slots_section_header") {
        val used = slots.size
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "9 Member Username/Password Slots",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            StatusPill(
                label = "$used/$MAX_MEMBER_CREDENTIAL_SLOTS Configured",
                textColor = OpticalCyan,
                backgroundColor = ObsidianSurfaceContainer
            )
        }
    }

    val bySlotNumber = slots.associateBy { it.slotNumber.toInt() }
    items((1..MAX_MEMBER_CREDENTIAL_SLOTS).toList(), key = { "cred_slot_$it" }) { slotNum ->
        val slot = bySlotNumber[slotNum]
        if (slot == null) {
            VaultGlassCard(
                borderColor = ObsidianBorder,
                onClick = { onEditSlot(slotNum, null) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianSurfaceHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "0$slotNum",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Member Slot #$slotNum • Open", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("Tap to set username, password & course access", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = "Add credentials for slot $slotNum",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        } else {
            VaultGlassCard(
                borderColor = if (slot.active) StatusEmerald.copy(alpha = 0.45f) else StatusAmber.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (slot.active) StatusEmeraldContainer else StatusAmberContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "0$slotNum",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (slot.active) StatusEmerald else StatusAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = slot.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                StatusPill(
                                    label = if (slot.active) "Active" else "Locked",
                                    textColor = if (slot.active) StatusEmerald else StatusAmber,
                                    backgroundColor = if (slot.active) StatusEmeraldContainer else StatusAmberContainer
                                )
                            }
                            Text(
                                text = "@${slot.username} • ${slot.clearanceLevel} • ${slot.grantedCourseIds.size}/${courses.size} courses",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onEditSlot(slotNum, slot) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("edit_slot_${slotNum}_btn")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit / Password", color = MaterialTheme.colorScheme.primary, maxLines = 1)
                        }
                        IconButton(
                            onClick = { onToggleSlotActive(slot) },
                            modifier = Modifier.testTag("toggle_slot_${slotNum}_btn")
                        ) {
                            Icon(
                                imageVector = if (slot.active) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                contentDescription = if (slot.active) "Lock slot $slotNum" else "Unlock slot $slotNum",
                                tint = if (slot.active) StatusAmber else StatusEmerald
                            )
                        }
                        IconButton(
                            onClick = { onDeleteSlot(slot) },
                            modifier = Modifier.testTag("delete_slot_${slotNum}_btn")
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Clear slot $slotNum",
                                tint = StatusCrimson
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAdminPasswordSheet(
    currentUsername: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var username by rememberSaveable { mutableStateOf(currentUsername.ifBlank { "admin" }) }
    var password by rememberSaveable { mutableStateOf("") }
    var showPw by rememberSaveable { mutableStateOf(false) }
    val strength = remember(password) { VaultCrypto.evaluatePasswordStrength(password) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Update Admin Master Password", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text(
                "Used on the lock screen to access the full Admin Studio.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.lowercase().take(32) },
                label = { Text("Admin Username") },
                leadingIcon = { Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it.take(64) },
                label = { Text("New Admin Password (6+ chars)") },
                leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showPw = !showPw }) {
                        Icon(if (showPw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = "Toggle password")
                    }
                },
                visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (password.isNotEmpty()) {
                VaultStrengthBar(score = strength.score, label = strength.label)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(50.dp)) {
                    Text("Cancel", color = TextSecondary)
                }
                Button(
                    onClick = { onSave(username, password) },
                    enabled = username.trim().length >= 3 && password.length >= 6,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("save_admin_pw_sheet_btn")
                ) {
                    Text("Save Password", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditVaultSlotSheet(
    slotNumber: Int,
    existing: VaultSlot?,
    courses: List<Course>,
    onDismiss: () -> Unit,
    onSave: (
        username: String,
        displayName: String,
        passwordOrBlank: String,
        active: Boolean,
        clearance: String,
        grantedCourseIds: List<String>
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var username by rememberSaveable { mutableStateOf(existing?.username ?: "member$slotNumber") }
    var displayName by rememberSaveable { mutableStateOf(existing?.displayName ?: "Member $slotNumber") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPw by rememberSaveable { mutableStateOf(false) }
    var active by rememberSaveable { mutableStateOf(existing?.active ?: true) }
    var clearance by rememberSaveable { mutableStateOf(existing?.clearanceLevel ?: "LEVEL 1") }
    var selectedCourses by remember { mutableStateOf(existing?.grantedCourseIds?.toSet() ?: emptySet()) }

    val strength = remember(password) { VaultCrypto.evaluatePasswordStrength(password) }
    val passwordOk = existing != null && password.isEmpty() || password.length >= 6

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) "Configure Member Slot #0$slotNumber" else "Edit Member Slot #0$slotNumber",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("slot_display_name_input")
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.lowercase().take(32) },
                label = { Text("Username (lowercase, 3–32 chars)") },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("slot_username_input")
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it.take(64) },
                label = {
                    Text(if (existing == null) "Password (6+ chars)" else "New Password (leave blank to keep)")
                },
                leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showPw = !showPw }) {
                        Icon(if (showPw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = "Toggle password")
                    }
                },
                visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("slot_password_input")
            )
            if (password.isNotEmpty()) {
                VaultStrengthBar(score = strength.score, label = strength.label)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Account Active", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("Disable anytime to immediately block login.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = active,
                    onCheckedChange = { active = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianVoid,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            Text("Clearance Tier", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("LEVEL 1", "LEVEL 2", "LEVEL 3").forEach { tier ->
                    FilterChip(
                        selected = clearance == tier,
                        onClick = { clearance = tier },
                        label = { Text(tier) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Text("Unlocked Courses (${selectedCourses.size} explicit)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            courses.forEach { course ->
                val checked = course.id in selectedCourses
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianSurfaceHigh)
                        .border(1.dp, if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else ObsidianBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            selectedCourses = if (checked) selectedCourses - course.id else selectedCourses + course.id
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = {
                            selectedCourses = if (it) selectedCourses + course.id else selectedCourses - course.id
                        },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(course.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            if (course.openToAllApproved) "${course.category} • Already open to all approved"
                            else "${course.category} • ${course.clearanceRequired} • Restricted",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(50.dp)) {
                    Text("Cancel", color = TextSecondary)
                }
                Button(
                    onClick = {
                        onSave(username.trim(), displayName.trim(), password, active, clearance, selectedCourses.toList())
                    },
                    enabled = username.trim().length >= 3 && displayName.trim().isNotEmpty() && passwordOk,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("save_slot_btn")
                ) {
                    Text("Save Slot", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
