package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.SwipeVertical
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.example.model.CursorInstance
import com.example.model.CursorTeamRole
import com.example.model.ScreenSnapshot
import com.example.model.TapRipple
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberCoral
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald

/**
 * Live Screen Preview viewport showing either the real captured Android screen bitmap +
 * detected Accessibility UI wireframe bounding boxes, or an interactive twin-cursor stage,
 * with compact rotated dart-chevron cursor arrows emerging from the bottom-middle edge.
 */
@Composable
fun LiveScreenPreviewViewport(
    snapshot: ScreenSnapshot?,
    cursors: List<CursorInstance>,
    ripples: List<TapRipple>,
    sandboxHits: Set<String>,
    hideArrows: Boolean = false,
    onPreviewTap: ((normX: Float, normY: Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val frameShape = RoundedCornerShape(24.dp)
        val primaryAccent = MaterialTheme.colorScheme.primary
        val secondaryAccent = MaterialTheme.colorScheme.secondary
        Box(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .clip(frameShape)
                .background(Color(0xFF0A1022))
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(
                        listOf(primaryAccent.copy(alpha = 0.78f), secondaryAccent.copy(alpha = 0.65f))
                    ),
                    shape = frameShape
                )
                .then(
                    if (onPreviewTap != null) {
                        Modifier.pointerInput(onPreviewTap) {
                            detectTapGestures { offset ->
                                if (size.width > 0 && size.height > 0) {
                                    val nx = ((offset.x / size.width.toFloat()) * 1000f).coerceIn(0f, 1000f)
                                    val ny = ((offset.y / size.height.toFloat()) * 1000f).coerceIn(0f, 1000f)
                                    onPreviewTap(nx, ny)
                                }
                            }
                        }
                    } else Modifier
                )
        ) {
            // Layer 1: Live screen bitmap OR interactive sandbox target stage
            val bmp = snapshot?.bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Live Android screen preview",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                SandboxTargetStage(
                    snapshot = snapshot,
                    sandboxHits = sandboxHits,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Layer 2: Figma-like blue selection wireframe bounding boxes on detected UI nodes
            if (snapshot != null && snapshot.nodes.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val blueWire = Color(0xFF2196F3)
                    snapshot.nodes.take(28).forEach { node ->
                        val l = (node.normLeft / 1000f) * size.width
                        val t = (node.normTop / 1000f) * size.height
                        val r = (node.normRight / 1000f) * size.width
                        val b = (node.normBottom / 1000f) * size.height
                        val wBox = (r - l).coerceAtLeast(2f)
                        val hBox = (b - t).coerceAtLeast(2f)
                        drawRect(
                            color = blueWire.copy(alpha = 0.65f),
                            topLeft = Offset(l, t),
                            size = Size(wBox, hBox),
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                        val handleSize = 3.dp.toPx()
                        listOf(
                            Offset(l, t),
                            Offset(r, t),
                            Offset(l, b),
                            Offset(r, b)
                        ).forEach { corner ->
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(corner.x - handleSize / 2f, corner.y - handleSize / 2f),
                                size = Size(handleSize, handleSize)
                            )
                            drawRect(
                                color = blueWire,
                                topLeft = Offset(corner.x - handleSize / 2f, corner.y - handleSize / 2f),
                                size = Size(handleSize, handleSize),
                                style = Stroke(width = 0.8.dp.toPx())
                            )
                        }
                    }
                }
            }

            // Layer 3: Synchronized Twin-Cursor Dart Arrows Canvas (hidden when hideArrows == true)
            if (!hideArrows) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val spawnX = w * 0.5f
                    val spawnY = h - 6.dp.toPx()

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CyberCyan.copy(alpha = if (cursors.isNotEmpty()) 0.48f else 0.18f),
                                Color.Transparent
                            ),
                            center = Offset(spawnX, spawnY),
                            radius = 40.dp.toPx()
                        ),
                        radius = 40.dp.toPx(),
                        center = Offset(spawnX, spawnY)
                    )

                    val now = System.currentTimeMillis()
                    ripples.forEach { ripple ->
                        val age = (now - ripple.createdAtMs).coerceIn(0L, 900L)
                        val t = age / 900f
                        val rx = (ripple.normX / 1000f) * w
                        val ry = (ripple.normY / 1000f) * h
                        drawCircle(
                            color = ripple.role.composeColor.copy(alpha = (1f - t) * 0.85f),
                            radius = (5.dp.toPx() + 20.dp.toPx() * t),
                            center = Offset(rx, ry),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    cursors.forEach { cursor ->
                        val cx = (cursor.normX / 1000f) * w
                        val cy = (cursor.normY / 1000f) * h
                        val scale = if (cursor.isTapping) 1.15f else 1f
                        val s = density * scale

                        val dart = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(-13.5f * s, -6.2f * s)
                            lineTo(-9.8f * s, 0f)
                            lineTo(-13.5f * s, 6.2f * s)
                            close()
                        }

                        translate(left = cx + 1.2.dp.toPx(), top = cy + 2.dp.toPx()) {
                            rotate(degrees = cursor.angleDeg, pivot = Offset.Zero) {
                                drawPath(dart, color = Color(0x44000000))
                            }
                        }

                        translate(left = cx, top = cy) {
                            rotate(degrees = cursor.angleDeg, pivot = Offset.Zero) {
                                drawPath(dart, color = cursor.role.composeColor)
                                drawPath(
                                    dart,
                                    color = Color.White,
                                    style = Stroke(
                                        width = 1.6.dp.toPx(),
                                        join = StrokeJoin.Round,
                                        cap = StrokeCap.Round
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Bottom-middle portal badge
            Surface(
                color = Color(0xCC0D1326),
                shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .border(
                        width = 1.dp,
                        color = CyberCyan.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                    )
            ) {
                Text(
                    text = when {
                        hideArrows -> "STEALTH MODE • ARROWS HIDDEN"
                        cursors.isNotEmpty() -> "BOTTOM-MIDDLE PORTAL • ${cursors.size} CURSORS ACTIVE"
                        else -> "SWARM SPAWN DOCK (BOTTOM-MIDDLE)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hideArrows) CyberAmber else CyberCyan,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SandboxTargetStage(
    snapshot: ScreenSnapshot?,
    sandboxHits: Set<String>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0C1328), Color(0xFF090E1D))
                )
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = snapshot?.packageName?.takeIf { it != "unknown" } ?: "Live Target Stage",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF9AA8CC),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (snapshot != null) CyberEmerald else CyberAmber)
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SandboxTargetTile(
                    label = "Tap Target",
                    role = CursorTeamRole.TAP,
                    isHit = "Tap Target" in sandboxHits,
                    icon = Icons.Default.TouchApp,
                    modifier = Modifier.weight(1f)
                )
                SandboxTargetTile(
                    label = "Reply Msg",
                    role = CursorTeamRole.REPLY,
                    isHit = "Reply Msg" in sandboxHits,
                    icon = Icons.AutoMirrored.Filled.Reply,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SandboxTargetTile(
                    label = "Scan Feed",
                    role = CursorTeamRole.SCROLL,
                    isHit = "Scan Feed" in sandboxHits,
                    icon = Icons.Default.SwipeVertical,
                    modifier = Modifier.weight(1f)
                )
                SandboxTargetTile(
                    label = "Call Desk",
                    role = CursorTeamRole.CALL,
                    isHit = "Call Desk" in sandboxHits,
                    icon = Icons.Default.Call,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun SandboxTargetTile(
    label: String,
    role: CursorTeamRole,
    isHit: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isHit) role.composeColor.copy(alpha = 0.22f) else Color(0xFF151E38),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(92.dp)
            .border(
                width = if (isHit) 1.5.dp else 1.dp,
                color = if (isHit) role.composeColor else role.composeColor.copy(alpha = 0.35f),
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = role.composeColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isHit) "${role.badgeTag} HIT" else role.badgeTag,
                style = MaterialTheme.typography.labelSmall,
                color = role.composeColor
            )
        }
    }
}
