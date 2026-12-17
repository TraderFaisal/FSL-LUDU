package com.example.engine

import com.example.model.*
import kotlin.random.Random

object SnakeLudoEngine {

    val DEFAULT_LADDERS: List<SnakeLudoLadder> = listOf(
        SnakeLudoLadder(bottom = 4, top = 25),
        SnakeLudoLadder(bottom = 13, top = 46),
        SnakeLudoLadder(bottom = 33, top = 49),
        SnakeLudoLadder(bottom = 42, top = 63),
        SnakeLudoLadder(bottom = 50, top = 69),
        SnakeLudoLadder(bottom = 62, top = 81),
        SnakeLudoLadder(bottom = 74, top = 92),
        SnakeLudoLadder(bottom = 80, top = 97)
    )

    val DEFAULT_SNAKES: List<SnakeLudoSnake> = listOf(
        SnakeLudoSnake(head = 27, tail = 5, bodyColorHex = 0xFF16A34A, stripeColorHex = 0xFFFACC15),
        SnakeLudoSnake(head = 40, tail = 3, bodyColorHex = 0xFFDC2626, stripeColorHex = 0xFFFDE047),
        SnakeLudoSnake(head = 43, tail = 18, bodyColorHex = 0xFF9333EA, stripeColorHex = 0xFFE9D5FF),
        SnakeLudoSnake(head = 54, tail = 31, bodyColorHex = 0xFF0284C7, stripeColorHex = 0xFFBAE6FD),
        SnakeLudoSnake(head = 66, tail = 45, bodyColorHex = 0xFFEA580C, stripeColorHex = 0xFFFEF08A),
        SnakeLudoSnake(head = 76, tail = 58, bodyColorHex = 0xFF059669, stripeColorHex = 0xFFA7F3D0),
        SnakeLudoSnake(head = 89, tail = 53, bodyColorHex = 0xFFE11D48, stripeColorHex = 0xFFFDA4AF),
        SnakeLudoSnake(head = 99, tail = 41, bodyColorHex = 0xFF7C3AED, stripeColorHex = 0xFFFACC15)
    )

    /**
     * Maps square 1..100 onto 10x10 board (row 0 = top 100..91, row 9 = bottom 1..10).
     * Boustrophedon (zig-zag) layout:
     * Row 9 (bottom, idxFromBottom=0): 1 (col 0) -> 10 (col 9)
     * Row 8 (idxFromBottom=1): 11 (col 9) -> 20 (col 0)
     * ...
     * Row 0 (idxFromBottom=9): 91 (col 9) -> 100 (col 0)
     */
    fun squareToGrid(square: Int): Pair<Int, Int> {
        val clamped = square.coerceIn(1, 100)
        val zeroBased = clamped - 1
        val rowFromBottom = zeroBased / 10
        val colInRow = zeroBased % 10
        val col = if (rowFromBottom % 2 == 0) colInRow else 9 - colInRow
        val row = 9 - rowFromBottom
        return row to col
    }

    /**
     * Inverse of [squareToGrid]: converts (row 0..9, col 0..9) back to square 1..100.
     */
    fun gridToSquare(row: Int, col: Int): Int {
        val r = row.coerceIn(0, 9)
        val c = col.coerceIn(0, 9)
        val rowFromBottom = 9 - r
        val colOffset = if (rowFromBottom % 2 == 0) c else 9 - c
        return rowFromBottom * 10 + colOffset + 1
    }

    fun rollDiceWithAdminControl(
        player: SnakeLudoPlayer,
        mode: GameMode,
        ladders: List<SnakeLudoLadder>,
        snakes: List<SnakeLudoSnake>,
        control: PassPlayAdminControl
    ): Int {
        control.forcedNextDice?.let { forced ->
            if (forced in 1..6) return forced
        }

        val applies = control.controlMode == PassPlayControlMode.ADMIN_CONTROLLED &&
            (mode == GameMode.PASS_AND_PLAY || control.applyToAllOfflineModes)
        if (!applies) {
            return Random.nextInt(1, 7)
        }

        val chance = control.winBiasStrength.coerceIn(50, 100)
        val isFavored = control.favoredWinnerColor == player.color
        val isNerfed = control.loseNerfedColor == player.color

        if (isFavored && Random.nextInt(100) < chance) {
            // Favor finishing on 100, hitting a ladder, or rolling 5/6 while avoiding snakes
            val bestRoll = (1..6).maxByOrNull { roll ->
                val raw = player.position + roll
                when {
                    raw == 100 -> 1000
                    ladders.any { it.bottom == raw } -> 500 + (ladders.first { it.bottom == raw }.top)
                    snakes.any { it.head == raw } -> -500
                    raw > 100 -> -100
                    else -> roll * 10
                }
            }
            if (bestRoll != null) return bestRoll
        }

        if (isNerfed && Random.nextInt(100) < chance) {
            // Unlucky player tends toward snakes or low rolls
            val worstRoll = (1..6).minByOrNull { roll ->
                val raw = player.position + roll
                when {
                    snakes.any { it.head == raw } -> -1000
                    ladders.any { it.bottom == raw } -> 500
                    raw == 100 -> 1000
                    else -> roll * 10
                }
            }
            if (worstRoll != null) return worstRoll
        }

        return Random.nextInt(1, 7)
    }

    fun resolveMove(
        player: SnakeLudoPlayer,
        diceRoll: Int,
        ruleVariant: SnakeLudoRuleVariant,
        ladders: List<SnakeLudoLadder> = DEFAULT_LADDERS,
        snakes: List<SnakeLudoSnake> = DEFAULT_SNAKES
    ): SnakeLudoMoveOutcome {
        val startPos = player.position
        val rawTarget = startPos + diceRoll

        if (rawTarget > 100) {
            if (!ruleVariant.bounceOnOvershoot) {
                val updated = player.copy(
                    lastDiceValue = diceRoll,
                    sixesRolled = player.sixesRolled + if (diceRoll == 6) 1 else 0
                )
                return SnakeLudoMoveOutcome(
                    updatedPlayer = updated,
                    startPos = startPos,
                    landedPos = startPos,
                    finalPos = startPos,
                    eventType = SnakeEventType.OVERSHOOT,
                    getsExtraTurn = false,
                    isWin = false
                )
            }
        }

        val landedPos = if (rawTarget > 100) 100 - (rawTarget - 100) else rawTarget
        val ladder = ladders.firstOrNull { it.bottom == landedPos }
        val snake = snakes.firstOrNull { it.head == landedPos }

        val finalPos = when {
            ladder != null -> ladder.top
            snake != null -> snake.tail
            else -> landedPos
        }

        val isWin = finalPos == 100
        val extraTurn = !isWin && (diceRoll == 6 || (ruleVariant == SnakeLudoRuleVariant.TURBO_LADDER && ladder != null))
        val eventType = when {
            isWin -> SnakeEventType.WIN
            ladder != null -> SnakeEventType.LADDER
            snake != null -> SnakeEventType.SNAKE
            diceRoll == 6 -> SnakeEventType.SIX_BONUS
            else -> SnakeEventType.NORMAL
        }

        val updated = player.copy(
            position = finalPos,
            lastDiceValue = diceRoll,
            laddersClimbed = player.laddersClimbed + if (ladder != null) 1 else 0,
            snakesBitten = player.snakesBitten + if (snake != null) 1 else 0,
            sixesRolled = player.sixesRolled + if (diceRoll == 6) 1 else 0
        )

        return SnakeLudoMoveOutcome(
            updatedPlayer = updated,
            startPos = startPos,
            landedPos = landedPos,
            finalPos = finalPos,
            eventType = eventType,
            getsExtraTurn = extraTurn,
            isWin = isWin
        )
    }
}
