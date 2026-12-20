package com.example

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutVault
import com.example.data.UserStatus
import com.example.data.VaultRepository
import com.example.ui.AdminTab
import com.example.ui.MemberTab
import com.example.ui.VaultSessionMode
import com.example.ui.VaultUiState
import com.example.ui.VaultViewModel
import com.example.ui.components.VaultGlassCard
import com.example.ui.screens.AdminCommandScreen
import com.example.ui.screens.AdminMembersScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.ClearancePendingScreen
import com.example.ui.screens.CourseDetailScreen
import com.example.ui.screens.CoursesCatalogScreen
import com.example.ui.screens.MemberAccountScreen
import com.example.ui.screens.SecurityAuditScreen
import com.example.ui.screens.VaultCredentialsGateScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonContainer
import com.example.ui.theme.TeamNeuralForageTheme
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {

    private var interactionCallback: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        // Enforce FLAG_SECURE by default until policy loads from Cloud Vault
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        setContent {
            TeamNeuralForageTheme {
                if (FirebaseApp.getApps(this@MainActivity).isEmpty()) {
                    FirebaseSetupRequiredScreen()
                } else {
                    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
                    DisposableEffect(Unit) {
                        val listener = FirebaseAuth.AuthStateListener { auth ->
                            currentUser = auth.currentUser
                        }
                        Firebase.auth.addAuthStateListener(listener)
                        onDispose {
                            Firebase.auth.removeAuthStateListener(listener)
                            interactionCallback = null
                        }
                    }

                    val signedInUser = currentUser
                    if (signedInUser == null) {
                        interactionCallback = null
                        LaunchedEffect(Unit) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                        AuthGateScreen(onAuthSuccess = { /* AuthStateListener drives transition */ })
                    } else {
                        val uid = signedInUser.uid
                        key(uid) {
                            val context = LocalContext.current
                            val scope = rememberCoroutineScope()
                            val credentialManager = remember(context) { CredentialManager.create(context) }

                            val vm: VaultViewModel = viewModel(
                                key = uid,
                                factory = viewModelFactory {
                                    initializer {
                                        val app = checkNotNull(this[APPLICATION_KEY])
                                        val dbId = app.getString(R.string.firestore_database_id)
                                        val db = FirebaseFirestore.getInstance(dbId)
                                        VaultViewModel(VaultRepository(db), uid)
                                    }
                                }
                            )
                            interactionCallback = { vm.registerUserInteraction() }
                            val state by vm.uiState.collectAsStateWithLifecycle()

                            val handleSignOut: () -> Unit = {
                                signOutVault(credentialManager, scope)
                            }

                            // Dynamically apply FLAG_SECURE according to Admin policy
                            LaunchedEffect(state.securityConfig.screenshotProtectionEnabled) {
                                if (state.securityConfig.screenshotProtectionEnabled) {
                                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                                } else {
                                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                                }
                            }

                            // Trigger auto-lock sign-out when inactivity timer expires
                            LaunchedEffect(state.autoLockTriggered) {
                                if (state.autoLockTriggered) {
                                    signOutVault(credentialManager, scope)
                                }
                            }

                            TeamNeuralForageApp(
                                state = state,
                                viewModel = vm,
                                onSignOut = handleSignOut
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        interactionCallback?.invoke()
    }
}

@Composable
private fun FirebaseSetupRequiredScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Firebase setup required",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Add the Firebase configuration file app/google-services.json to enable sign-in and vault access.",
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TeamNeuralForageApp(
    state: VaultUiState,
    viewModel: VaultViewModel,
    onSignOut: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedback?.id) {
        val fb = state.feedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = fb.message,
            duration = SnackbarDuration.Short
        )
        viewModel.dismissFeedback()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            state.currentUser == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    VaultGlassCard(borderColor = StatusCrimson.copy(alpha = 0.5f)) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = StatusCrimson,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Unable to load vault profile",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = state.errorMessage ?: "Your profile could not be synced from the cloud vault.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ObsidianBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("error_sign_out_btn")
                            ) {
                                Text("Sign Out & Retry", color = TextPrimary)
                            }
                        }
                    }
                }
            }

            state.isRootAdminAccount && !state.vaultCredentialLoaded -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            state.isRootAdminAccount && state.vaultSession is VaultSessionMode.Locked -> {
                VaultCredentialsGateScreen(
                    state = state,
                    onSetupAdmin = { username, password ->
                        viewModel.saveAdminVaultPassword(
                            username = username,
                            password = password,
                            unlockAfterSave = true
                        )
                    },
                    onVaultSignIn = viewModel::attemptVaultLogin,
                    onClearError = viewModel::clearVaultLoginError,
                    onDisconnectGoogle = onSignOut
                )
            }

            !state.isRootAdminAccount && !state.isApprovedMember -> {
                ClearancePendingScreen(
                    user = state.currentUser,
                    onSaveNote = viewModel::updateApplicantNote,
                    onSignOut = onSignOut
                )
            }

            else -> {
                AuthenticatedVaultShell(
                    state = state,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    onSignOut = onSignOut
                )
            }
        }

        // Global snackbar overlay for pending/error/gate states too
        if (state.currentUser == null ||
            (state.isRootAdminAccount && state.vaultSession is VaultSessionMode.Locked) ||
            (!state.isRootAdminAccount && !state.isApprovedMember)
        ) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(16.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = if (state.feedback?.isError == true) StatusCrimsonContainer else ObsidianSurfaceContainer,
                    contentColor = if (state.feedback?.isError == true) StatusCrimson else TextPrimary,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedVaultShell(
    state: VaultUiState,
    viewModel: VaultViewModel,
    snackbarHostState: SnackbarHostState,
    onSignOut: () -> Unit
) {
    val activeCourse = state.selectedCourse
    val activeVideo = state.selectedVideo
    val user = state.currentUser ?: return
    val inSubScreen = activeCourse != null || activeVideo != null

    var showCreateCourseSheet by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.statusBars,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (state.feedback?.isError == true) StatusCrimsonContainer else ObsidianSurfaceContainer,
                        contentColor = if (state.feedback?.isError == true) StatusCrimson else TextPrimary,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            bottomBar = {
                if (!isExpanded && !inSubScreen) {
                    if (state.isAdmin) {
                        AdminBottomBar(
                            currentTab = state.adminTab,
                            pendingCount = state.pendingMembers.size,
                            onSelect = viewModel::selectAdminTab
                        )
                    } else {
                        MemberBottomBar(
                            currentTab = state.memberTab,
                            onSelect = viewModel::selectMemberTab
                        )
                    }
                }
            },
            floatingActionButton = {
                if (state.isAdmin && !inSubScreen && state.adminTab == AdminTab.COURSES) {
                    ExtendedFloatingActionButton(
                        onClick = { showCreateCourseSheet = true },
                        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        text = { Text("Add Course") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_course")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded && !inSubScreen) {
                    if (state.isAdmin) {
                        AdminNavRail(
                            currentTab = state.adminTab,
                            pendingCount = state.pendingMembers.size,
                            onSelect = viewModel::selectAdminTab
                        )
                    } else {
                        MemberNavRail(
                            currentTab = state.memberTab,
                            onSelect = viewModel::selectMemberTab
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = if (isExpanded) 860.dp else 640.dp)
                    ) {
                        val activeSlot = state.activeSlotMember
                        when {
                            activeVideo != null && activeCourse != null -> {
                                VideoPlayerScreen(
                                    course = activeCourse,
                                    video = activeVideo,
                                    currentUser = user,
                                    isAdmin = state.isAdmin,
                                    isCompleted = activeVideo.id in state.completedVideoIds,
                                    watermarkEnabled = state.securityConfig.watermarkVideos,
                                    onBack = viewModel::closeVideo,
                                    onToggleCompleted = { viewModel.toggleVideoCompleted(activeCourse.id, activeVideo.id) },
                                    onUpdateMedia = viewModel::updateVideoMedia,
                                    watermarkIdentityOverride = activeSlot?.let { "@${it.username}" },
                                    seatLabelOverride = activeSlot?.let { "SLOT #0${it.slotNumber}" }
                                )
                            }

                            activeCourse != null -> {
                                CourseDetailScreen(
                                    course = activeCourse,
                                    videos = state.activeCourseVideos,
                                    completedVideoIds = state.completedVideoIds,
                                    isAdmin = state.isAdmin,
                                    onBack = viewModel::closeCourse,
                                    onPlayVideo = viewModel::openVideo,
                                    onAddVideo = viewModel::addVideo,
                                    onDeleteVideo = viewModel::deleteVideo,
                                    onToggleCoursePolicy = viewModel::toggleCoursePolicy,
                                    onDeleteCourse = viewModel::deleteCourse
                                )
                            }

                            state.isAdmin -> {
                                AnimatedContent(
                                    targetState = state.adminTab,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "admin_tabs"
                                ) { tab ->
                                    when (tab) {
                                        AdminTab.COMMAND -> AdminCommandScreen(
                                            state = state,
                                            onApproveMember = { profile -> viewModel.approveMember(profile) },
                                            onRejectMember = { profile -> viewModel.updateMemberStatus(profile, UserStatus.REVOKED) },
                                            onNavigateTab = viewModel::selectAdminTab,
                                            onVerifyChain = viewModel::verifyAuditChain,
                                            onLockVault = viewModel::lockVaultSession
                                        )
                                        AdminTab.MEMBERS -> AdminMembersScreen(
                                            state = state,
                                            onApproveMember = { profile -> viewModel.approveMember(profile) },
                                            onUpdateStatus = viewModel::updateMemberStatus,
                                            onSaveAccess = viewModel::saveMemberAccess,
                                            onDeleteMember = viewModel::deleteMember,
                                            onSaveAdminPassword = { username, pw, done ->
                                                viewModel.saveAdminVaultPassword(username, pw, unlockAfterSave = false, onSuccess = done)
                                            },
                                            onSaveVaultSlot = viewModel::saveVaultSlot,
                                            onToggleSlotActive = viewModel::toggleVaultSlotActive,
                                            onDeleteVaultSlot = viewModel::deleteVaultSlot,
                                            onLockToLoginScreen = viewModel::lockVaultSession
                                        )
                                        AdminTab.COURSES -> CoursesCatalogScreen(
                                            state = state,
                                            onOpenCourse = viewModel::openCourse,
                                            onCreateCourse = viewModel::createCourse,
                                            showCreateSheet = showCreateCourseSheet,
                                            onDismissCreateSheet = { showCreateCourseSheet = false }
                                        )
                                        AdminTab.SECURITY -> SecurityAuditScreen(
                                            state = state,
                                            onVerifyChain = viewModel::verifyAuditChain,
                                            onToggleScreenshotShield = viewModel::updateScreenshotProtection,
                                            onToggleWatermark = viewModel::updateWatermarkVideos,
                                            onSetAutoLock = viewModel::updateAutoLockMinutes,
                                            onLockVault = viewModel::lockVaultSession
                                        )
                                    }
                                }
                            }

                            else -> {
                                AnimatedContent(
                                    targetState = state.memberTab,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "member_tabs"
                                ) { tab ->
                                    when (tab) {
                                        MemberTab.LIBRARY -> CoursesCatalogScreen(
                                            state = state,
                                            onOpenCourse = viewModel::openCourse,
                                            onCreateCourse = { _, _, _, _, _, _, _ -> },
                                            showCreateSheet = false,
                                            onDismissCreateSheet = {}
                                        )
                                        MemberTab.CLEARANCE -> MemberAccountScreen(
                                            user = user,
                                            state = state,
                                            slotMember = activeSlot,
                                            onLockVault = if (activeSlot != null) viewModel::lockVaultSession else onSignOut
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminBottomBar(
    currentTab: AdminTab,
    pendingCount: Int,
    onSelect: (AdminTab) -> Unit
) {
    NavigationBar(
        containerColor = ObsidianSurface,
        contentColor = TextPrimary,
        windowInsets = WindowInsets.navigationBars,
        tonalElevation = 0.dp
    ) {
        AdminTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val icon = when (tab) {
                AdminTab.COMMAND -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
                AdminTab.MEMBERS -> if (selected) Icons.Filled.Group else Icons.Outlined.Group
                AdminTab.COURSES -> if (selected) Icons.Filled.School else Icons.Outlined.School
                AdminTab.SECURITY -> if (selected) Icons.Filled.Security else Icons.Outlined.Security
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = {
                    if (tab == AdminTab.MEMBERS && pendingCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = StatusAmber, contentColor = ObsidianVoid) {
                                    Text(pendingCount.toString())
                                }
                            }
                        ) {
                            Icon(icon, contentDescription = tab.label)
                        }
                    } else {
                        Icon(icon, contentDescription = tab.label)
                    }
                },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted
                ),
                modifier = Modifier.testTag("nav_admin_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun MemberBottomBar(
    currentTab: MemberTab,
    onSelect: (MemberTab) -> Unit
) {
    NavigationBar(
        containerColor = ObsidianSurface,
        contentColor = TextPrimary,
        windowInsets = WindowInsets.navigationBars,
        tonalElevation = 0.dp
    ) {
        MemberTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val icon = when (tab) {
                MemberTab.LIBRARY -> if (selected) Icons.Filled.School else Icons.Outlined.School
                MemberTab.CLEARANCE -> if (selected) Icons.Filled.VerifiedUser else Icons.Outlined.VerifiedUser
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = { Icon(icon, contentDescription = tab.label) },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted
                ),
                modifier = Modifier.testTag("nav_member_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun AdminNavRail(
    currentTab: AdminTab,
    pendingCount: Int,
    onSelect: (AdminTab) -> Unit
) {
    NavigationRail(
        containerColor = ObsidianSurface,
        contentColor = TextPrimary,
        header = {
            Spacer(modifier = Modifier.height(12.dp))
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    ) {
        AdminTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val icon = when (tab) {
                AdminTab.COMMAND -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
                AdminTab.MEMBERS -> if (selected) Icons.Filled.Group else Icons.Outlined.Group
                AdminTab.COURSES -> if (selected) Icons.Filled.School else Icons.Outlined.School
                AdminTab.SECURITY -> if (selected) Icons.Filled.Security else Icons.Outlined.Security
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = {
                    if (tab == AdminTab.MEMBERS && pendingCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = StatusAmber, contentColor = ObsidianVoid) {
                                    Text(pendingCount.toString())
                                }
                            }
                        ) { Icon(icon, contentDescription = tab.label) }
                    } else {
                        Icon(icon, contentDescription = tab.label)
                    }
                },
                label = { Text(tab.label) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted
                )
            )
        }
    }
}

@Composable
private fun MemberNavRail(
    currentTab: MemberTab,
    onSelect: (MemberTab) -> Unit
) {
    NavigationRail(containerColor = ObsidianSurface, contentColor = TextPrimary) {
        Spacer(modifier = Modifier.height(16.dp))
        MemberTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val icon = when (tab) {
                MemberTab.LIBRARY -> if (selected) Icons.Filled.School else Icons.Outlined.School
                MemberTab.CLEARANCE -> if (selected) Icons.Filled.VerifiedUser else Icons.Outlined.VerifiedUser
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = { Icon(icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted
                )
            )
        }
    }
}
