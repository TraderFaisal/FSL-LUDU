package com.example.model

enum class TokenState {
    IN_BASE,      // Inside player's home base yard
    ON_TRACK,     // Moving on common 52-tile perimeter track
    IN_HOME_PATH, // In private 5-step home column (steps 51 to 55)
    FINISHED      // Reached central home (step 56)
}

data class Token(
    val id: Int,
    val color: PlayerColor,
    val tokenIndex: Int, // 0, 1, 2, 3
    val state: TokenState = TokenState.IN_BASE,
    val stepCount: Int = 0 // 0 = base, 1 = start position, 51 = turn to home path, 56 = finished
) {
    /**
     * Calculates the track index on the 0..51 common perimeter board.
     * Only valid when state == TokenState.ON_TRACK.
     */
    val trackPosition: Int
        get() {
            if (state != TokenState.ON_TRACK) return -1
            return (color.startIndex + (stepCount - 1)) % 52
        }

    /**
     * Home path step (0..4 for 5 steps inside colored path, or 5 for center finish)
     */
    val homePathStep: Int
        get() {
            if (state == TokenState.IN_HOME_PATH) {
                return stepCount - 52
            }
            if (state == TokenState.FINISHED) return 5
            return -1
        }
}
