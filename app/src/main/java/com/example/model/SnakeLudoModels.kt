package com.example.model

data class SnakeLudoLadder(
    val bottom: Int,
    val top: Int
)

data class SnakeLudoSnake(
    val head: Int,
    val tail: Int,
    val bodyColorHex: Long,
    val stripeColorHex: Long
)

enum class SnakeLudoRuleVariant(
    val title: String,
    val subtitle: String,
    val bounceOnOvershoot: Boolean
) {
    CLASSIC_EXACT("Classic Exact 100", "Need exact roll to land on 100", false),
    BOUNCE_100("Bounce Back 100", "Overshooting 100 bounces backward", true),
    TURBO_LADDER("Turbo Ladder", "Fast dice & extra luck on ladders", false)
}

enum class SnakeEventType {
    NONE,
    NORMAL,
    LADDER,
    SNAKE,
    SIX_BONUS,
    OVERSHOOT,
    WIN
}

data class SnakeLudoPlayer(
    val id: String,
    val name: String,
    val color: PlayerColor,
    val isAI: Boolean = false,
    val avatarId: Int = 1,
    val position: Int = 0, // 0 = waiting before tile 1, 1..100 on board
    val lastDiceValue: Int = 1,
    val laddersClimbed: Int = 0,
    val snakesBitten: Int = 0,
    val sixesRolled: Int = 0
)

data class SnakeLudoMoveOutcome(
    val updatedPlayer: SnakeLudoPlayer,
    val startPos: Int,
    val landedPos: Int,
    val finalPos: Int,
    val eventType: SnakeEventType,
    val getsExtraTurn: Boolean,
    val isWin: Boolean
)

data class SnakeLudoState(
    val gameId: String = "snake_${System.currentTimeMillis()}",
    val mode: GameMode = GameMode.PLAY_WITH_AI,
    val ruleVariant: SnakeLudoRuleVariant = SnakeLudoRuleVariant.CLASSIC_EXACT,
    val players: List<SnakeLudoPlayer> = emptyList(),
    val currentTurnIndex: Int = 0,
    val diceValue: Int = 1,
    val isDiceRolling: Boolean = false,
    val isAnimatingMove: Boolean = false,
    val consecutiveSixes: Int = 0,
    val turnCount: Int = 1,
    val totalRolls: Int = 0,
    val lastEventType: SnakeEventType = SnakeEventType.NONE,
    val lastEventBanner: String? = "Tap the active player's dice to start!",
    val activeHighlightLadder: SnakeLudoLadder? = null,
    val activeHighlightSnake: SnakeLudoSnake? = null,
    val winners: List<SnakeLudoPlayer> = emptyList(),
    val isGameOver: Boolean = false,
    val isFastMode: Boolean = false,
    val isAutoPilot: Boolean = false,
    val stakeCoins: Int = 0,
    val moveLog: List<String> = emptyList(),
    val ladders: List<SnakeLudoLadder> = emptyList(),
    val snakes: List<SnakeLudoSnake> = emptyList(),
    val roomId: String = "",
    val displayCode: String = "",
    val matchEnvironment: MatchEnvironment = MatchEnvironment.LOCAL_PASS_PLAY,
    val matchStatus: MatchStatus = MatchStatus.ACTIVE,
    val expectedRollNonce: String = ""
) {
    val currentPlayer: SnakeLudoPlayer?
        get() = players.getOrNull(currentTurnIndex)
}
