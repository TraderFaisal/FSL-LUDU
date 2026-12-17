package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.SnakeLudoEngine
import com.example.model.SnakeLudoLadder
import com.example.model.SnakeLudoPlayer
import com.example.model.SnakeLudoSnake
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun SnakeLudoBoardCanvas(
    players: List<SnakeLudoPlayer>,
    currentTurnPlayerId: String?,
    ladders: List<SnakeLudoLadder>,
    snakes: List<SnakeLudoSnake>,
    activeHighlightLadder: SnakeLudoLadder?,
    activeHighlightSnake: SnakeLudoSnake?,
    tokenSkinName: String,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "snakeBoardAnim")
    val highlightPulse by inf.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(450, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "hlPulse"
    )

    val tilePalette = remember {
        listOf(
            Color(0xFFFFFBEB), // Cream
            Color(0xFFBAE6FD), // Sky
            Color(0xFFFDE68A), // Soft Gold
            Color(0xFFBBF7D0), // Mint
            Color(0xFFFECDD3)  // Coral Rose
        )
    }

    val numPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val badgePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .shadow(14.dp, RoundedCornerShape(14.dp), spotColor = Color.Black)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFFDE047), Color(0xFFD97706))))
            .border(3.dp, Color(0xFFFEF08A), RoundedCornerShape(14.dp))
            .padding(5.dp)
            .testTag("snake_ludo_board_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
        ) {
            val cellSize = size.width / 10f

            // 1. Draw 10x10 Zig-Zag Tiles (1 bottom-left -> 100 top-left)
            for (row in 0..9) {
                for (col in 0..9) {
                    val square = SnakeLudoEngine.gridToSquare(row, col)
                    val topLeft = Offset(col * cellSize, row * cellSize)
                    val tileColor = when (square) {
                        100 -> Color(0xFFFACC15)
                        1 -> Color(0xFF86EFAC)
                        else -> tilePalette[(row * 3 + col) % tilePalette.size]
                    }

                    drawRect(color = tileColor, topLeft = topLeft, size = Size(cellSize, cellSize))
                    drawRect(
                        color = Color(0xFF0F172A).copy(alpha = 0.25f),
                        topLeft = topLeft,
                        size = Size(cellSize, cellSize),
                        style = Stroke(width = 1.4f)
                    )

                    numPaint.color = if (square == 100) 0xFF78350F.toInt() else 0xFF1E293B.toInt()
                    numPaint.textSize = cellSize * 0.27f
                    drawContext.canvas.nativeCanvas.drawText(
                        "$square",
                        topLeft.x + cellSize * 0.10f,
                        topLeft.y + cellSize * 0.30f,
                        numPaint
                    )

                    if (square == 100) {
                        badgePaint.color = 0xFFB45309.toInt()
                        badgePaint.textSize = cellSize * 0.22f
                        drawContext.canvas.nativeCanvas.drawText(
                            "WIN",
                            topLeft.x + cellSize * 0.50f,
                            topLeft.y + cellSize * 0.78f,
                            badgePaint
                        )
                    } else if (square == 1) {
                        badgePaint.color = 0xFF166534.toInt()
                        badgePaint.textSize = cellSize * 0.20f
                        drawContext.canvas.nativeCanvas.drawText(
                            "START",
                            topLeft.x + cellSize * 0.50f,
                            topLeft.y + cellSize * 0.80f,
                            badgePaint
                        )
                    }
                }
            }

            fun squareCenter(square: Int): Offset {
                val (r, c) = SnakeLudoEngine.squareToGrid(square)
                return Offset(c * cellSize + cellSize / 2f, r * cellSize + cellSize / 2f)
            }

            // 2. Draw Wooden / Golden 3D Ladders
            ladders.forEach { ladder ->
                val start = squareCenter(ladder.bottom)
                val end = squareCenter(ladder.top)
                val isLit = activeHighlightLadder == ladder
                drawCanvasLadder(
                    start = start,
                    end = end,
                    cellSize = cellSize,
                    isHighlighted = isLit,
                    pulse = highlightPulse
                )
            }

            // 3. Draw Curved Colorful Snakes with Eyes & Forked Tongues
            snakes.forEachIndexed { idx, snake ->
                val headCenter = squareCenter(snake.head)
                val tailCenter = squareCenter(snake.tail)
                val isLit = activeHighlightSnake == snake
                drawCanvasSnake(
                    head = headCenter,
                    tail = tailCenter,
                    snake = snake,
                    cellSize = cellSize,
                    curveDir = if (idx % 2 == 0) 1f else -1f,
                    isHighlighted = isLit,
                    pulse = highlightPulse
                )
            }

            // 4. Draw Player Tokens grouped by Square so overlapping players stay visible
            val grouped = players.filter { it.position >= 1 }.groupBy { it.position }
            val isTornado = tokenSkinName.contains("Shadow", ignoreCase = true) ||
                tokenSkinName.contains("Tornado", ignoreCase = true)

            grouped.forEach { (sq, sqPlayers) ->
                val center = squareCenter(sq)
                val offsets = when (sqPlayers.size) {
                    1 -> listOf(Offset.Zero)
                    2 -> listOf(Offset(-cellSize * 0.18f, 0f), Offset(cellSize * 0.18f, 0f))
                    3 -> listOf(
                        Offset(0f, -cellSize * 0.17f),
                        Offset(-cellSize * 0.18f, cellSize * 0.15f),
                        Offset(cellSize * 0.18f, cellSize * 0.15f)
                    )
                    else -> listOf(
                        Offset(-cellSize * 0.18f, -cellSize * 0.16f),
                        Offset(cellSize * 0.18f, -cellSize * 0.16f),
                        Offset(-cellSize * 0.18f, cellSize * 0.16f),
                        Offset(cellSize * 0.18f, cellSize * 0.16f)
                    )
                }
                val tokenRadius = if (sqPlayers.size == 1) cellSize * 0.34f else cellSize * 0.24f

                sqPlayers.forEachIndexed { i, p ->
                    val pt = center + offsets[i]
                    val isCurrent = p.id == currentTurnPlayerId
                    if (isCurrent) {
                        drawCircle(
                            color = Color(0xFFFACC15).copy(alpha = 0.55f * highlightPulse),
                            radius = tokenRadius * 1.45f,
                            center = pt
                        )
                    }
                    if (isTornado) {
                        drawShadowTornadoToken(
                            center = pt,
                            radius = tokenRadius,
                            baseColor = p.color.primaryColor,
                            withShadow = true
                        )
                    } else {
                        drawGlossyStarTokenPuck(
                            center = pt,
                            radius = tokenRadius,
                            baseColor = p.color.primaryColor,
                            outerRimColor = Color.White,
                            withShadow = true
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCanvasLadder(
    start: Offset,
    end: Offset,
    cellSize: Float,
    isHighlighted: Boolean,
    pulse: Float
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val halfWidth = cellSize * 0.22f

    val s1 = Offset(start.x + nx * halfWidth, start.y + ny * halfWidth)
    val e1 = Offset(end.x + nx * halfWidth, end.y + ny * halfWidth)
    val s2 = Offset(start.x - nx * halfWidth, start.y - ny * halfWidth)
    val e2 = Offset(end.x - nx * halfWidth, end.y - ny * halfWidth)

    val railWidth = (cellSize * 0.11f).coerceAtLeast(3.5f)
    val rungWidth = (cellSize * 0.085f).coerceAtLeast(2.5f)
    val railColor = if (isHighlighted) Color(0xFFFDE047) else Color(0xFFB45309)
    val rungColor = if (isHighlighted) Color(0xFFFEF08A) else Color(0xFFD97706)

    // Drop shadow
    drawLine(Color.Black.copy(alpha = 0.22f), s1 + Offset(2f, 3f), e1 + Offset(2f, 3f), strokeWidth = railWidth, cap = StrokeCap.Round)
    drawLine(Color.Black.copy(alpha = 0.22f), s2 + Offset(2f, 3f), e2 + Offset(2f, 3f), strokeWidth = railWidth, cap = StrokeCap.Round)

    // Rungs
    val numRungs = (len / (cellSize * 0.55f)).toInt().coerceIn(3, 12)
    for (i in 1 until numRungs) {
        val t = i.toFloat() / numRungs.toFloat()
        val r1 = Offset(s1.x + (e1.x - s1.x) * t, s1.y + (e1.y - s1.y) * t)
        val r2 = Offset(s2.x + (e2.x - s2.x) * t, s2.y + (e2.y - s2.y) * t)
        drawLine(rungColor, r1, r2, strokeWidth = rungWidth, cap = StrokeCap.Round)
    }

    // Side rails
    drawLine(railColor, s1, e1, strokeWidth = railWidth, cap = StrokeCap.Round)
    drawLine(railColor, s2, e2, strokeWidth = railWidth, cap = StrokeCap.Round)

    if (isHighlighted) {
        drawLine(
            Color(0xFFFEF08A).copy(alpha = 0.55f * pulse),
            start,
            end,
            strokeWidth = cellSize * 0.6f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCanvasSnake(
    head: Offset,
    tail: Offset,
    snake: SnakeLudoSnake,
    cellSize: Float,
    curveDir: Float,
    isHighlighted: Boolean,
    pulse: Float
) {
    val dx = tail.x - head.x
    val dy = tail.y - head.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val amp = (cellSize * 0.85f).coerceAtMost(len * 0.28f) * curveDir

    val cp1 = Offset(head.x + dx * 0.30f + nx * amp, head.y + dy * 0.30f + ny * amp)
    val cp2 = Offset(head.x + dx * 0.70f - nx * amp, head.y + dy * 0.70f - ny * amp)

    val path = Path().apply {
        moveTo(head.x, head.y)
        cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, tail.x, tail.y)
    }

    val bodyColor = Color(snake.bodyColorHex)
    val stripeColor = Color(snake.stripeColorHex)
    val bodyStroke = (cellSize * 0.28f).coerceAtLeast(7f)

    // Soft shadow
    drawPath(path, Color.Black.copy(alpha = 0.25f), style = Stroke(width = bodyStroke + 3f, cap = StrokeCap.Round))
    if (isHighlighted) {
        drawPath(path, Color(0xFFFCA5A5).copy(alpha = 0.65f * pulse), style = Stroke(width = bodyStroke + 10f, cap = StrokeCap.Round))
    }

    // Main outer body
    drawPath(path, bodyColor, style = Stroke(width = bodyStroke, cap = StrokeCap.Round))
    // Inner dashed stripe effect
    drawPath(
        path,
        stripeColor.copy(alpha = 0.85f),
        style = Stroke(
            width = bodyStroke * 0.42f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(cellSize * 0.18f, cellSize * 0.22f), 0f)
        )
    )

    // Expressive Snake Head
    val headR = cellSize * 0.25f
    drawCircle(bodyColor, radius = headR, center = head)
    drawCircle(Color(0xFF0F172A), radius = headR, center = head, style = Stroke(1.8f))

    // Eyes
    drawCircle(Color.White, radius = headR * 0.30f, center = Offset(head.x - headR * 0.35f, head.y - headR * 0.25f))
    drawCircle(Color.White, radius = headR * 0.30f, center = Offset(head.x + headR * 0.35f, head.y - headR * 0.25f))
    drawCircle(Color.Black, radius = headR * 0.15f, center = Offset(head.x - headR * 0.35f, head.y - headR * 0.25f))
    drawCircle(Color.Black, radius = headR * 0.15f, center = Offset(head.x + headR * 0.35f, head.y - headR * 0.25f))

    // Forked crimson tongue
    val tBase = Offset(head.x, head.y - headR * 0.88f)
    val tMid = Offset(head.x, head.y - headR * 1.42f)
    drawLine(Color(0xFFEF4444), tBase, tMid, strokeWidth = 2.2f, cap = StrokeCap.Round)
    drawLine(Color(0xFFEF4444), tMid, Offset(tMid.x - headR * 0.28f, tMid.y - headR * 0.25f), strokeWidth = 2f, cap = StrokeCap.Round)
    drawLine(Color(0xFFEF4444), tMid, Offset(tMid.x + headR * 0.28f, tMid.y - headR * 0.25f), strokeWidth = 2f, cap = StrokeCap.Round)
}
