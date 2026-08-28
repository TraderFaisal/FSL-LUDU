package com.example.model

enum class GameMode(val displayName: String, val maxPlayers: Int) {
    CLASSIC_2P("Classic 2 Players", 2),
    CLASSIC_3P("Classic 3 Players", 3),
    CLASSIC_4P("Classic 4 Players", 4),
    PLAY_WITH_AI("Play with AI", 4),
    ONLINE_MULTIPLAYER("Online Multiplayer", 4),
    TOURNAMENT("Tournament Cup", 4)
}

enum class AIDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

data class ChatReaction(
    val senderId: String,
    val senderName: String,
    val message: String,
    val emoji: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class MoveHistoryItem(
    val playerColor: PlayerColor,
    val diceValue: Int,
    val actionDescription: String,
    val isCapture: Boolean = false
)

enum class GamePhase {
    WAITING_FOR_DICE_ROLL,
    WAITING_FOR_TOKEN_SELECTION,
    ANIMATING_MOVE,
    TURN_END,
    GAME_OVER
}

data class GameState(
    val gameId: String = "game_${System.currentTimeMillis()}",
    val mode: GameMode = GameMode.PLAY_WITH_AI,
    val players: List<Player> = emptyList(),
    val currentTurnPlayerIndex: Int = 0,
    val diceValue: Int = 1,
    val isDiceRolling: Boolean = false,
    val consecutiveSixes: Int = 0,
    val selectableTokenIds: Set<Int> = emptySet(),
    val gamePhase: GamePhase = GamePhase.WAITING_FOR_DICE_ROLL,
    val turnTimerSeconds: Int = 30,
    val turnTimerMax: Int = 30,
    val winnersList: List<Player> = emptyList(),
    val isGameOver: Boolean = false,
    val roomCode: String = "FSL" + (100..999).random(),
    val moveHistory: List<MoveHistoryItem> = emptyList(),
    val recentReaction: ChatReaction? = null,
    val lastActionBanner: String? = null
) {
    val currentPlayer: Player?
        get() = players.getOrNull(currentTurnPlayerIndex)

    companion object {
        // Star safe spot indices on the 52-cell track
        val SAFE_SPOTS: Set<Int> = setOf(0, 8, 13, 21, 26, 34, 39, 47)
    }
}
