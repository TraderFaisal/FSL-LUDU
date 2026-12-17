package com.example.model

data class Player(
    val id: String,
    val name: String,
    val avatarId: Int = 1,
    val color: PlayerColor,
    val isAI: Boolean = false,
    val aiDifficulty: AIDifficulty = AIDifficulty.MEDIUM,
    val tokens: List<Token> = (0..3).map { Token(id = it, color = color, tokenIndex = it) },
    val rank: Int? = null,
    val isReady: Boolean = true,
    val isDisconnected: Boolean = false,
    val timeoutCount: Int = 0,
    val coins: Int = 1000,
    val hasCapturedOpponent: Boolean = false,
    val lastDiceValue: Int = 1,
    val teamId: Int? = null, // 1 = Team Alpha, 2 = Team Bravo, null = Solo
    val isConnected: Boolean = true
) {
    fun isTeammateOf(other: Player): Boolean = teamId != null && other.teamId == teamId

    val finishedTokensCount: Int
        get() = tokens.count { it.state == TokenState.FINISHED }

    val hasWon: Boolean
        get() = finishedTokensCount == 4

    fun hasWonVariant(variant: GameVariant): Boolean {
        return when (variant) {
            GameVariant.QUICK_BLITZ -> finishedTokensCount >= 2
            else -> finishedTokensCount == 4
        }
    }
}
