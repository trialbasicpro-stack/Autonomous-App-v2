package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import com.example.model.AiProviderMode
import com.example.model.ContactEntry
import com.example.model.CursorTeamRole
import com.example.model.CustomApiConfig
import com.example.model.CustomFetchedModel
import com.example.model.DeviceNotificationItem
import com.example.model.DevicePermissionSnapshot
import com.example.model.GeminiModelOption
import com.example.model.ScreenSnapshot
import com.example.model.StorageSummary
import com.example.model.SwarmActionType
import com.example.model.SwarmPlan
import com.example.model.SwarmTask
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class SwarmAiPlanner {

    private val taskSchema = Schema.obj(
        properties = mapOf(
            "actionType" to Schema.enumeration(
                values = listOf(
                    "TAP", "DOUBLE_TAP", "LONG_PRESS", "REPLY", "SCROLL",
                    "CALL", "LAUNCH_APP", "GLOBAL",
                    "REPLY_NOTIFICATION", "DISMISS_NOTIFICATION",
                    "TOGGLE_FLASHLIGHT", "ADJUST_VOLUME", "OPEN_SETTING", "ASSISTANT_REPLY"
                ),
                description = "Type of Android action to execute"
            ),
            "label" to Schema.string(description = "Short 2-3 word label for the action"),
            "x" to Schema.integer(description = "Normalized target X coordinate (0 to 1000)"),
            "y" to Schema.integer(description = "Normalized target Y coordinate (0 to 1000)"),
            "endX" to Schema.integer(description = "Normalized end X for SCROLL (0 to 1000)"),
            "endY" to Schema.integer(description = "Normalized end Y for SCROLL (0 to 1000)"),
            "text" to Schema.string(description = "Text to type for REPLY/REPLY_NOTIFICATION, phone/contact for CALL, on/off/toggle for TOGGLE_FLASHLIGHT, up/down/mute/max for ADJUST_VOLUME, or setting key"),
            "appQuery" to Schema.string(description = "App name or package hint for LAUNCH_APP"),
            "notificationKey" to Schema.string(description = "Notification key from active notifications for REPLY_NOTIFICATION or DISMISS_NOTIFICATION (or 'ALL')"),
            "globalAction" to Schema.enumeration(
                values = listOf("BACK", "HOME", "RECENTS", "NOTIFICATIONS"),
                description = "Global navigation command when actionType is GLOBAL"
            )
        ),
        optionalProperties = listOf("endX", "endY", "text", "appQuery", "notificationKey", "globalAction")
    )

    private val planSchema = Schema.obj(
        properties = mapOf(
            "thought" to Schema.string(description = "Concise explanation of device/screen state and next move"),
            "replyText" to Schema.string(description = "Direct, natural spoken answer for the user (1-2 concise sentences summarizing findings or what was done)"),
            "status" to Schema.enumeration(
                values = listOf("CONTINUE", "NEEDS_CONFIRMATION", "DONE"),
                description = "DONE once user goal is complete or answered; NEEDS_CONFIRMATION before placing a call or sending a reply when caution is warranted; CONTINUE otherwise"
            ),
            "tasks" to Schema.array(
                items = taskSchema,
                description = "Coordinated device or screen tasks. Screen gesture tasks deploy 2 same-colored cursors from bottom-middle."
            )
        )
    )

    private val systemPromptText = """
        You are Autonomous 2.0, a full A-to-Z Android device assistant and multi-cursor controller.
        Every screen gesture deploys TWO synchronized cursors of the same color from the bottom-middle:
        - TAP / DOUBLE_TAP / LONG_PRESS / LAUNCH_APP / GLOBAL / OPEN_SETTING / TOGGLE_FLASHLIGHT -> Cyan Twin Pair
        - REPLY / REPLY_NOTIFICATION / DISMISS_NOTIFICATION / ASSISTANT_REPLY -> Coral Twin Pair
        - SCROLL / ADJUST_VOLUME -> Amber Twin Pair
        - CALL -> Emerald Twin Pair

        You have full device capabilities when permissions are granted:
        1. Screen Control (Accessibility): TAP, DOUBLE_TAP, LONG_PRESS, REPLY (type text), SCROLL, LAUNCH_APP, GLOBAL (BACK/HOME/RECENTS/NOTIFICATIONS). Coordinates use normalized 0..1000 space.
        2. Notifications: You receive live active notifications with their `key` and `[canReply]`. You can summarize them directly in `replyText`, reply directly via REPLY_NOTIFICATION (set `notificationKey` and `text`), or dismiss via DISMISS_NOTIFICATION (`notificationKey` or `"ALL"`).
        3. Contacts & Calls: Use provided Contacts list to find phone numbers by name! Emit CALL with the resolved phone number or contact name in `text`, or emit OPEN_SETTING with `text="call_list"` to open call history/dialer.
        4. Storage & Files: Report free/used storage or list files from the provided Storage summary in `replyText`, or emit OPEN_SETTING with `text="storage"`.
        5. Hardware & Settings: Emit TOGGLE_FLASHLIGHT (`text="on"/"off"/"toggle"`), ADJUST_VOLUME (`text="up"/"down"/"mute"/"unmute"/"max"`), or OPEN_SETTING (`text="wifi"/"bluetooth"/"sound"/"display"/"battery"/"storage"/"notifications"/"call_list"/"apps"`).
        6. Camera & Live Screen Vision: When a live screen preview screenshot and/or camera photo is attached, inspect visual UI targets accurately to place normalized x,y (0..1000) coordinates or describe what the camera sees.

        ALWAYS respond with a valid JSON object matching:
        {"thought": "...", "replyText": "...", "status": "DONE"|"CONTINUE"|"NEEDS_CONFIRMATION", "tasks": [{"actionType": "...", "label": "...", "x": 500, "y": 500, "endX": 500, "endY": 250, "text": "", "appQuery": "", "notificationKey": "", "globalAction": "BACK"}]}
    """.trimIndent()

    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    private fun getOrCreateModel(modelOption: GeminiModelOption): GenerativeModel {
        return modelCache.getOrPut(modelOption.modelId) {
            Firebase.ai.generativeModel(
                modelName = modelOption.modelId,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = planSchema
                    temperature = 0.2f
                },
                systemInstruction = content {
                    text(systemPromptText)
                }
            )
        }
    }

    suspend fun fetchCustomModels(
        rawBaseUrl: String,
        apiKey: String
    ): Result<List<CustomFetchedModel>> = withContext(Dispatchers.IO) {
        runCatching {
            val base = normalizeBaseUrl(rawBaseUrl)
            require(base.isNotBlank()) { "Enter a valid Custom API Base URL first." }
            val endpoint = if (base.endsWith("/models", ignoreCase = true)) base else "$base/models"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
                if (apiKey.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                }
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) {
                val msg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { !it.isNullOrBlank() } ?: "HTTP $code from $endpoint"
                throw IllegalStateException("Model fetch failed: $msg")
            }

            parseFetchedModelsJson(body, base)
        }
    }

    internal fun parseFetchedModelsJson(rawJson: String, baseUrl: String): List<CustomFetchedModel> {
        val trimmed = rawJson.trim()
        val arr: JSONArray = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            else -> {
                val root = JSONObject(trimmed)
                root.optJSONArray("data")
                    ?: root.optJSONArray("models")
                    ?: JSONArray()
            }
        }
        val isLocalEndpoint = baseUrl.contains("localhost", ignoreCase = true) ||
            baseUrl.contains("127.0.0.1") ||
            baseUrl.contains("10.0.2.2")

        val list = mutableListOf<CustomFetchedModel>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").ifBlank { obj.optString("name") }.trim()
            if (id.isBlank()) continue
            val displayName = obj.optString("name").ifBlank { id }

            val pricingObj = obj.optJSONObject("pricing")
            val promptCost = pricingObj?.optString("prompt")?.toDoubleOrNull()
            val completionCost = pricingObj?.optString("completion")?.toDoubleOrNull()
            val explicitFreeFlag = obj.optBoolean("is_free", false) ||
                obj.optString("tier", "").equals("free", ignoreCase = true)

            val isFree = isLocalEndpoint ||
                explicitFreeFlag ||
                id.contains(":free", ignoreCase = true) ||
                id.endsWith("-free", ignoreCase = true) ||
                (promptCost != null && completionCost != null && promptCost == 0.0 && completionCost == 0.0)

            val pricingLabel = when {
                isLocalEndpoint -> "FREE (Local)"
                isFree -> "FREE"
                promptCost != null && promptCost > 0.0 -> "PAID ($${String.format("%.2f", promptCost * 1_000_000)}/1M)"
                else -> "PAID"
            }

            list.add(
                CustomFetchedModel(
                    id = id,
                    displayName = displayName,
                    isFree = isFree,
                    pricingLabel = pricingLabel
                )
            )
        }
        return list.distinctBy { it.id }
            .sortedWith(compareByDescending<CustomFetchedModel> { it.isFree }.thenBy { it.id.lowercase() })
    }

    suspend fun planNextStep(
        goal: String,
        modelOption: GeminiModelOption,
        customApiConfig: CustomApiConfig,
        snapshot: ScreenSnapshot?,
        cameraBitmap: Bitmap?,
        history: List<String>,
        autoExecuteSensitive: Boolean,
        permissions: DevicePermissionSnapshot = DevicePermissionSnapshot(),
        notifications: List<DeviceNotificationItem> = emptyList(),
        contacts: List<ContactEntry> = emptyList(),
        storageSummary: StorageSummary = StorageSummary(),
        torchOn: Boolean = false,
        mediaVolumePercent: Int = 50,
        audioWavBytes: ByteArray? = null
    ): SwarmPlan {
        val promptText = buildStructuredPrompt(
            goal = goal,
            snapshot = snapshot,
            history = history,
            autoExecuteSensitive = autoExecuteSensitive,
            permissions = permissions,
            notifications = notifications,
            contacts = contacts,
            storageSummary = storageSummary,
            torchOn = torchOn,
            mediaVolumePercent = mediaVolumePercent,
            hasCameraFrame = cameraBitmap != null
        )

        val rawJson = if (customApiConfig.providerMode == AiProviderMode.CUSTOM_API) {
            callCustomApi(
                config = customApiConfig,
                promptText = promptText,
                screenBitmap = snapshot?.bitmap,
                cameraBitmap = cameraBitmap
            )
        } else {
            val activeModel = getOrCreateModel(modelOption)
            val response = withTimeout(60_000L) {
                activeModel.generateContent(
                    content {
                        if (audioWavBytes != null && audioWavBytes.isNotEmpty()) {
                            inlineData(audioWavBytes, "audio/wav")
                        }
                        snapshot?.bitmap?.let { image(it) }
                        cameraBitmap?.let { image(it) }
                        text(promptText)
                    }
                )
            }
            response.text ?: throw IllegalStateException("Gemini returned an empty plan.")
        }

        return parsePlan(extractJsonObjectString(rawJson), autoExecuteSensitive)
    }

    private suspend fun callCustomApi(
        config: CustomApiConfig,
        promptText: String,
        screenBitmap: Bitmap?,
        cameraBitmap: Bitmap?
    ): String = withTimeout(60_000L) {
        withContext(Dispatchers.IO) {
            val base = normalizeBaseUrl(config.baseUrl)
            require(base.isNotBlank()) { "Custom API Base URL is empty." }
            val modelId = config.selectedModelId.trim()
            require(modelId.isNotBlank()) { "Select or fetch a Custom API model first." }

            val endpoint = if (base.endsWith("/chat/completions", ignoreCase = true)) {
                base
            } else {
                "$base/chat/completions"
            }

            fun buildRequestJson(includeImages: Boolean, includeResponseFormat: Boolean): String {
                val userContent = JSONArray().apply {
                    put(JSONObject().put("type", "text").put("text", promptText))
                    if (includeImages) {
                        screenBitmap?.let { bmp ->
                            put(
                                JSONObject()
                                    .put("type", "image_url")
                                    .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,${bitmapToBase64Jpeg(bmp)}"))
                            )
                        }
                        cameraBitmap?.let { bmp ->
                            put(
                                JSONObject()
                                    .put("type", "image_url")
                                    .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,${bitmapToBase64Jpeg(bmp)}"))
                            )
                        }
                    }
                }
                val messages = JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPromptText))
                    .put(
                        JSONObject().put("role", "user").put(
                            "content",
                            if (includeImages && (screenBitmap != null || cameraBitmap != null)) userContent else promptText
                        )
                    )

                val payload = JSONObject()
                    .put("model", modelId)
                    .put("messages", messages)
                    .put("temperature", 0.2)
                if (includeResponseFormat) {
                    payload.put("response_format", JSONObject().put("type", "json_object"))
                }
                return payload.toString()
            }

            fun postPayload(payloadJson: String): Pair<Int, String> {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    if (config.apiKey.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer ${config.apiKey.trim()}")
                    }
                }
                conn.outputStream.use { it.write(payloadJson.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                conn.disconnect()
                return code to body
            }

            val hasImages = screenBitmap != null || cameraBitmap != null
            var (code, body) = postPayload(buildRequestJson(includeImages = hasImages, includeResponseFormat = true))
            if (code !in 200..299 && (hasImages || code == 400 || code == 422)) {
                // Retry cleanly for text-only or endpoints without response_format support
                val retry = postPayload(buildRequestJson(includeImages = false, includeResponseFormat = false))
                code = retry.first
                body = retry.second
            }

            if (code !in 200..299) {
                val msg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { !it.isNullOrBlank() } ?: "Custom API HTTP $code"
                throw IllegalStateException(msg)
            }

            val root = JSONObject(body)
            val contentValue = root.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.opt("content")

            when (contentValue) {
                is String -> contentValue
                is JSONArray -> buildString {
                    for (i in 0 until contentValue.length()) {
                        append(contentValue.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
                else -> throw IllegalStateException("Custom API returned no assistant content.")
            }
        }
    }

    private fun buildStructuredPrompt(
        goal: String,
        snapshot: ScreenSnapshot?,
        history: List<String>,
        autoExecuteSensitive: Boolean,
        permissions: DevicePermissionSnapshot,
        notifications: List<DeviceNotificationItem>,
        contacts: List<ContactEntry>,
        storageSummary: StorageSummary,
        torchOn: Boolean,
        mediaVolumePercent: Int,
        hasCameraFrame: Boolean
    ): String {
        val deviceContext = buildString {
            appendLine("=== DEVICE CAPABILITIES & STATE ===")
            appendLine(
                "Permissions: Accessibility=${permissions.accessibilityEnabled}, " +
                    "NotificationListener=${permissions.notificationListenerEnabled}, " +
                    "CallPhone=${permissions.callPhoneGranted}, " +
                    "Contacts=${permissions.readContactsGranted}, " +
                    "Mic=${permissions.recordAudioGranted}, " +
                    "Camera=${permissions.cameraGranted}, " +
                    "StorageFolder=${permissions.storageFolderGranted}"
            )
            appendLine("Flashlight=${if (torchOn) "ON" else "OFF"}, MediaVolume=${mediaVolumePercent}%, CameraPhotoAttached=$hasCameraFrame")

            if (storageSummary.totalBytes > 0L) {
                val freeGb = String.format("%.2f", storageSummary.freeBytes / (1024.0 * 1024.0 * 1024.0))
                val totalGb = String.format("%.2f", storageSummary.totalBytes / (1024.0 * 1024.0 * 1024.0))
                append("Internal Storage: ${freeGb} GB free / ${totalGb} GB total")
                if (storageSummary.grantedFolderLabel.isNotBlank()) {
                    val sampleFiles = storageSummary.items.take(8).joinToString { it.name }
                    append(" | Folder '${storageSummary.grantedFolderLabel}' (${storageSummary.items.size} items: $sampleFiles)")
                }
                appendLine()
            }

            if (notifications.isNotEmpty()) {
                appendLine("Active Notifications (${notifications.size}):")
                notifications.take(12).forEach { n ->
                    appendLine("- key=\"${n.key}\" app=${n.appName} canReply=${n.canReply} title=\"${n.title}\" body=\"${n.text.take(90)}\"")
                }
            } else {
                appendLine("Active Notifications: none visible (Listener=${permissions.notificationListenerEnabled})")
            }

            if (contacts.isNotEmpty()) {
                appendLine("Contacts Sample (${contacts.size}):")
                contacts.take(15).forEach { c ->
                    appendLine("- ${c.name}: ${c.phoneNumber}")
                }
            }
        }

        val nodeSummary = buildString {
            if (snapshot == null || snapshot.nodes.isEmpty()) {
                appendLine("No live Accessibility UI nodes available.")
            } else {
                appendLine("Active package: ${snapshot.packageName}")
                appendLine("Visible UI elements (normalized 0..1000 bounds):")
                snapshot.nodes.take(45).forEach { n ->
                    val flags = buildList {
                        if (n.clickable) add("clickable")
                        if (n.editable) add("editable")
                        if (n.scrollable) add("scrollable")
                    }.joinToString(",")
                    val label = listOf(n.text, n.contentDesc, n.viewId)
                        .filter { it.isNotBlank() }
                        .joinToString(" | ")
                    appendLine(
                        "- [${n.index}] ${n.className} ($flags) center=(${n.centerNormX.toInt()},${n.centerNormY.toInt()}) " +
                            "bounds=[${n.normLeft.toInt()},${n.normTop.toInt()},${n.normRight.toInt()},${n.normBottom.toInt()}] " +
                            "label=\"$label\""
                    )
                }
            }
        }

        return buildString {
            appendLine("USER REQUEST: $goal")
            appendLine("AUTO_EXECUTE_SENSITIVE: $autoExecuteSensitive")
            if (history.isNotEmpty()) {
                appendLine("PREVIOUS STEPS:")
                history.takeLast(5).forEach { appendLine("- $it") }
            }
            appendLine()
            append(deviceContext)
            appendLine()
            append(nodeSummary)
        }
    }

    private fun normalizeBaseUrl(raw: String): String =
        raw.trim().trimEnd('/')

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun extractJsonObjectString(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val firstBrace = cleaned.indexOf('{')
        val lastBrace = cleaned.lastIndexOf('}')
        return if (firstBrace >= 0 && lastBrace > firstBrace) {
            cleaned.substring(firstBrace, lastBrace + 1)
        } else {
            cleaned
        }
    }

    private fun parsePlan(jsonStr: String, autoExecuteSensitive: Boolean): SwarmPlan {
        val root = JSONObject(jsonStr)
        val thought = root.optString("thought", "Analyzing device & screen...")
        val replyText = root.optString("replyText", "").ifBlank { thought }
        var status = root.optString("status", "CONTINUE")
        val tasksArr = root.optJSONArray("tasks")
        val tasks = mutableListOf<SwarmTask>()

        if (tasksArr != null) {
            for (i in 0 until tasksArr.length()) {
                val obj = tasksArr.getJSONObject(i)
                val actionStr = obj.optString("actionType", "TAP").uppercase()
                val actionType = runCatching { SwarmActionType.valueOf(actionStr) }
                    .getOrDefault(SwarmActionType.ASSISTANT_REPLY)

                val role = when (actionType) {
                    SwarmActionType.REPLY,
                    SwarmActionType.REPLY_NOTIFICATION,
                    SwarmActionType.DISMISS_NOTIFICATION,
                    SwarmActionType.ASSISTANT_REPLY -> CursorTeamRole.REPLY
                    SwarmActionType.SCROLL,
                    SwarmActionType.ADJUST_VOLUME -> CursorTeamRole.SCROLL
                    SwarmActionType.CALL -> CursorTeamRole.CALL
                    SwarmActionType.TAP,
                    SwarmActionType.DOUBLE_TAP,
                    SwarmActionType.LONG_PRESS,
                    SwarmActionType.LAUNCH_APP,
                    SwarmActionType.GLOBAL,
                    SwarmActionType.TOGGLE_FLASHLIGHT,
                    SwarmActionType.OPEN_SETTING -> CursorTeamRole.TAP
                }

                val x = obj.optDouble("x", 500.0).toFloat().coerceIn(20f, 980f)
                val y = obj.optDouble("y", 500.0).toFloat().coerceIn(20f, 980f)
                val endX = obj.optDouble("endX", x.toDouble()).toFloat().coerceIn(20f, 980f)
                val endY = obj.optDouble("endY", (y - 300f).coerceAtLeast(80f).toDouble()).toFloat().coerceIn(20f, 980f)

                tasks.add(
                    SwarmTask(
                        id = UUID.randomUUID().toString(),
                        actionType = actionType,
                        role = role,
                        label = obj.optString("label", actionType.name).ifBlank { actionType.name },
                        normX = x,
                        normY = y,
                        normEndX = endX,
                        normEndY = endY,
                        text = obj.optString("text", ""),
                        appQuery = obj.optString("appQuery", ""),
                        globalAction = obj.optString("globalAction", "BACK"),
                        notificationKey = obj.optString("notificationKey", "")
                    )
                )
            }
        }

        val hasSensitive = tasks.any {
            it.actionType == SwarmActionType.CALL ||
                it.actionType == SwarmActionType.REPLY ||
                it.actionType == SwarmActionType.REPLY_NOTIFICATION
        }
        if (!autoExecuteSensitive && hasSensitive && status != "DONE") {
            status = "NEEDS_CONFIRMATION"
        }

        return SwarmPlan(
            thought = thought,
            replyText = replyText,
            status = status,
            tasks = tasks
        )
    }
}
