package com.example.runtime

import android.content.Context
import com.example.model.AgentLogEntry
import com.example.model.AppThemeOption
import com.example.model.CursorInstance
import com.example.model.CursorTeamRole
import com.example.model.DeviceNotificationItem
import com.example.model.GeminiModelOption
import com.example.model.ScreenSnapshot
import com.example.model.SwarmPlan
import com.example.model.SwarmStatus
import com.example.model.SwarmTask
import com.example.model.TapRipple
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

interface SwarmServiceController {
    suspend fun captureScreenSnapshot(): ScreenSnapshot?
    suspend fun executeTaskBatch(tasks: List<SwarmTask>, onCursorFrame: (List<CursorInstance>) -> Unit)
    fun showSystemCursors(cursors: List<CursorInstance>, ripples: List<TapRipple>)
    fun hideSystemCursors()
    fun updateOverlayStatus(text: String)
    fun setOverlayArrowsHidden(hidden: Boolean)
}

interface NotificationBridgeController {
    fun refreshActiveNotifications()
    fun replyToNotification(key: String, replyText: String): Boolean
    fun dismissNotification(key: String): Boolean
    fun dismissAllNotifications(): Boolean
}

/**
 * Shared singleton bridge connecting Jetpack Compose UI, AI Planners,
 * SwarmAccessibilityService, and SwarmNotificationListenerService.
 */
object AgentRuntimeBridge {
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private const val THEME_PREFS = "autonomous_theme_prefs"
    private const val KEY_THEME_ID = "selected_theme_id"

    private var controller: SwarmServiceController? = null
    private var notificationController: NotificationBridgeController? = null

    private val _isAccessibilityConnected = MutableStateFlow(false)
    val isAccessibilityConnected: StateFlow<Boolean> = _isAccessibilityConnected.asStateFlow()

    private val _isNotificationListenerConnected = MutableStateFlow(false)
    val isNotificationListenerConnected: StateFlow<Boolean> = _isNotificationListenerConnected.asStateFlow()

    private val _liveNotifications = MutableStateFlow<List<DeviceNotificationItem>>(emptyList())
    val liveNotifications: StateFlow<List<DeviceNotificationItem>> = _liveNotifications.asStateFlow()

    private val _assistantReply = MutableStateFlow<String?>(null)
    val assistantReply: StateFlow<String?> = _assistantReply.asStateFlow()

    private val _latestScreen = MutableStateFlow<ScreenSnapshot?>(null)
    val latestScreen: StateFlow<ScreenSnapshot?> = _latestScreen.asStateFlow()

    private val _activeCursors = MutableStateFlow<List<CursorInstance>>(emptyList())
    val activeCursors: StateFlow<List<CursorInstance>> = _activeCursors.asStateFlow()

    private val _tapRipples = MutableStateFlow<List<TapRipple>>(emptyList())
    val tapRipples: StateFlow<List<TapRipple>> = _tapRipples.asStateFlow()

    private val _swarmStatus = MutableStateFlow(SwarmStatus.IDLE)
    val swarmStatus: StateFlow<SwarmStatus> = _swarmStatus.asStateFlow()

    private val _statusHeadline = MutableStateFlow("Ready • Twin Cursor Teams Standby")
    val statusHeadline: StateFlow<String> = _statusHeadline.asStateFlow()

    private val _logs = MutableStateFlow<List<AgentLogEntry>>(emptyList())
    val logs: StateFlow<List<AgentLogEntry>> = _logs.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<SwarmPlan?>(null)
    val pendingConfirmation: StateFlow<SwarmPlan?> = _pendingConfirmation.asStateFlow()

    private val _autoExecuteSensitive = MutableStateFlow(false)
    val autoExecuteSensitive: StateFlow<Boolean> = _autoExecuteSensitive.asStateFlow()

    private val _hideArrows = MutableStateFlow(false)
    val hideArrows: StateFlow<Boolean> = _hideArrows.asStateFlow()

    private val _selectedModel = MutableStateFlow(GeminiModelOption.GEMINI_3_8_FLASH)
    val selectedModel: StateFlow<GeminiModelOption> = _selectedModel.asStateFlow()

    // First-open theme default is ALWAYS Crisp Light (AppThemeOption.LIGHT)
    private val _selectedTheme = MutableStateFlow(AppThemeOption.LIGHT)
    val selectedTheme: StateFlow<AppThemeOption> = _selectedTheme.asStateFlow()

    @Volatile
    var emergencyStopRequested: Boolean = false

    fun loadPersistedTheme(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE)
        val savedId = prefs.getString(KEY_THEME_ID, AppThemeOption.LIGHT.id) ?: AppThemeOption.LIGHT.id
        _selectedTheme.value = AppThemeOption.fromId(savedId)
    }

    fun setSelectedTheme(option: AppThemeOption, context: Context? = null) {
        _selectedTheme.value = option
        context?.applicationContext
            ?.getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_THEME_ID, option.id)
            ?.apply()
    }

    fun attachService(serviceController: SwarmServiceController) {
        controller = serviceController
        _isAccessibilityConnected.value = true
        serviceController.setOverlayArrowsHidden(_hideArrows.value)
        addLog(
            title = "Accessibility Connected",
            detail = "Full device control, live screen capture, scrolling, and cursor overlay active.",
            role = CursorTeamRole.TAP
        )
    }

    fun detachService() {
        controller = null
        _isAccessibilityConnected.value = false
        addLog(
            title = "Accessibility Disconnected",
            detail = "Enable Autonomous 2.0 in Accessibility Settings for cross-app control.",
            isError = true
        )
    }

    fun attachNotificationListener(notifController: NotificationBridgeController) {
        notificationController = notifController
        _isNotificationListenerConnected.value = true
        addLog(
            title = "Notification Listener Active",
            detail = "Assistant can read, summarize, reply to, and dismiss incoming notifications.",
            role = CursorTeamRole.REPLY
        )
    }

    fun detachNotificationListener() {
        notificationController = null
        _isNotificationListenerConnected.value = false
    }

    fun getController(): SwarmServiceController? = controller

    fun getNotificationController(): NotificationBridgeController? = notificationController

    fun publishNotifications(items: List<DeviceNotificationItem>) {
        _liveNotifications.value = items
    }

    fun setAssistantReply(text: String?) {
        _assistantReply.value = text
    }

    fun setAutoExecuteSensitive(enabled: Boolean) {
        _autoExecuteSensitive.value = enabled
    }

    fun setHideArrows(hidden: Boolean) {
        _hideArrows.value = hidden
        controller?.setOverlayArrowsHidden(hidden)
        if (hidden) {
            controller?.hideSystemCursors()
        }
    }

    fun setSelectedModel(option: GeminiModelOption) {
        _selectedModel.value = option
    }

    fun updateLatestScreen(snapshot: ScreenSnapshot?) {
        _latestScreen.value = snapshot
    }

    fun updateSwarmStatus(status: SwarmStatus, headline: String) {
        _swarmStatus.value = status
        _statusHeadline.value = headline
        controller?.updateOverlayStatus(headline)
    }

    fun setPendingConfirmation(plan: SwarmPlan?) {
        _pendingConfirmation.value = plan
    }

    fun publishCursors(cursors: List<CursorInstance>, ripples: List<TapRipple> = _tapRipples.value) {
        if (_hideArrows.value) {
            _activeCursors.value = emptyList()
            _tapRipples.value = emptyList()
            controller?.hideSystemCursors()
            return
        }
        _activeCursors.value = cursors
        _tapRipples.value = ripples
        controller?.showSystemCursors(cursors, ripples)
    }

    fun addTapRipple(role: CursorTeamRole, normX: Float, normY: Float) {
        if (_hideArrows.value) return
        val now = System.currentTimeMillis()
        val ripple = TapRipple(
            id = UUID.randomUUID().toString(),
            role = role,
            normX = normX,
            normY = normY,
            createdAtMs = now
        )
        val updated = (_tapRipples.value.filter { now - it.createdAtMs < 1100L } + ripple)
        _tapRipples.value = updated
        controller?.showSystemCursors(_activeCursors.value, updated)
    }

    fun clearCursors() {
        _activeCursors.value = emptyList()
        _tapRipples.value = emptyList()
        controller?.hideSystemCursors()
    }

    fun requestEmergencyStop() {
        emergencyStopRequested = true
        clearCursors()
        _pendingConfirmation.value = null
        updateSwarmStatus(SwarmStatus.IDLE, "Stopped by user")
        addLog(
            title = "Emergency Stop",
            detail = "All twin cursor teams recalled to bottom-middle dock.",
            isError = true
        )
    }

    fun addLog(
        title: String,
        detail: String,
        role: CursorTeamRole? = null,
        isError: Boolean = false
    ) {
        val entry = AgentLogEntry(
            id = UUID.randomUUID().toString(),
            timestampLabel = timeFormat.format(Date()),
            title = title,
            detail = detail,
            role = role,
            isError = isError
        )
        _logs.update { current ->
            (listOf(entry) + current).take(60)
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }
}
