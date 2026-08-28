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
    val coins: Int = 1000
) {
    val finishedTokensCount: Int
        get() = tokens.count { it.state == TokenState.FINISHED }

    val hasWon: Boolean
        get() = finishedTokensCount == 4
}
