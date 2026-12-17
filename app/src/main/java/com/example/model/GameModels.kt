package com.example.model

enum class GameMode(val displayName: String, val maxPlayers: Int) {
    CLASSIC_2P("Classic 2 Players", 2),
    CLASSIC_3P("Classic 3 Players", 3),
    CLASSIC_4P("Classic 4 Players", 4),
    PASS_AND_PLAY("Pass & Play (2-6P)", 6),
    PLAY_WITH_AI("Play with AI", 4),
    ONLINE_MULTIPLAYER("Online Multiplayer", 4),
    TOURNAMENT("Tournament Cup", 4),
    TEAM_UP("Team Up (2v2 / 3v3)", 6)
}

enum class GameVariant(
    val title: String,
    val subtitle: String,
    val icon: String,
    val badgeColorHex: Long
) {
    CLASSIC("Classic Ludo", "Traditional 4-token race to Home", "DICE", 0xFF3B82F6),
    QUICK_BLITZ("Quick Blitz", "1 token starts out • Win with 2 Home!", "BOLT", 0xFFF59E0B),
    MASTER("Master Mode", "Capture 1 enemy to enter Home Path", "SWORD", 0xFFF43F5E),
    POWER_ARENA("Power Arena", "Use Reroll, Shield & 2x Turbo Boosts", "SHIELD", 0xFF8B5CF6)
}

enum class PowerUpType(
    val title: String,
    val icon: String,
    val description: String
) {
    REROLL("Lucky Reroll", "REROLL", "Roll the dice again without losing your turn"),
    SHIELD("Token Shield", "SHIELD", "Protect a token on track from capture for 1 round"),
    DOUBLE_STEP("Turbo 2x", "BOLT", "Double your next dice movement distance")
}

enum class AIDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

enum class PassPlayControlMode(val title: String, val subtitle: String) {
    AUTO_RANDOM("Auto Control (Fair Random)", "Everyone gets natural random dice rolls"),
    ADMIN_CONTROLLED("Admin Win/Lose Control", "Admin controls favored winner & unlucky player")
}

data class PassPlayAdminControl(
    val controlMode: PassPlayControlMode = PassPlayControlMode.AUTO_RANDOM,
    val favoredWinnerColor: PlayerColor? = PlayerColor.RED,
    val loseNerfedColor: PlayerColor? = null,
    val winBiasStrength: Int = 80, // 50..100 (%)
    val forcedNextDice: Int? = null, // null = off, 1..6 = exact next roll
    val applyToAllOfflineModes: Boolean = false
)

data class SeatConfig(
    val color: PlayerColor,
    val name: String,
    val isAI: Boolean = false,
    val avatarId: Int = 1,
    val teamId: Int? = null
)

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
    val isCapture: Boolean = false,
    val turnNumber: Int = 1
)

data class MovePreviewInfo(
    val tokenId: Int,
    val targetStep: Int,
    val targetState: TokenState,
    val targetTrackPos: Int,
    val willCapture: Boolean,
    val willReachSafe: Boolean,
    val willFinish: Boolean,
    val willUnlock: Boolean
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
    val variant: GameVariant = GameVariant.CLASSIC,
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
    val lastActionBanner: String? = null,
    val isAutoPilotEnabled: Boolean = false,
    val isDoubleStepActive: Boolean = false,
    val isShieldSelectionActive: Boolean = false,
    val isFastDiceMode: Boolean = false,
    val stakeCoins: Int = 0,
    val turnCount: Int = 1,
    val totalRolls: Int = 0,
    val totalSixesInMatch: Int = 0,
    val totalCapturesInMatch: Int = 0,
    val movePreviews: Map<Int, MovePreviewInfo> = emptyMap(),
    val canUndoLastMove: Boolean = false,
    val isTeamMode: Boolean = false,
    val winningTeamId: Int? = null,
    val roomId: String = "",
    val matchEnvironment: MatchEnvironment = MatchEnvironment.LOCAL_PASS_PLAY,
    val matchStatus: MatchStatus = MatchStatus.ACTIVE,
    val diceHistory: List<DiceRollRecord> = emptyList(),
    val expectedRollNonce: String = "",
    val matchStartedAtMs: Long = System.currentTimeMillis()
) {
    val currentPlayer: Player?
        get() = players.getOrNull(currentTurnPlayerIndex)

    val isSixPlayerBoard: Boolean
        get() = players.size > 4 || players.any { it.color == PlayerColor.PURPLE || it.color == PlayerColor.ORANGE }

    companion object {
        // Star safe spot indices on the 52-cell track
        val SAFE_SPOTS: Set<Int> = setOf(0, 8, 13, 21, 26, 34, 39, 47)

        // Safe spot indices on the 78-cell 6-player track (starts + mid-arm stars)
        val SAFE_SPOTS_6P: Set<Int> = setOf(0, 8, 13, 21, 26, 34, 39, 47, 52, 60, 65, 73)
    }
}
