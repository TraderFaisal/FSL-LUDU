package com.example.security

import com.example.engine.LudoEngine
import com.example.model.AdminActionResult
import com.example.model.GameVariant
import com.example.model.MatchVerificationRecord
import com.example.model.MatchVerificationStatus
import com.example.model.Player
import com.example.model.PlayerRankingEntry
import com.example.model.TokenState

/**
 * Validates token step boundaries and produces authoritative MatchVerificationRecords.
 * Prevents duplicate wins, out-of-bounds token positions, and invalid variant win claims.
 */
object WinnerVerificationEngine {

    fun maxStepForBoard(isSixPlayerBoard: Boolean, isSnakeBoard: Boolean = false): Int {
        return when {
            isSnakeBoard -> 100
            isSixPlayerBoard -> 83
            else -> 56
        }
    }

    /**
     * Validates whether a proposed token move is structurally legal within board limits.
     * Returns null if valid, or a clear rejection reason string if invalid/tampered.
     */
    fun validateMoveBounds(
        isSixPlayerBoard: Boolean,
        fromStep: Int,
        toStep: Int,
        tokenState: TokenState,
        diceValue: Int,
        isSnakeBoard: Boolean = false
    ): String? {
        val maxStep = maxStepForBoard(isSixPlayerBoard, isSnakeBoard)
        if (diceValue !in 1..12) {
            return "Invalid dice magnitude ($diceValue) for token move."
        }
        if (fromStep < 0 || fromStep > maxStep) {
            return "Source step $fromStep outside board bounds (0..$maxStep)."
        }
        if (toStep < 0 || toStep > maxStep) {
            return "Target step $toStep outside board bounds (0..$maxStep)."
        }
        if (tokenState == TokenState.FINISHED) {
            return "Cannot move an already finished token."
        }
        if (!isSnakeBoard) {
            if (tokenState == TokenState.IN_BASE && toStep != 1) {
                return "Token unlocking from base must land on step 1 (got $toStep)."
            }
            if (tokenState != TokenState.IN_BASE && toStep < fromStep) {
                return "Backward Ludo step movement rejected ($fromStep -> $toStep)."
            }
        }
        return null
    }

    /**
     * Verifies match completion against active variant rules, computes deterministic rankings,
     * and blocks duplicate winner claims.
     */
    fun verifyMatchCompletion(
        roomId: String,
        matchSessionId: String,
        variant: GameVariant,
        players: List<Player>,
        isTeamMode: Boolean,
        totalRolls: Int,
        durationMs: Long,
        stateHash: String,
        alreadyCompleted: Boolean,
        verifiedAtMs: Long,
        requestedWinningTeamId: Int? = null,
        verificationStatus: MatchVerificationStatus = MatchVerificationStatus.VERIFIED,
        customNotes: String? = null
    ): AdminActionResult<MatchVerificationRecord> {
        if (alreadyCompleted) {
            return AdminActionResult.Rejected("Duplicate win blocked: match $roomId is already verified as completed.")
        }
        if (players.isEmpty()) {
            return AdminActionResult.Rejected("Cannot verify winner with empty player list.")
        }

        val isSnakeBoard = players.all { it.tokens.size == 1 }
        val isSixPlayer = !isSnakeBoard && (players.size > 4 || players.any { it.color.ordinal >= 4 })
        val maxStep = maxStepForBoard(isSixPlayer, isSnakeBoard)

        // Integrity check on every token before accepting victory
        for (p in players) {
            for (t in p.tokens) {
                if (t.stepCount < 0 || t.stepCount > maxStep) {
                    return AdminActionResult.Rejected(
                        "Impossible token position for ${p.name} token #${t.id + 1} (step=${t.stepCount}, max=$maxStep)."
                    )
                }
                if (t.state == TokenState.FINISHED && t.stepCount < maxStep) {
                    return AdminActionResult.Rejected(
                        "Corrupted finish state for ${p.name} token #${t.id + 1} (step=${t.stepCount} < $maxStep)."
                    )
                }
            }
        }

        val rankings = players
            .sortedWith(
                compareByDescending<Player> { it.finishedTokensCount }
                    .thenByDescending { it.tokens.sumOf { t -> t.stepCount } }
                    .thenBy { it.id }
            )
            .mapIndexed { idx, p ->
                PlayerRankingEntry(
                    rank = idx + 1,
                    playerId = p.id,
                    playerName = p.name,
                    color = p.color,
                    finishedTokens = p.finishedTokensCount,
                    totalSteps = p.tokens.sumOf { it.stepCount },
                    teamId = p.teamId
                )
            }

        val completedByPlayer = players.associate { it.id to it.finishedTokensCount }

        if (isSnakeBoard) {
            val snakeWinner = players.firstOrNull { p ->
                p.tokens.any { it.state == TokenState.FINISHED && it.stepCount >= 100 }
            } ?: return AdminActionResult.Rejected("No Snake Ludo player reached cell 100.")
            val record = MatchVerificationRecord(
                roomId = roomId,
                matchSessionId = matchSessionId,
                verifiedWinnerId = snakeWinner.id,
                verifiedWinnerName = snakeWinner.name,
                winningTeamId = null,
                finalRankings = rankings,
                completedTokensByPlayer = completedByPlayer,
                totalDiceRolls = totalRolls,
                matchDurationMs = durationMs.coerceAtLeast(0L),
                verificationStatus = verificationStatus,
                verificationNotes = customNotes ?: "Snake Ludo winner ${snakeWinner.name} verified at cell 100.",
                stateHash = stateHash,
                verifiedAtMs = verifiedAtMs
            )
            return AdminActionResult.Success(record, "Snake Ludo winner verified.")
        }

        if (isTeamMode) {
            val candidateTeams = if (requestedWinningTeamId != null) {
                listOf(requestedWinningTeamId)
            } else {
                players.mapNotNull { it.teamId }.distinct()
            }
            val verifiedTeam = candidateTeams.firstOrNull { teamId ->
                val rep = players.firstOrNull { it.teamId == teamId }
                rep != null && LudoEngine.isTeamVictory(players, rep, variant)
            } ?: return AdminActionResult.Rejected("Team victory criteria not satisfied for ${variant.title}.")

            val teamLead = players.firstOrNull { it.teamId == verifiedTeam }
            val record = MatchVerificationRecord(
                roomId = roomId,
                matchSessionId = matchSessionId,
                verifiedWinnerId = teamLead?.id,
                verifiedWinnerName = "Team ${if (verifiedTeam == 1) "Alpha" else "Bravo"}",
                winningTeamId = verifiedTeam,
                finalRankings = rankings,
                completedTokensByPlayer = completedByPlayer,
                totalDiceRolls = totalRolls,
                matchDurationMs = durationMs.coerceAtLeast(0L),
                verificationStatus = verificationStatus,
                verificationNotes = customNotes ?: "Team $verifiedTeam verified under ${variant.title} rules (${players.size}P).",
                stateHash = stateHash,
                verifiedAtMs = verifiedAtMs
            )
            return AdminActionResult.Success(record, "Team victory verified.")
        }

        val soloWinner = players.firstOrNull { it.hasWonVariant(variant) }
            ?: return AdminActionResult.Rejected("No player meets win threshold for ${variant.title}.")

        val record = MatchVerificationRecord(
            roomId = roomId,
            matchSessionId = matchSessionId,
            verifiedWinnerId = soloWinner.id,
            verifiedWinnerName = soloWinner.name,
            winningTeamId = null,
            finalRankings = rankings,
            completedTokensByPlayer = completedByPlayer,
            totalDiceRolls = totalRolls,
            matchDurationMs = durationMs.coerceAtLeast(0L),
            verificationStatus = verificationStatus,
            verificationNotes = customNotes ?: "Winner ${soloWinner.name} verified (${soloWinner.finishedTokensCount} finished) under ${variant.title}.",
            stateHash = stateHash,
            verifiedAtMs = verifiedAtMs
        )
        return AdminActionResult.Success(record, "Winner verified.")
    }
}
