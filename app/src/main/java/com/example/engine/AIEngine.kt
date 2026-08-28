package com.example.engine

import com.example.model.*
import kotlin.random.Random

object AIEngine {

    /**
     * Chooses the best token ID to move for the AI player based on its difficulty.
     */
    fun selectBestToken(
        aiPlayer: Player,
        allPlayers: List<Player>,
        movableTokenIds: Set<Int>,
        diceValue: Int
    ): Int {
        if (movableTokenIds.isEmpty()) return -1
        if (movableTokenIds.size == 1) return movableTokenIds.first()

        val tokens = aiPlayer.tokens.filter { movableTokenIds.contains(it.id) }

        return when (aiPlayer.aiDifficulty) {
            AIDifficulty.EASY -> {
                tokens.random().id
            }
            AIDifficulty.MEDIUM -> {
                evaluateMediumAI(tokens, allPlayers, diceValue)
            }
            AIDifficulty.HARD -> {
                evaluateHardAI(aiPlayer, tokens, allPlayers, diceValue)
            }
        }
    }

    private fun evaluateMediumAI(
        movableTokens: List<Token>,
        allPlayers: List<Player>,
        diceValue: Int
    ): Int {
        // 1. Try to capture an opponent token
        for (token in movableTokens) {
            if (willCapture(token, allPlayers, diceValue)) {
                return token.id
            }
        }

        // 2. Try to unlock a token from base on roll 6
        if (diceValue == 6) {
            val baseToken = movableTokens.firstOrNull { it.state == TokenState.IN_BASE }
            if (baseToken != null) return baseToken.id
        }

        // 3. Try to reach home
        val finishToken = movableTokens.firstOrNull { it.stepCount + diceValue == 56 }
        if (finishToken != null) return finishToken.id

        // 4. Move furthest token
        return movableTokens.maxByOrNull { it.stepCount }?.id ?: movableTokens.first().id
    }

    private fun evaluateHardAI(
        aiPlayer: Player,
        movableTokens: List<Token>,
        allPlayers: List<Player>,
        diceValue: Int
    ): Int {
        var bestTokenId = movableTokens.first().id
        var bestScore = Int.MIN_VALUE

        for (token in movableTokens) {
            var score = 0

            // New target position
            val newStep = if (token.state == TokenState.IN_BASE) 1 else token.stepCount + diceValue
            val isNowFinished = newStep == 56
            val isHomePath = newStep in 52..55

            // Finish piece (+200)
            if (isNowFinished) {
                score += 200
            }

            // Capture bonus (+150)
            if (willCapture(token, allPlayers, diceValue)) {
                score += 150
            }

            // Enter Home Path safely (+80)
            if (isHomePath && token.state == TokenState.ON_TRACK) {
                score += 80
            }

            // Unlock token on 6 (+70)
            if (token.state == TokenState.IN_BASE && diceValue == 6) {
                score += 70
            }

            // Target landed on safe spot (+50)
            if (newStep in 1..51) {
                val targetTrackPos = (token.color.startIndex + (newStep - 1)) % 52
                if (GameState.SAFE_SPOTS.contains(targetTrackPos)) {
                    score += 50
                }

                // Check vulnerability: is enemy within 1..6 steps behind target pos?
                var isThreatened = false
                for (other in allPlayers) {
                    if (other.color == token.color) continue
                    for (opToken in other.tokens) {
                        if (opToken.state == TokenState.ON_TRACK) {
                            val distance = (targetTrackPos - opToken.trackPosition + 52) % 52
                            if (distance in 1..6) {
                                isThreatened = true
                                break
                            }
                        }
                    }
                    if (isThreatened) break
                }
                if (isThreatened) {
                    score -= 40
                }
            }

            // Escaping enemy from current threatened position (+35)
            if (token.state == TokenState.ON_TRACK && !GameState.SAFE_SPOTS.contains(token.trackPosition)) {
                for (other in allPlayers) {
                    if (other.color == token.color) continue
                    for (opToken in other.tokens) {
                        if (opToken.state == TokenState.ON_TRACK) {
                            val dist = (token.trackPosition - opToken.trackPosition + 52) % 52
                            if (dist in 1..6) {
                                score += 35
                            }
                        }
                    }
                }
            }

            // Favor advancing pieces forward
            score += token.stepCount

            if (score > bestScore) {
                bestScore = score
                bestTokenId = token.id
            }
        }

        return bestTokenId
    }

    private fun willCapture(token: Token, allPlayers: List<Player>, diceValue: Int): Boolean {
        val newStep = if (token.state == TokenState.IN_BASE) 1 else token.stepCount + diceValue
        if (newStep !in 1..51) return false

        val targetTrackPos = (token.color.startIndex + (newStep - 1)) % 52
        if (GameState.SAFE_SPOTS.contains(targetTrackPos)) return false

        for (other in allPlayers) {
            if (other.color == token.color) continue
            for (opToken in other.tokens) {
                if (opToken.state == TokenState.ON_TRACK && opToken.trackPosition == targetTrackPos) {
                    return true
                }
            }
        }
        return false
    }
}
