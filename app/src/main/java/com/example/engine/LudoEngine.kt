package com.example.engine

import com.example.model.*
import kotlin.random.Random

object LudoEngine {

    /**
     * Finds which tokens of the active player can legally move with the current dice value.
     */
    fun getMovableTokenIds(player: Player, diceValue: Int): Set<Int> {
        val movable = mutableSetOf<Int>()
        for (token in player.tokens) {
            if (canTokenMove(token, diceValue)) {
                movable.add(token.id)
            }
        }
        return movable
    }

    fun canTokenMove(token: Token, diceValue: Int): Boolean {
        return when (token.state) {
            TokenState.IN_BASE -> diceValue == 6
            TokenState.ON_TRACK -> (token.stepCount + diceValue) <= 56
            TokenState.IN_HOME_PATH -> (token.stepCount + diceValue) <= 56
            TokenState.FINISHED -> false
        }
    }

    /**
     * Executes the token move, handles captures, and returns updated GameState and outcome details.
     */
    data class MoveOutcome(
        val updatedPlayers: List<Player>,
        val movedToken: Token,
        val capturedTokens: List<Token>,
        val reachedHome: Boolean,
        val getsExtraTurn: Boolean,
        val isPlayerWinner: Boolean
    )

    fun executeMove(
        players: List<Player>,
        activePlayerIndex: Int,
        tokenId: Int,
        diceValue: Int
    ): MoveOutcome {
        val playerList = players.toMutableList()
        val activePlayer = playerList[activePlayerIndex]
        val tokenToMove = activePlayer.tokens.first { it.id == tokenId }

        val newStepCount = when (tokenToMove.state) {
            TokenState.IN_BASE -> 1
            TokenState.ON_TRACK, TokenState.IN_HOME_PATH -> tokenToMove.stepCount + diceValue
            TokenState.FINISHED -> tokenToMove.stepCount
        }

        val newState = when {
            newStepCount == 56 -> TokenState.FINISHED
            newStepCount in 52..55 -> TokenState.IN_HOME_PATH
            newStepCount in 1..51 -> TokenState.ON_TRACK
            else -> tokenToMove.state
        }

        val updatedMovedToken = tokenToMove.copy(
            state = newState,
            stepCount = newStepCount
        )

        // Replace moved token in active player's tokens
        val updatedActiveTokens = activePlayer.tokens.map {
            if (it.id == tokenId) updatedMovedToken else it
        }
        playerList[activePlayerIndex] = activePlayer.copy(tokens = updatedActiveTokens)

        val capturedTokens = mutableListOf<Token>()
        var getsExtraTurn = (diceValue == 6)
        val reachedHome = (newState == TokenState.FINISHED && tokenToMove.state != TokenState.FINISHED)

        if (reachedHome) {
            getsExtraTurn = true
        }

        // Check for captures if landed on track and NOT on a safe spot
        if (newState == TokenState.ON_TRACK) {
            val landTrackPos = updatedMovedToken.trackPosition
            val isSafeSpot = GameState.SAFE_SPOTS.contains(landTrackPos)

            if (!isSafeSpot && landTrackPos != -1) {
                // Check all other players' tokens at this track position
                for (i in playerList.indices) {
                    if (i == activePlayerIndex) continue
                    val otherPlayer = playerList[i]
                    val opponentTokens = otherPlayer.tokens.map { opToken ->
                        if (opToken.state == TokenState.ON_TRACK && opToken.trackPosition == landTrackPos) {
                            capturedTokens.add(opToken)
                            opToken.copy(state = TokenState.IN_BASE, stepCount = 0)
                        } else {
                            opToken
                        }
                    }
                    playerList[i] = otherPlayer.copy(tokens = opponentTokens)
                }

                if (capturedTokens.isNotEmpty()) {
                    getsExtraTurn = true
                }
            }
        }

        val isWinner = playerList[activePlayerIndex].hasWon

        return MoveOutcome(
            updatedPlayers = playerList,
            movedToken = updatedMovedToken,
            capturedTokens = capturedTokens,
            reachedHome = reachedHome,
            getsExtraTurn = getsExtraTurn,
            isPlayerWinner = isWinner
        )
    }

    /**
     * Determines next active player index (skipping players who have finished all 4 tokens).
     */
    fun getNextPlayerIndex(players: List<Player>, currentIndex: Int): Int {
        var next = (currentIndex + 1) % players.size
        var attempts = 0
        while (players[next].hasWon && attempts < players.size) {
            next = (next + 1) % players.size
            attempts++
        }
        return next
    }
}
