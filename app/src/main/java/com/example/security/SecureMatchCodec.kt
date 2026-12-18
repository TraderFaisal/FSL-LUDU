package com.example.security

import com.example.model.DiceProbabilityConfig
import com.example.model.DiceRollRecord
import com.example.model.DiceValidationStatus
import com.example.model.MatchVerificationRecord
import com.example.model.MatchVerificationStatus
import com.example.model.PlayerColor
import com.example.model.PlayerPositionSnapshot
import com.example.model.PlayerRankingEntry

/**
 * Pure-Kotlin deterministic codec for persisting room snapshots & verification records
 * in Room DB without Android-only JSON runtime dependencies.
 */
object SecureMatchCodec {

    fun encodePlayers(players: List<PlayerPositionSnapshot>): String {
        return players.joinToString("\n") { p ->
            listOf(
                esc(p.playerId),
                esc(p.playerName),
                p.color.name,
                p.isAI.toString(),
                p.isConnected.toString(),
                p.teamId?.toString() ?: "",
                esc(p.tokenSummary),
                p.finishedCount.toString(),
                p.totalSteps.toString(),
                p.capturedCount.toString(),
                p.safeZoneTokens.toString()
            ).joinToString("|")
        }
    }

    fun decodePlayers(raw: String): List<PlayerPositionSnapshot> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split("|")
            if (parts.size < 9) return@mapNotNull null
            val color = runCatching { PlayerColor.valueOf(parts[2]) }.getOrDefault(PlayerColor.RED)
            PlayerPositionSnapshot(
                playerId = unesc(parts[0]),
                playerName = unesc(parts[1]),
                color = color,
                isAI = parts[3].toBooleanStrictOrNull() ?: false,
                isConnected = parts[4].toBooleanStrictOrNull() ?: true,
                teamId = parts[5].toIntOrNull(),
                tokenSummary = unesc(parts[6]),
                finishedCount = parts[7].toIntOrNull() ?: 0,
                totalSteps = parts[8].toIntOrNull() ?: 0,
                capturedCount = parts.getOrNull(9)?.toIntOrNull() ?: 0,
                safeZoneTokens = parts.getOrNull(10)?.toIntOrNull() ?: 0
            )
        }.toList()
    }

    fun encodeDiceHistory(history: List<DiceRollRecord>): String {
        return history.joinToString("\n") { r ->
            listOf(
                r.sequenceNumber.toString(),
                r.turnNumber.toString(),
                esc(r.playerId),
                esc(r.playerName),
                r.playerColor.name,
                r.diceValue.toString(),
                esc(r.rollNonce),
                r.isTestOverride.toString(),
                r.timestampMs.toString(),
                esc(r.eventId),
                esc(r.roomId),
                esc(r.matchId),
                r.validationStatus.name
            ).joinToString("|")
        }
    }

    fun decodeDiceHistory(raw: String): List<DiceRollRecord> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split("|")
            if (parts.size < 9) return@mapNotNull null
            val color = runCatching { PlayerColor.valueOf(parts[4]) }.getOrDefault(PlayerColor.RED)
            val seq = parts[0].toIntOrNull() ?: 0
            val isOverride = parts[7].toBooleanStrictOrNull() ?: false
            val defaultValStatus = if (isOverride) DiceValidationStatus.TEST_OVERRIDE else DiceValidationStatus.VERIFIED
            DiceRollRecord(
                sequenceNumber = seq,
                turnNumber = parts[1].toIntOrNull() ?: 1,
                playerId = unesc(parts[2]),
                playerName = unesc(parts[3]),
                playerColor = color,
                diceValue = parts[5].toIntOrNull() ?: 1,
                rollNonce = unesc(parts[6]),
                isTestOverride = isOverride,
                timestampMs = parts[8].toLongOrNull() ?: 0L,
                eventId = parts.getOrNull(9)?.let(::unesc)?.ifBlank { "EVT-$seq" } ?: "EVT-$seq",
                roomId = parts.getOrNull(10)?.let(::unesc) ?: "",
                matchId = parts.getOrNull(11)?.let(::unesc) ?: "",
                validationStatus = parts.getOrNull(12)?.let { DiceValidationStatus.fromString(it) } ?: defaultValStatus
            )
        }.toList()
    }

    fun encodeVerification(record: MatchVerificationRecord?): String {
        if (record == null) return ""
        val header = listOf(
            esc(record.roomId),
            esc(record.matchSessionId),
            esc(record.verifiedWinnerId ?: ""),
            esc(record.verifiedWinnerName ?: ""),
            record.winningTeamId?.toString() ?: "",
            record.totalDiceRolls.toString(),
            record.matchDurationMs.toString(),
            record.verificationStatus.name,
            esc(record.verificationNotes),
            esc(record.stateHash),
            record.verifiedAtMs.toString()
        ).joinToString("|")
        val rankings = record.finalRankings.joinToString("\n") { r ->
            listOf(
                r.rank.toString(),
                esc(r.playerId),
                esc(r.playerName),
                r.color.name,
                r.finishedTokens.toString(),
                r.totalSteps.toString(),
                r.teamId?.toString() ?: ""
            ).joinToString("|")
        }
        return if (rankings.isBlank()) header else "$header\n$rankings"
    }

    fun decodeVerification(raw: String): MatchVerificationRecord? {
        if (raw.isBlank()) return null
        val lines = raw.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return null
        val h = lines[0].split("|")
        if (h.size < 11) return null
        val rankings = lines.drop(1).mapNotNull { line ->
            val p = line.split("|")
            if (p.size < 7) return@mapNotNull null
            PlayerRankingEntry(
                rank = p[0].toIntOrNull() ?: 1,
                playerId = unesc(p[1]),
                playerName = unesc(p[2]),
                color = runCatching { PlayerColor.valueOf(p[3]) }.getOrDefault(PlayerColor.RED),
                finishedTokens = p[4].toIntOrNull() ?: 0,
                totalSteps = p[5].toIntOrNull() ?: 0,
                teamId = p[6].toIntOrNull()
            )
        }
        return MatchVerificationRecord(
            roomId = unesc(h[0]),
            matchSessionId = unesc(h[1]),
            verifiedWinnerId = unesc(h[2]).ifBlank { null },
            verifiedWinnerName = unesc(h[3]).ifBlank { null },
            winningTeamId = h[4].toIntOrNull(),
            finalRankings = rankings,
            completedTokensByPlayer = rankings.associate { it.playerId to it.finishedTokens },
            totalDiceRolls = h[5].toIntOrNull() ?: 0,
            matchDurationMs = h[6].toLongOrNull() ?: 0L,
            verificationStatus = MatchVerificationStatus.fromString(h[7]),
            verificationNotes = unesc(h[8]),
            stateHash = unesc(h[9]),
            verifiedAtMs = h[10].toLongOrNull() ?: 0L
        )
    }

    fun encodeProbabilityConfig(config: DiceProbabilityConfig): String {
        val w = listOf(1, 2, 3, 4, 5, 6).joinToString(",") { face -> "${config.weightFor(face)}" }
        return listOf(
            esc(config.presetName),
            config.isPaused.toString(),
            w
        ).joinToString("|")
    }

    fun decodeProbabilityConfig(raw: String): DiceProbabilityConfig {
        if (raw.isBlank()) return DiceProbabilityConfig()
        val parts = raw.split("|")
        if (parts.size < 3) return DiceProbabilityConfig()
        val presetName = unesc(parts[0]).ifBlank { "Custom" }
        val isPaused = parts[1].toBooleanStrictOrNull() ?: false
        val nums = parts[2].split(",").mapNotNull { it.toIntOrNull() }
        if (nums.size != 6) return DiceProbabilityConfig()
        val cfg = DiceProbabilityConfig(
            face1Pct = nums[0],
            face2Pct = nums[1],
            face3Pct = nums[2],
            face4Pct = nums[3],
            face5Pct = nums[4],
            face6Pct = nums[5],
            isPaused = isPaused,
            presetName = presetName
        )
        return if (cfg.isValid()) cfg else DiceProbabilityConfig()
    }

    private fun esc(value: String): String =
        value.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A")

    private fun unesc(value: String): String =
        value.replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")
}
