package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Course
import com.example.data.MAX_MEMBER_CREDENTIAL_SLOTS
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.UserStatus
import com.example.data.VaultConstants
import com.example.data.VaultSlot
import com.example.ui.VaultUiState
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.UserStatusPill
import com.example.ui.components.VaultGlassCard
import com.example.ui.components.VaultSeatMatrix
import com.example.ui.components.formatVaultTimestamp
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.OpticalCyan
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AdminMembersScreen(
    state: VaultUiState,
    onApproveMember: (UserProfile) -> Unit,
    onUpdateStatus: (UserProfile, String) -> Unit,
    onSaveAccess: (UserProfile, String, Set<String>, () -> Unit) -> Unit,
    onDeleteMember: (UserProfile) -> Unit,
    onSaveAdminPassword: (String, String, () -> Unit) -> Unit,
    onSaveVaultSlot: (Int, String, String, String, Boolean, String, List<String>, () -> Unit) -> Unit,
    onToggleSlotActive: (VaultSlot) -> Unit,
    onDeleteVaultSlot: (VaultSlot) -> Unit,
    onLockToLoginScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sectionMode by rememberSaveable { mutableIntStateOf(0) } // 0 = 9 Username/PW Slots, 1 = Google Members
    var filterIdx by rememberSaveable { mutableIntStateOf(0) }
    var accessTargetUser by remember { mutableStateOf<UserProfile?>(null) }
    var deleteTargetUser by remember { mutableStateOf<UserProfile?>(null) }
    var showEditAdminPwSheet by remember { mutableStateOf(false) }
    var editSlotPair by remember { mutableStateOf<Pair<Int, VaultSlot?>?>(null) }

    val memberList = remember(state.users, filterIdx) {
        val membersOnly = state.users.filter { it.role == UserRole.MEMBER }
        when (filterIdx) {
            1 -> membersOnly.filter { it.status == UserStatus.APPROVED }
            2 -> membersOnly.filter { it.status == UserStatus.PENDING }
            3 -> membersOnly.filter { it.status == UserStatus.SUSPENDED || it.status == UserStatus.REVOKED }
            else -> membersOnly
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("10-Seat Access Manager", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                Text(
                    "1 Admin password + $MAX_MEMBER_CREDENTIAL_SLOTS member username/password slots, plus Google-verified roster.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = sectionMode == 0,
                    onClick = { sectionMode = 0 },
                    label = { Text("9 Login Slots (${state.vaultSlots.size}/9)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        containerColor = ObsidianSurfaceContainer,
                        labelColor = TextSecondary
                    ),
                    modifier = Modifier.weight(1f).testTag("tab_vault_login_slots")
                )
                FilterChip(
                    selected = sectionMode == 1,
                    onClick = { sectionMode = 1 },
                    label = { Text("Google Members (${state.users.count { it.role == UserRole.MEMBER }})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        containerColor = ObsidianSurfaceContainer,
                        labelColor = TextSecondary
                    ),
                    modifier = Modifier.weight(1f).testTag("tab_google_members")
                )
            }
        }

        if (sectionMode == 0) {
            vaultCredentialSlotsSection(
                adminCred = state.adminVaultCredential,
                slots = state.vaultSlots,
                courses = state.courses,
                onEditAdminPassword = { showEditAdminPwSheet = true },
                onEditSlot = { slotNum, existing -> editSlotPair = slotNum to existing },
                onToggleSlotActive = onToggleSlotActive,
                onDeleteSlot = onDeleteVaultSlot,
                onLockToLoginScreen = onLockToLoginScreen
            )
        } else {
            item {
                VaultGlassCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        VaultSeatMatrix(
                            approvedMembers = state.approvedMembers,
                            pendingCount = state.pendingMembers.size,
                            onSeatClick = { user -> accessTargetUser = user }
                        )
                        if (state.seatsRemaining == 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            StatusPill("Cap Reached • 10/10 Seats Full", StatusAmber, StatusAmberContainer)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val labels = listOf(
                        "All (${state.users.count { it.role == UserRole.MEMBER }})",
                        "Approved (${state.approvedMembers.size})",
                        "Pending (${state.pendingMembers.size})",
                        "Locked (${state.lockedMembers.size})"
                    )
                    labels.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = filterIdx == idx,
                            onClick = { filterIdx = idx },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                containerColor = ObsidianSurfaceContainer,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = filterIdx == idx,
                                borderColor = ObsidianBorder,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("member_filter_$idx")
                        )
                    }
                }
            }

            if (memberList.isEmpty()) {
                item {
                    EmptyVaultState(
                        icon = Icons.Outlined.Group,
                        title = "No Google members in this view",
                        subtitle = "Members who sign in directly with Google appear here for your approval."
                    )
                }
            } else {
                items(memberList, key = { it.id }) { member ->
                    val grantedCount = state.grantedCourseIdsForUser(member.userId).size
                    MemberRosterCard(
                        member = member,
                        grantedCourseCount = grantedCount,
                        totalCourseCount = state.courses.size,
                        seatsFull = state.seatsRemaining == 0,
                        onApprove = { onApproveMember(member) },
                        onManageAccess = { accessTargetUser = member },
                        onSuspend = { onUpdateStatus(member, UserStatus.SUSPENDED) },
                        onRevoke = { onUpdateStatus(member, UserStatus.REVOKED) },
                        onDelete = { deleteTargetUser = member }
                    )
                }
            }
        }
    }

    if (showEditAdminPwSheet) {
        EditAdminPasswordSheet(
            currentUsername = state.adminVaultCredential?.username ?: "admin",
            onDismiss = { showEditAdminPwSheet = false },
            onSave = { username, password ->
                onSaveAdminPassword(username, password) { showEditAdminPwSheet = false }
            }
        )
    }

    editSlotPair?.let { (slotNum, existing) ->
        EditVaultSlotSheet(
            slotNumber = slotNum,
            existing = existing,
            courses = state.courses,
            onDismiss = { editSlotPair = null },
            onSave = { username, displayName, passwordOrBlank, active, clearance, grants ->
                onSaveVaultSlot(slotNum, username, displayName, passwordOrBlank, active, clearance, grants) {
                    editSlotPair = null
                }
            }
        )
    }

    accessTargetUser?.let { target ->
        ManageMemberAccessSheet(
            member = target,
            courses = state.courses,
            initialGrantedIds = state.grantedCourseIdsForUser(target.userId),
            onDismiss = { accessTargetUser = null },
            onSave = { clearance, ids ->
                onSaveAccess(target, clearance, ids) { accessTargetUser = null }
            }
        )
    }

    deleteTargetUser?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTargetUser = null },
            containerColor = ObsidianSurfaceContainer,
            title = { Text("Purge Member Account?", color = TextPrimary) },
            text = {
                Text(
                    "Remove ${target.fullName} (${target.email}) from the cloud vault? Their seat and all course grants will be revoked immediately.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMember(target)
                        deleteTargetUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCrimson, contentColor = TextPrimary),
                    modifier = Modifier.testTag("confirm_delete_member")
                ) { Text("Purge") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetUser = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun MemberRosterCard(
    member: UserProfile,
    grantedCourseCount: Int,
    totalCourseCount: Int,
    seatsFull: Boolean,
    onApprove: () -> Unit,
    onManageAccess: () -> Unit,
    onSuspend: () -> Unit,
    onRevoke: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = when (member.status) {
        UserStatus.APPROVED -> MaterialTheme.colorScheme.primary
        UserStatus.PENDING, UserStatus.SUSPENDED -> StatusAmber
        else -> StatusCrimson
    }

    VaultGlassCard(borderColor = accent.copy(alpha = if (member.status == UserStatus.PENDING) 0.55f else 0.25f)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MemberAvatarBadge(fullName = member.fullName, accent = accent)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = member.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (member.seatNumber != null) {
                            StatusPill(
                                label = "Seat #${member.seatNumber.toString().padStart(2, '0')}",
                                textColor = OpticalCyan,
                                backgroundColor = ObsidianSurfaceHigh
                            )
                        }
                    }
                    Text(member.email, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserStatusPill(status = member.status)
                        Text("${member.clearanceLevel} • $grantedCourseCount/$totalCourseCount explicit", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }

            if (member.note.isNotBlank()) {
                Text(member.note, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (member.status != UserStatus.APPROVED) {
                    Button(
                        onClick = onApprove,
                        enabled = !seatsFull,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusEmerald, contentColor = ObsidianSurfaceContainer),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (seatsFull) "Full (10/10)" else "Approve", maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = onManageAccess,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Courses & Access", maxLines = 1)
                    }
                }
                if (member.status == UserStatus.APPROVED) {
                    IconButton(onClick = onSuspend) {
                        Icon(Icons.Outlined.PauseCircle, contentDescription = "Suspend member", tint = StatusAmber)
                    }
                }
                if (member.status != UserStatus.REVOKED) {
                    IconButton(onClick = onRevoke) {
                        Icon(Icons.Outlined.Block, contentDescription = "Revoke access", tint = StatusCrimson)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete member", tint = TextMuted)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("FP ${member.fingerprint}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text("Updated: ${formatVaultTimestamp(member.updatedAt)}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManageMemberAccessSheet(
    member: UserProfile,
    courses: List<Course>,
    initialGrantedIds: Set<String>,
    onDismiss: () -> Unit,
    onSave: (String, Set<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var clearance by remember { mutableStateOf(member.clearanceLevel.ifBlank { "LEVEL 1" }) }
    var selected by remember { mutableStateOf(initialGrantedIds) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurfaceContainer
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(member.fullName, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text("Seat #${member.seatNumber?.toString()?.padStart(2, '0') ?: "--"} • ${member.email}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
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
            Text("Course Permissions (Synced to Firestore)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            courses.forEach { course ->
                val isChecked = course.id in selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianSurfaceHigh)
                        .border(1.dp, if (isChecked) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else ObsidianBorder, RoundedCornerShape(10.dp))
                        .clickable { selected = if (isChecked) selected - course.id else selected + course.id }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isChecked,
                        onCheckedChange = { selected = if (it) selected + course.id else selected - course.id },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(course.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            if (course.openToAllApproved) "${course.category} • Open to all approved seats"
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
                    onClick = { onSave(clearance, selected) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("save_member_access_btn")
                ) { Text("Save Grants", fontWeight = FontWeight.SemiBold) }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
