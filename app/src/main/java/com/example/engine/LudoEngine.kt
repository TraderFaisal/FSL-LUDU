package com.example.engine

import com.example.model.*
import java.security.SecureRandom
import kotlin.random.Random

object LudoEngine {
    private val secureRandom = SecureRandom()

    fun rollFairSecureDice(): Int = secureRandom.nextInt(6) + 1

    private fun trackLength(isSixPlayerBoard: Boolean) = if (isSixPlayerBoard) 78 else 52
    private fun homeStartStep(isSixPlayerBoard: Boolean) = if (isSixPlayerBoard) 78 else 52
    private fun finishStep(isSixPlayerBoard: Boolean) = if (isSixPlayerBoard) 83 else 56
    private fun safeSpots(isSixPlayerBoard: Boolean) =
        if (isSixPlayerBoard) GameState.SAFE_SPOTS_6P else GameState.SAFE_SPOTS

    fun getMovableTokenIds(
        player: Player,
        diceValue: Int,
        variant: GameVariant = GameVariant.CLASSIC,
        isSixPlayerBoard: Boolean = false
    ): Set<Int> {
        val movable = mutableSetOf<Int>()
        for (token in player.tokens) {
            if (canTokenMove(token, diceValue, player.hasCapturedOpponent, variant, isSixPlayerBoard)) {
                movable.add(token.id)
            }
        }
        return movable
    }

    fun canTokenMove(
        token: Token,
        diceValue: Int,
        playerHasCaptured: Boolean = true,
        variant: GameVariant = GameVariant.CLASSIC,
        isSixPlayerBoard: Boolean = false
    ): Boolean {
        val maxStep = finishStep(isSixPlayerBoard)
        val homeStart = homeStartStep(isSixPlayerBoard)
        return when (token.state) {
            TokenState.IN_BASE -> diceValue == 6
            TokenState.ON_TRACK -> {
                val targetStep = token.stepCount + diceValue
                if (targetStep > maxStep) return false
                if (variant == GameVariant.MASTER && targetStep >= homeStart && !playerHasCaptured) {
                    return false
                }
                true
            }
            TokenState.IN_HOME_PATH -> (token.stepCount + diceValue) <= maxStep
            TokenState.FINISHED -> false
        }
    }

    fun computeMovePreviews(
        players: List<Player>,
        activePlayerIndex: Int,
        movableIds: Set<Int>,
        diceValue: Int,
        isSixPlayerBoard: Boolean = false
    ): Map<Int, MovePreviewInfo> {
        val activePlayer = players.getOrNull(activePlayerIndex) ?: return emptyMap()
        val result = mutableMapOf<Int, MovePreviewInfo>()
        val maxStep = finishStep(isSixPlayerBoard)
        val homeStart = homeStartStep(isSixPlayerBoard)
        val trackLen = trackLength(isSixPlayerBoard)
        val safeSet = safeSpots(isSixPlayerBoard)
        val startOffset = if (isSixPlayerBoard) activePlayer.color.hexSectorIndex * 13 else activePlayer.color.startIndex

        for (tokenId in movableIds) {
            val token = activePlayer.tokens.firstOrNull { it.id == tokenId } ?: continue
            val newStep = when (token.state) {
                TokenState.IN_BASE -> 1
                TokenState.ON_TRACK, TokenState.IN_HOME_PATH -> token.stepCount + diceValue
                TokenState.FINISHED -> token.stepCount
            }
            val newState = when {
                newStep >= maxStep -> TokenState.FINISHED
                newStep in homeStart until maxStep -> TokenState.IN_HOME_PATH
                newStep in 1 until homeStart -> TokenState.ON_TRACK
                else -> token.state
            }
            val targetTrackPos = if (newState == TokenState.ON_TRACK) {
                (startOffset + (newStep - 1)) % trackLen
            } else -1

            val isSafe = targetTrackPos != -1 && safeSet.contains(targetTrackPos)
            var willCapture = false
            if (newState == TokenState.ON_TRACK && !isSafe && targetTrackPos != -1) {
                willCapture = players.indices.any { i ->
                    i != activePlayerIndex &&
                        !players[i].isTeammateOf(activePlayer) &&
                        players[i].tokens.any { op ->
                            op.state == TokenState.ON_TRACK &&
                                op.trackPositionForBoard(isSixPlayerBoard) == targetTrackPos &&
                                !op.isShielded
                        }
                }
            }

            result[tokenId] = MovePreviewInfo(
                tokenId = tokenId,
                targetStep = newStep,
                targetState = newState,
                targetTrackPos = targetTrackPos,
                willCapture = willCapture,
                willReachSafe = isSafe || newState == TokenState.IN_HOME_PATH,
                willFinish = newState == TokenState.FINISHED,
                willUnlock = token.state == TokenState.IN_BASE
            )
        }
        return result
    }

    data class MoveOutcome(
        val updatedPlayers: List<Player>,
        val movedToken: Token,
        val capturedTokens: List<Token>,
        val blockedByShieldCount: Int = 0,
        val reachedHome: Boolean,
        val getsExtraTurn: Boolean,
        val isPlayerWinner: Boolean
    )

    fun executeMove(
        players: List<Player>,
        activePlayerIndex: Int,
        tokenId: Int,
        diceValue: Int,
        variant: GameVariant = GameVariant.CLASSIC,
        isSixPlayerBoard: Boolean = false
    ): MoveOutcome {
        val playerList = players.toMutableList()
        val activePlayer = playerList[activePlayerIndex]
        val tokenToMove = activePlayer.tokens.first { it.id == tokenId }

        val maxStep = finishStep(isSixPlayerBoard)
        val homeStart = homeStartStep(isSixPlayerBoard)
        val safeSet = safeSpots(isSixPlayerBoard)

        val newStepCount = when (tokenToMove.state) {
            TokenState.IN_BASE -> 1
            TokenState.ON_TRACK, TokenState.IN_HOME_PATH -> tokenToMove.stepCount + diceValue
            TokenState.FINISHED -> tokenToMove.stepCount
        }

        val newState = when {
            newStepCount == maxStep -> TokenState.FINISHED
            newStepCount in homeStart until maxStep -> TokenState.IN_HOME_PATH
            newStepCount in 1 until homeStart -> TokenState.ON_TRACK
            else -> tokenToMove.state
        }

        val updatedMovedToken = tokenToMove.copy(
            state = newState,
            stepCount = newStepCount
        )

        val updatedActiveTokens = activePlayer.tokens.map {
            if (it.id == tokenId) updatedMovedToken else it
        }
        playerList[activePlayerIndex] = activePlayer.copy(tokens = updatedActiveTokens)

        val capturedTokens = mutableListOf<Token>()
        var blockedByShieldCount = 0
        var getsExtraTurn = (diceValue == 6)
        val reachedHome = (newState == TokenState.FINISHED && tokenToMove.state != TokenState.FINISHED)

        if (reachedHome) {
            getsExtraTurn = true
        }

        if (newState == TokenState.ON_TRACK) {
            val landTrackPos = updatedMovedToken.trackPositionForBoard(isSixPlayerBoard)
            val isSafeSpot = safeSet.contains(landTrackPos)

            if (!isSafeSpot && landTrackPos != -1) {
                for (i in playerList.indices) {
                    if (i == activePlayerIndex) continue
                    val otherPlayer = playerList[i]
                    if (otherPlayer.isTeammateOf(activePlayer)) continue
                    val opponentTokens = otherPlayer.tokens.map { opToken ->
                        if (opToken.state == TokenState.ON_TRACK &&
                            opToken.trackPositionForBoard(isSixPlayerBoard) == landTrackPos
                        ) {
                            if (opToken.isShielded) {
                                blockedByShieldCount++
                                opToken.copy(isShielded = false)
                            } else {
                                capturedTokens.add(opToken)
                                opToken.copy(state = TokenState.IN_BASE, stepCount = 0, isShielded = false)
                            }
                        } else {
                            opToken
                        }
                    }
                    playerList[i] = otherPlayer.copy(tokens = opponentTokens)
                }

                if (capturedTokens.isNotEmpty()) {
                    getsExtraTurn = true
                    playerList[activePlayerIndex] = playerList[activePlayerIndex].copy(
                        hasCapturedOpponent = true
                    )
                }
            }
        }

        val isWinner = playerList[activePlayerIndex].hasWonVariant(variant)

        return MoveOutcome(
            updatedPlayers = playerList,
            movedToken = updatedMovedToken,
            capturedTokens = capturedTokens,
            blockedByShieldCount = blockedByShieldCount,
            reachedHome = reachedHome,
            getsExtraTurn = getsExtraTurn,
            isPlayerWinner = isWinner
        )
    }

    fun isTeamVictory(
        players: List<Player>,
        activePlayer: Player,
        variant: GameVariant = GameVariant.CLASSIC
    ): Boolean {
        val tId = activePlayer.teamId ?: return false
        val teammates = players.filter { it.teamId == tId }
        return teammates.isNotEmpty() && teammates.all { it.hasWonVariant(variant) }
    }

    fun getNextPlayerIndex(
        players: List<Player>,
        currentIndex: Int,
        variant: GameVariant = GameVariant.CLASSIC
    ): Int {
        var next = (currentIndex + 1) % players.size
        var attempts = 0
        while (players[next].hasWonVariant(variant) && attempts < players.size) {
            next = (next + 1) % players.size
            attempts++
        }
        return next
    }

    /**
     * Generates dice roll respecting Admin Pass & Play Win/Lose controls when enabled,
     * otherwise pure natural random dice (1..6).
     */
    fun rollDiceWithAdminControl(
        activePlayer: Player,
        activePlayerIndex: Int,
        allPlayers: List<Player>,
        consecutiveSixes: Int,
        mode: GameMode,
        variant: GameVariant,
        isSixPlayerBoard: Boolean,
        control: PassPlayAdminControl
    ): Int {
        // 1. Exact forced next dice from Admin (if active for this mode)
        val isApplicableMode = (mode == GameMode.PASS_AND_PLAY ||
            mode == GameMode.CLASSIC_2P || mode == GameMode.CLASSIC_3P || mode == GameMode.CLASSIC_4P ||
            control.applyToAllOfflineModes)

        if (!isApplicableMode) {
            return Random.nextInt(1, 7)
        }

        control.forcedNextDice?.let { forced ->
            if (forced in 1..6) return forced
        }

        if (control.controlMode == PassPlayControlMode.AUTO_RANDOM) {
            return Random.nextInt(1, 7)
        }

        // 2. Admin Win / Lose Control
        val rollChance = Random.nextInt(100)
        val shouldApplyBias = rollChance < control.winBiasStrength.coerceIn(30, 100)

        if (shouldApplyBias && activePlayer.color == control.favoredWinnerColor) {
            // Avoid 3 consecutive sixes penalty
            val candidates = if (consecutiveSixes >= 2) (1..5).toList() else (1..6).toList()

            // Check if any candidate directly finishes or captures!
            for (d in candidates.shuffled()) {
                val movable = getMovableTokenIds(activePlayer, d, variant, isSixPlayerBoard)
                if (movable.isNotEmpty()) {
                    val previews = computeMovePreviews(allPlayers, activePlayerIndex, movable, d, isSixPlayerBoard)
                    if (previews.values.any { it.willFinish || it.willCapture }) {
                        return d
                    }
                }
            }

            // If any tokens are still in base and 6 is allowed, strongly favor 6
            if (consecutiveSixes < 2 && activePlayer.tokens.any { it.state == TokenState.IN_BASE }) {
                if (Random.nextInt(100) < 65) return 6
            }

            // Otherwise pick a strong valid roll (4, 5, 6)
            val highValid = candidates.filter { d ->
                d >= 4 && getMovableTokenIds(activePlayer, d, variant, isSixPlayerBoard).isNotEmpty()
            }
            if (highValid.isNotEmpty()) return highValid.random()
        }

        if (shouldApplyBias && activePlayer.color == control.loseNerfedColor) {
            // Avoid 6s, captures, and finishes for the unlucky player
            val lowCandidates = listOf(1, 2, 3, 4).filter { d ->
                val movable = getMovableTokenIds(activePlayer, d, variant, isSixPlayerBoard)
                if (movable.isEmpty()) true
                else {
                    val previews = computeMovePreviews(allPlayers, activePlayerIndex, movable, d, isSixPlayerBoard)
                    previews.values.none { it.willFinish || it.willCapture }
                }
            }
            if (lowCandidates.isNotEmpty()) return lowCandidates.random()
            return Random.nextInt(1, 5)
        }

        return Random.nextInt(1, 7)
    }
}
