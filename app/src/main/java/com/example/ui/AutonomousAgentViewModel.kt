package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SwarmAiPlanner
import com.example.data.AgentRepository
import com.example.data.AgentRun
import com.example.device.DeviceCapabilityManager
import com.example.model.AiProviderMode
import com.example.model.AppThemeOption
import com.example.model.CallHistoryItem
import com.example.model.ContactEntry
import com.example.model.CursorInstance
import com.example.model.CursorTeamRole
import com.example.model.CustomApiConfig
import com.example.model.CustomFetchedModel
import com.example.model.DevicePermissionSnapshot
import com.example.model.GeminiModelOption
import com.example.model.StorageSummary
import com.example.model.SwarmActionType
import com.example.model.SwarmPlan
import com.example.model.SwarmStatus
import com.example.model.SwarmTask
import com.example.model.VoiceLockState
import com.example.model.VoiceRecordingMode
import com.example.runtime.AgentRuntimeBridge
import com.example.voice.VoiceLockManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.sin

class SwarmViewModel(
    private val applicationRef: Application,
    private val repository: AgentRepository,
    private val currentUserId: String
) : ViewModel() {

    private val planner = SwarmAiPlanner()
    private val deviceManager = DeviceCapabilityManager(applicationRef)
    private val voiceLockManager = VoiceLockManager(applicationRef, currentUserId)
    private val customApiPrefs = applicationRef.getSharedPreferences(CUSTOM_API_PREFS, Context.MODE_PRIVATE)

    val isAccessibilityConnected = AgentRuntimeBridge.isAccessibilityConnected
    val isNotificationListenerConnected = AgentRuntimeBridge.isNotificationListenerConnected
    val liveNotifications = AgentRuntimeBridge.liveNotifications
    val assistantReply = AgentRuntimeBridge.assistantReply
    val latestScreen = AgentRuntimeBridge.latestScreen
    val activeCursors = AgentRuntimeBridge.activeCursors
    val tapRipples = AgentRuntimeBridge.tapRipples
    val swarmStatus = AgentRuntimeBridge.swarmStatus
    val statusHeadline = AgentRuntimeBridge.statusHeadline
    val logs = AgentRuntimeBridge.logs
    val pendingConfirmation = AgentRuntimeBridge.pendingConfirmation
    val autoExecuteSensitive = AgentRuntimeBridge.autoExecuteSensitive
    val hideArrows = AgentRuntimeBridge.hideArrows
    val selectedModel = AgentRuntimeBridge.selectedModel
    val selectedTheme = AgentRuntimeBridge.selectedTheme

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _commandInput = MutableStateFlow("")
    val commandInput: StateFlow<String> = _commandInput.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _sandboxHitLabels = MutableStateFlow<Set<String>>(emptySet())
    val sandboxHitLabels: StateFlow<Set<String>> = _sandboxHitLabels.asStateFlow()

    private val _isLivePreviewPolling = MutableStateFlow(false)
    val isLivePreviewPolling: StateFlow<Boolean> = _isLivePreviewPolling.asStateFlow()

    private val _permissionSnapshot = MutableStateFlow(DevicePermissionSnapshot())
    val permissionSnapshot: StateFlow<DevicePermissionSnapshot> = _permissionSnapshot.asStateFlow()

    private val _contacts = MutableStateFlow<List<ContactEntry>>(emptyList())
    val contacts: StateFlow<List<ContactEntry>> = _contacts.asStateFlow()

    private val _callHistory = MutableStateFlow<List<CallHistoryItem>>(emptyList())
    val callHistory: StateFlow<List<CallHistoryItem>> = _callHistory.asStateFlow()

    private val _storageSummary = MutableStateFlow(StorageSummary())
    val storageSummary: StateFlow<StorageSummary> = _storageSummary.asStateFlow()

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private val _mediaVolumePercent = MutableStateFlow(50)
    val mediaVolumePercent: StateFlow<Int> = _mediaVolumePercent.asStateFlow()

    private val _voiceLockState = MutableStateFlow(buildInitialVoiceState())
    val voiceLockState: StateFlow<VoiceLockState> = _voiceLockState.asStateFlow()

    private val _customApiConfig = MutableStateFlow(loadCustomApiConfig())
    val customApiConfig: StateFlow<CustomApiConfig> = _customApiConfig.asStateFlow()

    private val _attachedCameraBitmap = MutableStateFlow<Bitmap?>(null)
    val attachedCameraBitmap: StateFlow<Bitmap?> = _attachedCameraBitmap.asStateFlow()

    val savedRuns: StateFlow<List<AgentRun>> = repository.observeRuns(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing agent runs", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private var activeAgentJob: Job? = null
    private var previewPollJob: Job? = null
    private var voiceJob: Job? = null

    init {
        AgentRuntimeBridge.loadPersistedTheme(applicationRef)
        repository.observePreferences(currentUserId)
            .onEach { prefs ->
                if (prefs != null) {
                    AgentRuntimeBridge.setSelectedModel(GeminiModelOption.fromId(prefs.selectedModel))
                    if (prefs.selectedTheme.isNotBlank()) {
                        AgentRuntimeBridge.setSelectedTheme(AppThemeOption.fromId(prefs.selectedTheme), applicationRef)
                    }
                    if (prefs.providerMode.isNotBlank()) {
                        _customApiConfig.update { current ->
                            current.copy(
                                providerMode = AiProviderMode.fromId(prefs.providerMode),
                                baseUrl = prefs.customBaseUrl.ifBlank { current.baseUrl },
                                selectedModelId = prefs.customModelId.ifBlank { current.selectedModelId }
                            )
                        }
                    }
                    AgentRuntimeBridge.setHideArrows(prefs.hideArrows)
                    AgentRuntimeBridge.setAutoExecuteSensitive(prefs.autoExecuteSensitive)
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing user preferences", firestoreError ?: error)
            }
            .launchIn(viewModelScope)

        refreshDeviceContext()
    }

    private fun buildInitialVoiceState(): VoiceLockState {
        val enrolled = voiceLockManager.hasEnrolledVoiceprint()
        val enabled = voiceLockManager.isVoiceLockEnabled()
        val samples = voiceLockManager.getEnrolledSampleCount()
        return VoiceLockState(
            isEnrolled = enrolled,
            isEnabled = enabled,
            requireVoiceForText = voiceLockManager.isRequireVoiceForText(),
            speakRepliesAloud = voiceLockManager.isSpeakRepliesAloud(),
            enrolledSampleCount = samples,
            similarityThreshold = voiceLockManager.getThreshold(),
            isUnlockedThisSession = !enabled,
            lastVerificationMessage = when {
                enabled -> "Voice Lock Active — Speak to verify owner voice"
                enrolled -> "Owner Voiceprint saved (Lock currently paused)"
                else -> "Enroll 3 voice samples to lock assistant to your voice"
            }
        )
    }

    fun refreshDeviceContext() {
        val perms = deviceManager.getPermissionSnapshot(isAccessibilityConnected.value)
        _permissionSnapshot.value = perms
        _contacts.value = if (perms.readContactsGranted) deviceManager.queryContacts() else emptyList()
        _callHistory.value = deviceManager.getCallHistory()
        _storageSummary.value = deviceManager.readStorageSummary()
        _isTorchOn.value = deviceManager.isFlashlightActive()
        _mediaVolumePercent.value = deviceManager.getMediaVolumePercent()
        AgentRuntimeBridge.getNotificationController()?.refreshActiveNotifications()
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
        if (index == 2 && isAccessibilityConnected.value) {
            startLivePreviewPolling()
        } else {
            stopLivePreviewPolling()
        }
        if (index == 1 || index == 3) {
            refreshDeviceContext()
        }
    }

    fun updateCommandInput(value: String) {
        _commandInput.value = value
    }

    fun dismissError() {
        _errorMessage.value = null
    }

    fun dismissAssistantReply() {
        AgentRuntimeBridge.setAssistantReply(null)
    }

    private fun customKey(suffix: String) = "custom_${currentUserId}_$suffix"

    private fun loadCustomApiConfig(): CustomApiConfig {
        val modeId = customApiPrefs.getString(customKey("mode"), AiProviderMode.GEMINI_FIREBASE.id)
            ?: AiProviderMode.GEMINI_FIREBASE.id
        val baseUrl = customApiPrefs.getString(customKey("base_url"), "https://openrouter.ai/api/v1")
            ?: "https://openrouter.ai/api/v1"
        val apiKey = customApiPrefs.getString(customKey("api_key"), "") ?: ""
        val selectedModelId = customApiPrefs.getString(customKey("model_id"), "") ?: ""
        val cachedJson = customApiPrefs.getString(customKey("fetched_models"), null)
        val cachedModels = if (!cachedJson.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(cachedJson)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    CustomFetchedModel(
                        id = o.getString("id"),
                        displayName = o.optString("displayName", o.getString("id")),
                        isFree = o.optBoolean("isFree", false),
                        pricingLabel = o.optString("pricingLabel", if (o.optBoolean("isFree", false)) "FREE" else "PAID")
                    )
                }
            }.getOrDefault(emptyList())
        } else emptyList()

        return CustomApiConfig(
            providerMode = AiProviderMode.fromId(modeId),
            baseUrl = baseUrl,
            apiKey = apiKey,
            selectedModelId = selectedModelId,
            fetchedModels = cachedModels
        )
    }

    private fun saveCustomApiLocal(config: CustomApiConfig) {
        val arr = JSONArray()
        config.fetchedModels.take(150).forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("displayName", m.displayName)
                    put("isFree", m.isFree)
                    put("pricingLabel", m.pricingLabel)
                }
            )
        }
        customApiPrefs.edit()
            .putString(customKey("mode"), config.providerMode.id)
            .putString(customKey("base_url"), config.baseUrl)
            .putString(customKey("api_key"), config.apiKey)
            .putString(customKey("model_id"), config.selectedModelId)
            .putString(customKey("fetched_models"), arr.toString())
            .apply()
    }

    fun selectTheme(theme: AppThemeOption) {
        AgentRuntimeBridge.setSelectedTheme(theme, applicationRef)
        AgentRuntimeBridge.addLog(
            title = "Theme Updated",
            detail = "Switched interface theme to ${theme.displayName}.",
            role = CursorTeamRole.TAP
        )
        persistPreferences()
    }

    fun cycleTheme() {
        val entries = AppThemeOption.entries
        val next = entries[(entries.indexOf(selectedTheme.value) + 1) % entries.size]
        selectTheme(next)
    }

    fun setProviderMode(mode: AiProviderMode) {
        _customApiConfig.update { current ->
            current.copy(providerMode = mode).also { saveCustomApiLocal(it) }
        }
        AgentRuntimeBridge.addLog(
            title = "AI Provider Switched",
            detail = "Using ${mode.displayName}.",
            role = CursorTeamRole.TAP
        )
        persistPreferences()
    }

    fun updateCustomBaseUrl(baseUrl: String) {
        _customApiConfig.update { current ->
            current.copy(baseUrl = baseUrl).also { saveCustomApiLocal(it) }
        }
    }

    fun updateCustomApiKey(apiKey: String) {
        _customApiConfig.update { current ->
            current.copy(apiKey = apiKey).also { saveCustomApiLocal(it) }
        }
    }

    fun selectCustomModel(modelId: String) {
        _customApiConfig.update { current ->
            current.copy(
                providerMode = AiProviderMode.CUSTOM_API,
                selectedModelId = modelId.trim()
            ).also { saveCustomApiLocal(it) }
        }
        AgentRuntimeBridge.addLog(
            title = "Custom Model Selected",
            detail = "Active Custom API model: $modelId",
            role = CursorTeamRole.TAP
        )
        persistPreferences()
    }

    fun fetchCustomModels() {
        val currentCfg = _customApiConfig.value
        val base = currentCfg.baseUrl.trim()
        if (base.isEmpty()) {
            _errorMessage.value = "Enter a Custom API Base URL (for example, https://openrouter.ai/api/v1)."
            return
        }
        viewModelScope.launch {
            _customApiConfig.update {
                it.copy(isFetchingModels = true, fetchStatusMessage = "Fetching available models…")
            }
            val result = planner.fetchCustomModels(base, currentCfg.apiKey)
            result.onSuccess { models ->
                val freeCount = models.count { it.isFree }
                val paidCount = models.size - freeCount
                val pickedId = currentCfg.selectedModelId.takeIf { sel ->
                    models.any { it.id == sel }
                } ?: models.firstOrNull { it.isFree }?.id
                    ?: models.firstOrNull()?.id
                    ?: currentCfg.selectedModelId

                val updated = _customApiConfig.value.copy(
                    fetchedModels = models,
                    selectedModelId = pickedId,
                    isFetchingModels = false,
                    fetchStatusMessage = "Found ${models.size} models ($freeCount Free • $paidCount Paid)"
                )
                _customApiConfig.value = updated
                saveCustomApiLocal(updated)
                persistPreferences()
                AgentRuntimeBridge.addLog(
                    title = "Fetched Custom Models",
                    detail = updated.fetchStatusMessage,
                    role = CursorTeamRole.SCROLL
                )
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to fetch models"
                _customApiConfig.update {
                    it.copy(isFetchingModels = false, fetchStatusMessage = msg)
                }
                _errorMessage.value = msg
            }
        }
    }

    fun attachCameraBitmap(bitmap: Bitmap?) {
        _attachedCameraBitmap.value = bitmap
        if (bitmap != null) {
            AgentRuntimeBridge.addLog(
                title = "Camera Frame Attached",
                detail = "Camera vision image (${bitmap.width}x${bitmap.height}) ready for AI command.",
                role = CursorTeamRole.TAP
            )
        }
    }

    fun clearAttachedCameraBitmap() {
        _attachedCameraBitmap.value = null
    }

    fun selectModel(option: GeminiModelOption) {
        AgentRuntimeBridge.setSelectedModel(option)
        _customApiConfig.update { current ->
            current.copy(providerMode = AiProviderMode.GEMINI_FIREBASE).also { saveCustomApiLocal(it) }
        }
        AgentRuntimeBridge.addLog(
            title = "Model Switched",
            detail = "Active AI brain: ${option.displayName} (${option.tierLabel})",
            role = CursorTeamRole.TAP
        )
        persistPreferences()
    }

    fun setHideArrows(hidden: Boolean) {
        AgentRuntimeBridge.setHideArrows(hidden)
        AgentRuntimeBridge.addLog(
            title = if (hidden) "Arrows Hidden" else "Arrows Visible",
            detail = if (hidden) {
                "Stealth execution enabled: gestures run without visible cursor arrows."
            } else {
                "Twin-cursor dart arrows visible from bottom-middle dock."
            },
            role = CursorTeamRole.SCROLL
        )
        persistPreferences()
    }

    fun toggleAutoExecuteSensitive(enabled: Boolean) {
        AgentRuntimeBridge.setAutoExecuteSensitive(enabled)
        persistPreferences()
    }

    private fun persistPreferences() {
        val customCfg = _customApiConfig.value
        viewModelScope.launch {
            repository.savePreferences(
                userId = currentUserId,
                selectedModel = selectedModel.value.modelId,
                hideArrows = hideArrows.value,
                autoExecuteSensitive = autoExecuteSensitive.value,
                selectedTheme = selectedTheme.value.id,
                providerMode = customCfg.providerMode.id,
                customBaseUrl = customCfg.baseUrl,
                customModelId = customCfg.selectedModelId
            )
        }
    }

    fun clearLogs() {
        AgentRuntimeBridge.clearLogs()
    }

    // --- Voice Lock Enrollment & Biometric Verification ---

    fun setVoiceLockEnabled(enabled: Boolean) {
        if (enabled && !voiceLockManager.hasEnrolledVoiceprint()) {
            _errorMessage.value = "Record 3 voice samples in Device Hub first to enable Voice Lock."
            return
        }
        voiceLockManager.setVoiceLockEnabled(enabled)
        _voiceLockState.update {
            it.copy(
                isEnabled = voiceLockManager.isVoiceLockEnabled(),
                isUnlockedThisSession = !enabled,
                lastVerificationMessage = if (enabled) {
                    "Voice Lock ARMED — Assistant now answers only your voice"
                } else {
                    "Voice Lock paused"
                }
            )
        }
    }

    fun setRequireVoiceForText(required: Boolean) {
        voiceLockManager.setRequireVoiceForText(required)
        _voiceLockState.update { it.copy(requireVoiceForText = required) }
    }

    fun setSpeakRepliesAloud(speak: Boolean) {
        voiceLockManager.setSpeakRepliesAloud(speak)
        if (!speak) voiceLockManager.stopSpeaking()
        _voiceLockState.update { it.copy(speakRepliesAloud = speak) }
    }

    fun setVoiceSimilarityThreshold(threshold: Float) {
        voiceLockManager.setThreshold(threshold)
        _voiceLockState.update { it.copy(similarityThreshold = voiceLockManager.getThreshold()) }
    }

    fun lockVoiceSessionNow() {
        if (!voiceLockManager.isVoiceLockEnabled()) return
        voiceLockManager.stopSpeaking()
        _voiceLockState.update {
            it.copy(
                isUnlockedThisSession = false,
                lastVerificationMessage = "Locked — Speak to verify your voiceprint"
            )
        }
        AgentRuntimeBridge.setAssistantReply(null)
    }

    fun resetVoiceEnrollment() {
        voiceJob?.cancel()
        voiceLockManager.clearEnrollment()
        _voiceLockState.value = buildInitialVoiceState()
        AgentRuntimeBridge.addLog(
            title = "Voiceprint Cleared",
            detail = "Owner Voice Lock reset. Record 3 new samples to re-enroll.",
            role = CursorTeamRole.CALL
        )
    }

    fun stopVoiceRecording() {
        voiceLockManager.requestStopCapture()
    }

    fun recordEnrollmentSample() {
        refreshDeviceContext()
        if (!_permissionSnapshot.value.recordAudioGranted) {
            _errorMessage.value = "Grant Microphone permission to enroll your Voice Lock."
            return
        }
        if (_voiceLockState.value.recordingMode != VoiceRecordingMode.NONE) {
            stopVoiceRecording()
            return
        }
        voiceJob?.cancel()
        voiceJob = viewModelScope.launch {
            _voiceLockState.update {
                it.copy(
                    recordingMode = VoiceRecordingMode.ENROLLING_SAMPLE,
                    lastVerificationMessage = "Speak clearly: \"Hey Autonomous, unlock and assist me\"…"
                )
            }
            val clip = voiceLockManager.captureVoiceClip(maxDurationMs = 3400L) { rms ->
                _voiceLockState.update { it.copy(liveRmsLevel = rms) }
            }
            if (clip == null) {
                _voiceLockState.update {
                    it.copy(
                        recordingMode = VoiceRecordingMode.NONE,
                        liveRmsLevel = 0f,
                        lastVerificationMessage = "Microphone capture failed. Check Mic permission."
                    )
                }
                return@launch
            }
            val (ok, msg) = voiceLockManager.addEnrollmentClip(clip)
            val enrolled = voiceLockManager.hasEnrolledVoiceprint()
            val enabled = voiceLockManager.isVoiceLockEnabled()
            _voiceLockState.update {
                it.copy(
                    isEnrolled = enrolled,
                    isEnabled = enabled,
                    enrolledSampleCount = voiceLockManager.getEnrolledSampleCount(),
                    recordingMode = VoiceRecordingMode.NONE,
                    liveRmsLevel = 0f,
                    isUnlockedThisSession = true,
                    lastVerificationMessage = msg
                )
            }
            AgentRuntimeBridge.addLog(
                title = if (ok) "Voiceprint Sample" else "Voiceprint Retry",
                detail = msg,
                role = CursorTeamRole.CALL,
                isError = !ok
            )
            if (enabled) {
                voiceLockManager.speakAnswerIfPermitted(
                    "Voice lock active. I will remember your voice and answer only to you.",
                    isOwnerVerified = true
                )
            }
        }
    }

    fun startVoiceCommandOrUnlock(unlockOnly: Boolean = false) {
        refreshDeviceContext()
        if (!_permissionSnapshot.value.recordAudioGranted) {
            _errorMessage.value = "Grant Microphone permission to speak to Autonomous 2.0."
            return
        }
        if (_voiceLockState.value.recordingMode != VoiceRecordingMode.NONE) {
            stopVoiceRecording()
            return
        }

        voiceJob?.cancel()
        voiceJob = viewModelScope.launch {
            _voiceLockState.update {
                it.copy(
                    recordingMode = VoiceRecordingMode.VOICE_COMMAND_OR_UNLOCK,
                    lastVerificationMessage = if (unlockOnly) {
                        "Listening to verify owner voice…"
                    } else {
                        "Listening for your voice command… (tap Mic again when done)"
                    }
                )
            }

            val clip = voiceLockManager.captureVoiceClip(maxDurationMs = 4200L) { rms ->
                _voiceLockState.update { it.copy(liveRmsLevel = rms) }
            }

            if (clip == null) {
                _voiceLockState.update {
                    it.copy(
                        recordingMode = VoiceRecordingMode.NONE,
                        liveRmsLevel = 0f,
                        lastVerificationMessage = "Could not capture audio."
                    )
                }
                return@launch
            }

            val verification = voiceLockManager.verifyClip(clip)
            _voiceLockState.update {
                it.copy(
                    recordingMode = VoiceRecordingMode.NONE,
                    liveRmsLevel = 0f,
                    isUnlockedThisSession = verification.matched,
                    lastMatchScore = verification.score,
                    lastVerificationMessage = verification.reason
                )
            }

            AgentRuntimeBridge.addLog(
                title = if (verification.matched) "Voice Lock Verified" else "Voice Lock Blocked",
                detail = verification.reason,
                role = CursorTeamRole.CALL,
                isError = !verification.matched
            )

            if (!verification.matched && voiceLockManager.isVoiceLockEnabled()) {
                voiceLockManager.stopSpeaking()
                AgentRuntimeBridge.setAssistantReply(null)
                _errorMessage.value = verification.reason
                return@launch
            }

            if (unlockOnly) {
                val msg = "Owner voice verified. Autonomous 2.0 is unlocked and ready."
                AgentRuntimeBridge.setAssistantReply(msg)
                voiceLockManager.speakAnswerIfPermitted(msg, isOwnerVerified = true)
                return@launch
            }

            // Execute Gemini multimodal audio + screen + device command directly
            val goalPrompt = _commandInput.value.trim().ifBlank {
                "Listen to the attached spoken voice command and execute or answer it completely."
            }
            executeAgentRun(
                goal = goalPrompt,
                audioWavBytes = verification.wavBytes,
                ownerVerified = true
            )
        }
    }

    // --- Device Capability Direct Controls ---

    fun onStorageFolderGranted(uri: Uri) {
        deviceManager.saveGrantedStorageTreeUri(uri)
        refreshDeviceContext()
        AgentRuntimeBridge.addLog(
            title = "Storage Folder Granted",
            detail = "Connected ${_storageSummary.value.grantedFolderLabel} (${_storageSummary.value.items.size} items).",
            role = CursorTeamRole.SCROLL
        )
    }

    fun onMediaPicked(uri: Uri) {
        deviceManager.addPickedMediaRecord(uri)
        refreshDeviceContext()
        AgentRuntimeBridge.addLog(
            title = "Media Selected",
            detail = "Added media via zero-permission Android Photo Picker.",
            role = CursorTeamRole.TAP
        )
    }

    fun openStorageDocument(uriString: String, mimeType: String) {
        val opened = deviceManager.openDocumentUri(uriString, mimeType)
        if (!opened) {
            _errorMessage.value = "No viewer app found to open this file."
        }
    }

    fun replyToNotification(key: String, replyText: String) {
        val notifCtrl = AgentRuntimeBridge.getNotificationController()
        if (notifCtrl == null) {
            _errorMessage.value = "Enable Notification Access in Device Hub first."
            return
        }
        val sent = notifCtrl.replyToNotification(key, replyText)
        if (!sent) {
            _errorMessage.value = "This notification does not support quick inline reply."
        }
    }

    fun dismissNotification(key: String) {
        AgentRuntimeBridge.getNotificationController()?.dismissNotification(key)
    }

    fun dismissAllNotifications() {
        AgentRuntimeBridge.getNotificationController()?.dismissAllNotifications()
    }

    fun callContactOrNumber(nameOrNumber: String) {
        val (ok, detail) = deviceManager.placeCallOrDial(nameOrNumber)
        refreshDeviceContext()
        AgentRuntimeBridge.addLog(
            title = if (ok) "Phone Call Initiated" else "Call Error",
            detail = detail,
            role = CursorTeamRole.CALL,
            isError = !ok
        )
        if (!ok) _errorMessage.value = detail
    }

    fun openDeviceCallList() {
        if (!deviceManager.openDeviceCallListScreen()) {
            _errorMessage.value = "Could not open the device Phone/Call List app."
        }
    }

    fun toggleFlashlight(mode: String = "toggle") {
        val (ok, detail) = deviceManager.setFlashlight(mode)
        _isTorchOn.value = deviceManager.isFlashlightActive()
        AgentRuntimeBridge.addLog(
            title = "Flashlight Control",
            detail = detail,
            role = CursorTeamRole.TAP,
            isError = !ok
        )
        if (!ok) _errorMessage.value = detail
    }

    fun adjustVolume(command: String) {
        val (ok, detail) = deviceManager.adjustVolume(command)
        _mediaVolumePercent.value = deviceManager.getMediaVolumePercent()
        AgentRuntimeBridge.addLog(
            title = "Volume Adjusted",
            detail = detail,
            role = CursorTeamRole.SCROLL,
            isError = !ok
        )
        if (!ok) _errorMessage.value = detail
    }

    fun openSystemSetting(target: String) {
        val (ok, detail) = deviceManager.openSystemSetting(target)
        AgentRuntimeBridge.addLog(
            title = "System Settings",
            detail = detail,
            role = CursorTeamRole.TAP,
            isError = !ok
        )
        if (!ok) _errorMessage.value = detail
    }

    // --- Screen Capture & Swarm Execution ---

    fun captureScreenNow() {
        viewModelScope.launch {
            val controller = AgentRuntimeBridge.getController()
            if (controller == null) {
                _errorMessage.value = "Enable Autonomous 2.0 in Accessibility Settings to capture the device screen."
                return@launch
            }
            AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.OBSERVING, "Capturing live screen…")
            val snap = controller.captureScreenSnapshot()
            if (snap != null) {
                AgentRuntimeBridge.addLog(
                    title = "Live Screen Captured",
                    detail = "${snap.packageName} • ${snap.nodes.size} UI nodes detected",
                    role = CursorTeamRole.SCROLL
                )
            }
            AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.IDLE, "Preview updated")
        }
    }

    fun startLivePreviewPolling() {
        if (previewPollJob?.isActive == true) return
        _isLivePreviewPolling.value = true
        previewPollJob = viewModelScope.launch {
            while (_isLivePreviewPolling.value && isAccessibilityConnected.value) {
                val controller = AgentRuntimeBridge.getController()
                if (controller != null && swarmStatus.value == SwarmStatus.IDLE) {
                    controller.captureScreenSnapshot()
                }
                delay(1500L)
            }
            _isLivePreviewPolling.value = false
        }
    }

    fun stopLivePreviewPolling() {
        _isLivePreviewPolling.value = false
        previewPollJob?.cancel()
        previewPollJob = null
    }

    fun emergencyStop() {
        activeAgentJob?.cancel()
        activeAgentJob = null
        voiceLockManager.stopSpeaking()
        AgentRuntimeBridge.requestEmergencyStop()
    }

    fun triggerQuickScroll(down: Boolean) {
        _errorMessage.value = null
        AgentRuntimeBridge.emergencyStopRequested = false
        activeAgentJob?.cancel()

        val scrollTask = SwarmTask(
            id = UUID.randomUUID().toString(),
            actionType = SwarmActionType.SCROLL,
            role = CursorTeamRole.SCROLL,
            label = if (down) "Scroll Down" else "Scroll Up",
            normX = 500f,
            normY = if (down) 760f else 280f,
            normEndX = 500f,
            normEndY = if (down) 260f else 780f
        )

        activeAgentJob = viewModelScope.launch {
            val controller = AgentRuntimeBridge.getController()
            AgentRuntimeBridge.updateSwarmStatus(
                SwarmStatus.EXECUTING,
                if (down) "Scrolling down…" else "Scrolling up…"
            )
            if (controller != null) {
                controller.executeTaskBatch(listOf(scrollTask)) { frame ->
                    AgentRuntimeBridge.publishCursors(frame)
                }
            } else {
                _selectedTab.value = 2
                runSandboxSwarmAnimation(listOf(scrollTask))
            }
            AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.DONE, "Scroll complete")
        }
    }

    fun triggerDirectPreviewTap(normX: Float, normY: Float) {
        _errorMessage.value = null
        AgentRuntimeBridge.emergencyStopRequested = false
        activeAgentJob?.cancel()

        val tapTask = SwarmTask(
            id = UUID.randomUUID().toString(),
            actionType = SwarmActionType.TAP,
            role = CursorTeamRole.TAP,
            label = "Preview Tap",
            normX = normX.coerceIn(20f, 980f),
            normY = normY.coerceIn(20f, 980f)
        )

        activeAgentJob = viewModelScope.launch {
            val controller = AgentRuntimeBridge.getController()
            AgentRuntimeBridge.updateSwarmStatus(
                SwarmStatus.EXECUTING,
                "Tapping (${normX.toInt()}, ${normY.toInt()})…"
            )
            if (controller != null) {
                controller.executeTaskBatch(listOf(tapTask)) { frame ->
                    AgentRuntimeBridge.publishCursors(frame)
                }
            } else {
                runSandboxSwarmAnimation(listOf(tapTask))
            }
            AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.DONE, "Tap complete")
        }
    }

    fun runAiGoal(goalOverride: String? = null) {
        val goal = (goalOverride ?: _commandInput.value).trim()
        if (goal.isEmpty()) {
            _errorMessage.value = "Enter a task or tap the Mic button to speak to Autonomous 2.0."
            return
        }

        val voiceState = _voiceLockState.value
        if (voiceState.isEnabled && voiceState.requireVoiceForText && !voiceState.isUnlockedThisSession) {
            _errorMessage.value = "Voice Lock Active: Tap Speak / Unlock to verify your voice first."
            AgentRuntimeBridge.addLog(
                title = "Voice Lock Required",
                detail = "Typed command held until owner's voice verifies.",
                role = CursorTeamRole.CALL,
                isError = true
            )
            return
        }

        executeAgentRun(
            goal = goal,
            audioWavBytes = null,
            ownerVerified = !voiceState.isEnabled || voiceState.isUnlockedThisSession
        )
    }

    private fun executeAgentRun(
        goal: String,
        audioWavBytes: ByteArray?,
        ownerVerified: Boolean
    ) {
        _errorMessage.value = null
        AgentRuntimeBridge.emergencyStopRequested = false
        activeAgentJob?.cancel()
        refreshDeviceContext()

        val chosenModel = selectedModel.value
        val customCfg = _customApiConfig.value
        val activeModelLabel = if (customCfg.providerMode == AiProviderMode.CUSTOM_API) {
            customCfg.selectedModelId.ifBlank { "Custom API" }
        } else {
            chosenModel.displayName
        }
        val cameraFrame = _attachedCameraBitmap.value

        activeAgentJob = viewModelScope.launch {
            val controller = AgentRuntimeBridge.getController()
            val history = mutableListOf<String>()
            var finalStatus = "DONE"
            var latestReply = ""

            try {
                val maxSteps = if (controller != null) 8 else 1
                for (step in 1..maxSteps) {
                    if (AgentRuntimeBridge.emergencyStopRequested) {
                        finalStatus = "STOPPED"
                        break
                    }

                    val snapshot = if (controller != null) {
                        AgentRuntimeBridge.updateSwarmStatus(
                            SwarmStatus.OBSERVING,
                            "Step $step: Capturing live screen preview…"
                        )
                        controller.captureScreenSnapshot()
                    } else {
                        latestScreen.value
                    }

                    AgentRuntimeBridge.updateSwarmStatus(
                        SwarmStatus.THINKING,
                        "Step $step: $activeModelLabel thinking…"
                    )

                    val plan = planner.planNextStep(
                        goal = goal,
                        modelOption = chosenModel,
                        customApiConfig = customCfg,
                        snapshot = snapshot,
                        cameraBitmap = if (step == 1) cameraFrame else null,
                        history = history,
                        autoExecuteSensitive = autoExecuteSensitive.value,
                        permissions = _permissionSnapshot.value,
                        notifications = liveNotifications.value,
                        contacts = _contacts.value,
                        storageSummary = _storageSummary.value,
                        torchOn = _isTorchOn.value,
                        mediaVolumePercent = _mediaVolumePercent.value,
                        audioWavBytes = if (step == 1) audioWavBytes else null
                    )

                    if (plan.replyText.isNotBlank()) {
                        latestReply = plan.replyText
                        AgentRuntimeBridge.setAssistantReply(latestReply)
                    }

                    AgentRuntimeBridge.addLog(
                        title = "$activeModelLabel (Step $step)",
                        detail = plan.replyText.ifBlank { plan.thought },
                        role = plan.tasks.firstOrNull()?.role ?: CursorTeamRole.TAP
                    )

                    if (plan.status == "NEEDS_CONFIRMATION" && plan.tasks.isNotEmpty()) {
                        AgentRuntimeBridge.setPendingConfirmation(plan)
                        AgentRuntimeBridge.updateSwarmStatus(
                            SwarmStatus.AWAITING_CONFIRMATION,
                            "Confirm reply/call action"
                        )
                        voiceLockManager.speakAnswerIfPermitted(
                            "Please confirm this sensitive action on screen.",
                            isOwnerVerified = ownerVerified
                        )
                        return@launch
                    }

                    if (plan.tasks.isNotEmpty()) {
                        val (deviceTasks, screenTasks) = splitAndResolveTasks(plan.tasks)
                        executeDirectDeviceTasks(deviceTasks)

                        if (screenTasks.isNotEmpty()) {
                            AgentRuntimeBridge.updateSwarmStatus(
                                SwarmStatus.EXECUTING,
                                "Executing ${screenTasks.size} team action(s)…"
                            )
                            if (controller != null) {
                                controller.executeTaskBatch(screenTasks) { frameCursors ->
                                    AgentRuntimeBridge.publishCursors(frameCursors)
                                }
                            } else {
                                _selectedTab.value = 2
                                runSandboxSwarmAnimation(screenTasks)
                            }
                        }

                        history.add(
                            "Step $step: ${plan.thought} -> " +
                                plan.tasks.joinToString { "${it.actionType}:${it.label}" }
                        )
                    }

                    if (plan.status == "DONE" || plan.tasks.isEmpty() || controller == null) {
                        AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.DONE, "Assistant finished")
                        break
                    }

                    delay(650L)
                }

                if (latestReply.isNotBlank()) {
                    voiceLockManager.speakAnswerIfPermitted(latestReply, isOwnerVerified = ownerVerified)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI planning timed out", e)
                finalStatus = "ERROR"
                _errorMessage.value = "Gemini request timed out after 60s. Check connection and try again."
                AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.ERROR, "Timed out")
                AgentRuntimeBridge.addLog("AI Timeout", "Request exceeded 60 seconds.", isError = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Swarm AI failed", e)
                finalStatus = "ERROR"
                val msg = e.localizedMessage ?: "AI planning failed."
                _errorMessage.value = msg
                AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.ERROR, "AI error")
                AgentRuntimeBridge.addLog("AI Error", msg, isError = true)
            } finally {
                AgentRuntimeBridge.clearCursors()
                _attachedCameraBitmap.value = null
                refreshDeviceContext()
                repository.recordRun(
                    userId = currentUserId,
                    goal = if (audioWavBytes != null) "[Voice] $latestReply".take(80) else goal,
                    modelUsed = activeModelLabel,
                    status = finalStatus,
                    stepsSummary = latestReply.ifBlank { history.joinToString(" | ").ifBlank { "Single step run" } }
                )
                if (swarmStatus.value == SwarmStatus.EXECUTING ||
                    swarmStatus.value == SwarmStatus.OBSERVING ||
                    swarmStatus.value == SwarmStatus.THINKING
                ) {
                    AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.IDLE, "Ready")
                }
            }
        }
    }

    private fun splitAndResolveTasks(tasks: List<SwarmTask>): Pair<List<SwarmTask>, List<SwarmTask>> {
        val deviceTypes = setOf(
            SwarmActionType.REPLY_NOTIFICATION,
            SwarmActionType.DISMISS_NOTIFICATION,
            SwarmActionType.TOGGLE_FLASHLIGHT,
            SwarmActionType.ADJUST_VOLUME,
            SwarmActionType.OPEN_SETTING,
            SwarmActionType.ASSISTANT_REPLY
        )
        val deviceTasks = mutableListOf<SwarmTask>()
        val screenTasks = mutableListOf<SwarmTask>()
        val hasAccessibility = AgentRuntimeBridge.getController() != null

        for (task in tasks) {
            if (task.actionType in deviceTypes) {
                deviceTasks.add(task)
            } else if (task.actionType == SwarmActionType.CALL) {
                val (displayName, resolvedNum) = deviceManager.resolveNumberForCall(task.text)
                if (hasAccessibility) {
                    screenTasks.add(task.copy(text = resolvedNum.ifBlank { task.text }, label = "Call $displayName"))
                } else {
                    deviceTasks.add(task.copy(text = resolvedNum.ifBlank { task.text }))
                }
            } else {
                screenTasks.add(task)
            }
        }
        return deviceTasks to screenTasks
    }

    private fun executeDirectDeviceTasks(tasks: List<SwarmTask>) {
        for (task in tasks) {
            when (task.actionType) {
                SwarmActionType.REPLY_NOTIFICATION -> {
                    val key = task.notificationKey.ifBlank {
                        liveNotifications.value.firstOrNull { it.canReply }?.key.orEmpty()
                    }
                    if (key.isNotBlank()) {
                        replyToNotification(key, task.text)
                    } else {
                        AgentRuntimeBridge.addLog(
                            title = "No Reply Notification Found",
                            detail = "Could not find a replyable notification for \"${task.label}\".",
                            role = CursorTeamRole.REPLY,
                            isError = true
                        )
                    }
                }

                SwarmActionType.DISMISS_NOTIFICATION -> {
                    if (task.notificationKey.equals("ALL", ignoreCase = true) || task.notificationKey.isBlank()) {
                        dismissAllNotifications()
                    } else {
                        dismissNotification(task.notificationKey)
                    }
                }

                SwarmActionType.TOGGLE_FLASHLIGHT -> toggleFlashlight(task.text.ifBlank { "toggle" })
                SwarmActionType.ADJUST_VOLUME -> adjustVolume(task.text.ifBlank { "up" })
                SwarmActionType.OPEN_SETTING -> openSystemSetting(task.text.ifBlank { "settings" })
                SwarmActionType.CALL -> callContactOrNumber(task.text)
                SwarmActionType.ASSISTANT_REPLY -> {
                    if (task.text.isNotBlank()) {
                        AgentRuntimeBridge.setAssistantReply(task.text)
                    }
                }
                else -> Unit
            }
        }
    }

    fun confirmPendingPlan() {
        val plan = pendingConfirmation.value ?: return
        AgentRuntimeBridge.setPendingConfirmation(null)
        val controller = AgentRuntimeBridge.getController()

        activeAgentJob = viewModelScope.launch {
            try {
                AgentRuntimeBridge.updateSwarmStatus(
                    SwarmStatus.EXECUTING,
                    "Executing confirmed team action…"
                )
                val (deviceTasks, screenTasks) = splitAndResolveTasks(plan.tasks)
                executeDirectDeviceTasks(deviceTasks)
                if (controller != null && screenTasks.isNotEmpty()) {
                    controller.executeTaskBatch(screenTasks) { frameCursors ->
                        AgentRuntimeBridge.publishCursors(frameCursors)
                    }
                }
                if (plan.replyText.isNotBlank()) {
                    AgentRuntimeBridge.setAssistantReply(plan.replyText)
                    voiceLockManager.speakAnswerIfPermitted(
                        plan.replyText,
                        isOwnerVerified = !_voiceLockState.value.isEnabled || _voiceLockState.value.isUnlockedThisSession
                    )
                }
                AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.DONE, "Confirmed action finished")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.localizedMessage ?: "Execution failed."
                AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.ERROR, "Execution failed")
            } finally {
                AgentRuntimeBridge.clearCursors()
                refreshDeviceContext()
            }
        }
    }

    fun cancelPendingPlan() {
        AgentRuntimeBridge.setPendingConfirmation(null)
        AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.IDLE, "Action cancelled")
        AgentRuntimeBridge.addLog("Confirmation Cancelled", "User declined sensitive action.", isError = true)
    }

    fun launchTwinCursorTeamDemo() {
        _errorMessage.value = null
        AgentRuntimeBridge.emergencyStopRequested = false
        activeAgentJob?.cancel()
        _sandboxHitLabels.value = emptySet()

        val demoTasks = listOf(
            SwarmTask(
                id = UUID.randomUUID().toString(),
                actionType = SwarmActionType.TAP,
                role = CursorTeamRole.TAP,
                label = "Tap Target",
                normX = 250f,
                normY = 290f
            ),
            SwarmTask(
                id = UUID.randomUUID().toString(),
                actionType = SwarmActionType.REPLY,
                role = CursorTeamRole.REPLY,
                label = "Reply Msg",
                normX = 750f,
                normY = 290f,
                text = "On my way!"
            ),
            SwarmTask(
                id = UUID.randomUUID().toString(),
                actionType = SwarmActionType.SCROLL,
                role = CursorTeamRole.SCROLL,
                label = "Scan Feed",
                normX = 270f,
                normY = 620f,
                normEndX = 270f,
                normEndY = 380f
            ),
            SwarmTask(
                id = UUID.randomUUID().toString(),
                actionType = SwarmActionType.CALL,
                role = CursorTeamRole.CALL,
                label = "Call Desk",
                normX = 750f,
                normY = 620f,
                text = ""
            )
        )

        activeAgentJob = viewModelScope.launch {
            val controller = AgentRuntimeBridge.getController()
            AgentRuntimeBridge.updateSwarmStatus(
                SwarmStatus.EXECUTING,
                "4 Twin Pairs (8 Cursors) Deployed from Bottom-Middle"
            )
            AgentRuntimeBridge.addLog(
                title = "Twin-Cursor Team Launched",
                detail = "2x Cyan (Tap), 2x Coral (Reply), 2x Amber (Scan), 2x Emerald (Call) emerging from bottom-middle.",
                role = CursorTeamRole.TAP
            )

            if (controller != null && _selectedTab.value != 2) {
                val safeOverlayDemo = demoTasks.map {
                    if (it.actionType == SwarmActionType.CALL || it.actionType == SwarmActionType.REPLY) {
                        it.copy(actionType = SwarmActionType.TAP)
                    } else {
                        it
                    }
                }
                controller.executeTaskBatch(safeOverlayDemo) { cursors ->
                    AgentRuntimeBridge.publishCursors(cursors)
                }
            } else {
                _selectedTab.value = 2
                runSandboxSwarmAnimation(demoTasks)
            }

            AgentRuntimeBridge.updateSwarmStatus(SwarmStatus.DONE, "Twin-Cursor Team Demo Complete")
        }
    }

    private suspend fun runSandboxSwarmAnimation(tasks: List<SwarmTask>) {
        val spawnX = 500f
        val spawnY = 985f
        val frames = 28

        for (step in 1..frames) {
            if (AgentRuntimeBridge.emergencyStopRequested) {
                AgentRuntimeBridge.clearCursors()
                return
            }
            val t = step.toFloat() / frames.toFloat()
            val eased = 1f - (1f - t) * (1f - t) * (1f - t)

            val frame = tasks.flatMapIndexed { idx, task ->
                val fanSign = if (idx % 2 == 0) -1f else 1f
                val arc = sin(t * Math.PI).toFloat() * 38f * fanSign

                listOf(0, 1).map { twinIdx ->
                    val offsetX = if (twinIdx == 0) -20f else 20f
                    val offsetY = if (twinIdx == 0) -6f else 6f
                    val destX = task.normX + offsetX
                    val destY = task.normY + offsetY
                    val headingDeg = Math.toDegrees(
                        kotlin.math.atan2((destY - spawnY).toDouble(), (destX - spawnX).toDouble())
                    ).toFloat()
                    CursorInstance(
                        id = "${task.id}_$twinIdx",
                        role = task.role,
                        twinIndex = twinIdx,
                        label = task.label,
                        normX = (spawnX + (destX - spawnX) * eased + arc).coerceIn(10f, 990f),
                        normY = (spawnY + (destY - spawnY) * eased).coerceIn(10f, 990f),
                        targetNormX = task.normX,
                        targetNormY = task.normY,
                        angleDeg = headingDeg,
                        isTapping = false,
                        progress = eased
                    )
                }
            }
            AgentRuntimeBridge.publishCursors(frame)
            delay(18L)
        }

        for (task in tasks) {
            if (AgentRuntimeBridge.emergencyStopRequested) break
            val pulseFrame = tasks.flatMap { t ->
                val active = t.id == task.id
                listOf(0, 1).map { twinIdx ->
                    val offsetX = if (twinIdx == 0) -16f else 16f
                    val offsetY = if (twinIdx == 0) -5f else 5f
                    val destX = t.normX + offsetX
                    val destY = t.normY + offsetY
                    val headingDeg = Math.toDegrees(
                        kotlin.math.atan2((destY - spawnY).toDouble(), (destX - spawnX).toDouble())
                    ).toFloat()
                    CursorInstance(
                        id = "${t.id}_$twinIdx",
                        role = t.role,
                        twinIndex = twinIdx,
                        label = t.label,
                        normX = destX.coerceIn(10f, 990f),
                        normY = destY.coerceIn(10f, 990f),
                        targetNormX = t.normX,
                        targetNormY = t.normY,
                        angleDeg = headingDeg,
                        isTapping = active,
                        progress = 1f
                    )
                }
            }
            AgentRuntimeBridge.publishCursors(pulseFrame)
            AgentRuntimeBridge.addTapRipple(task.role, task.normX, task.normY)
            _sandboxHitLabels.value = _sandboxHitLabels.value + task.label
            AgentRuntimeBridge.addLog(
                title = "${task.role.badgeTag}: ${task.label}",
                detail = "Both ${task.role.displayName} arrows executed at (${task.normX.toInt()}, ${task.normY.toInt()})",
                role = task.role
            )
            delay(360L)
        }

        for (step in 1..12) {
            if (AgentRuntimeBridge.emergencyStopRequested) break
            val t = step.toFloat() / 12f
            val retract = tasks.flatMap { task ->
                listOf(0, 1).map { twinIdx ->
                    val offsetX = if (twinIdx == 0) -16f else 16f
                    val startX = task.normX + offsetX
                    val returnDeg = Math.toDegrees(
                        kotlin.math.atan2((spawnY - task.normY).toDouble(), (spawnX - startX).toDouble())
                    ).toFloat()
                    CursorInstance(
                        id = "${task.id}_$twinIdx",
                        role = task.role,
                        twinIndex = twinIdx,
                        label = task.label,
                        normX = startX + (spawnX - startX) * t,
                        normY = task.normY + (spawnY - task.normY) * t,
                        targetNormX = spawnX,
                        targetNormY = spawnY,
                        angleDeg = returnDeg,
                        isTapping = false,
                        progress = 1f - t
                    )
                }
            }
            AgentRuntimeBridge.publishCursors(retract)
            delay(16L)
        }
        AgentRuntimeBridge.clearCursors()
    }

    override fun onCleared() {
        previewPollJob?.cancel()
        activeAgentJob?.cancel()
        voiceJob?.cancel()
        voiceLockManager.shutdown()
        super.onCleared()
    }

    companion object {
        private const val TAG = "SwarmViewModel"
        private const val CUSTOM_API_PREFS = "autonomous_custom_api_prefs"
    }
}
