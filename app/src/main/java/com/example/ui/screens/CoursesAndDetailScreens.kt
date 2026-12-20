package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Course
import com.example.data.CourseVideo
import com.example.ui.VaultUiState
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultGlassCard
import com.example.ui.components.courseCoverDrawable
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OpticalCyan
import com.example.ui.theme.OpticalCyanContainer
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoursesCatalogScreen(
    state: VaultUiState,
    onOpenCourse: (String) -> Unit,
    onCreateCourse: (String, String, String, String, String, Boolean, () -> Unit) -> Unit,
    showCreateSheet: Boolean,
    onDismissCreateSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("ALL") }

    val visibleCourses = state.visibleCourses
    val categories = remember(visibleCourses) {
        listOf("ALL") + visibleCourses.map { it.category }.distinct().sorted()
    }
    val filteredCourses = remember(visibleCourses, query, selectedCategory) {
        visibleCourses.filter { course ->
            val matchCat = selectedCategory == "ALL" || course.category == selectedCategory
            val q = query.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                course.title.lowercase().contains(q) ||
                course.subtitle.lowercase().contains(q) ||
                course.category.lowercase().contains(q)
            matchCat && matchQuery
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (state.isAdmin) "Vault Course Studio" else "My Cleared Library",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
                Text(
                    text = when {
                        state.isAdmin ->
                            "Add courses, attach verified HTTPS or device videos, and control member grants."
                        state.activeSlotMember != null ->
                            "Watermarked modules unlocked for ${state.activeSlotMember!!.displayName} (Slot #0${state.activeSlotMember!!.slotNumber})."
                        else ->
                            "Watermarked modules unlocked specifically for Seat #${state.currentUser?.seatNumber?.toString()?.padStart(2, '0') ?: "--"}."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search encrypted modules...", color = TextMuted) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("course_search_input")
            )
        }

        if (categories.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                containerColor = ObsidianSurfaceContainer,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedCategory == cat,
                                borderColor = ObsidianBorder,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            )
                        )
                    }
                }
            }
        }

        if (filteredCourses.isEmpty()) {
            item {
                EmptyVaultState(
                    icon = Icons.Outlined.School,
                    title = if (state.isAdmin) "No matching courses" else "No courses unlocked yet",
                    subtitle = if (state.isAdmin)
                        "Tap + Add Course to create a new restricted or team-wide course."
                    else
                        "Ask the Root Admin to assign course grants to your seat."
                )
            }
        } else {
            items(filteredCourses, key = { it.id }) { course ->
                VaultCourseCard(
                    course = course,
                    isAdmin = state.isAdmin,
                    onClick = { onOpenCourse(course.id) }
                )
            }
        }
    }

    if (showCreateSheet && state.isAdmin) {
        CreateCourseSheet(
            onDismiss = onDismissCreateSheet,
            onCreate = { title, subtitle, category, coverKey, clearance, openToAll ->
                onCreateCourse(title, subtitle, category, coverKey, clearance, openToAll, onDismissCreateSheet)
            }
        )
    }
}

@Composable
private fun VaultCourseCard(
    course: Course,
    isAdmin: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("course_card_${course.id}"),
        shape = MaterialTheme.shapes.large,
        color = ObsidianSurfaceContainer,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
            ) {
                Image(
                    painter = painterResource(courseCoverDrawable(course.coverKey)),
                    contentDescription = stringResource(R.string.content_desc_course_cover),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ObsidianVoid.copy(alpha = 0.25f),
                                    ObsidianVoid.copy(alpha = 0.85f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    StatusPill(
                        label = course.category,
                        textColor = OpticalCyan,
                        backgroundColor = ObsidianVoid.copy(alpha = 0.78f)
                    )
                    StatusPill(
                        label = if (course.openToAllApproved) "All Approved" else "Restricted",
                        textColor = if (course.openToAllApproved) StatusEmerald else StatusAmber,
                        backgroundColor = ObsidianVoid.copy(alpha = 0.82f),
                        icon = if (course.openToAllApproved) Icons.Outlined.Public else Icons.Outlined.Lock
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = course.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = course.subtitle.ifBlank { "Encrypted team training module." },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isAdmin) {
                                    if (course.openToAllApproved) "All approved"
                                    else "${course.grantedUids.size} granted"
                                } else "Tap to view lessons",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = course.clearanceRequired,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Text(
                        text = if (isAdmin) "Manage" else "Open course",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    course: Course,
    videos: List<CourseVideo>,
    completedVideoIds: Set<String>,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onPlayVideo: (String) -> Unit,
    onAddVideo: (Course, String, String, String, String, () -> Unit) -> Unit,
    onDeleteVideo: (CourseVideo) -> Unit,
    onToggleCoursePolicy: (Course) -> Unit,
    onDeleteCourse: (Course) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var showAddVideoSheet by remember { mutableStateOf(false) }
    var showDeleteCourseDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Full-bleed Course Banner Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {
                Image(
                    painter = painterResource(courseCoverDrawable(course.coverKey)),
                    contentDescription = stringResource(R.string.content_desc_course_cover),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ObsidianVoid.copy(alpha = 0.65f),
                                    ObsidianVoid.copy(alpha = 0.35f),
                                    ObsidianVoid
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ObsidianVoid.copy(alpha = 0.55f))
                            .testTag("course_detail_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.content_desc_back),
                            tint = TextPrimary
                        )
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = { showDeleteCourseDialog = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ObsidianVoid.copy(alpha = 0.55f))
                                .testTag("delete_course_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete course",
                                tint = StatusCrimson
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            label = course.category,
                            textColor = OpticalCyan,
                            backgroundColor = OpticalCyanContainer
                        )
                        StatusPill(
                            label = if (course.openToAllApproved) "All Approved" else "Restricted",
                            textColor = if (course.openToAllApproved) StatusEmerald else StatusAmber,
                            backgroundColor = if (course.openToAllApproved) StatusEmeraldContainer else StatusAmberContainer,
                            icon = if (course.openToAllApproved) Icons.Outlined.Public else Icons.Outlined.Lock
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = course.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = course.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        if (isAdmin) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VaultGlassCard {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Open to All Approved Seats", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    "When off, only members explicitly granted this course can view it.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = course.openToAllApproved,
                                onCheckedChange = { onToggleCoursePolicy(course) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }

                    Button(
                        onClick = { showAddVideoSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("add_video_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add Cloud Video / Lesson", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Course Modules (${videos.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "ZERO-TRUST CLOUD",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (videos.isEmpty()) {
            item {
                EmptyVaultState(
                    icon = Icons.Outlined.VideoLibrary,
                    title = "No videos yet",
                    subtitle = if (isAdmin)
                        "Attach an HTTPS stream link or pick a device video using the button above."
                    else
                        "The Root Admin hasn't uploaded modules to this course yet."
                )
            }
        } else {
            items(videos, key = { it.id }) { video ->
                val done = video.id in completedVideoIds
                val hasMedia = video.sourceUrl.isNotBlank()
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    VaultGlassCard(
                        borderColor = if (done) StatusEmerald.copy(alpha = 0.4f) else ObsidianBorder,
                        onClick = { onPlayVideo(video.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (done) StatusEmeraldContainer
                                        else MaterialTheme.colorScheme.primaryContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        done -> Icons.Outlined.CheckCircle
                                        hasMedia -> Icons.Outlined.PlayArrow
                                        else -> Icons.Outlined.Description
                                    },
                                    contentDescription = null,
                                    tint = if (done) StatusEmerald else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = video.durationLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = if (hasMedia) "MEDIA READY" else "BRIEFING",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasMedia) StatusEmerald else OpticalCyan
                                    )
                                }
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = { onDeleteVideo(video) },
                                    modifier = Modifier.testTag("delete_video_${video.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete video",
                                        tint = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddVideoSheet) {
        AddVideoSheet(
            onDismiss = { showAddVideoSheet = false },
            onSave = { title, duration, url, notes ->
                onAddVideo(course, title, duration, url, notes) {
                    showAddVideoSheet = false
                }
            }
        )
    }

    if (showDeleteCourseDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteCourseDialog = false },
            containerColor = ObsidianSurfaceContainer,
            title = { Text("Delete Course?", color = TextPrimary) },
            text = {
                Text(
                    "Delete \"${course.title}\" and all video modules inside it?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteCourseDialog = false
                        onDeleteCourse(course)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusCrimson, contentColor = TextPrimary)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteCourseDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateCourseSheet(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, String, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable { mutableStateOf("") }
    var subtitle by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("NEURAL CORE") }
    var coverKey by rememberSaveable { mutableStateOf("neural") }
    var clearance by rememberSaveable { mutableStateOf("LEVEL 1") }
    var openToAll by rememberSaveable { mutableStateOf(false) }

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
            Text("Create Cloud Vault Course", style = MaterialTheme.typography.titleLarge, color = TextPrimary)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Course Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("new_course_title")
            )
            OutlinedTextField(
                value = subtitle,
                onValueChange = { subtitle = it },
                label = { Text("Course Description") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("new_course_subtitle")
            )
            OutlinedTextField(
                value = category,
                onValueChange = { category = it.take(20) },
                label = { Text("Category Tag") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Cover Artwork", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("neural" to "Neural", "security" to "Crypto", "systems" to "Systems", "vault" to "Vault").forEach { (key, label) ->
                    val selected = coverKey == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else ObsidianBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { coverKey = key }
                    ) {
                        Image(
                            painter = painterResource(courseCoverDrawable(key)),
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().alpha(if (selected) 1f else 0.55f)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianVoid.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                }
            }

            Text("Minimum Clearance", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Open to all approved seats", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("Off = explicit per-member grant required", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = openToAll,
                    onCheckedChange = { openToAll = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianVoid,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            Button(
                onClick = { onCreate(title, subtitle, category, coverKey, clearance, openToAll) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_create_course")
            ) {
                Text("Create Course", fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddVideoSheet(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable { mutableStateOf("") }
    var duration by rememberSaveable { mutableStateOf("15 min") }
    var sourceUrl by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }

    // Zero-permission Android Photo/Video Picker
    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            sourceUrl = uri.toString()
        }
    }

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
            Text("Add Cloud Video Module", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text(
                "Only approved seats with explicit grants (or team-wide courses) can read this module in Firestore.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Lesson / Video Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("new_video_title")
            )
            OutlinedTextField(
                value = duration,
                onValueChange = { duration = it.take(20) },
                label = { Text("Duration (e.g., 18 min)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = sourceUrl,
                onValueChange = { sourceUrl = it },
                label = { Text("HTTPS Video URL (optional)") },
                placeholder = { Text("https://example.com/lesson.mp4") },
                leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("new_video_url")
            )
            OutlinedButton(
                onClick = {
                    pickVideoLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Outlined.VideoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pick Video from Device", color = MaterialTheme.colorScheme.primary)
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(1500) },
                label = { Text("Encrypted Briefing Notes") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth().testTag("new_video_notes")
            )

            Button(
                onClick = { onSave(title, duration, sourceUrl, notes) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_add_video")
            ) {
                Text("Save & Publish Module", fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
