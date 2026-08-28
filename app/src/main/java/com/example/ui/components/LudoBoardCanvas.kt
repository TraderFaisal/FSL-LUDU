package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.*
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Standard 15x15 Ludo Board Grid Coordinates
 */
object BoardGridCoordinates {
    // 52-step track coordinates (col, row) on 15x15 grid (0-indexed)
    val TRACK_CELLS: List<Pair<Int, Int>> = listOf(
        // Red start (bottom-left area ascending)
        Pair(6, 13), // 0 (Red Start Safe)
        Pair(6, 12), // 1
        Pair(6, 11), // 2
        Pair(6, 10), // 3
        Pair(6, 9),  // 4
        // Turn left into green horizontal arm
        Pair(5, 8),  // 5
        Pair(4, 8),  // 6
        Pair(3, 8),  // 7
        Pair(2, 8),  // 8 (Safe Star)
        Pair(1, 8),  // 9
        Pair(0, 8),  // 10
        Pair(0, 7),  // 11 (Green turn)
        Pair(0, 6),  // 12
        // Green start (top-left moving right)
        Pair(1, 6),  // 13 (Green Start Safe)
        Pair(2, 6),  // 14
        Pair(3, 6),  // 15
        Pair(4, 6),  // 16
        Pair(5, 6),  // 17
        // Turn up into yellow vertical arm
        Pair(6, 5),  // 18
        Pair(6, 4),  // 19
        Pair(6, 3),  // 20
        Pair(6, 2),  // 21 (Safe Star)
        Pair(6, 1),  // 22
        Pair(6, 0),  // 23
        Pair(7, 0),  // 24 (Yellow turn)
        Pair(8, 0),  // 25
        // Yellow start (top-right moving down)
        Pair(8, 1),  // 26 (Yellow Start Safe)
        Pair(8, 2),  // 27
        Pair(8, 3),  // 28
        Pair(8, 4),  // 29
        Pair(8, 5),  // 30
        // Turn right into blue horizontal arm
        Pair(9, 6),  // 31
        Pair(10, 6), // 32
        Pair(11, 6), // 33
        Pair(12, 6), // 34 (Safe Star)
        Pair(13, 6), // 35
        Pair(14, 6), // 36
        Pair(14, 7), // 37 (Blue turn)
        Pair(14, 8), // 38
        // Blue start (bottom-right moving left)
        Pair(13, 8), // 39 (Blue Start Safe)
        Pair(12, 8), // 40
        Pair(11, 8), // 41
        Pair(10, 8), // 42
        Pair(9, 8),  // 43
        // Turn down into red vertical arm
        Pair(8, 9),  // 44
        Pair(8, 10), // 45
        Pair(8, 11), // 46
        Pair(8, 12), // 47 (Safe Star)
        Pair(8, 13), // 48
        Pair(8, 14), // 49
        Pair(7, 14), // 50 (Red turn)
        Pair(6, 14)  // 51
    )

    // 5-step Home Columns for each color
    val HOME_PATHS: Map<PlayerColor, List<Pair<Int, Int>>> = mapOf(
        PlayerColor.RED to listOf(Pair(7, 13), Pair(7, 12), Pair(7, 11), Pair(7, 10), Pair(7, 9)),
        PlayerColor.GREEN to listOf(Pair(1, 7), Pair(2, 7), Pair(3, 7), Pair(4, 7), Pair(5, 7)),
        PlayerColor.YELLOW to listOf(Pair(7, 1), Pair(7, 2), Pair(7, 3), Pair(7, 4), Pair(7, 5)),
        PlayerColor.BLUE to listOf(Pair(13, 7), Pair(12, 7), Pair(11, 7), Pair(10, 7), Pair(9, 7))
    )

    // Yard base positions (4 token slots in each 6x6 corner)
    val BASE_POSITIONS: Map<PlayerColor, List<Pair<Float, Float>>> = mapOf(
        PlayerColor.RED to listOf(Pair(1.8f, 10.8f), Pair(3.8f, 10.8f), Pair(1.8f, 12.8f), Pair(3.8f, 12.8f)),
        PlayerColor.GREEN to listOf(Pair(1.8f, 1.8f), Pair(3.8f, 1.8f), Pair(1.8f, 3.8f), Pair(3.8f, 3.8f)),
        PlayerColor.YELLOW to listOf(Pair(10.8f, 1.8f), Pair(12.8f, 1.8f), Pair(10.8f, 3.8f), Pair(12.8f, 3.8f)),
        PlayerColor.BLUE to listOf(Pair(10.8f, 10.8f), Pair(12.8f, 10.8f), Pair(10.8f, 12.8f), Pair(12.8f, 12.8f))
    )
}

@Composable
fun LudoBoardCanvas(
    players: List<Player>,
    selectableTokenIds: Set<Int>,
    activePlayerColor: PlayerColor,
    onTokenClicked: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // Pulse animation for selectable tokens
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tokenPulse"
    )

    Surface(
        modifier = modifier
            .aspectRatio(1f)
            .fillMaxWidth()
            .testTag("ludo_board_canvas"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0B1120),
        shadowElevation = 14.dp,
        border = androidx.compose.foundation.BorderStroke(2.dp, Color.White.copy(alpha = 0.15f))
    ) {
        var tokenLocations by remember { mutableStateOf<List<Triple<Int, Offset, Float>>>(emptyList()) }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp)
                .pointerInput(selectableTokenIds, tokenLocations) {
                    detectTapGestures { tapOffset ->
                        // Check if tap hit any selectable token
                        for ((tokenId, center, radius) in tokenLocations) {
                            if (selectableTokenIds.contains(tokenId)) {
                                val distance = (tapOffset - center).getDistance()
                                if (distance <= radius * 1.6f) {
                                    onTokenClicked(tokenId)
                                    break
                                }
                            }
                        }
                    }
                }
        ) {
            val boardSize = size.minDimension
            val cellSize = boardSize / 15f

            // 1. Draw Background Grid & Board Outline
            drawRect(color = Color(0xFF0F172A), size = Size(boardSize, boardSize))

            // 2. Draw 4 Corner Home Bases (6x6 cells each)
            drawHomeBase(PlayerColor.GREEN, 0f, 0f, cellSize * 6)
            drawHomeBase(PlayerColor.YELLOW, cellSize * 9, 0f, cellSize * 6)
            drawHomeBase(PlayerColor.RED, 0f, cellSize * 9, cellSize * 6)
            drawHomeBase(PlayerColor.BLUE, cellSize * 9, cellSize * 9, cellSize * 6)

            // 3. Draw Track Cells (White/Dark tiles + Safe Spots + Colored Start cells)
            drawTrackGrid(cellSize)

            // 4. Draw Center Winning Triangle
            drawCenterTriangle(cellSize)

            // 5. Draw Home Path Cells
            drawHomePaths(cellSize)

            // 6. Draw Player Tokens & Collect Tappable Bounds
            val newLocations = mutableListOf<Triple<Int, Offset, Float>>()

            for (player in players) {
                val isPlayerTurn = (player.color == activePlayerColor)
                for (token in player.tokens) {
                    val isSelectable = isPlayerTurn && selectableTokenIds.contains(token.id)
                    val tokenRadius = cellSize * 0.42f * (if (isSelectable) pulseScale else 1f)

                    val centerOffset = calculateTokenCenter(token, cellSize)
                    drawLudoToken(token, centerOffset, tokenRadius, isSelectable)

                    if (isSelectable) {
                        newLocations.add(Triple(token.id, centerOffset, tokenRadius))
                    }
                }
            }

            tokenLocations = newLocations
        }
    }
}

private fun DrawScope.drawHomeBase(color: PlayerColor, left: Float, top: Float, size: Float) {
    val yardColor = when (color) {
        PlayerColor.RED -> LudoRed
        PlayerColor.GREEN -> LudoGreen
        PlayerColor.YELLOW -> LudoYellow
        PlayerColor.BLUE -> LudoBlue
    }

    // Outer colored square
    drawRoundRect(
        color = yardColor,
        topLeft = Offset(left, top),
        size = Size(size, size),
        cornerRadius = CornerRadius(14f, 14f)
    )

    // Inner dark circle yard
    val innerSize = size * 0.72f
    val innerOffset = Offset(left + (size - innerSize) / 2f, top + (size - innerSize) / 2f)
    drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = innerOffset,
        size = Size(innerSize, innerSize),
        cornerRadius = CornerRadius(14f, 14f)
    )

    // 4 Token Seat Circles
    val slotRadius = size * 0.12f
    val slotOffsets = listOf(
        Offset(innerOffset.x + innerSize * 0.28f, innerOffset.y + innerSize * 0.28f),
        Offset(innerOffset.x + innerSize * 0.72f, innerOffset.y + innerSize * 0.28f),
        Offset(innerOffset.x + innerSize * 0.28f, innerOffset.y + innerSize * 0.72f),
        Offset(innerOffset.x + innerSize * 0.72f, innerOffset.y + innerSize * 0.72f)
    )

    for (slot in slotOffsets) {
        drawCircle(color = yardColor.copy(alpha = 0.25f), radius = slotRadius, center = slot)
        drawCircle(color = yardColor, radius = slotRadius, center = slot, style = Stroke(width = 2f))
    }
}

private fun DrawScope.drawTrackGrid(cellSize: Float) {
    // Draw all 52 track cells
    BoardGridCoordinates.TRACK_CELLS.forEachIndexed { index, (col, row) ->
        val x = col * cellSize
        val y = row * cellSize

        val isSafe = GameState.SAFE_SPOTS.contains(index)
        val startColor = when (index) {
            0 -> LudoRed
            13 -> LudoGreen
            26 -> LudoYellow
            39 -> LudoBlue
            else -> null
        }

        // Cell background
        val bg = startColor?.copy(alpha = 0.85f) ?: if (isSafe) Color(0xFF1E293B) else Color(0xFF0F172A)
        drawRect(color = bg, topLeft = Offset(x, y), size = Size(cellSize, cellSize))
        drawRect(color = Color(0xFF334155), topLeft = Offset(x, y), size = Size(cellSize, cellSize), style = Stroke(width = 1f))

        // Draw Safe Star / Arrow
        if (isSafe) {
            drawStar(Offset(x + cellSize / 2f, y + cellSize / 2f), cellSize * 0.28f, CoinGold)
        }
    }
}

private fun DrawScope.drawHomePaths(cellSize: Float) {
    BoardGridCoordinates.HOME_PATHS.forEach { (color, paths) ->
        val c = when (color) {
            PlayerColor.RED -> LudoRed
            PlayerColor.GREEN -> LudoGreen
            PlayerColor.YELLOW -> LudoYellow
            PlayerColor.BLUE -> LudoBlue
        }
        for ((col, row) in paths) {
            val x = col * cellSize
            val y = row * cellSize
            drawRect(color = c, topLeft = Offset(x, y), size = Size(cellSize, cellSize))
            drawRect(color = Color(0xFF1E0E38), topLeft = Offset(x, y), size = Size(cellSize, cellSize), style = Stroke(width = 1.2f))
        }
    }
}

private fun DrawScope.drawCenterTriangle(cellSize: Float) {
    val centerLeft = 6 * cellSize
    val centerTop = 6 * cellSize
    val centerRight = 9 * cellSize
    val centerBottom = 9 * cellSize
    val midX = 7.5f * cellSize
    val midY = 7.5f * cellSize

    // Green (Left)
    drawPath(Path().apply {
        moveTo(centerLeft, centerTop)
        lineTo(midX, midY)
        lineTo(centerLeft, centerBottom)
        close()
    }, LudoGreen)

    // Yellow (Top)
    drawPath(Path().apply {
        moveTo(centerLeft, centerTop)
        lineTo(centerRight, centerTop)
        lineTo(midX, midY)
        close()
    }, LudoYellow)

    // Blue (Right)
    drawPath(Path().apply {
        moveTo(centerRight, centerTop)
        lineTo(centerRight, centerBottom)
        lineTo(midX, midY)
        close()
    }, LudoBlue)

    // Red (Bottom)
    drawPath(Path().apply {
        moveTo(centerLeft, centerBottom)
        lineTo(centerRight, centerBottom)
        lineTo(midX, midY)
        close()
    }, LudoRed)

    // Golden Trophy Star in center
    drawCircle(color = Color(0xFF160A2C), radius = cellSize * 0.65f, center = Offset(midX, midY))
    drawStar(Offset(midX, midY), cellSize * 0.45f, PrimaryGold)
}

private fun DrawScope.drawLudoToken(
    token: Token,
    center: Offset,
    radius: Float,
    isSelectable: Boolean
) {
    val tokenColor = when (token.color) {
        PlayerColor.RED -> LudoRed
        PlayerColor.GREEN -> LudoGreen
        PlayerColor.YELLOW -> LudoYellow
        PlayerColor.BLUE -> LudoBlue
    }

    if (isSelectable) {
        // Glowing halo ring
        drawCircle(
            color = PrimaryGold.copy(alpha = 0.5f),
            radius = radius * 1.45f,
            center = center
        )
        drawCircle(
            color = Color.White,
            radius = radius * 1.25f,
            center = center,
            style = Stroke(width = 3.5f)
        )
    }

    // Outer rim
    drawCircle(
        color = Color(0xFF0F051D),
        radius = radius,
        center = center
    )

    // Main 3D token gradient
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.7f), tokenColor, tokenColor.copy(alpha = 0.9f)),
            center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
            radius = radius * 1.2f
        ),
        radius = radius * 0.88f,
        center = center
    )

    // Center jewel core
    drawCircle(
        color = Color.White,
        radius = radius * 0.32f,
        center = center
    )
}

private fun calculateTokenCenter(token: Token, cellSize: Float): Offset {
    return when (token.state) {
        TokenState.IN_BASE -> {
            val baseCoords = BoardGridCoordinates.BASE_POSITIONS[token.color] ?: emptyList()
            val (col, row) = baseCoords.getOrElse(token.tokenIndex) { Pair(1.8f, 1.8f) }
            Offset(col * cellSize, row * cellSize)
        }
        TokenState.ON_TRACK -> {
            val trackIdx = token.trackPosition
            val (col, row) = BoardGridCoordinates.TRACK_CELLS.getOrElse(trackIdx) { Pair(7, 7) }
            // Slight offset for stacked tokens if needed
            val jitter = ((token.tokenIndex % 2) - 0.5f) * (cellSize * 0.15f)
            Offset((col + 0.5f) * cellSize + jitter, (row + 0.5f) * cellSize + jitter)
        }
        TokenState.IN_HOME_PATH -> {
            val paths = BoardGridCoordinates.HOME_PATHS[token.color] ?: emptyList()
            val step = token.homePathStep.coerceIn(0, 4)
            val (col, row) = paths.getOrElse(step) { Pair(7, 7) }
            Offset((col + 0.5f) * cellSize, (row + 0.5f) * cellSize)
        }
        TokenState.FINISHED -> {
            // Reached center home
            val midX = 7.5f * cellSize
            val midY = 7.5f * cellSize
            val angle = when (token.color) {
                PlayerColor.GREEN -> Math.PI
                PlayerColor.YELLOW -> -Math.PI / 2
                PlayerColor.BLUE -> 0.0
                PlayerColor.RED -> Math.PI / 2
            }
            Offset(
                (midX + cos(angle) * cellSize * 0.7f).toFloat(),
                (midY + sin(angle) * cellSize * 0.7f).toFloat()
            )
        }
    }
}

private fun DrawScope.drawStar(center: Offset, radius: Float, color: Color) {
    val path = Path()
    val spikes = 5
    val step = PI / spikes

    for (i in 0 until 2 * spikes) {
        val r = if (i % 2 == 0) radius else radius * 0.48f
        val angle = i * step - PI / 2
        val x = (center.x + cos(angle) * r).toFloat()
        val y = (center.y + sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}
