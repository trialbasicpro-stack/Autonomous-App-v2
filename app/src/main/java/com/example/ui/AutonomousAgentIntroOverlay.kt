package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberCoral
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.GreatVibesFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val SIGNATURE_PHASE_MS = 3400L
private const val LETTER_STEP_MS = 200L // 0.2s per letter: F, a, h, i, m
private const val YOUTUBE_TRIAL_PHASE_MS = 3400L
private const val TOTAL_INTRO_MS = SIGNATURE_PHASE_MS + YOUTUBE_TRIAL_PHASE_MS

private data class GoldParticleSpec(
    val seedX: Float,
    val seedY: Float,
    val angle: Float,
    val speed: Float,
    val radius: Float,
    val phaseOffset: Float,
    val triggerIndex: Int
)

private data class CursorSpriteState(
    val color: Color,
    val x: Float,
    val y: Float,
    val angle: Float,
    val ripple: Float = 0f
)

/**
 * Opening sequence shown on launch (total duration preserved at 6.8s):
 * Act 1 (0..3.4s): "Made by Fahim" cursor-driven signature written by the agent (0.2s/letter)
 *                  with golden particles, followed by all cursors merging into ONE glowing
 *                  Power-of-the-Agent Cursor Symbol resting behind "Fahim".
 * Act 2 (3.4..6.8s): YouTube Agent Trial:
 *                    1) Plays a code-generated Autonomous Agent trailer inside YouTube player.
 *                    2) First agent taps black-background / white-text Subscribe button ->
 *                       YouTube black Bell icon appears -> second agent taps the black Bell.
 *                    3) Scroll pair smoothly scrolls the template videos feed down.
 */
@Composable
fun StartupIntroOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        var elapsedMs by remember { mutableLongStateOf(0L) }

        LaunchedEffect(visible) {
            if (!visible) return@LaunchedEffect
            elapsedMs = 0L
            var startNanos = 0L
            while (true) {
                val frameElapsed = withFrameNanos { frameTimeNanos ->
                    if (startNanos == 0L) startNanos = frameTimeNanos
                    (frameTimeNanos - startNanos) / 1_000_000L
                }
                elapsedMs = frameElapsed
                if (frameElapsed >= TOTAL_INTRO_MS) {
                    onFinished()
                    break
                }
            }
        }

        val inYouTubeTrial = elapsedMs >= SIGNATURE_PHASE_MS
        val ytElapsedMs = (elapsedMs - SIGNATURE_PHASE_MS).coerceAtLeast(0L)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF050811), Color(0xFF0B1224), Color(0xFF060912))
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            if (!inYouTubeTrial) {
                MadeByFahimWoodGoldenStage(
                    sigElapsedMs = elapsedMs,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                YouTubeAgentTrialStage(
                    demoElapsedMs = ytElapsedMs,
                    modifier = Modifier.fillMaxSize()
                )
            }

            TextButton(
                onClick = onFinished,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("skip_intro_button")
            ) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFB4C2E2)
                )
            }
        }
    }
}

@Composable
private fun YouTubeAgentTrialStage(
    demoElapsedMs: Long,
    modifier: Modifier = Modifier
) {
    val progress = (demoElapsedMs.toFloat() / YOUTUBE_TRIAL_PHASE_MS.toFloat()).coerceIn(0f, 1f)

    // Sub-phases inside 3.4s YouTube trial:
    // 0.00..0.28: Cyan Pair taps Play -> code-made trailer plays inside YouTube player
    // 0.28..0.44: Coral Pair taps black Subscribe button -> switches to Subscribed + black Bell appears
    // 0.44..0.60: Emerald Pair taps the black YouTube Bell icon -> bell activates ("All Alerts ON")
    // 0.60..1.00: Amber Pair scrolls template videos feed down smoothly
    val isVideoPlaying = progress >= 0.16f
    val isSubscribed = progress >= 0.38f
    val isBellEnabled = progress >= 0.54f

    val stepTitle = when {
        progress < 0.28f -> "1. Agent taps Play • Trailer Playing"
        progress < 0.44f -> "2. Agent taps Subscribe • Black Bell Unlocked"
        progress < 0.60f -> "3. Second Agent clicks Black YouTube Bell"
        else -> "4. Scrolling Template Videos Feed Down"
    }

    val videoPlaybackFraction = if (isVideoPlaying) {
        ((progress - 0.16f) / 0.84f).coerceIn(0f, 1f)
    } else 0f

    val scrollOffsetPx = when {
        progress < 0.60f -> 0f
        else -> {
            val sT = ((progress - 0.60f) / 0.36f).coerceIn(0f, 1f)
            val eased = 1f - (1f - sT) * (1f - sT)
            eased * 210f
        }
    }

    Column(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = CyberCyan.copy(alpha = 0.14f),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.border(1.dp, CyberCyan.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
        ) {
            Text(
                text = "AUTONOMOUS AGENT • YOUTUBE TRIAL",
                style = MaterialTheme.typography.labelSmall,
                color = CyberCyan,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = stepTitle,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(14.dp))

        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val frameShape = RoundedCornerShape(26.dp)
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .fillMaxWidth()
                    .aspectRatio(9f / 15.2f)
                    .clip(frameShape)
                    .background(Color(0xFF0F162A))
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(CyberCyan.copy(alpha = 0.7f), CyberCoral.copy(alpha = 0.55f))
                        ),
                        shape = frameShape
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFFAFBFD))
                ) {
                    // Browser URL bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF1F3F6))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color(0xFF5F6368),
                            modifier = Modifier.size(13.dp)
                        )
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFF188038),
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "youtube.com/watch?v=autonomous",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF202124),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // YouTube Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = Color(0xFFFF0033),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.size(width = 24.dp, height = 17.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Text(
                                text = "YouTube",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFF111111),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = Color(0xFF333333),
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    // Active YouTube Video Player
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp)
                            .height(128.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0A1228), Color(0xFF16284F), Color(0xFF1B1438))
                                )
                            )
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val vw = size.width
                            val vh = size.height
                            val t = videoPlaybackFraction

                            val cardL = vw * 0.14f
                            val cardT = vh * 0.14f
                            val cardW = vw * 0.72f
                            val cardH = vh * 0.68f
                            drawRoundRect(
                                color = Color(0xFF121C38),
                                topLeft = Offset(cardL, cardT),
                                size = Size(cardW, cardH),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )
                            drawRoundRect(
                                color = CyberCyan.copy(alpha = 0.45f),
                                topLeft = Offset(cardL, cardT),
                                size = Size(cardW, cardH),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                style = Stroke(width = 1.2.dp.toPx())
                            )

                            drawRoundRect(
                                color = Color(0xFF24345E),
                                topLeft = Offset(cardL + 10.dp.toPx(), cardT + 10.dp.toPx()),
                                size = Size(cardW * 0.46f, 12.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                            drawRoundRect(
                                color = CyberEmerald.copy(alpha = 0.25f),
                                topLeft = Offset(cardL + 10.dp.toPx(), cardT + 30.dp.toPx()),
                                size = Size(cardW * 0.75f, 18.dp.toPx()),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )

                            if (isVideoPlaying) {
                                val s = density * 0.62f
                                val miniDart = Path().apply {
                                    moveTo(0f, 0f)
                                    lineTo(-12f * s, -5.5f * s)
                                    lineTo(-8.5f * s, 0f)
                                    lineTo(-12f * s, 5.5f * s)
                                    close()
                                }
                                val m1x = cardL + cardW * (0.25f + 0.50f * ((sin(t * 9.5f) + 1f) * 0.5f))
                                val m1y = cardT + cardH * (0.35f + 0.35f * ((cos(t * 7.2f) + 1f) * 0.5f))
                                val m2x = cardL + cardW * (0.75f - 0.42f * ((sin(t * 8.0f) + 1f) * 0.5f))
                                val m2y = cardT + cardH * (0.65f - 0.30f * ((cos(t * 6.4f) + 1f) * 0.5f))

                                drawCircle(
                                    color = CyberCyan.copy(alpha = 0.55f),
                                    radius = (4f + (sin(t * 14f) + 1f) * 5f).dp.toPx(),
                                    center = Offset(m1x, m1y),
                                    style = Stroke(width = 1.4.dp.toPx())
                                )
                                listOf(
                                    Triple(m1x, m1y, CyberCyan),
                                    Triple(m2x, m2y, CyberCoral)
                                ).forEach { (mx, my, mc) ->
                                    translate(left = mx, top = my) {
                                        rotate(degrees = -35f, pivot = Offset.Zero) {
                                            drawPath(miniDart, color = mc)
                                            drawPath(miniDart, color = Color.White, style = Stroke(width = 1.dp.toPx()))
                                        }
                                    }
                                }

                                val barColors = listOf(CyberCyan, CyberCoral, CyberAmber, CyberEmerald)
                                barColors.forEachIndexed { idx, col ->
                                    val barH = (4f + ((sin(t * 24f + idx * 1.4f) + 1f) * 0.5f) * 12f).dp.toPx()
                                    drawRoundRect(
                                        color = col,
                                        topLeft = Offset(vw - 34.dp.toPx() + idx * 6.dp.toPx(), vh - 16.dp.toPx() - barH),
                                        size = Size(3.5.dp.toPx(), barH),
                                        cornerRadius = CornerRadius(2f, 2f)
                                    )
                                }
                            }
                        }

                        Surface(
                            color = if (isVideoPlaying) Color(0xCCF0002F) else Color(0x88000000),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = if (isVideoPlaying) "PLAYING • AUTONOMOUS DEMO" else "TEMPLATE TRAILER • 0:28",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        if (!isVideoPlaying) {
                            Surface(
                                color = Color(0xCC000000),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(width = 48.dp, height = 34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(Color(0x55FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fraction = videoPlaybackFraction.coerceAtLeast(0.05f))
                                    .background(Color(0xFFFF0033))
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Video Title + Original Black/White Subscribe & Black YouTube Bell + Scrolling Feed
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .offset { IntOffset(0, -scrollOffsetPx.roundToInt()) },
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Autonomous Agent: Full Android Control",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF141414),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0F0F0F)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "F",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Fahim AI",
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                            color = Color(0xFF0F0F0F)
                                        )
                                        Text(
                                            text = if (isSubscribed) "128K subscribers" else "127K subscribers",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = Color(0xFF606060)
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Authentic YouTube Subscribe button: solid BLACK background (#0F0F0F) & WHITE text
                                    Surface(
                                        color = Color(0xFF0F0F0F),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (isSubscribed) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                            Text(
                                                text = if (isSubscribed) "Subscribed" else "Subscribe",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    // Black YouTube Bell icon appears right after tapping Subscribe, and activates when clicked!
                                    AnimatedVisibility(
                                        visible = isSubscribed,
                                        enter = fadeIn() + scaleIn()
                                    ) {
                                        Surface(
                                            color = if (isBellEnabled) Color(0xFF0F0F0F) else Color(0xFFF2F2F2),
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .size(26.dp)
                                                .border(
                                                    width = 1.dp,
                                                    color = Color(0xFF0F0F0F),
                                                    shape = CircleShape
                                                )
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (isBellEnabled) {
                                                        Icons.Default.NotificationsActive
                                                    } else {
                                                        Icons.Default.Notifications
                                                    },
                                                    contentDescription = "YouTube Bell",
                                                    tint = if (isBellEnabled) Color.White else Color(0xFF0F0F0F),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color(0xFFF2F2F2),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ThumbUp,
                                            contentDescription = null,
                                            tint = Color(0xFF0F0F0F),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "14K",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = Color(0xFF0F0F0F)
                                        )
                                    }
                                }
                                if (isBellEnabled) {
                                    Surface(
                                        color = Color(0xFF0F0F0F),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "Bell ON • All",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            TemplateVideoRecommendationCard(
                                title = "Multi-Cursor Tap & Reply Engine",
                                meta = "Fahim AI • 3:12",
                                colorA = Color(0xFF0E2A47),
                                colorB = Color(0xFF00B8D4)
                            )
                            TemplateVideoRecommendationCard(
                                title = "Voice Lock: Answers Only to You",
                                meta = "Fahim AI • 2:05",
                                colorA = Color(0xFF2D1436),
                                colorB = Color(0xFFFF4D79)
                            )
                            TemplateVideoRecommendationCard(
                                title = "A-to-Z Device & Storage Assistant",
                                meta = "Fahim AI • 4:40",
                                colorA = Color(0xFF143326),
                                colorB = Color(0xFF00E676)
                            )
                        }
                    }
                }

                // Foreground Canvas: Selection wireframes + Multi-Agent Cursors from bottom-middle
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val spawnX = w * 0.5f
                    val spawnY = h - 8.dp.toPx()

                    val sprites = mutableListOf<CursorSpriteState>()

                    if (progress < 0.28f) {
                        val local = (progress / 0.28f).coerceIn(0f, 1f)
                        val ease = 1f - (1f - local) * (1f - local) * (1f - local)
                        val tx = w * 0.50f
                        val ty = h * 0.27f
                        val cx = spawnX + (tx - spawnX) * ease
                        val cy = spawnY + (ty - spawnY) * ease
                        val ang = Math.toDegrees(atan2((ty - spawnY).toDouble(), (tx - spawnX).toDouble())).toFloat()
                        val rip = if (local > 0.52f) (local - 0.52f) / 0.48f else 0f
                        sprites.add(CursorSpriteState(CyberCyan, cx - 10.dp.toPx(), cy - 3.dp.toPx(), ang, rip))
                        sprites.add(CursorSpriteState(CyberCyan, cx + 10.dp.toPx(), cy + 3.dp.toPx(), ang, 0f))

                        drawRect(
                            color = Color(0xFF2196F3).copy(alpha = 0.72f),
                            topLeft = Offset(w * 0.04f, h * 0.14f),
                            size = Size(w * 0.92f, h * 0.28f),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    } else if (progress < 0.60f) {
                        // Agent 1 taps Black Subscribe -> Black Bell appears -> Agent 2 clicks Black Bell
                        val subLocal = ((progress - 0.28f) / 0.16f).coerceIn(0f, 1f)
                        val subEase = 1f - (1f - subLocal) * (1f - subLocal) * (1f - subLocal)
                        val subX = if (isSubscribed) w * 0.69f else w * 0.80f
                        val subY = h * 0.515f
                        val c1x = spawnX + (subX - spawnX) * subEase
                        val c1y = spawnY + (subY - spawnY) * subEase
                        val a1 = Math.toDegrees(atan2((subY - spawnY).toDouble(), (subX - spawnX).toDouble())).toFloat()
                        val rip1 = if (subLocal > 0.48f && progress < 0.44f) (subLocal - 0.48f) / 0.52f else 0f
                        sprites.add(CursorSpriteState(CyberCoral, c1x - 8.dp.toPx(), c1y - 2.dp.toPx(), a1, rip1))
                        sprites.add(CursorSpriteState(CyberCoral, c1x + 8.dp.toPx(), c1y + 3.dp.toPx(), a1, 0f))

                        val bellLocal = ((progress - 0.39f) / 0.19f).coerceIn(0f, 1f)
                        if (bellLocal > 0f) {
                            val bellEase = 1f - (1f - bellLocal) * (1f - bellLocal) * (1f - bellLocal)
                            val bellX = w * 0.895f
                            val bellY = h * 0.515f
                            val c2x = spawnX + (bellX - spawnX) * bellEase
                            val c2y = spawnY + (bellY - spawnY) * bellEase
                            val a2 = Math.toDegrees(atan2((bellY - spawnY).toDouble(), (bellX - spawnX).toDouble())).toFloat()
                            val rip2 = if (bellLocal > 0.52f) (bellLocal - 0.52f) / 0.48f else 0f
                            sprites.add(CursorSpriteState(CyberEmerald, c2x - 7.dp.toPx(), c2y - 2.dp.toPx(), a2, rip2))
                            sprites.add(CursorSpriteState(CyberEmerald, c2x + 7.dp.toPx(), c2y + 3.dp.toPx(), a2, 0f))
                        }

                        drawRect(
                            color = Color(0xFF0F0F0F).copy(alpha = 0.65f),
                            topLeft = Offset(w * 0.56f, h * 0.47f),
                            size = Size(w * 0.40f, h * 0.085f),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    } else {
                        val local = ((progress - 0.60f) / 0.40f).coerceIn(0f, 1f)
                        val sx = w * 0.50f
                        val sy = h * (0.84f - 0.28f * local)
                        val ang = -90f
                        sprites.add(CursorSpriteState(CyberAmber, sx - 12.dp.toPx(), sy, ang, local))
                        sprites.add(CursorSpriteState(CyberAmber, sx + 12.dp.toPx(), sy + 6.dp.toPx(), ang, 0f))

                        drawRect(
                            color = CyberAmber.copy(alpha = 0.65f),
                            topLeft = Offset(w * 0.05f, h * 0.56f),
                            size = Size(w * 0.90f, h * 0.36f),
                            style = Stroke(width = 1.3.dp.toPx())
                        )
                    }

                    val s = density
                    val dart = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(-13.5f * s, -6.2f * s)
                        lineTo(-9.8f * s, 0f)
                        lineTo(-13.5f * s, 6.2f * s)
                        close()
                    }

                    sprites.forEach { sprite ->
                        if (sprite.ripple > 0f && sprite.ripple < 1f) {
                            drawCircle(
                                color = sprite.color.copy(alpha = (1f - sprite.ripple) * 0.85f),
                                radius = (5.dp.toPx() + 18.dp.toPx() * sprite.ripple),
                                center = Offset(sprite.x, sprite.y),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                        translate(left = sprite.x, top = sprite.y) {
                            rotate(degrees = sprite.angle, pivot = Offset.Zero) {
                                drawPath(dart, color = sprite.color)
                                drawPath(
                                    dart,
                                    color = Color.White,
                                    style = Stroke(
                                        width = 1.5.dp.toPx(),
                                        join = StrokeJoin.Round,
                                        cap = StrokeCap.Round
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateVideoRecommendationCard(
    title: String,
    meta: String,
    colorA: Color,
    colorB: Color
) {
    Surface(
        color = Color(0xFFF3F6FB),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 74.dp, height = 44.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Brush.linearGradient(listOf(colorA, colorB))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    color = Color(0xFF141414),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = Color(0xFF5F6368)
                )
            }
        }
    }
}

@Composable
private fun MadeByFahimWoodGoldenStage(
    sigElapsedMs: Long,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    // 5 letters: "F", "a", "h", "i", "m" — signed sequentially 0.2s per letter with golden particles, no box.
    // Afterwards (1.88s..3.40s), ALL cursors merge into ONE giant luminous Power-of-the-Agent Cursor Symbol
    // positioned right in the background behind "Fahim", explicitly showing Fahim was written by the agent!
    val letters = remember { listOf("F", "a", "h", "i", "m") }

    val particles = remember {
        val rng = Random(202602L)
        List(95) { idx ->
            GoldParticleSpec(
                seedX = rng.nextFloat(),
                seedY = rng.nextFloat(),
                angle = rng.nextFloat() * 2f * PI.toFloat(),
                speed = 26f + rng.nextFloat() * 105f,
                radius = 1.5f + rng.nextFloat() * 3.3f,
                phaseOffset = rng.nextFloat(),
                triggerIndex = idx % 5
            )
        }
    }

    val signStartMs = 460L
    val signLettersEndMs = signStartMs + letters.size * LETTER_STEP_MS // 1460ms
    val flourishDurationMs = 340L
    val flourishEndMs = signLettersEndMs + flourishDurationMs // 1800ms
    val footerStartMs = 1480L
    val footerDurationMs = 420L

    val mergeStartMs = 1900L
    val mergeEndMs = 2480L
    val mergeProgress = ((sigElapsedMs - mergeStartMs).toFloat() / (mergeEndMs - mergeStartMs).toFloat())
        .coerceIn(0f, 1f)
    val mergeEase = 1f - (1f - mergeProgress) * (1f - mergeProgress) * (1f - mergeProgress)

    val masterSymbolProgress = ((sigElapsedMs - 2280L).toFloat() / 560L).coerceIn(0f, 1f)
    val masterEase = 1f - (1f - masterSymbolProgress) * (1f - masterSymbolProgress)

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val spawnX = w * 0.5f
            val spawnY = h - 20.dp.toPx()
            val sec = sigElapsedMs / 1000f

            val sigCenterX = w * 0.5f
            val sigCenterY = h * 0.48f

            // Ambient golden/cyan nebula behind signature stage
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x30FFD54F),
                        Color(0x1600E5FF),
                        Color.Transparent
                    ),
                    center = Offset(sigCenterX, sigCenterY),
                    radius = w * 0.56f
                ),
                radius = w * 0.56f,
                center = Offset(sigCenterX, sigCenterY)
            )

            // POWER OF THE AGENT SYMBOL: One giant luminous Cursor emblem behind "Fahim" after cursors merge!
            if (masterEase > 0.01f) {
                val pulse = 1f + 0.045f * sin(sec * 6.5f)
                val bgRadius = (w * 0.38f) * masterEase * pulse

                // Energy aura rings behind the cursor emblem
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CyberCyan.copy(alpha = 0.28f * masterEase),
                            Color(0x38FFD54F),
                            Color.Transparent
                        ),
                        center = Offset(sigCenterX, sigCenterY),
                        radius = bgRadius
                    ),
                    radius = bgRadius,
                    center = Offset(sigCenterX, sigCenterY)
                )
                drawCircle(
                    color = CyberCyan.copy(alpha = 0.34f * masterEase),
                    radius = bgRadius * 0.68f,
                    center = Offset(sigCenterX, sigCenterY),
                    style = Stroke(width = 1.6.dp.toPx())
                )
                drawCircle(
                    color = Color(0xFFFFD54F).copy(alpha = 0.26f * masterEase),
                    radius = bgRadius * 0.88f,
                    center = Offset(sigCenterX, sigCenterY),
                    style = Stroke(width = 1.1.dp.toPx())
                )

                // Heroic Giant Merged Cursor Symbol resting in the background behind "Fahim"
                val heroScale = density * (4.2f + 2.6f * masterEase) * pulse
                val heroDart = Path().apply {
                    moveTo(0f, -20f * heroScale * 0.45f)
                    lineTo(-14.5f * heroScale, -6.6f * heroScale)
                    lineTo(-9.8f * heroScale, 0f)
                    lineTo(-14.5f * heroScale, 6.6f * heroScale)
                    close()
                }
                val masterCentered = Path().apply {
                    // Symmetric hero cursor arrow centered around (0,0) pointing up-left / heroic diagonal
                    moveTo(18f * heroScale * 0.48f, -18f * heroScale * 0.48f)
                    lineTo(-19f * heroScale * 0.48f, -3f * heroScale * 0.48f)
                    lineTo(-4f * heroScale * 0.48f, 3.5f * heroScale * 0.48f)
                    lineTo(2.5f * heroScale * 0.48f, 19f * heroScale * 0.48f)
                    close()
                }
                translate(left = sigCenterX, top = sigCenterY - 4.dp.toPx()) {
                    drawPath(
                        masterCentered,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                CyberCyan.copy(alpha = 0.34f * masterEase),
                                Color(0xFFFFD54F).copy(alpha = 0.30f * masterEase),
                                CyberCoral.copy(alpha = 0.24f * masterEase)
                            )
                        )
                    )
                    drawPath(
                        masterCentered,
                        color = CyberCyan.copy(alpha = 0.72f * masterEase),
                        style = Stroke(
                            width = 2.4.dp.toPx(),
                            join = StrokeJoin.Round,
                            cap = StrokeCap.Round
                        )
                    )
                }
            }

            fun drawDartCursor(x: Float, y: Float, angleDeg: Float, color: Color, scaleMul: Float = 1f, alphaMul: Float = 1f) {
                if (alphaMul <= 0.02f) return
                val s = density * scaleMul
                val dart = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(-14.5f * s, -6.6f * s)
                    lineTo(-10.5f * s, 0f)
                    lineTo(-14.5f * s, 6.6f * s)
                    close()
                }
                translate(left = x + 1.5.dp.toPx(), top = y + 2.5.dp.toPx()) {
                    rotate(degrees = angleDeg, pivot = Offset.Zero) {
                        drawPath(dart, color = Color(0x55000000).copy(alpha = 0.35f * alphaMul))
                    }
                }
                translate(left = x, top = y) {
                    rotate(degrees = angleDeg, pivot = Offset.Zero) {
                        drawPath(dart, color = color.copy(alpha = alphaMul))
                        drawPath(
                            dart,
                            color = Color.White.copy(alpha = alphaMul),
                            style = Stroke(
                                width = 1.7.dp.toPx(),
                                join = StrokeJoin.Round,
                                cap = StrokeCap.Round
                            )
                        )
                    }
                }
            }

            // 1. "MADE BY" built by Cyan Twin Cursor Pair
            val madeByStyle = TextStyle(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = 6.sp
            )
            val madeByLayout = textMeasurer.measure(text = "MADE BY", style = madeByStyle)
            val madeByOriginX = (w - madeByLayout.size.width) / 2f
            val madeByOriginY = h * 0.33f

            val madeByReveal = (sigElapsedMs.toFloat() / 460f).coerceIn(0f, 1f)
            if (madeByReveal > 0.05f) {
                clipRect(
                    left = madeByOriginX - 4.dp.toPx(),
                    top = madeByOriginY - 4.dp.toPx(),
                    right = madeByOriginX + (madeByLayout.size.width + 8.dp.toPx()) * madeByReveal,
                    bottom = madeByOriginY + madeByLayout.size.height + 4.dp.toPx()
                ) {
                    drawText(
                        textLayoutResult = madeByLayout,
                        color = Color(0xFFE7C873),
                        topLeft = Offset(madeByOriginX, madeByOriginY)
                    )
                }
            }

            if (sigElapsedMs in 80L..900L) {
                val frameAlpha = if (sigElapsedMs < 650L) 0.7f else ((900L - sigElapsedMs) / 250f).coerceIn(0f, 0.7f)
                val pad = 8.dp.toPx()
                drawRect(
                    color = CyberCyan.copy(alpha = frameAlpha),
                    topLeft = Offset(madeByOriginX - pad, madeByOriginY - pad * 0.5f),
                    size = Size(madeByLayout.size.width + pad * 2, madeByLayout.size.height + pad),
                    style = Stroke(width = 1.1.dp.toPx())
                )
            }

            // Cyan Pair position -> converges to center behind Fahim during mergePhase
            val cyanPreMergeX = if (sigElapsedMs < 460L) {
                madeByOriginX + madeByLayout.size.width * madeByReveal
            } else {
                madeByOriginX - 24.dp.toPx() + cos(sec * 2.2f) * 10.dp.toPx()
            }
            val cyanPreMergeY = if (sigElapsedMs < 460L) {
                madeByOriginY + madeByLayout.size.height * 0.5f + sin(madeByReveal * PI.toFloat() * 4f) * 5.dp.toPx()
            } else {
                madeByOriginY + madeByLayout.size.height * 0.5f + sin(sec * 2.6f) * 8.dp.toPx()
            }
            val cyanArrive = (sigElapsedMs / 220f).coerceIn(0f, 1f)
            val cyanEase = 1f - (1f - cyanArrive) * (1f - cyanArrive)
            val cyanBaseX = spawnX + (cyanPreMergeX - spawnX) * cyanEase
            val cyanBaseY = spawnY + (cyanPreMergeY - spawnY) * cyanEase
            val cyanX = cyanBaseX + (sigCenterX - cyanBaseX) * mergeEase
            val cyanY = cyanBaseY + (sigCenterY - cyanBaseY) * mergeEase
            val cyanAlpha = (1f - mergeProgress * 0.9f).coerceIn(0f, 1f)
            val cyanAngle = Math.toDegrees(atan2((cyanY - spawnY).toDouble(), (cyanX - spawnX).toDouble())).toFloat()
            listOf(-12.dp.toPx(), 12.dp.toPx()).forEachIndexed { idx, ox ->
                val oy = if (idx == 0) -4.dp.toPx() else 4.dp.toPx()
                drawDartCursor(cyanX + ox * (1f - mergeEase), cyanY + oy * (1f - mergeEase), cyanAngle, CyberCyan, 0.95f, cyanAlpha)
            }

            // 2. "Fahim" signed box-free by Colored Gold Signature Cursor Pair (0.2s per letter)
            val signatureStyle = TextStyle(
                fontFamily = GreatVibesFontFamily,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Normal,
                fontSize = 86.sp,
                letterSpacing = 1.sp
            )
            val fullLayout = textMeasurer.measure(text = "Fahim", style = signatureStyle)
            val textOriginX = (w - fullLayout.size.width) / 2f
            val textOriginY = sigCenterY - fullLayout.size.height * 0.5f

            val woodGoldInkBrush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFECB3),
                    Color(0xFFD99B52),
                    Color(0xFF9C5E28),
                    Color(0xFFFFD54F)
                ),
                startY = textOriginY,
                endY = textOriginY + fullLayout.size.height
            )

            var activeSignTip = Offset(textOriginX, textOriginY + fullLayout.size.height * 0.55f)
            var activeSignHeading = -45f

            for (idx in letters.indices) {
                val letterStartMs = signStartMs + idx * LETTER_STEP_MS
                val letterProgress = ((sigElapsedMs - letterStartMs).toFloat() / LETTER_STEP_MS.toFloat())
                    .coerceIn(0f, 1f)
                if (letterProgress <= 0f) continue

                val charRect = fullLayout.getBoundingBox(idx)
                val glyphLeft = textOriginX + charRect.left - 8.dp.toPx()
                val glyphRight = textOriginX + charRect.right + 10.dp.toPx()
                val glyphTop = textOriginY + charRect.top
                val glyphBottom = textOriginY + charRect.bottom
                val revealRight = glyphLeft + (glyphRight - glyphLeft) * letterProgress

                if (letterProgress < 1f) {
                    val waveY = sin(letterProgress * PI.toFloat() * 2.5f) * 13.dp.toPx()
                    val slopeY = cos(letterProgress * PI.toFloat() * 2.5f) * 18f
                    activeSignTip = Offset(revealRight, (glyphTop + glyphBottom) * 0.52f + waveY)
                    activeSignHeading = (-140f + slopeY)
                }

                clipRect(
                    left = glyphLeft,
                    top = textOriginY - 12.dp.toPx(),
                    right = revealRight,
                    bottom = textOriginY + fullLayout.size.height + 12.dp.toPx()
                ) {
                    drawText(
                        textLayoutResult = fullLayout,
                        color = Color(0xBB05070E),
                        topLeft = Offset(textOriginX + 2.5.dp.toPx(), textOriginY + 3.5.dp.toPx())
                    )
                    drawText(
                        textLayoutResult = fullLayout,
                        brush = woodGoldInkBrush,
                        topLeft = Offset(textOriginX, textOriginY)
                    )
                }
            }

            val underlineY = textOriginY + fullLayout.size.height * 0.88f
            val swashPath = Path().apply {
                val startX = textOriginX - 10.dp.toPx()
                val endX = textOriginX + fullLayout.size.width + 16.dp.toPx()
                moveTo(startX, underlineY + 6.dp.toPx())
                cubicTo(
                    startX + (endX - startX) * 0.35f,
                    underlineY - 6.dp.toPx(),
                    startX + (endX - startX) * 0.68f,
                    underlineY + 12.dp.toPx(),
                    endX,
                    underlineY - 3.dp.toPx()
                )
            }

            val flourishProgress = ((sigElapsedMs - signLettersEndMs).toFloat() / flourishDurationMs.toFloat())
                .coerceIn(0f, 1f)
            if (flourishProgress > 0f) {
                val pathMeasure = PathMeasure()
                pathMeasure.setPath(swashPath, false)
                val swashLength = pathMeasure.length
                val partialSwash = Path()
                pathMeasure.getSegment(0f, swashLength * flourishProgress, partialSwash, true)

                drawPath(
                    path = partialSwash,
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF9C5E28), Color(0xFFFFD54F), Color(0xFFFFECB3))
                    ),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                if (flourishProgress < 1f) {
                    activeSignTip = pathMeasure.getPosition(swashLength * flourishProgress)
                    activeSignHeading = 12f
                }
            }

            // Shimmering golden particles
            particles.forEach { p ->
                val spawnMs = signStartMs + p.triggerIndex * LETTER_STEP_MS + 25L
                val lifeMs = sigElapsedMs - spawnMs
                if (lifeMs > 0L) {
                    val charBox = fullLayout.getBoundingBox(p.triggerIndex)
                    val originX = textOriginX + (charBox.left + charBox.right) * 0.5f +
                        (p.seedX - 0.5f) * 14.dp.toPx()
                    val originY = textOriginY + (charBox.top + charBox.bottom) * 0.5f +
                        (p.seedY - 0.5f) * 14.dp.toPx()

                    val ageSec = (lifeMs / 1000f).coerceIn(0f, 2.8f)
                    val px = originX + cos(p.angle) * p.speed * ageSec * 0.55f
                    val py = originY + sin(p.angle) * p.speed * ageSec * 0.35f - 32f * ageSec
                    val twinkle = 0.45f + 0.55f * sin(sec * 7.5f + p.phaseOffset * 12f)
                    val fadeOut = (1f - ageSec / 2.7f).coerceIn(0f, 1f)
                    val alpha = (twinkle * fadeOut).coerceIn(0f, 1f)

                    if (alpha > 0.02f) {
                        val r = p.radius.dp.toPx() * (0.65f + 0.4f * twinkle)
                        drawCircle(
                            color = Color(0xFFFFE082).copy(alpha = alpha * 0.92f),
                            radius = r,
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = alpha * 0.55f),
                            radius = r * 0.42f,
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // Colored Gold Signature Cursors -> after flourish, merge into the single background cursor symbol
            val goldFlyT = ((sigElapsedMs - 160L).toFloat() / 300f).coerceIn(0f, 1f)
            if (goldFlyT > 0f && mergeProgress < 0.95f) {
                val preMergeX: Float
                val preMergeY: Float
                val goldAngle: Float
                when {
                    sigElapsedMs < signStartMs -> {
                        val ease = 1f - (1f - goldFlyT) * (1f - goldFlyT)
                        preMergeX = spawnX + (textOriginX - spawnX) * ease
                        preMergeY = spawnY + (textOriginY + fullLayout.size.height * 0.5f - spawnY) * ease
                        goldAngle = Math.toDegrees(atan2((preMergeY - spawnY).toDouble(), (preMergeX - spawnX).toDouble())).toFloat()
                    }
                    sigElapsedMs <= flourishEndMs -> {
                        preMergeX = activeSignTip.x
                        preMergeY = activeSignTip.y
                        goldAngle = activeSignHeading
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color.White, Color(0xFFFFD54F), Color.Transparent),
                                center = Offset(preMergeX, preMergeY),
                                radius = 15.dp.toPx()
                            ),
                            radius = 15.dp.toPx(),
                            center = Offset(preMergeX, preMergeY)
                        )
                    }
                    else -> {
                        preMergeX = textOriginX + fullLayout.size.width + 24.dp.toPx()
                        preMergeY = underlineY - 8.dp.toPx()
                        goldAngle = -145f
                    }
                }

                val gx = preMergeX + (sigCenterX - preMergeX) * mergeEase
                val gy = preMergeY + (sigCenterY - preMergeY) * mergeEase
                val gAlpha = (1f - mergeProgress * 0.9f).coerceIn(0f, 1f)
                drawDartCursor(gx, gy, goldAngle, Color(0xFFFFD54F), 1.12f, gAlpha)
                drawDartCursor(
                    gx + 16.dp.toPx() * (1f - mergeEase),
                    gy + 8.dp.toPx() * (1f - mergeEase),
                    goldAngle,
                    CyberAmber,
                    1.0f,
                    gAlpha
                )
            }

            // 3. Bottom Credit Line written by Emerald Cursors (shows Fahim was written by the agent)
            val footerStyle = TextStyle(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            val footerText = if (mergeProgress > 0.65f) {
                "Written by Autonomous Agent • Power of the Agent"
            } else {
                "Signed by Autonomous Agent"
            }
            val footerLayout = textMeasurer.measure(text = footerText, style = footerStyle)
            val footerOriginX = (w - footerLayout.size.width) / 2f
            val footerOriginY = h * 0.65f

            val footerReveal = ((sigElapsedMs - footerStartMs).toFloat() / footerDurationMs.toFloat())
                .coerceIn(0f, 1f)
            if (footerReveal > 0f) {
                clipRect(
                    left = footerOriginX - 4.dp.toPx(),
                    top = footerOriginY - 4.dp.toPx(),
                    right = footerOriginX + (footerLayout.size.width + 8.dp.toPx()) * footerReveal,
                    bottom = footerOriginY + footerLayout.size.height + 4.dp.toPx()
                ) {
                    drawText(
                        textLayoutResult = footerLayout,
                        color = Color(0xFFEBD292),
                        topLeft = Offset(footerOriginX, footerOriginY)
                    )
                }

                if (mergeProgress < 0.95f) {
                    val emFly = ((sigElapsedMs - (footerStartMs - 220L)).toFloat() / 220f).coerceIn(0f, 1f)
                    val emPreX = footerOriginX + footerLayout.size.width * footerReveal
                    val emPreY = footerOriginY + footerLayout.size.height * 0.5f
                    val emBaseX = spawnX + (emPreX - spawnX) * emFly
                    val emBaseY = spawnY + (emPreY - spawnY) * emFly
                    val emX = emBaseX + (sigCenterX - emBaseX) * mergeEase
                    val emY = emBaseY + (sigCenterY - emBaseY) * mergeEase
                    val emAlpha = (1f - mergeProgress * 0.9f).coerceIn(0f, 1f)
                    val emAngle = Math.toDegrees(atan2((emY - spawnY).toDouble(), (emX - spawnX).toDouble())).toFloat()
                    listOf(-11.dp.toPx(), 11.dp.toPx()).forEachIndexed { idx, ox ->
                        val oy = if (idx == 0) -3.dp.toPx() else 3.dp.toPx()
                        drawDartCursor(emX + ox * (1f - mergeEase), emY + oy * (1f - mergeEase), emAngle, CyberEmerald, 0.92f, emAlpha)
                    }
                }
            }

            // 4. Coral Pair converging into center symbol
            val coralFly = ((sigElapsedMs - 850L).toFloat() / 360f).coerceIn(0f, 1f)
            if (coralFly > 0f && mergeProgress < 0.95f) {
                val coralPreX = w * 0.16f + sin(sec * 1.9f) * 14.dp.toPx()
                val coralPreY = h * 0.50f + cos(sec * 2.3f) * 18.dp.toPx()
                val cBaseX = spawnX + (coralPreX - spawnX) * coralFly
                val cBaseY = spawnY + (coralPreY - spawnY) * coralFly
                val cx = cBaseX + (sigCenterX - cBaseX) * mergeEase
                val cy = cBaseY + (sigCenterY - cBaseY) * mergeEase
                val cAlpha = (1f - mergeProgress * 0.9f).coerceIn(0f, 1f)
                val cAngle = Math.toDegrees(atan2((cy - spawnY).toDouble(), (cx - spawnX).toDouble())).toFloat()
                listOf(-11.dp.toPx(), 11.dp.toPx()).forEachIndexed { idx, ox ->
                    val oy = if (idx == 0) -4.dp.toPx() else 4.dp.toPx()
                    drawDartCursor(cx + ox * (1f - mergeEase), cy + oy * (1f - mergeEase), cAngle, CyberCoral, 0.92f, cAlpha)
                }
            }

            val badgeText = when {
                sigElapsedMs < signStartMs -> "WRITTEN BY AUTONOMOUS AGENT"
                sigElapsedMs <= flourishEndMs -> "AGENT CURSOR • SIGNING \"FAHIM\""
                sigElapsedMs < mergeEndMs -> "ALL CURSORS MERGING INTO ONE…"
                else -> "POWER OF THE AGENT • CURSOR EMBLEM"
            }
            val badgeStyle = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp
            )
            val badgeLayout = textMeasurer.measure(text = badgeText, style = badgeStyle)
            drawText(
                textLayoutResult = badgeLayout,
                color = CyberCyan.copy(alpha = 0.92f),
                topLeft = Offset((w - badgeLayout.size.width) / 2f, h * 0.14f)
            )
        }
    }
}
