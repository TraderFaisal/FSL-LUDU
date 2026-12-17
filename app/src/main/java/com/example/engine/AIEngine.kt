package com.example.engine

import com.example.model.*

object AIEngine {

    fun selectBestToken(
        aiPlayer: Player,
        allPlayers: List<Player>,
        movableTokenIds: Set<Int>,
        diceValue: Int,
        isSixPlayerBoard: Boolean = false
    ): Int {
        if (movableTokenIds.isEmpty()) return -1
        if (movableTokenIds.size == 1) return movableTokenIds.first()

        val tokens = aiPlayer.tokens.filter { movableTokenIds.contains(it.id) }

        return when (aiPlayer.aiDifficulty) {
            AIDifficulty.EASY -> tokens.random().id
            AIDifficulty.MEDIUM -> evaluateMediumAI(aiPlayer, tokens, allPlayers, diceValue, isSixPlayerBoard)
            AIDifficulty.HARD -> evaluateHardAI(aiPlayer, tokens, allPlayers, diceValue, isSixPlayerBoard)
        }
    }

    private fun evaluateMediumAI(
        aiPlayer: Player,
        movableTokens: List<Token>,
        allPlayers: List<Player>,
        diceValue: Int,
        isSixPlayerBoard: Boolean
    ): Int {
        val finishStep = if (isSixPlayerBoard) 83 else 56

        for (token in movableTokens) {
            if (willCapture(aiPlayer, token, allPlayers, diceValue, isSixPlayerBoard)) {
                return token.id
            }
        }

        if (diceValue == 6) {
            val baseToken = movableTokens.firstOrNull { it.state == TokenState.IN_BASE }
            if (baseToken != null) return baseToken.id
        }

        val finishToken = movableTokens.firstOrNull { it.stepCount + diceValue == finishStep }
        if (finishToken != null) return finishToken.id

        return movableTokens.maxByOrNull { it.stepCount }?.id ?: movableTokens.first().id
    }

    private fun evaluateHardAI(
        aiPlayer: Player,
        movableTokens: List<Token>,
        allPlayers: List<Player>,
        diceValue: Int,
        isSixPlayerBoard: Boolean
    ): Int {
        var bestTokenId = movableTokens.first().id
        var bestScore = Int.MIN_VALUE

        val finishStep = if (isSixPlayerBoard) 83 else 56
        val homeStart = if (isSixPlayerBoard) 78 else 52
        val trackLen = if (isSixPlayerBoard) 78 else 52
        val safeSet = if (isSixPlayerBoard) GameState.SAFE_SPOTS_6P else GameState.SAFE_SPOTS

        for (token in movableTokens) {
            var score = 0

            val newStep = if (token.state == TokenState.IN_BASE) 1 else token.stepCount + diceValue
            val isNowFinished = newStep == finishStep
            val isHomePath = newStep in homeStart until finishStep
            val startOffset = if (isSixPlayerBoard) token.color.hexSectorIndex * 13 else token.color.startIndex

            if (isNowFinished) score += 200
            if (willCapture(aiPlayer, token, allPlayers, diceValue, isSixPlayerBoard)) score += 150
            if (isHomePath && token.state == TokenState.ON_TRACK) score += 80
            if (token.state == TokenState.IN_BASE && diceValue == 6) score += 70

            if (newStep in 1 until homeStart) {
                val targetTrackPos = (startOffset + (newStep - 1)) % trackLen
                if (safeSet.contains(targetTrackPos)) {
                    score += 50
                }

                var isThreatened = false
                for (other in allPlayers) {
                    if (other.color == token.color || other.isTeammateOf(aiPlayer)) continue
                    for (opToken in other.tokens) {
                        if (opToken.state == TokenState.ON_TRACK) {
                            val opPos = opToken.trackPositionForBoard(isSixPlayerBoard)
                            val distance = (targetTrackPos - opPos + trackLen) % trackLen
                            if (distance in 1..6) {
                                isThreatened = true
                                break
                            }
                        }
                    }
                    if (isThreatened) break
                }
                if (isThreatened) score -= 40
            }

            val curPos = token.trackPositionForBoard(isSixPlayerBoard)
            if (token.state == TokenState.ON_TRACK && !safeSet.contains(curPos)) {
                for (other in allPlayers) {
                    if (other.color == token.color || other.isTeammateOf(aiPlayer)) continue
                    for (opToken in other.tokens) {
                        if (opToken.state == TokenState.ON_TRACK) {
                            val opPos = opToken.trackPositionForBoard(isSixPlayerBoard)
                            val dist = (curPos - opPos + trackLen) % trackLen
                            if (dist in 1..6) score += 35
                        }
                    }
                }
            }

            score += token.stepCount

            if (score > bestScore) {
                bestScore = score
                bestTokenId = token.id
            }
        }

        return bestTokenId
    }

    private fun willCapture(
        aiPlayer: Player,
        token: Token,
        allPlayers: List<Player>,
        diceValue: Int,
        isSixPlayerBoard: Boolean
    ): Boolean {
        val homeStart = if (isSixPlayerBoard) 78 else 52
        val trackLen = if (isSixPlayerBoard) 78 else 52
        val safeSet = if (isSixPlayerBoard) GameState.SAFE_SPOTS_6P else GameState.SAFE_SPOTS
        val startOffset = if (isSixPlayerBoard) token.color.hexSectorIndex * 13 else token.color.startIndex

        val newStep = if (token.state == TokenState.IN_BASE) 1 else token.stepCount + diceValue
        if (newStep !in 1 until homeStart) return false

        val targetTrackPos = (startOffset + (newStep - 1)) % trackLen
        if (safeSet.contains(targetTrackPos)) return false

        for (other in allPlayers) {
            if (other.color == token.color || other.isTeammateOf(aiPlayer)) continue
            for (opToken in other.tokens) {
                if (opToken.state == TokenState.ON_TRACK &&
                    !opToken.isShielded &&
                    opToken.trackPositionForBoard(isSixPlayerBoard) == targetTrackPos
                ) {
                    return true
                }
            }
        }
        return false
    }
}
