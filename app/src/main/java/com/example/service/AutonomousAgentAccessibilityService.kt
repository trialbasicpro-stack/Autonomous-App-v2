package com.example.service

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import com.example.model.CursorInstance
import com.example.model.CursorTeamRole
import com.example.model.ScreenSnapshot
import com.example.model.SwarmActionType
import com.example.model.SwarmTask
import com.example.model.TapRipple
import com.example.model.UiNodeSnapshot
import com.example.runtime.AgentRuntimeBridge
import com.example.runtime.SwarmServiceController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.sin

class SwarmAccessibilityService : AccessibilityService(), SwarmServiceController {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var cursorOverlay: SwarmCursorOverlayView? = null
    private var dockOverlay: FloatingDockOverlayView? = null

    private var screenWidthPx = 1080
    private var screenHeightPx = 2400

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "SwarmAccessibilityService connected")
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        refreshScreenBounds()
        attachOverlays()
        AgentRuntimeBridge.attachService(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Lightweight passive tracking; active captures happen during agent observation
    }

    override fun onInterrupt() {
        Log.w(TAG, "SwarmAccessibilityService interrupted")
        AgentRuntimeBridge.requestEmergencyStop()
    }

    override fun onDestroy() {
        detachOverlays()
        AgentRuntimeBridge.detachService()
        super.onDestroy()
    }

    private fun refreshScreenBounds() {
        val wm = windowManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            screenWidthPx = bounds.width().coerceAtLeast(1)
            screenHeightPx = bounds.height().coerceAtLeast(1)
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            screenWidthPx = metrics.widthPixels.coerceAtLeast(1)
            screenHeightPx = metrics.heightPixels.coerceAtLeast(1)
        }
    }

    private fun attachOverlays() {
        val wm = windowManager ?: return
        mainHandler.post {
            try {
                if (cursorOverlay == null) {
                    val overlay = SwarmCursorOverlayView(this)
                    val params = WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                        PixelFormat.TRANSLUCENT
                    )
                    wm.addView(overlay, params)
                    cursorOverlay = overlay
                }

                if (dockOverlay == null) {
                    val dock = FloatingDockOverlayView(
                        context = this,
                        onToggleArrows = {
                            val next = !AgentRuntimeBridge.hideArrows.value
                            AgentRuntimeBridge.setHideArrows(next)
                        },
                        onEmergencyStop = {
                            AgentRuntimeBridge.requestEmergencyStop()
                        }
                    )
                    val dockParams = WindowManager.LayoutParams(
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT
                    ).apply {
                        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                        y = 96
                    }
                    dock.visibility = android.view.View.GONE
                    wm.addView(dock, dockParams)
                    dockOverlay = dock
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach accessibility overlays", e)
            }
        }
    }

    private fun detachOverlays() {
        val wm = windowManager ?: return
        mainHandler.post {
            cursorOverlay?.let { runCatching { wm.removeView(it) } }
            dockOverlay?.let { runCatching { wm.removeView(it) } }
            cursorOverlay = null
            dockOverlay = null
        }
    }

    override fun showSystemCursors(cursors: List<CursorInstance>, ripples: List<TapRipple>) {
        mainHandler.post {
            val hidden = AgentRuntimeBridge.hideArrows.value
            cursorOverlay?.setArrowsHidden(hidden)
            cursorOverlay?.updateSwarm(cursors, ripples)
            dockOverlay?.setArrowsHidden(hidden)
            dockOverlay?.visibility =
                if (cursors.isNotEmpty() || AgentRuntimeBridge.swarmStatus.value == com.example.model.SwarmStatus.EXECUTING) {
                    android.view.View.VISIBLE
                } else {
                    android.view.View.GONE
                }
        }
    }

    override fun hideSystemCursors() {
        mainHandler.post {
            cursorOverlay?.updateSwarm(emptyList(), emptyList())
            dockOverlay?.visibility = android.view.View.GONE
        }
    }

    override fun updateOverlayStatus(text: String) {
        mainHandler.post {
            dockOverlay?.setStatusText(text)
        }
    }

    override fun setOverlayArrowsHidden(hidden: Boolean) {
        mainHandler.post {
            cursorOverlay?.setArrowsHidden(hidden)
            dockOverlay?.setArrowsHidden(hidden)
        }
    }

    override suspend fun captureScreenSnapshot(): ScreenSnapshot? {
        refreshScreenBounds()
        val nodes = withContext(Dispatchers.Main) {
            extractVisibleNodes()
        }
        val pkgName = rootInActiveWindow?.packageName?.toString() ?: "unknown"

        val capturedBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            captureScreenshotApi30()
        } else {
            null
        }

        val snapshot = ScreenSnapshot(
            timestampMs = System.currentTimeMillis(),
            packageName = pkgName,
            screenWidthPx = screenWidthPx,
            screenHeightPx = screenHeightPx,
            bitmap = capturedBitmap,
            nodes = nodes
        )
        AgentRuntimeBridge.updateLatestScreen(snapshot)
        return snapshot
    }

    private suspend fun captureScreenshotApi30(): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return suspendCancellableCoroutine { continuation ->
            try {
                // Temporarily hide our overlays so the screenshot shows the underlying app cleanly
                mainHandler.post {
                    cursorOverlay?.visibility = android.view.View.INVISIBLE
                    dockOverlay?.visibility = android.view.View.INVISIBLE
                }
                mainHandler.postDelayed({
                    takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        mainExecutor,
                        object : TakeScreenshotCallback {
                            override fun onSuccess(screenshot: ScreenshotResult) {
                                cursorOverlay?.visibility = android.view.View.VISIBLE
                                val hwBuffer = screenshot.hardwareBuffer
                                val colorSpace = screenshot.colorSpace
                                val rawBitmap = Bitmap.wrapHardwareBuffer(hwBuffer, colorSpace)
                                val softBitmap = rawBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                                rawBitmap?.recycle()
                                hwBuffer.close()

                                val scaled = softBitmap?.let { bmp ->
                                    val maxWidth = 640
                                    if (bmp.width > maxWidth) {
                                        val ratio = maxWidth.toFloat() / bmp.width.toFloat()
                                        val targetH = (bmp.height * ratio).toInt().coerceAtLeast(1)
                                        Bitmap.createScaledBitmap(bmp, maxWidth, targetH, true).also {
                                            if (it != bmp) bmp.recycle()
                                        }
                                    } else {
                                        bmp
                                    }
                                }
                                if (continuation.isActive) {
                                    continuation.resume(scaled)
                                }
                            }

                            override fun onFailure(errorCode: Int) {
                                cursorOverlay?.visibility = android.view.View.VISIBLE
                                Log.w(TAG, "takeScreenshot failed with error code $errorCode")
                                if (continuation.isActive) {
                                    continuation.resume(null)
                                }
                            }
                        }
                    )
                }, 60L)
            } catch (e: Exception) {
                Log.e(TAG, "Exception taking screenshot", e)
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private fun extractVisibleNodes(): List<UiNodeSnapshot> {
        val root = rootInActiveWindow ?: return emptyList()
        val list = mutableListOf<UiNodeSnapshot>()
        val rect = Rect()

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 18 || list.size >= 60) return
            if (node.isVisibleToUser) {
                node.getBoundsInScreen(rect)
                val validBounds = rect.width() > 4 && rect.height() > 4 &&
                    rect.right > 0 && rect.bottom > 0 &&
                    rect.left < screenWidthPx && rect.top < screenHeightPx

                val text = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                val viewId = node.viewIdResourceName?.substringAfterLast("/")?.trim().orEmpty()
                val interesting = node.isClickable || node.isEditable || node.isScrollable ||
                    text.isNotEmpty() || desc.isNotEmpty()

                if (validBounds && interesting) {
                    val normL = (rect.left.toFloat() / screenWidthPx * 1000f).coerceIn(0f, 1000f)
                    val normT = (rect.top.toFloat() / screenHeightPx * 1000f).coerceIn(0f, 1000f)
                    val normR = (rect.right.toFloat() / screenWidthPx * 1000f).coerceIn(0f, 1000f)
                    val normB = (rect.bottom.toFloat() / screenHeightPx * 1000f).coerceIn(0f, 1000f)

                    list.add(
                        UiNodeSnapshot(
                            index = list.size,
                            className = node.className?.toString()?.substringAfterLast(".") ?: "View",
                            text = text.take(80),
                            contentDesc = desc.take(80),
                            viewId = viewId.take(50),
                            clickable = node.isClickable,
                            editable = node.isEditable,
                            scrollable = node.isScrollable,
                            normLeft = normL,
                            normTop = normT,
                            normRight = normR,
                            normBottom = normB
                        )
                    )
                }
            }

            for (i in 0 until node.childCount) {
                traverse(node.getChild(i), depth + 1)
            }
        }

        traverse(root, 0)
        return list
    }

    /**
     * Executes a batch of SwarmTasks where EVERY task deploys TWO same-colored cursors
     * emerging simultaneously from the bottom-middle of the screen and working on the same target.
     */
    override suspend fun executeTaskBatch(
        tasks: List<SwarmTask>,
        onCursorFrame: (List<CursorInstance>) -> Unit
    ) {
        if (tasks.isEmpty()) return
        refreshScreenBounds()

        // Step 1: Emerge all twin cursor pairs from bottom-middle (500f, 990f) to their task targets
        val frames = 22
        val spawnX = 500f
        val spawnY = 992f

        for (step in 1..frames) {
            if (AgentRuntimeBridge.emergencyStopRequested) return
            val t = step.toFloat() / frames.toFloat()
            val eased = 1f - (1f - t) * (1f - t) * (1f - t) // Cubic ease-out

            val activeFrame = tasks.flatMapIndexed { taskIdx, task ->
                val fanSign = if (taskIdx % 2 == 0) -1f else 1f
                val arcSpread = sin(t * Math.PI).toFloat() * 34f * fanSign

                listOf(0, 1).map { twinIdx ->
                    val twinOffsetX = if (twinIdx == 0) -18f else 18f
                    val twinOffsetY = if (twinIdx == 0) -5f else 5f
                    val destX = task.normX + twinOffsetX
                    val destY = task.normY + twinOffsetY
                    val curX = spawnX + (destX - spawnX) * eased + arcSpread
                    val curY = spawnY + (destY - spawnY) * eased
                    val headingDeg = Math.toDegrees(
                        kotlin.math.atan2((destY - spawnY).toDouble(), (destX - spawnX).toDouble())
                    ).toFloat()
                    CursorInstance(
                        id = "${task.id}_$twinIdx",
                        role = task.role,
                        twinIndex = twinIdx,
                        label = task.label,
                        normX = curX.coerceIn(10f, 990f),
                        normY = curY.coerceIn(10f, 990f),
                        targetNormX = task.normX,
                        targetNormY = task.normY,
                        angleDeg = headingDeg,
                        isTapping = false,
                        progress = eased
                    )
                }
            }
            onCursorFrame(activeFrame)
            delay(16L)
        }

        // Step 2: Execute each task synchronously while its twin pair locks on target & ripples
        for (task in tasks) {
            if (AgentRuntimeBridge.emergencyStopRequested) return

            // Flash tapping state on this task's twin pair
            val tappingCursors = tasks.flatMap { t ->
                val isCurrent = t.id == task.id
                listOf(0, 1).map { twinIdx ->
                    val twinOffsetX = if (twinIdx == 0) -14f else 14f
                    val twinOffsetY = if (twinIdx == 0) -4f else 4f
                    val destX = t.normX + twinOffsetX
                    val destY = t.normY + twinOffsetY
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
                        isTapping = isCurrent,
                        progress = 1f
                    )
                }
            }
            onCursorFrame(tappingCursors)
            AgentRuntimeBridge.addTapRipple(task.role, task.normX, task.normY)

            executeSingleAction(task)
            delay(260L)
        }

        // Step 3: Smoothly retract twin pairs back into the bottom-middle dock
        for (step in 1..10) {
            if (AgentRuntimeBridge.emergencyStopRequested) return
            val t = step.toFloat() / 10f
            val retracted = tasks.flatMap { task ->
                listOf(0, 1).map { twinIdx ->
                    val twinOffsetX = if (twinIdx == 0) -14f else 14f
                    val startX = task.normX + twinOffsetX
                    val curX = startX + (spawnX - startX) * t
                    val curY = task.normY + (spawnY - task.normY) * t
                    val returnDeg = Math.toDegrees(
                        kotlin.math.atan2((spawnY - task.normY).toDouble(), (spawnX - startX).toDouble())
                    ).toFloat()
                    CursorInstance(
                        id = "${task.id}_$twinIdx",
                        role = task.role,
                        twinIndex = twinIdx,
                        label = task.label,
                        normX = curX,
                        normY = curY,
                        targetNormX = spawnX,
                        targetNormY = spawnY,
                        angleDeg = returnDeg,
                        isTapping = false,
                        progress = 1f - t
                    )
                }
            }
            onCursorFrame(retracted)
            delay(14L)
        }

        AgentRuntimeBridge.clearCursors()
    }

    private suspend fun executeSingleAction(task: SwarmTask) {
        val pxX = (task.normX / 1000f) * screenWidthPx
        val pxY = (task.normY / 1000f) * screenHeightPx
        val endPxX = (task.normEndX / 1000f) * screenWidthPx
        val endPxY = (task.normEndY / 1000f) * screenHeightPx

        when (task.actionType) {
            SwarmActionType.TAP -> {
                val tapped = performTapGesture(pxX, pxY)
                if (!tapped) {
                    withContext(Dispatchers.Main) { clickNodeAt(pxX, pxY) }
                }
                AgentRuntimeBridge.addLog(
                    title = "${task.role.badgeTag}: ${task.label}",
                    detail = "Twin cursors tapped (${pxX.toInt()}, ${pxY.toInt()})",
                    role = task.role
                )
            }

            SwarmActionType.DOUBLE_TAP -> {
                performTapGesture(pxX, pxY)
                delay(90L)
                performTapGesture(pxX, pxY)
                AgentRuntimeBridge.addLog(
                    title = "${task.role.badgeTag}: ${task.label}",
                    detail = "Twin cursors double-tapped (${pxX.toInt()}, ${pxY.toInt()})",
                    role = task.role
                )
            }

            SwarmActionType.LONG_PRESS -> {
                val pressed = performTapGesture(pxX, pxY, durationMs = 620L)
                if (!pressed) {
                    withContext(Dispatchers.Main) {
                        val root = rootInActiveWindow
                        root?.let {
                            findClosestNode(it, pxX.toInt(), pxY.toInt(), requireEditable = false)
                                ?.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
                        }
                    }
                }
                AgentRuntimeBridge.addLog(
                    title = "${task.role.badgeTag}: ${task.label}",
                    detail = "Twin cursors long-pressed (${pxX.toInt()}, ${pxY.toInt()})",
                    role = task.role
                )
            }

            SwarmActionType.REPLY -> {
                performTapGesture(pxX, pxY)
                delay(180L)
                val typed = withContext(Dispatchers.Main) {
                    setTextOnEditableNode(pxX, pxY, task.text)
                }
                AgentRuntimeBridge.addLog(
                    title = "${task.role.badgeTag}: ${task.label}",
                    detail = if (typed) "Entered reply: \"${task.text}\"" else "Focused field; ready for text input",
                    role = CursorTeamRole.REPLY
                )
            }

            SwarmActionType.SCROLL -> {
                val swiped = performSwipeGesture(pxX, pxY, endPxX, endPxY, 380L)
                if (!swiped) {
                    val forward = endPxY < pxY || endPxX < pxX
                    withContext(Dispatchers.Main) {
                        scrollNearestContainer(forward)
                    }
                }
                AgentRuntimeBridge.addLog(
                    title = "${task.role.badgeTag}: ${task.label}",
                    detail = "Scrolled (${pxX.toInt()},${pxY.toInt()}) -> (${endPxX.toInt()},${endPxY.toInt()})",
                    role = CursorTeamRole.SCROLL
                )
            }

            SwarmActionType.CALL -> {
                placePhoneCall(task.text)
                AgentRuntimeBridge.addLog(
                    title = "${task.role.badgeTag}: ${task.label}",
                    detail = "Initiating call to ${task.text}",
                    role = CursorTeamRole.CALL
                )
            }

            SwarmActionType.LAUNCH_APP -> {
                val launched = launchAppByQuery(task.appQuery.ifBlank { task.text })
                AgentRuntimeBridge.addLog(
                    title = "${task.role.badgeTag}: Launch App",
                    detail = if (launched) "Opened ${task.appQuery.ifBlank { task.text }}" else "Could not find app \"${task.appQuery}\"",
                    role = CursorTeamRole.TAP,
                    isError = !launched
                )
            }

            SwarmActionType.GLOBAL -> {
                val action = when (task.globalAction.uppercase()) {
                    "HOME" -> GLOBAL_ACTION_HOME
                    "RECENTS" -> GLOBAL_ACTION_RECENTS
                    "NOTIFICATIONS" -> GLOBAL_ACTION_NOTIFICATIONS
                    else -> GLOBAL_ACTION_BACK
                }
                withContext(Dispatchers.Main) { performGlobalAction(action) }
                AgentRuntimeBridge.addLog(
                    title = "${task.role.badgeTag}: System ${task.globalAction}",
                    detail = "Performed global navigation action",
                    role = task.role
                )
            }

            SwarmActionType.REPLY_NOTIFICATION,
            SwarmActionType.DISMISS_NOTIFICATION,
            SwarmActionType.TOGGLE_FLASHLIGHT,
            SwarmActionType.ADJUST_VOLUME,
            SwarmActionType.OPEN_SETTING,
            SwarmActionType.ASSISTANT_REPLY -> {
                AgentRuntimeBridge.addLog(
                    title = "${task.role.badgeTag}: ${task.label}",
                    detail = task.text.ifBlank { "System assistant action dispatched" },
                    role = task.role
                )
            }
        }
    }

    private suspend fun performTapGesture(x: Float, y: Float, durationMs: Long = 65L): Boolean {
        return suspendCancellableCoroutine { cont ->
            val path = Path().apply {
                moveTo(x.coerceIn(1f, screenWidthPx - 1f), y.coerceIn(1f, screenHeightPx - 1f))
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                mainHandler
            )
            if (!dispatched && cont.isActive) {
                cont.resume(false)
            }
        }
    }

    private suspend fun performSwipeGesture(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): Boolean {
        return suspendCancellableCoroutine { cont ->
            val path = Path().apply {
                moveTo(startX.coerceIn(2f, screenWidthPx - 2f), startY.coerceIn(2f, screenHeightPx - 2f))
                lineTo(endX.coerceIn(2f, screenWidthPx - 2f), endY.coerceIn(2f, screenHeightPx - 2f))
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                mainHandler
            )
            if (!dispatched && cont.isActive) {
                cont.resume(false)
            }
        }
    }

    private fun clickNodeAt(pxX: Float, pxY: Float): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = findClosestNode(root, pxX.toInt(), pxY.toInt(), requireEditable = false)
        return target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
    }

    private fun scrollNearestContainer(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        fun findScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.isVisibleToUser && node.isScrollable) return node
            for (i in 0 until node.childCount) {
                findScrollable(node.getChild(i))?.let { return it }
            }
            return null
        }
        val scrollable = findScrollable(root) ?: return false
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        return scrollable.performAction(action)
    }

    private fun setTextOnEditableNode(pxX: Float, pxY: Float, text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val target = if (focused != null && focused.isEditable) {
            focused
        } else {
            findClosestNode(root, pxX.toInt(), pxY.toInt(), requireEditable = true)
        } ?: return false

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findClosestNode(
        root: AccessibilityNodeInfo,
        x: Int,
        y: Int,
        requireEditable: Boolean
    ): AccessibilityNodeInfo? {
        var best: AccessibilityNodeInfo? = null
        var bestDist = Int.MAX_VALUE
        val rect = Rect()

        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null) return
            if (node.isVisibleToUser) {
                node.getBoundsInScreen(rect)
                val matchesType = if (requireEditable) node.isEditable else node.isClickable
                if (matchesType) {
                    val cx = rect.centerX()
                    val cy = rect.centerY()
                    val dist = abs(cx - x) + abs(cy - y)
                    if (rect.contains(x, y) || dist < bestDist) {
                        if (rect.contains(x, y)) {
                            best = node
                            bestDist = 0
                        } else if (dist < bestDist) {
                            best = node
                            bestDist = dist
                        }
                    }
                }
            }
            for (i in 0 until node.childCount) {
                walk(node.getChild(i))
            }
        }

        walk(root)
        return best
    }

    private fun placePhoneCall(rawNumber: String) {
        val sanitized = rawNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        val telUri = Uri.parse("tel:$sanitized")
        val hasCallPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intent = if (hasCallPermission && sanitized.isNotEmpty()) {
            Intent(Intent.ACTION_CALL, telUri)
        } else {
            Intent(Intent.ACTION_DIAL, telUri)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun launchAppByQuery(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return false
        val pm = packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        val match = resolveInfos.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            val pkg = info.activityInfo.packageName.lowercase()
            label == q || label.contains(q) || pkg.contains(q)
        } ?: return false

        val launchIntent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        startActivity(launchIntent)
        return true
    }

    companion object {
        private const val TAG = "SwarmA11yService"
    }
}
