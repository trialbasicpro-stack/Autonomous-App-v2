package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.model.CursorInstance
import com.example.model.TapRipple

/**
 * Full-screen non-touchable Accessibility Overlay view that renders compact, rotated
 * dart-chevron multiplayer cursor arrows in synchronized same-color twin pairs,
 * emerging from the bottom-middle of the Android screen.
 */
class SwarmCursorOverlayView(context: Context) : View(context) {

    private var cursors: List<CursorInstance> = emptyList()
    private var ripples: List<TapRipple> = emptyList()
    private var arrowsHidden: Boolean = false

    private val density = resources.displayMetrics.density

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x44000000
    }

    private val arrowFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val arrowStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.9f * density
        color = Color.WHITE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
    }

    private val portalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val dartPath = Path()

    fun setArrowsHidden(hidden: Boolean) {
        arrowsHidden = hidden
        invalidate()
    }

    fun updateSwarm(newCursors: List<CursorInstance>, newRipples: List<TapRipple>) {
        cursors = newCursors
        ripples = newRipples
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (arrowsHidden) return
        if (cursors.isEmpty() && ripples.isEmpty()) return

        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)
        val spawnX = w * 0.5f
        val spawnY = h - 4f * density

        if (cursors.isNotEmpty()) {
            val portalRadius = 64f * density
            portalPaint.shader = LinearGradient(
                spawnX, spawnY - portalRadius * 0.6f,
                spawnX, spawnY,
                intArrayOf(0x0000E5FF, 0x3300E5FF, 0x668C6DFF),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(spawnX, spawnY, portalRadius, portalPaint)
        }

        val now = System.currentTimeMillis()
        ripples.forEach { ripple ->
            val age = (now - ripple.createdAtMs).coerceIn(0L, 900L)
            val t = age / 900f
            val rx = (ripple.normX / 1000f) * w
            val ry = (ripple.normY / 1000f) * h
            val radius = (6f + 26f * t) * density
            val alpha = ((1f - t) * 210).toInt().coerceIn(0, 255)
            ripplePaint.color = (ripple.role.colorHex and 0x00FFFFFF) or (alpha shl 24)
            canvas.drawCircle(rx, ry, radius, ripplePaint)
        }

        cursors.forEach { cursor ->
            val cx = (cursor.normX / 1000f) * w
            val cy = (cursor.normY / 1000f) * h
            val scale = density * (if (cursor.isTapping) 1.15f else 1.0f)

            dartPath.reset()
            dartPath.moveTo(0f, 0f)
            dartPath.lineTo(-16f * scale, -7.2f * scale)
            dartPath.lineTo(-11.8f * scale, 0f)
            dartPath.lineTo(-16f * scale, 7.2f * scale)
            dartPath.close()

            canvas.save()
            canvas.translate(cx + 1.5f * density, cy + 2.5f * density)
            canvas.rotate(cursor.angleDeg)
            canvas.drawPath(dartPath, shadowPaint)
            canvas.restore()

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(cursor.angleDeg)
            arrowFillPaint.color = cursor.role.colorHex
            canvas.drawPath(dartPath, arrowFillPaint)
            canvas.drawPath(dartPath, arrowStrokePaint)
            canvas.restore()
        }

        if (ripples.any { now - it.createdAtMs < 900L }) {
            postInvalidateOnAnimation()
        }
    }
}

/**
 * Compact top-docked control HUD shown during active cross-app automation.
 * Includes an instant Arrows Hide/Show toggle and Emergency Stop button.
 */
class FloatingDockOverlayView(
    context: Context,
    private val onToggleArrows: () -> Unit,
    private val onEmergencyStop: () -> Unit
) : LinearLayout(context) {

    private val statusLabel: TextView
    private val arrowToggleChip: TextView
    private val stopChip: TextView

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val d = resources.displayMetrics.density
        setPadding((14 * d).toInt(), (8 * d).toInt(), (10 * d).toInt(), (8 * d).toInt())

        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 24f * d
            setColor(0xEE0D1326.toInt())
            setStroke((1.5f * d).toInt(), 0xFF00E5FF.toInt())
        }

        val dot = ImageView(context).apply {
            val size = (10 * d).toInt()
            layoutParams = LayoutParams(size, size).apply {
                marginEnd = (8 * d).toInt()
            }
            setBackgroundDrawable(GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF00E676.toInt())
            })
        }

        statusLabel = TextView(context).apply {
            text = "Autonomous 2.0 Ready"
            setTextColor(0xFFF0F4FF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            maxLines = 1
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = (8 * d).toInt()
            }
        }

        arrowToggleChip = TextView(context).apply {
            text = "HIDE ARROWS"
            setTextColor(0xFF00E5FF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding((8 * d).toInt(), (4 * d).toInt(), (8 * d).toInt(), (4 * d).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 12f * d
                setColor(0xFF172242.toInt())
            }
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = (6 * d).toInt()
            }
            setOnClickListener { onToggleArrows() }
        }

        stopChip = TextView(context).apply {
            text = "STOP"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding((10 * d).toInt(), (4 * d).toInt(), (10 * d).toInt(), (4 * d).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14f * d
                setColor(0xFFFF4D79.toInt())
            }
            setOnClickListener { onEmergencyStop() }
        }

        addView(dot)
        addView(statusLabel)
        addView(arrowToggleChip)
        addView(stopChip)
    }

    fun setStatusText(text: String) {
        statusLabel.text = text.take(28)
    }

    fun setArrowsHidden(hidden: Boolean) {
        arrowToggleChip.text = if (hidden) "SHOW ARROWS" else "HIDE ARROWS"
    }
}
