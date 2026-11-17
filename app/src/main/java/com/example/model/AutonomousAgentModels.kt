package com.example.model

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberCoral
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald

enum class AppThemeOption(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val swatchPrimaryHex: Long,
    val swatchBgHex: Long
) {
    LIGHT(
        id = "LIGHT",
        displayName = "Crisp Light",
        subtitle = "Clean daylight high-contrast UI (Default)",
        swatchPrimaryHex = 0xFF007C99,
        swatchBgHex = 0xFFF5F8FD
    ),
    CLAUDE_LIGHT(
        id = "CLAUDE_LIGHT",
        displayName = "Claude Warm",
        subtitle = "Warm alabaster & terracotta inspired by Claude AI",
        swatchPrimaryHex = 0xFFD97757,
        swatchBgHex = 0xFFFAF9F5
    ),
    DARK(
        id = "DARK",
        displayName = "Cyber Dark",
        subtitle = "Deep navy night command interface",
        swatchPrimaryHex = 0xFF00E5FF,
        swatchBgHex = 0xFF070B16
    );

    companion object {
        fun fromId(id: String): AppThemeOption =
            entries.firstOrNull { it.id == id } ?: LIGHT
    }
}

enum class AiProviderMode(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    GEMINI_FIREBASE(
        id = "GEMINI_FIREBASE",
        displayName = "Gemini (Built-in)",
        subtitle = "Firebase AI Logic multimodal agent"
    ),
    CUSTOM_API(
        id = "CUSTOM_API",
        displayName = "Custom API",
        subtitle = "Any OpenAI-compatible Base URL & Key"
    );

    companion object {
        fun fromId(id: String): AiProviderMode =
            entries.firstOrNull { it.id == id } ?: GEMINI_FIREBASE
    }
}

enum class GeminiModelOption(
    val modelId: String,
    val displayName: String,
    val tagline: String,
    val isFree: Boolean,
    val tierLabel: String
) {
    GEMINI_3_8_FLASH(
        modelId = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        tagline = "Balanced multimodal screen & device agent (Default)",
        isFree = true,
        tierLabel = "FREE"
    ),
    GEMINI_3_5_FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash-Lite",
        tagline = "Ultra-fast low-latency tap & scroll steps",
        isFree = true,
        tierLabel = "FREE"
    ),
    GEMINI_2_5_FLASH(
        modelId = "gemini-2.5-flash",
        displayName = "Gemini 2.5 Flash",
        tagline = "Fast multimodal vision & reply agent",
        isFree = true,
        tierLabel = "FREE"
    ),
    GEMINI_2_5_PRO(
        modelId = "gemini-2.5-pro",
        displayName = "Gemini 2.5 Pro",
        tagline = "Precision complex reasoning & analysis",
        isFree = false,
        tierLabel = "PAID"
    ),
    GEMINI_4_ARGON(
        modelId = "gemini-4-argon",
        displayName = "Gemini 4 Argon",
        tagline = "Deepest agent reasoning (Requires Blaze Paid)",
        isFree = false,
        tierLabel = "PAID"
    );

    companion object {
        fun fromId(id: String): GeminiModelOption =
            entries.firstOrNull { it.modelId == id } ?: GEMINI_3_8_FLASH
    }
}

data class CustomFetchedModel(
    val id: String,
    val displayName: String,
    val isFree: Boolean,
    val pricingLabel: String
)

data class CustomApiConfig(
    val providerMode: AiProviderMode = AiProviderMode.GEMINI_FIREBASE,
    val baseUrl: String = "https://openrouter.ai/api/v1",
    val apiKey: String = "",
    val selectedModelId: String = "",
    val fetchedModels: List<CustomFetchedModel> = emptyList(),
    val isFetchingModels: Boolean = false,
    val fetchStatusMessage: String = ""
) {
    val activeSelectedModel: CustomFetchedModel?
        get() = fetchedModels.firstOrNull { it.id == selectedModelId }
}

/**
 * Each specialized team role deploys TWO synchronized cursors of the exact same color
 * emerging from the unified home cursor at the bottom-middle of the screen.
 */
enum class CursorTeamRole(
    val displayName: String,
    val taskFocus: String,
    val colorHex: Int,
    val composeColor: Color,
    val badgeTag: String
) {
    TAP(
        displayName = "Cyan Tap Pair",
        taskFocus = "Tap, Double Tap & Long Press",
        colorHex = 0xFF00E5FF.toInt(),
        composeColor = CyberCyan,
        badgeTag = "TAP x2"
    ),
    REPLY(
        displayName = "Coral Reply Pair",
        taskFocus = "Smart Replies & Text Input",
        colorHex = 0xFFFF4D79.toInt(),
        composeColor = CyberCoral,
        badgeTag = "REPLY x2"
    ),
    SCROLL(
        displayName = "Amber Scan Pair",
        taskFocus = "Scrolling & Screen Discovery",
        colorHex = 0xFFFFB300.toInt(),
        composeColor = CyberAmber,
        badgeTag = "SCAN x2"
    ),
    CALL(
        displayName = "Emerald Call Pair",
        taskFocus = "Voice Calls & Quick Dial",
        colorHex = 0xFF00E676.toInt(),
        composeColor = CyberEmerald,
        badgeTag = "CALL x2"
    )
}

enum class SwarmActionType {
    TAP,
    DOUBLE_TAP,
    LONG_PRESS,
    REPLY,
    SCROLL,
    CALL,
    LAUNCH_APP,
    GLOBAL,
    REPLY_NOTIFICATION,
    DISMISS_NOTIFICATION,
    TOGGLE_FLASHLIGHT,
    ADJUST_VOLUME,
    OPEN_SETTING,
    ASSISTANT_REPLY
}

enum class SwarmStatus {
    IDLE,
    OBSERVING,
    THINKING,
    EXECUTING,
    AWAITING_CONFIRMATION,
    DONE,
    ERROR
}

data class SwarmTask(
    val id: String,
    val actionType: SwarmActionType,
    val role: CursorTeamRole,
    val label: String,
    val normX: Float,       // 0f..1000f
    val normY: Float,       // 0f..1000f
    val normEndX: Float = normX,
    val normEndY: Float = normY,
    val durationMs: Long = 0L,
    val text: String = "",
    val appQuery: String = "",
    val globalAction: String = "",
    val notificationKey: String = ""
)

data class SwarmPlan(
    val thought: String,
    val replyText: String = "",
    val status: String, // "CONTINUE", "NEEDS_CONFIRMATION", "DONE"
    val tasks: List<SwarmTask>
)

data class CursorInstance(
    val id: String,
    val role: CursorTeamRole,
    val twinIndex: Int,
    val label: String,
    val normX: Float,
    val normY: Float,
    val targetNormX: Float,
    val targetNormY: Float,
    val angleDeg: Float = -55f,
    val isTapping: Boolean = false,
    val holdProgress: Float = 0f,
    val isMerging: Boolean = false,
    val progress: Float = 0f
)

data class TapRipple(
    val id: String,
    val role: CursorTeamRole,
    val normX: Float,
    val normY: Float,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class UiNodeSnapshot(
    val index: Int,
    val className: String,
    val text: String,
    val contentDesc: String,
    val viewId: String,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
    val normLeft: Float,
    val normTop: Float,
    val normRight: Float,
    val normBottom: Float
) {
    val centerNormX: Float get() = (normLeft + normRight) / 2f
    val centerNormY: Float get() = (normTop + normBottom) / 2f
}

data class ScreenSnapshot(
    val timestampMs: Long,
    val packageName: String,
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val bitmap: Bitmap?,
    val nodes: List<UiNodeSnapshot>
)

data class AgentLogEntry(
    val id: String,
    val timestampLabel: String,
    val title: String,
    val detail: String,
    val role: CursorTeamRole? = null,
    val isError: Boolean = false
)

data class DeviceNotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMs: Long,
    val canReply: Boolean,
    val isOngoing: Boolean
)

data class ContactEntry(
    val id: String,
    val name: String,
    val phoneNumber: String
)

data class CallHistoryItem(
    val id: String,
    val contactName: String,
    val phoneNumber: String,
    val timestampMs: Long,
    val directionLabel: String
)

data class StorageItem(
    val name: String,
    val uriString: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val mimeType: String,
    val lastModifiedMs: Long
)

data class StorageSummary(
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val grantedFolderLabel: String = "",
    val grantedFolderUri: String = "",
    val items: List<StorageItem> = emptyList(),
    val pickedMediaLabels: List<String> = emptyList()
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0L)
}

data class DevicePermissionSnapshot(
    val accessibilityEnabled: Boolean = false,
    val notificationListenerEnabled: Boolean = false,
    val callPhoneGranted: Boolean = false,
    val readContactsGranted: Boolean = false,
    val recordAudioGranted: Boolean = false,
    val cameraGranted: Boolean = false,
    val postNotificationsGranted: Boolean = false,
    val storageFolderGranted: Boolean = false
) {
    val grantedCount: Int
        get() = listOf(
            accessibilityEnabled,
            notificationListenerEnabled,
            callPhoneGranted,
            readContactsGranted,
            recordAudioGranted,
            cameraGranted,
            postNotificationsGranted,
            storageFolderGranted
        ).count { it }
    val totalCount: Int get() = 8
}

enum class VoiceRecordingMode {
    NONE,
    ENROLLING_SAMPLE,
    VOICE_COMMAND_OR_UNLOCK
}

data class VoiceLockState(
    val isEnrolled: Boolean = false,
    val isEnabled: Boolean = false,
    val requireVoiceForText: Boolean = true,
    val speakRepliesAloud: Boolean = true,
    val enrolledSampleCount: Int = 0,
    val requiredSampleCount: Int = 3,
    val similarityThreshold: Float = 0.80f,
    val recordingMode: VoiceRecordingMode = VoiceRecordingMode.NONE,
    val liveRmsLevel: Float = 0f,
    val isUnlockedThisSession: Boolean = false,
    val lastMatchScore: Float? = null,
    val lastVerificationMessage: String = "Voice Lock not enrolled yet"
)
