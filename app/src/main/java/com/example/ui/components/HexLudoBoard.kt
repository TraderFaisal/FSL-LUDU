package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.*
import com.example.ui.theme.LudoOrange
import com.example.ui.theme.LudoPurple
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun LudoBoardTheme.colorFor(playerColor: PlayerColor): Color = when (playerColor) {
    PlayerColor.RED -> redAccent
    PlayerColor.GREEN -> greenAccent
    PlayerColor.YELLOW -> yellowAccent
    PlayerColor.BLUE -> blueAccent
    PlayerColor.PURPLE -> LudoPurple
    PlayerColor.ORANGE -> LudoOrange
}

private fun hexArmAngleRad(sector: Int): Double = ((sector * 60.0) - 150.0) * PI / 180.0

private fun hexCellCenter(
    sector: Int,
    lane: Int, // -1, 0, +1
    row: Int,  // 0..5 (0 nearest center, 5 outermost tip)
    cx: Float,
    cy: Float,
    boardRadius: Float
): Offset {
    val angle = hexArmAngleRad(sector)
    val ux = cos(angle).toFloat()
    val uy = sin(angle).toFloat()
    val vx = -sin(angle).toFloat()
    val vy = cos(angle).toFloat()

    val innerApothem = boardRadius * 0.23f
    val cellH = boardRadius * 0.115f
    val cellW = boardRadius * 0.088f

    val dist = innerApothem + (row + 0.5f) * cellH
    val lat = lane * cellW
    return Offset(cx + ux * dist + vx * lat, cy + uy * dist + vy * lat)
}

private fun hexTrackCoord(trackPos: Int): Triple<Int, Int, Int> {
    val pos = ((trackPos % 78) + 78) % 78
    val s = pos / 13
    val offset = pos % 13
    val nextS = (s + 1) % 6
    return when (offset) {
        0 -> Triple(s, 1, 4)
        1 -> Triple(s, 1, 3)
        2 -> Triple(s, 1, 2)
        3 -> Triple(s, 1, 1)
        4 -> Triple(s, 1, 0)
        5 -> Triple(nextS, -1, 0)
        6 -> Triple(nextS, -1, 1)
        7 -> Triple(nextS, -1, 2)
        8 -> Triple(nextS, -1, 3)
        9 -> Triple(nextS, -1, 4)
        10 -> Triple(nextS, -1, 5)
        11 -> Triple(nextS, 0, 5)
        else -> Triple(nextS, 1, 5)
    }
}

internal fun getHexTokenCenter(
    token: Token,
    cx: Float,
    cy: Float,
    boardRadius: Float
): Offset {
    val sector = token.color.hexSectorIndex
    return when (token.state) {
        TokenState.IN_BASE -> {
            val yardAngle = ((sector * 60.0) - 120.0) * PI / 180.0
            val yardCenter = Offset(
                cx + (boardRadius * 0.69f * cos(yardAngle)).toFloat(),
                cy + (boardRadius * 0.69f * sin(yardAngle)).toFloat()
            )
            val spread = boardRadius * 0.068f
            val dx = if (token.tokenIndex % 2 == 0) -spread else spread
            val dy = if (token.tokenIndex < 2) -spread else spread
            Offset(yardCenter.x + dx, yardCenter.y + dy)
        }
        TokenState.ON_TRACK -> {
            val pos = token.trackPositionForBoard(isSixPlayerBoard = true)
            val (s, lane, row) = hexTrackCoord(pos)
            hexCellCenter(s, lane, row, cx, cy, boardRadius)
        }
        TokenState.IN_HOME_PATH -> {
            val step = token.homePathStepForBoard(isSixPlayerBoard = true).coerceIn(0, 4)
            hexCellCenter(sector, 0, 4 - step, cx, cy, boardRadius)
        }
        TokenState.FINISHED -> {
            val angle = hexArmAngleRad(sector)
            Offset(
                cx + (boardRadius * 0.13f * cos(angle)).toFloat(),
                cy + (boardRadius * 0.13f * sin(angle)).toFloat()
            )
        }
    }
}

internal fun getHexPreviewCenter(
    color: PlayerColor,
    preview: MovePreviewInfo,
    cx: Float,
    cy: Float,
    boardRadius: Float
): Offset {
    val sector = color.hexSectorIndex
    return when (preview.targetState) {
        TokenState.ON_TRACK -> {
            val (s, lane, row) = hexTrackCoord(preview.targetTrackPos)
            hexCellCenter(s, lane, row, cx, cy, boardRadius)
        }
        TokenState.IN_HOME_PATH -> {
            val step = (preview.targetStep - 78).coerceIn(0, 4)
            hexCellCenter(sector, 0, 4 - step, cx, cy, boardRadius)
        }
        TokenState.FINISHED, TokenState.IN_BASE -> Offset(cx, cy)
    }
}

internal fun DrawScope.drawSixPlayerHexBoard(
    theme: LudoBoardTheme,
    players: List<Player>,
    currentTurnPlayerColor: PlayerColor?,
    selectableTokenIds: Set<Int>,
    tokenSkinName: String,
    movePreviews: Map<Int, MovePreviewInfo>,
    pulseScale: Float,
    pulseAlpha: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val boardRadius = size.width * 0.485f
    val innerApothem = boardRadius * 0.23f
    val cellH = boardRadius * 0.115f
    val cellW = boardRadius * 0.088f
    val tokenBaseRadius = boardRadius * 0.038f

    // 1. Surface Background
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(theme.boardSurfaceTop, theme.boardSurfaceBottom),
            center = Offset(cx, cy),
            radius = boardRadius * 1.1f
        ),
        size = size
    )

    // Subtle outer hex border ring
    drawCircle(
        color = theme.frameInnerBorder.copy(alpha = 0.22f),
        radius = boardRadius * 0.96f,
        center = Offset(cx, cy),
        style = Stroke(width = 2.5f)
    )

    // 2. 6 Wedge Home Yards
    val allSixColors = PlayerColor.entries
    allSixColors.forEachIndexed { sector, pColor ->
        val accent = theme.colorFor(pColor)
        val isActiveSeat = players.any { it.color == pColor }
        val yardAngle = ((sector * 60.0) - 120.0) * PI / 180.0
        val yardCenter = Offset(
            cx + (boardRadius * 0.69f * cos(yardAngle)).toFloat(),
            cy + (boardRadius * 0.69f * sin(yardAngle)).toFloat()
        )
        val yardR = boardRadius * 0.165f

        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = if (isActiveSeat) 0.9f else 0.35f), accent.copy(alpha = if (isActiveSeat) 0.65f else 0.2f)),
                center = yardCenter,
                radius = yardR
            ),
            radius = yardR,
            center = yardCenter
        )
        drawCircle(
            color = theme.yardInnerColor,
            radius = yardR * 0.78f,
            center = yardCenter
        )
        drawCircle(
            color = accent,
            radius = yardR,
            center = yardCenter,
            style = Stroke(width = 2.5f)
        )

        // 4 token slots
        val spread = boardRadius * 0.068f
        listOf(
            Offset(-spread, -spread),
            Offset(spread, -spread),
            Offset(-spread, spread),
            Offset(spread, spread)
        ).forEach { off ->
            val sc = yardCenter + off
            drawCircle(color = accent.copy(alpha = 0.22f), radius = tokenBaseRadius * 1.1f, center = sc)
            drawCircle(color = accent.copy(alpha = 0.75f), radius = tokenBaseRadius * 1.1f, center = sc, style = Stroke(1.8f))
        }
    }

    // 3. 6 Radial Arms (each 3 lanes x 6 rows)
    allSixColors.forEachIndexed { sector, pColor ->
        val angle = hexArmAngleRad(sector)
        val ux = cos(angle).toFloat()
        val uy = sin(angle).toFloat()
        val vx = -sin(angle).toFloat()
        val vy = cos(angle).toFloat()
        val armColor = theme.colorFor(pColor)

        for (row in 0..5) {
            for (lane in -1..1) {
                val d0 = innerApothem + row * cellH
                val d1 = innerApothem + (row + 1) * cellH
                val l0 = (lane - 0.5f) * cellW
                val l1 = (lane + 0.5f) * cellW

                val p1 = Offset(cx + ux * d0 + vx * l0, cy + uy * d0 + vy * l0)
                val p2 = Offset(cx + ux * d0 + vx * l1, cy + uy * d0 + vy * l1)
                val p3 = Offset(cx + ux * d1 + vx * l1, cy + uy * d1 + vy * l1)
                val p4 = Offset(cx + ux * d1 + vx * l0, cy + uy * d1 + vy * l0)

                val path = Path().apply {
                    moveTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    lineTo(p3.x, p3.y)
                    lineTo(p4.x, p4.y)
                    close()
                }

                val isStartTile = (lane == 1 && row == 4)
                val isStarSafe = (lane == -1 && row == 3)
                val isHomeCol = (lane == 0 && row in 0..4)

                val fill = when {
                    isStartTile -> armColor
                    isHomeCol -> armColor.copy(alpha = 0.85f)
                    isStarSafe -> theme.safeSpotBgColor
                    (row + lane) % 2 == 0 -> theme.trackTileColor
                    else -> theme.trackTileAltColor
                }

                drawPath(path, fill)
                drawPath(path, theme.trackGridLineColor, style = Stroke(width = 1.1f))

                if (isStartTile || isStarSafe) {
                    val cellCenter = hexCellCenter(sector, lane, row, cx, cy, boardRadius)
                    drawSafeSpotEmblem(
                        style = theme.safeSpotStyle,
                        center = cellCenter,
                        radius = cellW * 0.34f,
                        color = if (isStartTile) Color.White.copy(alpha = 0.9f) else theme.safeSpotTint
                    )
                }
            }
        }
    }

    // 4. Central Hexagon Finish Zone (6 colored triangles)
    val hexVertR = innerApothem / cos(30.0 * PI / 180.0).toFloat()
    val hexVertices = (0 until 6).map { i ->
        val a = ((i * 60.0) - 180.0) * PI / 180.0
        Offset(cx + (hexVertR * cos(a)).toFloat(), cy + (hexVertR * sin(a)).toFloat())
    }
    allSixColors.forEachIndexed { sector, pColor ->
        val v1 = hexVertices[sector]
        val v2 = hexVertices[(sector + 1) % 6]
        val tri = Path().apply {
            moveTo(cx, cy)
            lineTo(v1.x, v1.y)
            lineTo(v2.x, v2.y)
            close()
        }
        drawPath(tri, theme.colorFor(pColor).copy(alpha = 0.9f))
        drawPath(tri, theme.frameInnerBorder.copy(alpha = 0.6f), style = Stroke(1.5f))
    }

    drawCircle(color = theme.centerBgColor, radius = innerApothem * 0.45f, center = Offset(cx, cy))
    drawCircle(color = theme.centerAccentColor, radius = innerApothem * 0.45f, center = Offset(cx, cy), style = Stroke(2.2f))
    drawSafeSpotEmblem(
        style = SafeSpotStyle.CROWN,
        center = Offset(cx, cy),
        radius = innerApothem * 0.25f,
        color = theme.centerAccentColor
    )

    // 5. Move Preview Target Rings
    if (movePreviews.isNotEmpty() && currentTurnPlayerColor != null) {
        movePreviews.values.forEach { preview ->
            val targetCenter = getHexPreviewCenter(currentTurnPlayerColor, preview, cx, cy, boardRadius)
            val ringColor = when {
                preview.willCapture -> Color(0xFFF43F5E)
                preview.willFinish -> Color(0xFFFBBF24)
                preview.willReachSafe -> Color(0xFF10B981)
                else -> theme.frameInnerBorder
            }
            drawCircle(
                color = ringColor.copy(alpha = 0.25f * pulseAlpha),
                radius = cellW * 0.48f,
                center = targetCenter
            )
            drawCircle(
                color = ringColor.copy(alpha = pulseAlpha),
                radius = cellW * 0.40f * (0.92f + 0.08f * pulseScale),
                center = targetCenter,
                style = Stroke(width = 2.6f)
            )
        }
    }

    // 6. Tokens grouped by approximate cell coordinate
    val allTokens = players.flatMap { it.tokens }
    val grouped = allTokens.groupBy { token ->
        val pos = getHexTokenCenter(token, cx, cy, boardRadius)
        Pair((pos.x / 6f).toInt(), (pos.y / 6f).toInt())
    }

    grouped.values.forEach { cellTokens ->
        val count = cellTokens.size
        cellTokens.forEachIndexed { idx, token ->
            val baseCenter = getHexTokenCenter(token, cx, cy, boardRadius)
            val offsetDelta = if (count == 1) Offset.Zero else {
                val spread = tokenBaseRadius * 0.45f
                when (idx % 4) {
                    0 -> Offset(-spread, -spread)
                    1 -> Offset(spread, -spread)
                    2 -> Offset(-spread, spread)
                    else -> Offset(spread, spread)
                }
            }
            val isSelectable = (token.color == currentTurnPlayerColor) && selectableTokenIds.contains(token.id)
            val radius = if (count > 1) tokenBaseRadius * 0.85f else tokenBaseRadius * 1.05f
            drawBoardTokenPiece(
                center = baseCenter + offsetDelta,
                radius = radius,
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
