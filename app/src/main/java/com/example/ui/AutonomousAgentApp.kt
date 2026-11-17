package com.example.ui

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutFromGoogle
import com.example.data.AgentRepository
import com.example.data.AgentRun
import com.example.model.AgentLogEntry
import com.example.model.AiProviderMode
import com.example.model.AppThemeOption
import com.example.model.CursorTeamRole
import com.example.model.CustomApiConfig
import com.example.model.GeminiModelOption
import com.example.model.SwarmPlan
import com.example.model.SwarmStatus
import com.example.model.VoiceLockState
import com.example.model.VoiceRecordingMode
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberCoral
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun SwarmApp() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var showIntro by rememberSaveable { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        if (user == null) {
            SignInScreen()
        } else {
            key(user.uid) {
                val viewModel: SwarmViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            SwarmViewModel(
                                applicationRef = app,
                                repository = AgentRepository(db),
                                currentUserId = user.uid
                            )
                        }
                    }
                )
                AuthenticatedSwarmContent(
                    user = user,
                    viewModel = viewModel,
                    onReplayIntro = { showIntro = true }
                )
            }
        }

        StartupIntroOverlay(
            visible = showIntro,
            onFinished = { showIntro = false }
        )
    }
}

@Composable
private fun SignInScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { authError = null },
            onUnauthenticated = { },
            scope = scope
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                TwinCursorMiniLogo(sizeDp = 64)

                Text(
                    text = "Autonomous 2.0",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Sign in with Google to sync your Gemini model selection, stealth arrow preferences, and device automation history.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TwinTeamFeatureRow(CyberCyan, "Twin-Cursor Team", "2 same-color dart arrows per task")
                        TwinTeamFeatureRow(CyberCoral, "Gemini Model Switcher", "Flash, Flash-Lite & Argon agents")
                        TwinTeamFeatureRow(CyberAmber, "Scroll & Stealth Mode", "Full Accessibility gestures + Hide Arrows")
                        TwinTeamFeatureRow(CyberEmerald, "Calls, Replies & Preview", "Live screen vision & instant Stop")
                    }
                }

                authError?.let { msg ->
                    ErrorBanner(message = msg, onDismiss = { authError = null })
                }

                GoogleSignInButton(
                    onAuthSuccess = { authError = null },
                    onAuthError = { msg -> authError = msg }
                )
            }
        }
    }
}

@Composable
private fun TwinTeamFeatureRow(color: Color, title: String, subtitle: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Column {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = color)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AuthenticatedSwarmContent(
    user: FirebaseUser,
    viewModel: SwarmViewModel,
    onReplayIntro: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val commandInput by viewModel.commandInput.collectAsStateWithLifecycle()
    val isAccessibilityConnected by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val latestScreen by viewModel.latestScreen.collectAsStateWithLifecycle()
    val activeCursors by viewModel.activeCursors.collectAsStateWithLifecycle()
    val tapRipples by viewModel.tapRipples.collectAsStateWithLifecycle()
    val swarmStatus by viewModel.swarmStatus.collectAsStateWithLifecycle()
    val statusHeadline by viewModel.statusHeadline.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val savedRuns by viewModel.savedRuns.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val autoExecuteSensitive by viewModel.autoExecuteSensitive.collectAsStateWithLifecycle()
    val hideArrows by viewModel.hideArrows.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val selectedTheme by viewModel.selectedTheme.collectAsStateWithLifecycle()
    val customApiConfig by viewModel.customApiConfig.collectAsStateWithLifecycle()
    val attachedCameraBitmap by viewModel.attachedCameraBitmap.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val sandboxHits by viewModel.sandboxHitLabels.collectAsStateWithLifecycle()
    val isPreviewPolling by viewModel.isLivePreviewPolling.collectAsStateWithLifecycle()

    val permissionSnapshot by viewModel.permissionSnapshot.collectAsStateWithLifecycle()
    val voiceLockState by viewModel.voiceLockState.collectAsStateWithLifecycle()
    val assistantReply by viewModel.assistantReply.collectAsStateWithLifecycle()
    val liveNotifications by viewModel.liveNotifications.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val callHistory by viewModel.callHistory.collectAsStateWithLifecycle()
    val storageSummary by viewModel.storageSummary.collectAsStateWithLifecycle()
    val isTorchOn by viewModel.isTorchOn.collectAsStateWithLifecycle()
    val mediaVolumePercent by viewModel.mediaVolumePercent.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDeviceContext()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshDeviceContext() }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshDeviceContext() }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshDeviceContext() }

    val takePicturePreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.attachCameraBitmap(bitmap)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDeviceContext()
        if (granted) {
            takePicturePreviewLauncher.launch(null)
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshDeviceContext() }

    val storageTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let { viewModel.onStorageFolderGranted(it) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.onMediaPicked(it) }
    }

    val onTriggerMicCommand: () -> Unit = {
        if (voiceLockState.recordingMode != VoiceRecordingMode.NONE) {
            viewModel.stopVoiceRecording()
        } else if (!permissionSnapshot.recordAudioGranted) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            viewModel.startVoiceCommandOrUnlock(unlockOnly = false)
        }
    }

    val onTriggerCameraCapture: () -> Unit = {
        if (!permissionSnapshot.cameraGranted) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        } else {
            takePicturePreviewLauncher.launch(null)
        }
    }

    val openAccessibilitySettings = {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val openNotificationListenerSettings = {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val isRunning = swarmStatus == SwarmStatus.OBSERVING ||
        swarmStatus == SwarmStatus.THINKING ||
        swarmStatus == SwarmStatus.EXECUTING

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    SwarmNavigationBar(
                        selectedTab = selectedTab,
                        onSelectTab = viewModel::selectTab
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    SwarmNavigationRail(
                        selectedTab = selectedTab,
                        onSelectTab = viewModel::selectTab
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TopCommandStatusHeader(
                        isAccessibilityConnected = isAccessibilityConnected,
                        swarmStatus = swarmStatus,
                        statusHeadline = statusHeadline,
                        isRunning = isRunning,
                        hideArrows = hideArrows,
                        selectedTheme = selectedTheme,
                        onCycleTheme = viewModel::cycleTheme,
                        onToggleHideArrows = { viewModel.setHideArrows(!hideArrows) },
                        onStopClick = viewModel::emergencyStop,
                        onEnableAccessibility = openAccessibilitySettings
                    )

                    AnimatedVisibility(visible = errorMessage != null) {
                        errorMessage?.let { msg ->
                            ErrorBanner(
                                message = msg,
                                onDismiss = viewModel::dismissError
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    ) {
                        when (selectedTab) {
                            0 -> CommandCenterTab(
                                commandInput = commandInput,
                                onCommandChange = viewModel::updateCommandInput,
                                selectedModel = selectedModel,
                                onSelectModel = viewModel::selectModel,
                                customApiConfig = customApiConfig,
                                onSelectProviderMode = viewModel::setProviderMode,
                                onUpdateCustomBaseUrl = viewModel::updateCustomBaseUrl,
                                onUpdateCustomApiKey = viewModel::updateCustomApiKey,
                                onFetchCustomModels = viewModel::fetchCustomModels,
                                onSelectCustomModel = viewModel::selectCustomModel,
                                hideArrows = hideArrows,
                                onToggleHideArrows = { viewModel.setHideArrows(!hideArrows) },
                                voiceLockState = voiceLockState,
                                attachedCameraBitmap = attachedCameraBitmap,
                                hasLiveScreenSnapshot = latestScreen != null,
                                assistantReply = assistantReply,
                                onVoiceSpeakClick = onTriggerMicCommand,
                                onCameraClick = onTriggerCameraCapture,
                                onClearCamera = viewModel::clearAttachedCameraBitmap,
                                onStopVoiceClick = viewModel::stopVoiceRecording,
                                onUnlockOnlyClick = {
                                    if (!permissionSnapshot.recordAudioGranted) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.startVoiceCommandOrUnlock(unlockOnly = true)
                                    }
                                },
                                onLockVoiceClick = viewModel::lockVoiceSessionNow,
                                onOpenVoiceSetup = { viewModel.selectTab(1) },
                                onDismissAssistantReply = viewModel::dismissAssistantReply,
                                onRunAi = { viewModel.runAiGoal() },
                                onQuickCommand = { prompt ->
                                    viewModel.updateCommandInput(prompt)
                                    viewModel.runAiGoal(prompt)
                                },
                                onScrollDown = { viewModel.triggerQuickScroll(down = true) },
                                onScrollUp = { viewModel.triggerQuickScroll(down = false) },
                                onDemoSwarm = viewModel::launchTwinCursorTeamDemo,
                                onStop = viewModel::emergencyStop,
                                isRunning = isRunning,
                                isAccessibilityConnected = isAccessibilityConnected,
                                onEnableAccessibility = openAccessibilitySettings,
                                logs = logs,
                                savedRuns = savedRuns,
                                onClearLogs = viewModel::clearLogs
                            )

                            1 -> DeviceHubTab(
                                permissions = permissionSnapshot,
                                voiceLockState = voiceLockState,
                                notifications = liveNotifications,
                                contacts = contacts,
                                callHistory = callHistory,
                                storageSummary = storageSummary,
                                isTorchOn = isTorchOn,
                                mediaVolumePercent = mediaVolumePercent,
                                onRefreshAll = viewModel::refreshDeviceContext,
                                onEnrollVoiceSample = viewModel::recordEnrollmentSample,
                                onStopVoiceRecording = viewModel::stopVoiceRecording,
                                onResetVoiceEnrollment = viewModel::resetVoiceEnrollment,
                                onToggleVoiceLockEnabled = viewModel::setVoiceLockEnabled,
                                onToggleRequireVoiceForText = viewModel::setRequireVoiceForText,
                                onToggleSpeakAloud = viewModel::setSpeakRepliesAloud,
                                onChangeVoiceThreshold = viewModel::setVoiceSimilarityThreshold,
                                onVerifyVoiceNow = { viewModel.startVoiceCommandOrUnlock(unlockOnly = true) },
                                onLockVoiceNow = viewModel::lockVoiceSessionNow,
                                onToggleTorch = { viewModel.toggleFlashlight() },
                                onAdjustVolume = viewModel::adjustVolume,
                                onOpenSystemSetting = viewModel::openSystemSetting,
                                onOpenAccessibilitySettings = openAccessibilitySettings,
                                onOpenNotificationListenerSettings = openNotificationListenerSettings,
                                onRequestMicPermission = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onRequestCameraPermission = {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                onRequestContactsPermission = {
                                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                },
                                onRequestCallPermission = {
                                    callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                                },
                                onRequestPostNotifPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onPickStorageFolder = { storageTreeLauncher.launch(null) },
                                onPickPhotoOrVideo = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onOpenStorageDocument = viewModel::openStorageDocument,
                                onReplyNotification = viewModel::replyToNotification,
                                onDismissNotification = viewModel::dismissNotification,
                                onDismissAllNotifications = viewModel::dismissAllNotifications,
                                onCallTarget = viewModel::callContactOrNumber,
                                onOpenDeviceCallList = viewModel::openDeviceCallList
                            )

                            2 -> LivePreviewTab(
                                snapshot = latestScreen,
                                cursors = activeCursors,
                                ripples = tapRipples,
                                sandboxHits = sandboxHits,
                                hideArrows = hideArrows,
                                onToggleHideArrows = { viewModel.setHideArrows(!hideArrows) },
                                onScrollDown = { viewModel.triggerQuickScroll(down = true) },
                                onScrollUp = { viewModel.triggerQuickScroll(down = false) },
                                isAccessibilityConnected = isAccessibilityConnected,
                                isPolling = isPreviewPolling,
                                commandInput = commandInput,
                                onCommandChange = viewModel::updateCommandInput,
                                isRecordingVoice = voiceLockState.recordingMode != VoiceRecordingMode.NONE,
                                isRunning = isRunning,
                                attachedCameraBitmap = attachedCameraBitmap,
                                onMicClick = onTriggerMicCommand,
                                onCameraClick = onTriggerCameraCapture,
                                onClearCamera = viewModel::clearAttachedCameraBitmap,
                                onRunAi = { viewModel.runAiGoal() },
                                onStop = viewModel::emergencyStop,
                                onPreviewTap = viewModel::triggerDirectPreviewTap,
                                onCaptureNow = viewModel::captureScreenNow,
                                onDemoSwarm = viewModel::launchTwinCursorTeamDemo,
                                onEnableAccessibility = openAccessibilitySettings
                            )

                            else -> TeamAndSetupTab(
                                user = user,
                                selectedTheme = selectedTheme,
                                onSelectTheme = viewModel::selectTheme,
                                selectedModel = selectedModel,
                                onSelectModel = viewModel::selectModel,
                                customApiConfig = customApiConfig,
                                onSelectProviderMode = viewModel::setProviderMode,
                                onUpdateCustomBaseUrl = viewModel::updateCustomBaseUrl,
                                onUpdateCustomApiKey = viewModel::updateCustomApiKey,
                                onFetchCustomModels = viewModel::fetchCustomModels,
                                onSelectCustomModel = viewModel::selectCustomModel,
                                hideArrows = hideArrows,
                                onToggleHideArrows = viewModel::setHideArrows,
                                isAccessibilityConnected = isAccessibilityConnected,
                                hasCallPermission = permissionSnapshot.callPhoneGranted,
                                autoExecuteSensitive = autoExecuteSensitive,
                                onToggleAutoExecute = viewModel::toggleAutoExecuteSensitive,
                                onOpenAccessibilitySettings = openAccessibilitySettings,
                                onRequestCallPermission = {
                                    callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                                },
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onLaunchDemo = viewModel::launchTwinCursorTeamDemo,
                                onReplayIntro = onReplayIntro,
                                onSignOut = {
                                    signOutFromGoogle(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingConfirmation?.let { plan ->
        SensitiveActionDialog(
            plan = plan,
            onConfirm = viewModel::confirmPendingPlan,
            onCancel = viewModel::cancelPendingPlan
        )
    }
}

@Composable
private fun SwarmNavigationBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.navigationBarsPadding()
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 0) Icons.Filled.Terminal else Icons.Outlined.Terminal,
                    contentDescription = stringResource(R.string.tab_command)
                )
            },
            label = { Text(stringResource(R.string.tab_command), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("nav_command")
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 1) Icons.Filled.DevicesOther else Icons.Outlined.DevicesOther,
                    contentDescription = stringResource(R.string.tab_device_hub)
                )
            },
            label = { Text(stringResource(R.string.tab_device_hub), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("nav_device_hub")
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 2) Icons.Filled.Visibility else Icons.Outlined.Visibility,
                    contentDescription = stringResource(R.string.tab_preview)
                )
            },
            label = { Text(stringResource(R.string.tab_preview), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("nav_preview")
        )
        NavigationBarItem(
            selected = selectedTab == 3,
            onClick = { onSelectTab(3) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 3) Icons.Filled.Groups else Icons.Outlined.Groups,
                    contentDescription = stringResource(R.string.tab_team)
                )
            },
            label = { Text(stringResource(R.string.tab_team), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("nav_team")
        )
    }
}

@Composable
private fun SwarmNavigationRail(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Spacer(Modifier.height(16.dp))
        NavigationRailItem(
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 0) Icons.Filled.Terminal else Icons.Outlined.Terminal,
                    contentDescription = stringResource(R.string.tab_command)
                )
            },
            label = { Text(stringResource(R.string.tab_command)) },
            modifier = Modifier.testTag("nav_command")
        )
        NavigationRailItem(
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 1) Icons.Filled.DevicesOther else Icons.Outlined.DevicesOther,
                    contentDescription = stringResource(R.string.tab_device_hub)
                )
            },
            label = { Text(stringResource(R.string.tab_device_hub)) },
            modifier = Modifier.testTag("nav_device_hub")
        )
        NavigationRailItem(
            selected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 2) Icons.Filled.Visibility else Icons.Outlined.Visibility,
                    contentDescription = stringResource(R.string.tab_preview)
                )
            },
            label = { Text(stringResource(R.string.tab_preview)) },
            modifier = Modifier.testTag("nav_preview")
        )
        NavigationRailItem(
            selected = selectedTab == 3,
            onClick = { onSelectTab(3) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 3) Icons.Filled.Groups else Icons.Outlined.Groups,
                    contentDescription = stringResource(R.string.tab_team)
                )
            },
            label = { Text(stringResource(R.string.tab_team)) },
            modifier = Modifier.testTag("nav_team")
        )
    }
}

@Composable
private fun TopCommandStatusHeader(
    isAccessibilityConnected: Boolean,
    swarmStatus: SwarmStatus,
    statusHeadline: String,
    isRunning: Boolean,
    hideArrows: Boolean,
    selectedTheme: AppThemeOption,
    onCycleTheme: () -> Unit,
    onToggleHideArrows: () -> Unit,
    onStopClick: () -> Unit,
    onEnableAccessibility: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    TwinCursorMiniLogo(sizeDp = 38)
                    Column {
                        Text(
                            text = "Autonomous 2.0",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = statusHeadline,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (swarmStatus == SwarmStatus.ERROR) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onCycleTheme,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("header_theme_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Theme: ${selectedTheme.displayName} (Tap to switch)",
                            tint = Color(selectedTheme.swatchPrimaryHex)
                        )
                    }

                    IconButton(
                        onClick = onToggleHideArrows,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("header_hide_arrows_button")
                    ) {
                        Icon(
                            imageVector = if (hideArrows) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (hideArrows) "Show cursor arrows" else "Hide cursor arrows",
                            tint = if (hideArrows) CyberAmber else MaterialTheme.colorScheme.primary
                        )
                    }

                    if (isRunning) {
                        Button(
                            onClick = onStopClick,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCoral),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("stop_swarm_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.StopCircle,
                                contentDescription = stringResource(R.string.btn_stop_swarm),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("STOP")
                        }
                    } else {
                        Surface(
                            color = if (isAccessibilityConnected) {
                                CyberEmerald.copy(alpha = 0.16f)
                            } else {
                                CyberAmber.copy(alpha = 0.16f)
                            },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(enabled = !isAccessibilityConnected) { onEnableAccessibility() }
                                .border(
                                    width = 1.dp,
                                    color = if (isAccessibilityConnected) CyberEmerald else CyberAmber,
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .testTag("accessibility_status_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isAccessibilityConnected) CyberEmerald else CyberAmber)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isAccessibilityConnected) "A11y On" else "Enable A11y",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isAccessibilityConnected) CyberEmerald else CyberAmber
                                )
                            }
                        }
                    }
                }
            }

            if (isRunning) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    color = CyberCyan,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
private fun TwinCursorMiniLogo(sizeDp: Int = 40) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp * 0.3f).dp))
            .background(
                Brush.linearGradient(listOf(Color(0xFF101936), Color(0xFF1E2D57)))
            )
            .border(1.dp, CyberCyan.copy(alpha = 0.45f), RoundedCornerShape((sizeDp * 0.3f).dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size((sizeDp * 0.6f).dp)) {
            val w = size.width
            val h = size.height
            fun drawMiniDart(ox: Float, oy: Float, color: Color) {
                val p = Path().apply {
                    moveTo(ox, oy)
                    lineTo(ox + w * 0.10f, oy + h * 0.42f)
                    lineTo(ox + w * 0.22f, oy + h * 0.26f)
                    lineTo(ox + w * 0.40f, oy + h * 0.30f)
                    close()
                }
                drawPath(p, color = color)
                drawPath(p, color = Color.White, style = Stroke(width = 1.6f, join = StrokeJoin.Round))
            }
            drawMiniDart(w * 0.14f, h * 0.14f, CyberCyan)
            drawMiniDart(w * 0.48f, h * 0.38f, CyberCoral)
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = "Error",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun CommandCenterTab(
    commandInput: String,
    onCommandChange: (String) -> Unit,
    selectedModel: GeminiModelOption,
    onSelectModel: (GeminiModelOption) -> Unit,
    customApiConfig: CustomApiConfig,
    onSelectProviderMode: (AiProviderMode) -> Unit,
    onUpdateCustomBaseUrl: (String) -> Unit,
    onUpdateCustomApiKey: (String) -> Unit,
    onFetchCustomModels: () -> Unit,
    onSelectCustomModel: (String) -> Unit,
    hideArrows: Boolean,
    onToggleHideArrows: () -> Unit,
    voiceLockState: VoiceLockState,
    attachedCameraBitmap: Bitmap?,
    hasLiveScreenSnapshot: Boolean,
    assistantReply: String?,
    onVoiceSpeakClick: () -> Unit,
    onCameraClick: () -> Unit,
    onClearCamera: () -> Unit,
    onStopVoiceClick: () -> Unit,
    onUnlockOnlyClick: () -> Unit,
    onLockVoiceClick: () -> Unit,
    onOpenVoiceSetup: () -> Unit,
    onDismissAssistantReply: () -> Unit,
    onRunAi: () -> Unit,
    onQuickCommand: (String) -> Unit,
    onScrollDown: () -> Unit,
    onScrollUp: () -> Unit,
    onDemoSwarm: () -> Unit,
    onStop: () -> Unit,
    isRunning: Boolean,
    isAccessibilityConnected: Boolean,
    onEnableAccessibility: () -> Unit,
    logs: List<AgentLogEntry>,
    savedRuns: List<AgentRun>,
    onClearLogs: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            VoiceAssistantBanner(
                voiceLockState = voiceLockState,
                assistantReply = assistantReply,
                onVoiceSpeakClick = onVoiceSpeakClick,
                onStopVoiceClick = onStopVoiceClick,
                onUnlockOnlyClick = onUnlockOnlyClick,
                onLockNowClick = onLockVoiceClick,
                onOpenVoiceSetup = onOpenVoiceSetup,
                onDismissReply = onDismissAssistantReply
            )
        }
        if (!isAccessibilityConnected) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = CyberAmber.copy(alpha = 0.12f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CyberAmber.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessibilityNew,
                            contentDescription = "Accessibility permission required",
                            tint = CyberAmber,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Accessibility Control",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Grants cross-app screen capture, scrolling, taps, replies, calls, and cursor overlay.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onEnableAccessibility,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("enable_accessibility_button")
                        ) {
                            Text("Enable")
                        }
                    }
                }
            }
        }

        // Gemini + Custom API Provider & Free/Paid Model Selector + Stealth Arrow Toggle
        item {
            AiProviderAndModelsCard(
                selectedModel = selectedModel,
                customApiConfig = customApiConfig,
                isCompact = true,
                hideArrows = hideArrows,
                onToggleHideArrows = onToggleHideArrows,
                onSelectProviderMode = onSelectProviderMode,
                onSelectGeminiModel = onSelectModel,
                onUpdateCustomBaseUrl = onUpdateCustomBaseUrl,
                onUpdateCustomApiKey = onUpdateCustomApiKey,
                onFetchCustomModels = onFetchCustomModels,
                onSelectCustomModel = onSelectCustomModel
            )
        }

        // Main Agent Prompt Card with Mic, Camera & Live Screen Vision
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        RoundedCornerShape(22.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Swarm Command",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Dispatch Twin-Cursor AI Team",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Use text, Microphone, Camera, or Live Screen Vision. Each task deploys 2 same-color dart arrows.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    VisionMicCameraControls(
                        commandInput = commandInput,
                        onCommandChange = onCommandChange,
                        hintText = stringResource(R.string.cmd_hint),
                        isRecordingVoice = voiceLockState.recordingMode != VoiceRecordingMode.NONE,
                        isRunning = isRunning,
                        attachedCameraBitmap = attachedCameraBitmap,
                        hasLiveScreenSnapshot = hasLiveScreenSnapshot,
                        onMicClick = onVoiceSpeakClick,
                        onCameraClick = onCameraClick,
                        onClearCamera = onClearCamera,
                        onRunCommand = onRunAi,
                        onStopCommand = onStop,
                        secondaryButton = {
                            OutlinedButton(
                                onClick = onDemoSwarm,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 50.dp)
                                    .testTag("demo_swarm_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = stringResource(R.string.btn_demo_swarm),
                                    tint = CyberEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Test 8 Cursors")
                            }
                        }
                    )

                    Spacer(Modifier.height(12.dp))

                    // Quick actions including Scroll Down / Scroll Up
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = onScrollDown,
                            label = { Text("Scroll Down", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = "Scroll Down",
                                    tint = CyberAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quick_scroll_down")
                        )
                        AssistChip(
                            onClick = onScrollUp,
                            label = { Text("Scroll Up", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = "Scroll Up",
                                    tint = CyberAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quick_scroll_up")
                        )
                        QuickPresetChip(
                            label = "Summarize Notifications",
                            color = CyberCoral,
                            onClick = { onQuickCommand("Read and summarize my active notifications") }
                        )
                        QuickPresetChip(
                            label = "Check Storage",
                            color = CyberAmber,
                            onClick = { onQuickCommand("Check my device storage space and connected files") }
                        )
                        QuickPresetChip(
                            label = "Toggle Flashlight",
                            color = CyberCyan,
                            onClick = { onQuickCommand("Toggle my flashlight") }
                        )
                        QuickPresetChip(
                            label = "Open Call List",
                            color = CyberEmerald,
                            onClick = { onQuickCommand("Open my Phone call list") }
                        )
                        QuickPresetChip(
                            label = "Open Settings & Scroll",
                            color = CyberCyan,
                            onClick = { onQuickCommand("Open Settings and scroll down to see options") }
                        )
                        QuickPresetChip(
                            label = "Reply On My Way",
                            color = CyberCoral,
                            onClick = { onQuickCommand("Reply \"I'm on my way!\" in the active message field") }
                        )
                    }
                }
            }
        }

        // Live Telemetry Log Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Swarm Execution Log",
                    style = MaterialTheme.typography.titleMedium
                )
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = onClearLogs,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Clear logs",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = "No telemetry yet",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Ready. Choose a Gemini model above, enter a task, or tap \"Test 8 Cursors\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(logs, key = { it.id }) { entry ->
                LogEntryCard(entry)
            }
        }

        if (savedRuns.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Synced Cloud Run History",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(savedRuns.take(8), key = { it.id }) { run ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = run.goal,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${run.modelUsed} • ${run.status}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = run.stepsSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPresetChip(
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.heightIn(min = 48.dp)
    )
}

@Composable
private fun LogEntryCard(entry: AgentLogEntry) {
    val accent = when {
        entry.isError -> MaterialTheme.colorScheme.error
        entry.role != null -> entry.role.composeColor
        else -> CyberCyan
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = entry.timestampLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = entry.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun LivePreviewTab(
    snapshot: com.example.model.ScreenSnapshot?,
    cursors: List<com.example.model.CursorInstance>,
    ripples: List<com.example.model.TapRipple>,
    sandboxHits: Set<String>,
    hideArrows: Boolean,
    onToggleHideArrows: () -> Unit,
    onScrollDown: () -> Unit,
    onScrollUp: () -> Unit,
    isAccessibilityConnected: Boolean,
    isPolling: Boolean,
    commandInput: String,
    onCommandChange: (String) -> Unit,
    isRecordingVoice: Boolean,
    isRunning: Boolean,
    attachedCameraBitmap: Bitmap?,
    onMicClick: () -> Unit,
    onCameraClick: () -> Unit,
    onClearCamera: () -> Unit,
    onRunAi: () -> Unit,
    onStop: () -> Unit,
    onPreviewTap: (Float, Float) -> Unit,
    onCaptureNow: () -> Unit,
    onDemoSwarm: () -> Unit,
    onEnableAccessibility: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live Screen Preview",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = when {
                        isAccessibilityConnected && isPolling ->
                            "Streaming live screen • Tap anywhere or command with Mic/Camera"
                        isAccessibilityConnected ->
                            "Accessibility connected • Tap preview or command with Mic/Camera"
                        else ->
                            "Tap preview directly, or speak/type a command to watch cursors tap"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isAccessibilityConnected) {
                FilledTonalButton(
                    onClick = onCaptureNow,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("capture_screen_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Capture screen now",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Capture")
                }
            } else {
                OutlinedButton(
                    onClick = onEnableAccessibility,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("preview_enable_a11y_button")
                ) {
                    Text("Enable Live Mirror")
                }
            }
        }

        // Controls bar: Hide Arrows + Scroll Down + Scroll Up
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = hideArrows,
                onClick = onToggleHideArrows,
                label = { Text(if (hideArrows) "Arrows Hidden" else "Hide Arrows") },
                leadingIcon = {
                    Icon(
                        imageVector = if (hideArrows) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Toggle arrows",
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("preview_hide_arrows_chip")
            )
            OutlinedButton(
                onClick = onScrollDown,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("preview_scroll_down_button")
            ) {
                Icon(Icons.Default.ArrowDownward, contentDescription = "Scroll Down", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Scroll Down")
            }
            OutlinedButton(
                onClick = onScrollUp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("preview_scroll_up_button")
            ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Scroll Up", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Scroll Up")
            }
        }

        LiveScreenPreviewViewport(
            snapshot = snapshot,
            cursors = cursors,
            ripples = ripples,
            sandboxHits = sandboxHits,
            hideArrows = hideArrows,
            onPreviewTap = onPreviewTap
        )

        // Command This Live Screen using Mic, Camera, or Text
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Command Live Screen (Voice • Camera • Tap)",
                    style = MaterialTheme.typography.titleMedium
                )
                VisionMicCameraControls(
                    commandInput = commandInput,
                    onCommandChange = onCommandChange,
                    hintText = "e.g. Tap the target seen on my live screen preview",
                    isRecordingVoice = isRecordingVoice,
                    isRunning = isRunning,
                    attachedCameraBitmap = attachedCameraBitmap,
                    hasLiveScreenSnapshot = snapshot != null,
                    onMicClick = onMicClick,
                    onCameraClick = onCameraClick,
                    onClearCamera = onClearCamera,
                    onRunCommand = onRunAi,
                    onStopCommand = onStop
                )
            }
        }

        Button(
            onClick = onDemoSwarm,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .heightIn(min = 50.dp)
                .testTag("preview_launch_demo_button")
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Launch Twin-Cursor Team",
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Launch Twin-Cursor Team from Bottom-Middle",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun TeamAndSetupTab(
    user: FirebaseUser,
    selectedTheme: AppThemeOption,
    onSelectTheme: (AppThemeOption) -> Unit,
    selectedModel: GeminiModelOption,
    onSelectModel: (GeminiModelOption) -> Unit,
    customApiConfig: CustomApiConfig,
    onSelectProviderMode: (AiProviderMode) -> Unit,
    onUpdateCustomBaseUrl: (String) -> Unit,
    onUpdateCustomApiKey: (String) -> Unit,
    onFetchCustomModels: () -> Unit,
    onSelectCustomModel: (String) -> Unit,
    hideArrows: Boolean,
    onToggleHideArrows: (Boolean) -> Unit,
    isAccessibilityConnected: Boolean,
    hasCallPermission: Boolean,
    autoExecuteSensitive: Boolean,
    onToggleAutoExecute: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestCallPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onLaunchDemo: () -> Unit,
    onReplayIntro: () -> Unit,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Signed-in Google Account Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (user.displayName ?: user.email ?: "U").take(1).uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.displayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = user.email ?: user.uid,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        // Theme Switcher (Crisp Light Default, Claude Warm, Cyber Dark)
        item {
            ThemeSelectorSection(
                selectedTheme = selectedTheme,
                onSelectTheme = onSelectTheme
            )
        }

        // Gemini & Custom API Model Browser (Free / Paid tags + Fetch Models)
        item {
            AiProviderAndModelsCard(
                selectedModel = selectedModel,
                customApiConfig = customApiConfig,
                isCompact = false,
                onSelectProviderMode = onSelectProviderMode,
                onSelectGeminiModel = onSelectModel,
                onUpdateCustomBaseUrl = onUpdateCustomBaseUrl,
                onUpdateCustomApiKey = onUpdateCustomApiKey,
                onFetchCustomModels = onFetchCustomModels,
                onSelectCustomModel = onSelectCustomModel
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Synchronized Twin-Cursor Roster",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Each role deploys 2 identical colored dart arrows from the bottom-middle of your screen working together on the same task.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(CursorTeamRole.entries) { role ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, role.composeColor.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(role.composeColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (role) {
                                CursorTeamRole.TAP -> Icons.Default.Groups
                                CursorTeamRole.REPLY -> Icons.AutoMirrored.Filled.Reply
                                CursorTeamRole.SCROLL -> Icons.Default.Visibility
                                CursorTeamRole.CALL -> Icons.Default.Call
                            },
                            contentDescription = role.displayName,
                            tint = role.composeColor
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${role.displayName} (2 Arrows)",
                            style = MaterialTheme.typography.titleMedium,
                            color = role.composeColor
                        )
                        Text(
                            text = role.taskFocus,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        color = role.composeColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = role.badgeTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = role.composeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Visibility, Permissions & Guardrails",
                style = MaterialTheme.typography.titleLarge
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (hideArrows) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Hide Cursor Arrows",
                        tint = CyberAmber,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hide Cursor Arrows (Stealth Mode)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Execute taps, scrolling, replies, and calls without displaying the cursor arrows on screen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = hideArrows,
                        onCheckedChange = onToggleHideArrows,
                        modifier = Modifier.testTag("hide_arrows_switch")
                    )
                }
            }
        }

        item {
            PermissionRowCard(
                title = "Accessibility Service",
                subtitle = if (isAccessibilityConnected) {
                    "Connected: Screen reading, scrolling, gestures & system cursor overlay enabled."
                } else {
                    "Required for tapping, scrolling, replying, live screen capture & system overlay."
                },
                granted = isAccessibilityConnected,
                actionLabel = if (isAccessibilityConnected) "Settings" else "Enable",
                onAction = onOpenAccessibilitySettings,
                testTag = "setup_accessibility_button"
            )
        }

        item {
            PermissionRowCard(
                title = "Direct Phone Calling",
                subtitle = if (hasCallPermission) {
                    "CALL_PHONE granted: Emerald Call Pair can place calls directly."
                } else {
                    "Optional: Allows Emerald Call Pair to dial directly instead of opening Dialer."
                },
                granted = hasCallPermission,
                actionLabel = if (hasCallPermission) "Granted" else stringResource(R.string.action_grant_call),
                onAction = onRequestCallPermission,
                testTag = "grant_call_button"
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                PermissionRowCard(
                    title = "Agent Alerts",
                    subtitle = "Allow status notifications during multi-step tasks.",
                    granted = false,
                    actionLabel = "Request",
                    onAction = onRequestNotificationPermission,
                    testTag = "grant_notifications_button"
                )
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Safety Confirmation Toggle",
                        tint = CyberCoral,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Execute Calls & Replies",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "When off, Autonomous 2.0 asks before sending a reply or placing a phone call.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoExecuteSensitive,
                        onCheckedChange = onToggleAutoExecute,
                        modifier = Modifier.testTag("auto_execute_switch")
                    )
                }
            }
        }

        item {
            FilledTonalButton(
                onClick = onLaunchDemo,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("setup_test_demo_button")
            ) {
                Text("Test Bottom-Middle 8-Cursor Formation")
            }
        }

        item {
            OutlinedButton(
                onClick = onReplayIntro,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("replay_intro_button")
            ) {
                Text("Replay Startup Demo & Made by Fahim")
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (granted) CyberEmerald.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                RoundedCornerShape(18.dp)
            )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.AccessibilityNew,
                contentDescription = title,
                tint = if (granted) CyberEmerald else CyberAmber,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onAction,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun SensitiveActionDialog(
    plan: SwarmPlan,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Confirm Agent Action") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = plan.thought,
                    style = MaterialTheme.typography.bodyMedium
                )
                plan.tasks.forEach { task ->
                    Surface(
                        color = task.role.composeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${task.role.badgeTag} • ${task.label}" +
                                if (task.text.isNotBlank()) ": \"${task.text}\"" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = task.role.composeColor,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_sensitive_action")
            ) {
                Text("Deploy Twin Team")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_sensitive_action")
            ) {
                Text("Cancel")
            }
        }
    )
}
