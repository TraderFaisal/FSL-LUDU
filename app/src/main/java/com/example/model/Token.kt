package com.example.model

enum class TokenState {
    IN_BASE,      // Inside player's home base yard
    ON_TRACK,     // Moving on common perimeter track (52 cells for 4P, 78 cells for 6P)
    IN_HOME_PATH, // In private 5-step home column
    FINISHED      // Reached central home
}

data class Token(
    val id: Int,
    val color: PlayerColor,
    val tokenIndex: Int, // 0, 1, 2, 3
    val state: TokenState = TokenState.IN_BASE,
    val stepCount: Int = 0, // 4P: 0=base, 1..51=track, 52..55=home, 56=finished | 6P: 1..77=track, 78..82=home, 83=finished
    val isShielded: Boolean = false
) {
    val trackPosition: Int
        get() = trackPositionForBoard(isSixPlayerBoard = false)

    fun trackPositionForBoard(isSixPlayerBoard: Boolean): Int {
        if (state != TokenState.ON_TRACK) return -1
        return if (isSixPlayerBoard) {
            (color.hexSectorIndex * 13 + (stepCount - 1)) % 78
        } else {
            (color.startIndex + (stepCount - 1)) % 52
        }
    }

    val homePathStep: Int
        get() = homePathStepForBoard(isSixPlayerBoard = false)

    fun homePathStepForBoard(isSixPlayerBoard: Boolean): Int {
        val homeStart = if (isSixPlayerBoard) 78 else 52
        val finishStep = if (isSixPlayerBoard) 83 else 56
        if (state == TokenState.IN_HOME_PATH) {
            return stepCount - homeStart
        }
        if (state == TokenState.FINISHED) return 5
        return -1
    }
}
