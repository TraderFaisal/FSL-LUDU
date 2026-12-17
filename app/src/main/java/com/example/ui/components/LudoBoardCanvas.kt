package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.*

@Composable
fun LudoBoardCanvas(
    players: List<Player>,
    currentTurnPlayerColor: PlayerColor?,
    selectableTokenIds: Set<Int>,
    onTokenSelected: (Int) -> Unit,
    boardThemeName: String = "Classic",
    tokenSkinName: String = "Royal Crown",
    movePreviews: Map<Int, MovePreviewInfo> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val theme = remember(boardThemeName) { BoardThemeCatalog.resolve(boardThemeName) }
    val isSixPlayerBoard = remember(players) {
        players.size > 4 || players.any { it.color == PlayerColor.PURPLE || it.color == PlayerColor.ORANGE }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "boardPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    var boardSizePx by remember { mutableFloatStateOf(0f) }

    val frameShape = if (theme.isReferenceClassic) RoundedCornerShape(2.dp) else RoundedCornerShape(22.dp)
    val innerShape = if (theme.isReferenceClassic) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .then(
                if (theme.isReferenceClassic) {
                    Modifier
                        .shadow(16.dp, frameShape, spotColor = Color.Black.copy(alpha = 0.55f))
                        .clip(frameShape)
                        .background(Color(0xFF0A2244))
                        .border(1.5.dp, Color(0xFF0A2244), frameShape)
                        .padding(0.dp)
                } else {
                    Modifier
                        .shadow(20.dp, frameShape, spotColor = theme.frameInnerBorder.copy(alpha = 0.45f))
                        .clip(frameShape)
                        .background(
                            Brush.linearGradient(
                                listOf(theme.frameOuterColor, theme.boardSurfaceBottom)
                            )
                        )
                        .border(3.dp, theme.frameInnerBorder.copy(alpha = 0.75f), frameShape)
                        .padding(6.dp)
                }
            )
            .testTag("ludo_board_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(innerShape)
                .pointerInput(players, selectableTokenIds, currentTurnPlayerColor, isSixPlayerBoard) {
                    detectTapGestures { tapOffset ->
                        if (boardSizePx <= 0f || currentTurnPlayerColor == null || selectableTokenIds.isEmpty()) return@detectTapGestures
                        val activePlayer = players.firstOrNull { it.color == currentTurnPlayerColor } ?: return@detectTapGestures

                        if (isSixPlayerBoard) {
                            val cx = boardSizePx / 2f
                            val cy = boardSizePx / 2f
                            val boardRadius = boardSizePx * 0.485f
                            val hitRadius = boardRadius * 0.088f
                            for (token in activePlayer.tokens) {
                                if (selectableTokenIds.contains(token.id)) {
                                    val center = getHexTokenCenter(token, cx, cy, boardRadius)
                                    if ((tapOffset - center).getDistance() <= hitRadius) {
                                        onTokenSelected(token.id)
                                        break
                                    }
                                }
                            }
                        } else {
                            val cellSize = boardSizePx / 15f
                            for (token in activePlayer.tokens) {
                                if (selectableTokenIds.contains(token.id)) {
                                    val (row, col) = getTokenGridCoordinate(token)
                                    val tokenCenter = Offset((col + 0.5f) * cellSize, (row + 0.5f) * cellSize)
                                    if ((tapOffset - tokenCenter).getDistance() <= cellSize * 0.95f) {
                                        onTokenSelected(token.id)
                                        break
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            boardSizePx = size.width

            if (isSixPlayerBoard) {
                drawSixPlayerHexBoard(
                    theme = theme,
                    players = players,
                    currentTurnPlayerColor = currentTurnPlayerColor,
                    selectableTokenIds = selectableTokenIds,
                    tokenSkinName = tokenSkinName,
                    movePreviews = movePreviews,
                    pulseScale = pulseScale,
                    pulseAlpha = pulseAlpha
                )
            } else {
                val cellSize = size.width / 15f

                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(theme.boardSurfaceTop, theme.boardSurfaceBottom)
                    ),
                    size = size
                )

                drawThemedHomeBase(0, 0, theme.redAccent, theme, cellSize)
                drawThemedHomeBase(0, 9, theme.greenAccent, theme, cellSize)
                drawThemedHomeBase(9, 9, theme.yellowAccent, theme, cellSize)
                drawThemedHomeBase(9, 0, theme.blueAccent, theme, cellSize)

                drawThemedTrackGrid(cellSize, theme)
                drawThemedCenterHome(cellSize, theme)

                // Player names inside the 4 corner yard borders matching reference positions & orientations
                drawYardPlayerLabels(
                    players = players,
                    currentTurnPlayerColor = currentTurnPlayerColor,
                    cellSize = cellSize,
                    isClassicRef = theme.isReferenceClassic
                )

                if (movePreviews.isNotEmpty() && currentTurnPlayerColor != null) {
                    movePreviews.values.forEach { preview ->
                        val (tRow, tCol) = getPreviewGridCoordinate(currentTurnPlayerColor, preview)
                        val targetCenter = Offset((tCol + 0.5f) * cellSize, (tRow + 0.5f) * cellSize)
                        val ringColor = when {
                            preview.willCapture -> Color(0xFFF43F5E)
                            preview.willFinish -> Color(0xFFFBBF24)
                            preview.willReachSafe -> Color(0xFF10B981)
                            else -> theme.frameInnerBorder
                        }
                        drawCircle(
                            color = ringColor.copy(alpha = 0.25f * pulseAlpha),
                            radius = cellSize * 0.44f,
                            center = targetCenter
                        )
                        drawCircle(
                            color = ringColor.copy(alpha = pulseAlpha),
                            radius = cellSize * 0.36f * (0.92f + 0.08f * pulseScale),
                            center = targetCenter,
                            style = Stroke(width = 2.8f)
                        )
                    }
                }

                val allTokens = players.flatMap { it.tokens }
                val grouped = allTokens.groupBy { token ->
                    getTokenGridCoordinate(token)
                }

                grouped.forEach { (coord, cellTokens) ->
                    val (row, col) = coord
                    val baseCenter = Offset((col + 0.5f) * cellSize, (row + 0.5f) * cellSize)
                    val count = cellTokens.size

                    cellTokens.forEachIndexed { idx, token ->
                        val offsetDelta = if (count == 1) Offset.Zero else {
                            val spread = cellSize * 0.16f
                            when (idx % 4) {
                                0 -> Offset(-spread, -spread)
                                1 -> Offset(spread, -spread)
                                2 -> Offset(-spread, spread)
                                else -> Offset(spread, spread)
                            }
                        }

                        val isSelectable = (token.color == currentTurnPlayerColor) && selectableTokenIds.contains(token.id)
                        val tokenRadius = if (count > 1) {
                            cellSize * 0.28f
                        } else if (token.state == TokenState.IN_BASE) {
                            cellSize * 0.44f
                        } else {
                            cellSize * 0.39f
                        }

                        drawBoardTokenPiece(
                            center = baseCenter + offsetDelta,
                            radius = tokenRadius,
                            token = token,
                            theme = theme,
                            tokenSkinName = tokenSkinName,
                            isSelectable = isSelectable,
                            pulseScale = pulseScale,
                            pulseAlpha = pulseAlpha
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawYardPlayerLabels(
    players: List<Player>,
    currentTurnPlayerColor: PlayerColor?,
    cellSize: Float,
    isClassicRef: Boolean
) {
    val labelSlots = listOf(
        // Bottom-Left Blue: upright along bottom margin
        Triple(PlayerColor.BLUE, Offset(3f * cellSize, 14.48f * cellSize), 0f),
        // Top-Left Red: rotated +90 deg along left vertical margin
        Triple(PlayerColor.RED, Offset(0.52f * cellSize, 3f * cellSize), 90f),
        // Top-Right Green: rotated 180 deg along top margin
        Triple(PlayerColor.GREEN, Offset(12f * cellSize, 0.52f * cellSize), 180f),
        // Bottom-Right Yellow: rotated -90 deg along right vertical margin
        Triple(PlayerColor.YELLOW, Offset(14.48f * cellSize, 12f * cellSize), -90f)
    )

    val textSizePx = cellSize * 0.52f
    val maxLabelWidth = cellSize * 4.4f

    val strokePaint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        textSize = textSizePx
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        style = Paint.Style.STROKE
        strokeWidth = (cellSize * 0.12f).coerceAtLeast(3f)
        strokeJoin = Paint.Join.ROUND
        color = android.graphics.Color.argb(225, 10, 15, 28)
    }

    val fillPaint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        textSize = textSizePx
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        style = Paint.Style.FILL
    }

    labelSlots.forEach { (color, pivot, degrees) ->
        val player = players.firstOrNull { it.color == color } ?: return@forEach
        var label = player.name.trim()
        if (label.isEmpty()) label = color.title
        while (label.length > 3 && fillPaint.measureText(label) > maxLabelWidth) {
            label = label.dropLast(2) + "…"
        }

        val isTurn = currentTurnPlayerColor == color
        fillPaint.color = if (isTurn && !isClassicRef) {
            android.graphics.Color.rgb(254, 240, 138)
        } else {
            android.graphics.Color.WHITE
        }

        val fm = fillPaint.fontMetrics
        val baselineOffset = -(fm.ascent + fm.descent) / 2f

        withTransform({
            rotate(degrees = degrees, pivot = pivot)
        }) {
            drawContext.canvas.nativeCanvas.drawText(label, pivot.x, pivot.y + baselineOffset, strokePaint)
            drawContext.canvas.nativeCanvas.drawText(label, pivot.x, pivot.y + baselineOffset, fillPaint)
        }
    }
}

/**
 * Shared 3D glossy star puck used on the board AND inside the corner player docks.
 */
internal fun DrawScope.drawGlossyStarTokenPuck(
    center: Offset,
    radius: Float,
    baseColor: Color,
    outerRimColor: Color = Color(0xFFF1F5F9),
    withShadow: Boolean = true
) {
    val lightColor = baseColor.copy(
        red = (baseColor.red + 0.28f).coerceAtMost(1f),
        green = (baseColor.green + 0.28f).coerceAtMost(1f),
        blue = (baseColor.blue + 0.28f).coerceAtMost(1f)
    )
    val deepColor = baseColor.copy(
        red = (baseColor.red * 0.68f).coerceIn(0f, 1f),
        green = (baseColor.green * 0.68f).coerceIn(0f, 1f),
        blue = (baseColor.blue * 0.68f).coerceIn(0f, 1f)
    )

    if (withShadow) {
        drawCircle(
            color = Color.Black.copy(alpha = 0.42f),
            radius = radius * 1.03f,
            center = Offset(center.x, center.y + radius * 0.16f)
        )
    }

    // Crisp outer specular rim
    drawCircle(
        brush = Brush.verticalGradient(
            listOf(Color.White, outerRimColor, Color(0xFF94A3B8))
        ),
        radius = radius,
        center = center
    )

    // Colored 3D puck dome
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(lightColor, baseColor, deepColor),
            center = Offset(center.x - radius * 0.26f, center.y - radius * 0.28f),
            radius = radius * 1.28f
        ),
        radius = radius * 0.87f,
        center = center
    )

    // White inner bevel ring (signature Ludo King star token ring)
    drawCircle(
        color = Color.White.copy(alpha = 0.92f),
        radius = radius * 0.68f,
        center = center,
        style = Stroke(width = (radius * 0.14f).coerceAtLeast(1.8f))
    )

    // Inner colored medallion disc
    drawCircle(
        brush = Brush.verticalGradient(
            listOf(baseColor, deepColor)
        ),
        radius = radius * 0.61f,
        center = center
    )

    // Crisp white 5-point star emblem
    drawFivePointStar(
        center = center,
        radius = radius * 0.47f,
        color = Color.White
    )
}

internal fun DrawScope.drawBoardTokenPiece(
    center: Offset,
    radius: Float,
    token: Token,
    theme: LudoBoardTheme,
    tokenSkinName: String,
    isSelectable: Boolean,
    pulseScale: Float,
    pulseAlpha: Float
) {
    val baseColor = theme.colorFor(token.color)

    if (token.isShielded) {
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = 0.25f),
            radius = radius * 1.48f,
            center = center
        )
        drawCircle(
            color = Color(0xFF38BDF8),
            radius = radius * 1.38f,
            center = center,
            style = Stroke(width = 3f)
        )
    }

    if (isSelectable) {
        drawCircle(
            color = Color.White.copy(alpha = pulseAlpha),
            radius = radius * pulseScale * 1.24f,
            center = center,
            style = Stroke(width = 3.2f)
        )
    }

    when {
        tokenSkinName.contains("Shadow", ignoreCase = true) ||
            tokenSkinName.contains("Tornado", ignoreCase = true) -> {
            drawShadowTornadoToken(
                center = center,
                radius = radius * 1.04f,
                baseColor = baseColor,
                withShadow = true
            )
        }
        tokenSkinName.contains("Cosmic", ignoreCase = true) -> {
            drawGlossyStarTokenPuck(
                center = center,
                radius = radius,
                baseColor = baseColor,
                outerRimColor = Color(0xFF38BDF8)
            )
            drawCircle(Color.White.copy(alpha = 0.85f), radius = radius * 0.34f, center = center, style = Stroke(2f))
        }
        tokenSkinName.contains("Knight", ignoreCase = true) -> {
            drawGlossyStarTokenPuck(
                center = center,
                radius = radius,
                baseColor = baseColor,
                outerRimColor = Color(0xFFE2E8F0)
            )
            val shield = Path().apply {
                moveTo(center.x - radius * 0.32f, center.y - radius * 0.28f)
                lineTo(center.x + radius * 0.32f, center.y - radius * 0.28f)
                lineTo(center.x + radius * 0.28f, center.y + radius * 0.12f)
                lineTo(center.x, center.y + radius * 0.38f)
                lineTo(center.x - radius * 0.28f, center.y + radius * 0.12f)
                close()
            }
            drawPath(shield, Color.White.copy(alpha = 0.9f))
        }
        else -> {
            val rim = if (theme.isReferenceClassic) Color(0xFFF8FAFC) else Color(0xFFFEF08A)
            drawGlossyStarTokenPuck(
                center = center,
                radius = radius,
                baseColor = baseColor,
                outerRimColor = rim
            )
        }
    }
}

/**
 * Premium Shadow Tornado / Ninja Umbrella Top token inspired by the user's reference artwork:
 * fluted conical bamboo hat + glowing eyes in dark hood + spiraling metallic tornado tail.
 */
internal fun DrawScope.drawShadowTornadoToken(
    center: Offset,
    radius: Float,
    baseColor: Color,
    withShadow: Boolean = true
) {
    val cx = center.x
    val cy = center.y

    val highlightColor = baseColor.copy(
        red = (baseColor.red + 0.42f).coerceAtMost(1f),
        green = (baseColor.green + 0.42f).coerceAtMost(1f),
        blue = (baseColor.blue + 0.48f).coerceAtMost(1f)
    )
    val midBrightColor = baseColor.copy(
        red = (baseColor.red + 0.20f).coerceAtMost(1f),
        green = (baseColor.green + 0.20f).coerceAtMost(1f),
        blue = (baseColor.blue + 0.25f).coerceAtMost(1f)
    )
    val deepShadow = baseColor.copy(
        red = (baseColor.red * 0.40f).coerceIn(0f, 1f),
        green = (baseColor.green * 0.40f).coerceIn(0f, 1f),
        blue = (baseColor.blue * 0.45f).coerceIn(0f, 1f)
    )
    val outlineDark = Color(0xFF060913)
    val outlineStroke = (radius * 0.085f).coerceAtLeast(1.2f)

    // 1. Subtle ground drop shadow under the spinning tip
    if (withShadow) {
        drawOval(
            color = Color.Black.copy(alpha = 0.35f),
            topLeft = Offset(cx - radius * 0.45f, cy + radius * 0.92f),
            size = Size(radius * 0.90f, radius * 0.24f)
        )
    }

    // 2. Spiral Tornado Conical Body (from hood bottom down to sharp tip)
    val coneTopY = cy - radius * 0.22f
    val coneTipY = cy + radius * 1.06f
    val coneHeight = coneTipY - coneTopY
    val coneTopHalfW = radius * 0.62f

    // Dark backing silhouette for crisp outer border
    val fullCone = Path().apply {
        moveTo(cx - coneTopHalfW, coneTopY)
        lineTo(cx + coneTopHalfW, coneTopY)
        quadraticTo(cx + coneTopHalfW * 0.45f, cy + radius * 0.56f, cx, coneTipY)
        quadraticTo(cx - coneTopHalfW * 0.45f, cy + radius * 0.56f, cx - coneTopHalfW, coneTopY)
        close()
    }
    drawPath(fullCone, color = outlineDark)

    // 5 diagonal spiral tornado coils layered from bottom tip up to hood
    val tiers = 5
    for (i in (tiers - 1) downTo 0) {
        val tTop = i / tiers.toFloat()
        val tBot = (i + 1) / tiers.toFloat()

        val yLTop = coneTopY + coneHeight * (tTop * 0.88f)
        val yRTop = coneTopY + coneHeight * ((tTop + 0.14f).coerceAtMost(1f) * 0.92f)
        val yLBot = coneTopY + coneHeight * (tBot * 0.92f)
        val yRBot = coneTopY + coneHeight * ((tBot + 0.14f).coerceAtMost(1f) * 0.96f)

        val wTop = coneTopHalfW * (1f - tTop * 0.88f)
        val wBot = coneTopHalfW * (1f - tBot * 0.96f)

        val coilPath = Path().apply {
            moveTo(cx - wTop, yLTop)
            quadraticTo(cx, yLTop + radius * 0.08f, cx + wTop, yRTop)
            if (i == tiers - 1) {
                lineTo(cx, coneTipY)
            } else {
                lineTo(cx + wBot, yRBot)
                quadraticTo(cx, yLBot + radius * 0.10f, cx - wBot, yLBot)
            }
            close()
        }

        drawPath(
            path = coilPath,
            brush = Brush.horizontalGradient(
                colors = listOf(midBrightColor, highlightColor, baseColor, deepShadow),
                startX = cx - wTop.coerceAtLeast(4f),
                endX = cx + wTop.coerceAtLeast(4f)
            )
        )
        drawPath(
            path = coilPath,
            color = outlineDark,
            style = Stroke(width = outlineStroke * 0.82f)
        )
    }

    // 3. Dark Shadow Hood & Fierce Glowing White Eyes
    val hoodTop = cy - radius * 0.34f
    val hoodH = radius * 0.34f
    val hoodW = radius * 1.18f
    drawOval(
        color = Color(0xFF05070E),
        topLeft = Offset(cx - hoodW / 2f, hoodTop),
        size = Size(hoodW, hoodH)
    )

    // Left slanted eye
    val leftEye = Path().apply {
        moveTo(cx - radius * 0.36f, cy - radius * 0.21f)
        quadraticTo(cx - radius * 0.20f, cy - radius * 0.19f, cx - radius * 0.11f, cy - radius * 0.11f)
        quadraticTo(cx - radius * 0.26f, cy - radius * 0.08f, cx - radius * 0.36f, cy - radius * 0.21f)
        close()
    }
    // Right slanted eye
    val rightEye = Path().apply {
        moveTo(cx + radius * 0.36f, cy - radius * 0.21f)
        quadraticTo(cx + radius * 0.20f, cy - radius * 0.19f, cx + radius * 0.11f, cy - radius * 0.11f)
        quadraticTo(cx + radius * 0.26f, cy - radius * 0.08f, cx + radius * 0.36f, cy - radius * 0.21f)
        close()
    }
    drawPath(leftEye, color = Color.White)
    drawPath(rightEye, color = Color.White)

    // 4. Conical Fluted Umbrella / Ninja Hat
    val apex = Offset(cx, cy - radius * 0.94f)
    val brimY = cy - radius * 0.20f
    val hatHalfW = radius * 1.04f
    val scallops = 6

    val hatPath = Path().apply {
        moveTo(apex.x, apex.y)
        lineTo(cx - hatHalfW, brimY)
        val stepW = (hatHalfW * 2f) / scallops
        for (s in 0 until scallops) {
            val sx = (cx - hatHalfW) + s * stepW
            val ex = sx + stepW
            val midX = (sx + ex) / 2f
            quadraticTo(midX, brimY + radius * 0.07f, ex, brimY)
        }
        close()
    }

    drawPath(
        path = hatPath,
        brush = Brush.horizontalGradient(
            colors = listOf(midBrightColor, highlightColor, baseColor, deepShadow),
            startX = cx - hatHalfW,
            endX = cx + hatHalfW
        )
    )

    // Radiating umbrella pleats from apex to brim
    val ribStep = (hatHalfW * 2f) / scallops
    for (s in 1 until scallops) {
        val bx = (cx - hatHalfW) + s * ribStep
        val isLeftLit = s <= scallops / 2
        drawLine(
            color = if (isLeftLit) highlightColor.copy(alpha = 0.78f) else deepShadow.copy(alpha = 0.9f),
            start = apex,
            end = Offset(bx, brimY + radius * 0.01f),
            strokeWidth = (radius * 0.055f).coerceAtLeast(1f)
        )
    }

    drawPath(
        path = hatPath,
        color = outlineDark,
        style = Stroke(width = outlineStroke)
    )

    // 5. Top Finial Sphere
    val finialCenter = Offset(cx, apex.y - radius * 0.04f)
    val finialR = radius * 0.125f
    drawCircle(color = outlineDark, radius = finialR + outlineStroke * 0.6f, center = finialCenter)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(highlightColor, baseColor, deepShadow),
            center = Offset(finialCenter.x - finialR * 0.3f, finialCenter.y - finialR * 0.3f),
            radius = finialR * 1.3f
        ),
        radius = finialR,
        center = finialCenter
    )
}

private fun getPreviewGridCoordinate(color: PlayerColor, preview: MovePreviewInfo): Pair<Float, Float> {
    return when (preview.targetState) {
        TokenState.ON_TRACK -> {
            val pos = preview.targetTrackPos.coerceIn(0, 51)
            val (r, c) = TRACK_COORDS[pos]
            r.toFloat() to c.toFloat()
        }
        TokenState.IN_HOME_PATH -> {
            val step = (preview.targetStep - 52).coerceIn(0, 4)
            val (r, c) = getHomePathCoord(color, step)
            r.toFloat() to c.toFloat()
        }
        TokenState.FINISHED, TokenState.IN_BASE -> 7f to 7f
    }
}

private fun DrawScope.drawThemedHomeBase(
    startRow: Int,
    startCol: Int,
    accentColor: Color,
    theme: LudoBoardTheme,
    cellSize: Float
) {
    val topLeft = Offset(startCol * cellSize, startRow * cellSize)
    val yardSize = cellSize * 6f

    if (theme.isReferenceClassic) {
        drawRect(
            color = accentColor,
            topLeft = topLeft,
            size = Size(yardSize, yardSize)
        )
        drawRect(
            color = theme.trackGridLineColor,
            topLeft = topLeft,
            size = Size(yardSize, yardSize),
            style = Stroke(width = 1.1f)
        )

        val innerPadding = cellSize * 1.05f
        val innerTopLeft = Offset(topLeft.x + innerPadding, topLeft.y + innerPadding)
        val innerSize = yardSize - innerPadding * 2f

        drawRect(
            color = theme.yardInnerColor,
            topLeft = innerTopLeft,
            size = Size(innerSize, innerSize)
        )
        drawRect(
            color = Color(0xFF475569).copy(alpha = 0.65f),
            topLeft = innerTopLeft,
            size = Size(innerSize, innerSize),
            style = Stroke(width = 1.2f)
        )

        val slotOffsets = listOf(
            Offset(0.27f, 0.27f),
            Offset(0.73f, 0.27f),
            Offset(0.27f, 0.73f),
            Offset(0.73f, 0.73f)
        )
        slotOffsets.forEach { rel ->
            val slotCenter = Offset(
                innerTopLeft.x + innerSize * rel.x,
                innerTopLeft.y + innerSize * rel.y
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.14f),
                radius = cellSize * 0.48f,
                center = slotCenter
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.50f),
                radius = cellSize * 0.48f,
                center = slotCenter,
                style = Stroke(width = 1.5f)
            )
        }
    } else {
        drawRect(
            brush = Brush.linearGradient(
                listOf(accentColor, accentColor.copy(alpha = 0.78f)),
                start = topLeft,
                end = Offset(topLeft.x + yardSize, topLeft.y + yardSize)
            ),
            topLeft = topLeft,
            size = Size(yardSize, yardSize)
        )

        drawThemeYardPattern(theme, topLeft, yardSize, Color.White)

        val innerPadding = cellSize * 1.05f
        val innerTopLeft = Offset(topLeft.x + innerPadding, topLeft.y + innerPadding)
        val innerSize = yardSize - innerPadding * 2f

        drawRoundRect(
            color = theme.yardInnerColor,
            topLeft = innerTopLeft,
            size = Size(innerSize, innerSize),
            cornerRadius = CornerRadius(cellSize * 0.40f, cellSize * 0.40f)
        )
        drawRoundRect(
            color = accentColor.copy(alpha = 0.55f),
            topLeft = innerTopLeft,
            size = Size(innerSize, innerSize),
            cornerRadius = CornerRadius(cellSize * 0.40f, cellSize * 0.40f),
            style = Stroke(width = 2.5f)
        )

        drawThemeYardPattern(theme, innerTopLeft, innerSize, accentColor)

        val slotOffsets = listOf(
            Offset(0.27f, 0.27f),
            Offset(0.73f, 0.27f),
            Offset(0.27f, 0.73f),
            Offset(0.73f, 0.73f)
        )
        slotOffsets.forEach { rel ->
            val slotCenter = Offset(
                innerTopLeft.x + innerSize * rel.x,
                innerTopLeft.y + innerSize * rel.y
            )
            drawCircle(color = accentColor.copy(alpha = 0.20f), radius = cellSize * 0.48f, center = slotCenter)
            drawCircle(color = accentColor.copy(alpha = 0.65f), radius = cellSize * 0.48f, center = slotCenter, style = Stroke(width = 2.2f))
        }
    }
}

private fun DrawScope.drawThemedTrackGrid(cellSize: Float, theme: LudoBoardTheme) {
    for (r in 0..14) {
        for (c in 0..14) {
            val inTopLeft = r < 6 && c < 6
            val inTopRight = r < 6 && c > 8
            val inBottomLeft = r > 8 && c < 6
            val inBottomRight = r > 8 && c > 8
            val inCenter = r in 6..8 && c in 6..8

            if (inTopLeft || inTopRight || inBottomLeft || inBottomRight || inCenter) continue

            val topLeft = Offset(c * cellSize, r * cellSize)
            val isAlt = (r + c) % 2 == 0
            var bgColor = if (isAlt) theme.trackTileColor else theme.trackTileAltColor
            var isSafeSpot = false
            var isStartTile = false

            when {
                r == 6 && c == 1 -> { bgColor = theme.redAccent; isStartTile = true }
                r == 1 && c == 8 -> { bgColor = theme.greenAccent; isStartTile = true }
                r == 8 && c == 13 -> { bgColor = theme.yellowAccent; isStartTile = true }
                r == 13 && c == 6 -> { bgColor = theme.blueAccent; isStartTile = true }

                r == 7 && c in 1..5 -> bgColor = if (theme.isReferenceClassic) theme.redAccent else theme.redAccent.copy(alpha = 0.85f)
                c == 7 && r in 1..5 -> bgColor = if (theme.isReferenceClassic) theme.greenAccent else theme.greenAccent.copy(alpha = 0.85f)
                r == 7 && c in 9..13 -> bgColor = if (theme.isReferenceClassic) theme.yellowAccent else theme.yellowAccent.copy(alpha = 0.85f)
                c == 7 && r in 9..13 -> bgColor = if (theme.isReferenceClassic) theme.blueAccent else theme.blueAccent.copy(alpha = 0.85f)

                (r == 2 && c == 6) || (r == 6 && c == 12) || (r == 12 && c == 8) || (r == 8 && c == 2) -> {
                    bgColor = theme.safeSpotBgColor
                    isSafeSpot = true
                }
            }

            drawRect(color = bgColor, topLeft = topLeft, size = Size(cellSize, cellSize))
            drawRect(color = theme.trackGridLineColor, topLeft = topLeft, size = Size(cellSize, cellSize), style = Stroke(width = 1.1f))

            val cellCenter = Offset(topLeft.x + cellSize / 2f, topLeft.y + cellSize / 2f)

            // Outer middle entry arrows pointing into each home path
            when {
                r == 7 && c == 0 -> drawTrackEntryArrow(cellCenter, cellSize * 0.28f, 0f, theme.redAccent)
                r == 0 && c == 7 -> drawTrackEntryArrow(cellCenter, cellSize * 0.28f, 90f, theme.greenAccent)
                r == 7 && c == 14 -> drawTrackEntryArrow(cellCenter, cellSize * 0.28f, 180f, theme.yellowAccent)
                r == 14 && c == 7 -> drawTrackEntryArrow(cellCenter, cellSize * 0.28f, 270f, theme.blueAccent)
            }

            if (isSafeSpot) {
                if (theme.isReferenceClassic) {
                    drawOutlinedFivePointStar(
                        center = cellCenter,
                        radius = cellSize * 0.36f,
                        strokeColor = Color(0xFF475569),
                        strokeWidth = (cellSize * 0.055f).coerceAtLeast(1.8f)
                    )
                } else {
                    drawSafeSpotEmblem(
                        style = theme.safeSpotStyle,
                        center = cellCenter,
                        radius = cellSize * 0.30f,
                        color = theme.safeSpotTint
                    )
                }
            } else if (isStartTile && !theme.isReferenceClassic) {
                drawSafeSpotEmblem(
                    style = theme.safeSpotStyle,
                    center = cellCenter,
                    radius = cellSize * 0.30f,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

private fun DrawScope.drawThemedCenterHome(cellSize: Float, theme: LudoBoardTheme) {
    val startX = 6f * cellSize
    val startY = 6f * cellSize
    val homeSize = 3f * cellSize
    val center = Offset(startX + homeSize / 2f, startY + homeSize / 2f)

    drawRect(color = theme.centerBgColor, topLeft = Offset(startX, startY), size = Size(homeSize, homeSize))

    val triangles = listOf(
        Pair(theme.redAccent, listOf(Offset(startX, startY), Offset(startX, startY + homeSize), center)),
        Pair(theme.greenAccent, listOf(Offset(startX, startY), Offset(startX + homeSize, startY), center)),
        Pair(theme.yellowAccent, listOf(Offset(startX + homeSize, startY), Offset(startX + homeSize, startY + homeSize), center)),
        Pair(theme.blueAccent, listOf(Offset(startX, startY + homeSize), Offset(startX + homeSize, startY + homeSize), center))
    )

    triangles.forEach { (col, pts) ->
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            lineTo(pts[1].x, pts[1].y)
            lineTo(pts[2].x, pts[2].y)
            close()
        }
        drawPath(path = path, color = if (theme.isReferenceClassic) col else col.copy(alpha = 0.88f))
        drawPath(
            path = path,
            color = if (theme.isReferenceClassic) Color(0xFF475569) else theme.frameInnerBorder.copy(alpha = 0.5f),
            style = Stroke(width = 1.4f)
        )
    }

    if (!theme.isReferenceClassic) {
        drawCircle(color = theme.centerBgColor, radius = cellSize * 0.44f, center = center)
        drawCircle(color = theme.centerAccentColor, radius = cellSize * 0.44f, center = center, style = Stroke(width = 2.5f))
        drawSafeSpotEmblem(
            style = SafeSpotStyle.CROWN,
            center = center,
            radius = cellSize * 0.25f,
            color = theme.centerAccentColor
        )
    }
}

private fun getTokenGridCoordinate(token: Token): Pair<Float, Float> {
    return when (token.state) {
        TokenState.IN_BASE -> {
            val baseRow = when (token.color) {
                PlayerColor.RED, PlayerColor.GREEN -> 0f
                else -> 9f
            }
            val baseCol = when (token.color) {
                PlayerColor.RED, PlayerColor.BLUE -> 0f
                else -> 9f
            }
            // Centered within innerPadding=1.05, innerSize=3.90, slots at 0.27 & 0.73 -> 2.103 & 3.897 (-0.5f grid center offset)
            when (token.tokenIndex) {
                0 -> Pair(baseRow + 1.603f, baseCol + 1.603f)
                1 -> Pair(baseRow + 1.603f, baseCol + 3.397f)
                2 -> Pair(baseRow + 3.397f, baseCol + 1.603f)
                else -> Pair(baseRow + 3.397f, baseCol + 3.397f)
            }
        }
        TokenState.ON_TRACK -> {
            val pos = token.trackPosition.coerceIn(0, 51)
            val (r, c) = TRACK_COORDS[pos]
            Pair(r.toFloat(), c.toFloat())
        }
        TokenState.IN_HOME_PATH -> {
            val step = token.homePathStep.coerceIn(0, 4)
            val (r, c) = getHomePathCoord(token.color, step)
            Pair(r.toFloat(), c.toFloat())
        }
        TokenState.FINISHED -> {
            when (token.color) {
                PlayerColor.RED -> Pair(7f, 6.45f)
                PlayerColor.GREEN -> Pair(6.45f, 7f)
                PlayerColor.YELLOW -> Pair(7f, 7.55f)
                else -> Pair(7.55f, 7f)
            }
        }
    }
}

private val TRACK_COORDS = listOf(
    Pair(6, 1), Pair(6, 2), Pair(6, 3), Pair(6, 4), Pair(6, 5),
    Pair(5, 6), Pair(4, 6), Pair(3, 6), Pair(2, 6), Pair(1, 6), Pair(0, 6),
    Pair(0, 7),
    Pair(0, 8), Pair(1, 8), Pair(2, 8), Pair(3, 8), Pair(4, 8), Pair(5, 8),
    Pair(6, 9), Pair(6, 10), Pair(6, 11), Pair(6, 12), Pair(6, 13), Pair(6, 14),
    Pair(7, 14),
    Pair(8, 14), Pair(8, 13), Pair(8, 12), Pair(8, 11), Pair(8, 10), Pair(8, 9),
    Pair(9, 8), Pair(10, 8), Pair(11, 8), Pair(12, 8), Pair(13, 8), Pair(14, 8),
    Pair(14, 7),
    Pair(14, 6), Pair(13, 6), Pair(12, 6), Pair(11, 6), Pair(10, 6), Pair(9, 6),
    Pair(8, 5), Pair(8, 4), Pair(8, 3), Pair(8, 2), Pair(8, 1), Pair(8, 0),
    Pair(7, 0),
    Pair(6, 0)
)

private fun getHomePathCoord(color: PlayerColor, step: Int): Pair<Int, Int> {
    val s = step.coerceIn(0, 4)
    return when (color) {
        PlayerColor.RED -> Pair(7, 1 + s)
        PlayerColor.GREEN -> Pair(1 + s, 7)
        PlayerColor.YELLOW -> Pair(7, 13 - s)
        else -> Pair(13 - s, 7)
    }
}
