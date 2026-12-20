package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.Course
import com.example.data.CourseVideo
import com.example.data.UserProfile
import com.example.security.VaultCrypto
import com.example.ui.components.ForensicWatermarkOverlay
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultGlassCard
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OpticalCyan
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    course: Course,
    video: CourseVideo,
    currentUser: UserProfile,
    isAdmin: Boolean,
    isCompleted: Boolean,
    watermarkEnabled: Boolean,
    onBack: () -> Unit,
    onToggleCompleted: () -> Unit,
    onUpdateMedia: (CourseVideo, String, String, () -> Unit) -> Unit,
    watermarkIdentityOverride: String? = null,
    seatLabelOverride: String? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var showEditSheet by remember { mutableStateOf(false) }

    val safeUrl = remember(video.sourceUrl) {
        if (video.sourceUrl.isNotBlank() && VaultCrypto.isSafeVideoSource(video.sourceUrl)) video.sourceUrl else ""
    }
    val isDirectMedia = remember(safeUrl) { safeUrl.isNotBlank() && VaultCrypto.isDirectPlayableMedia(safeUrl) }
    val seatLabel = seatLabelOverride ?: if (isAdmin) "ROOT ADMIN" else "SEAT #${currentUser.seatNumber?.toString()?.padStart(2, '0') ?: "--"}"
    val watermarkIdentity = watermarkIdentityOverride ?: currentUser.email

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("player_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.content_desc_back),
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1
                )
            }
            if (isAdmin) {
                IconButton(
                    onClick = { showEditSheet = true },
                    modifier = Modifier.testTag("edit_video_source_btn")
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit video source", tint = TextSecondary)
                }
            }
        }

        // Video Theater Surface with Forensic Watermark
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(ObsidianSurfaceContainer)
                .border(BorderStroke(1.dp, ObsidianBorder)),
            contentAlignment = Alignment.Center
        ) {
            if (isDirectMedia) {
                var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
                DisposableEffect(safeUrl) {
                    onDispose {
                        videoViewRef?.stopPlayback()
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoURI(Uri.parse(safeUrl))
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                start()
                            }
                            videoViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (safeUrl.isNotBlank()) {
                // External verified HTTPS stream
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = "Verified External HTTPS Stream",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                            runCatching { context.startActivity(intent) }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("open_external_stream_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Launch Secure Stream")
                    }
                }
            } else {
                // Encrypted briefing mode when no media URI is attached yet
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = OpticalCyan,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Private Briefing Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = if (isAdmin) "Tap the edit icon above to attach an HTTPS stream or device video."
                        else "Read the module briefing below while media is prepared.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (watermarkEnabled) {
                ForensicWatermarkOverlay(
                    userEmail = watermarkIdentity,
                    seatLabel = seatLabel,
                    modifier = Modifier.matchParentSize()
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            label = video.durationLabel,
                            textColor = OpticalCyan,
                            backgroundColor = ObsidianSurfaceContainer
                        )
                        StatusPill(
                            label = if (watermarkEnabled) "Watermarked" else "Unmarked",
                            textColor = if (watermarkEnabled) StatusEmerald else TextMuted,
                            backgroundColor = if (watermarkEnabled) StatusEmeraldContainer else ObsidianSurfaceContainer
                        )
                    }
                    StatusPill(
                        label = seatLabel,
                        textColor = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer
                    )
                }
            }

            item {
                VaultGlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Module Briefing Notes",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = video.notes.ifBlank { "No supplemental briefing notes attached to this module." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = onToggleCompleted,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCompleted) StatusEmeraldContainer else MaterialTheme.colorScheme.primary,
                        contentColor = if (isCompleted) StatusEmerald else MaterialTheme.colorScheme.onPrimary
                    ),
                    border = if (isCompleted) BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.5f)) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("toggle_complete_video_btn")
                ) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isCompleted) "Module Completed" else "Mark Module Completed",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showEditSheet && isAdmin) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var urlDraft by remember(video.id) { mutableStateOf(video.sourceUrl) }
        var notesDraft by remember(video.id) { mutableStateOf(video.notes) }
        val picker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) urlDraft = uri.toString()
        }

        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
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
                Text("Update Cloud Media Source", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                OutlinedTextField(
                    value = urlDraft,
                    onValueChange = { urlDraft = it },
                    label = { Text("HTTPS Video URL or Content URI") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pick Video from Device")
                }
                OutlinedTextField(
                    value = notesDraft,
                    onValueChange = { notesDraft = it.take(1500) },
                    label = { Text("Briefing Notes") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onUpdateMedia(video, urlDraft, notesDraft) { showEditSheet = false }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("Save Changes")
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
