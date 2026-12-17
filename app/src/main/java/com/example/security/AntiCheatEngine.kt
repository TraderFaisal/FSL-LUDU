package com.example.security

import com.example.model.AntiCheatEventType
import com.example.model.PlayerRiskProfile
import com.example.model.SuspiciousActivityEvent
import com.example.model.SuspiciousReviewStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

/**
 * Real-time Anti-Cheat Intelligence Engine.
 *
 * Detects abnormal dice/move/frequency/connection/position/escalation signals,
 * maintains per-player and per-room risk scores, and enforces manual human Admin review
 * before any punitive enforcement (never auto-bans on unreviewed suspicion).
 */
class AntiCheatEngine(
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val onPersistEvent: (SuspiciousActivityEvent) -> Unit = {}
) {
    private val lock = Any()
    private val secureRandom = SecureRandom()

    private val events = mutableListOf<SuspiciousActivityEvent>()
    private val actionWindows = mutableMapOf<String, ArrayDeque<Long>>()
    private val lastFreqFlagAt = mutableMapOf<String, Long>()
    private val connectionSwitchWindows = mutableMapOf<String, ArrayDeque<Long>>()

    private val _suspiciousEvents = MutableStateFlow<List<SuspiciousActivityEvent>>(emptyList())
    val suspiciousEvents: StateFlow<List<SuspiciousActivityEvent>> = _suspiciousEvents.asStateFlow()

    private val _playerRiskProfiles = MutableStateFlow<List<PlayerRiskProfile>>(emptyList())
    val playerRiskProfiles: StateFlow<List<PlayerRiskProfile>> = _playerRiskProfiles.asStateFlow()

    companion object {
        private const val FREQ_WINDOW_MS = 2_000L
        private const val MAX_ACTIONS_PER_WINDOW = 12
        private const val RECONNECT_WINDOW_MS = 15_000L
        private const val RECONNECT_BURST_THRESHOLD = 4
        private const val MAX_STORED_EVENTS = 400
    }

    fun hydrateEvents(persisted: List<SuspiciousActivityEvent>) {
        if (persisted.isEmpty()) return
        synchronized(lock) {
            val existingIds = events.mapTo(HashSet()) { it.eventId }
            val merged = (events + persisted.filter { !existingIds.contains(it.eventId) })
                .sortedByDescending { it.timestampMs }
                .take(MAX_STORED_EVENTS)
            events.clear()
            events.addAll(merged)
            publishLocked()
        }
    }

    fun recordActionFrequencyCheck(
        roomId: String,
        matchSessionId: String,
        playerId: String,
        playerName: String
    ): SuspiciousActivityEvent? {
        val now = timeProvider()
        val shouldFlag = synchronized(lock) {
            val key = "$roomId:$playerId"
            val q = actionWindows.getOrPut(key) { ArrayDeque() }
            while (q.isNotEmpty() && now - q.first() > FREQ_WINDOW_MS) {
                q.removeFirst()
            }
            q.addLast(now)
            val prevFlag = lastFreqFlagAt[key] ?: 0L
            if (q.size > MAX_ACTIONS_PER_WINDOW && now - prevFlag >= FREQ_WINDOW_MS) {
                lastFreqFlagAt[key] = now
                q.size
            } else null
        }
        return if (shouldFlag != null) {
            recordSignal(
                roomId = roomId,
                matchSessionId = matchSessionId,
                playerId = playerId,
                playerName = playerName,
                eventType = AntiCheatEventType.ABNORMAL_EVENT_FREQUENCY,
                details = "Burst rate detected: $shouldFlag actions in ${FREQ_WINDOW_MS}ms",
                timestampMs = now
            )
        } else null
    }

    fun recordConnectionSwitch(
        roomId: String,
        matchSessionId: String,
        playerId: String,
        playerName: String,
        connected: Boolean
    ): SuspiciousActivityEvent? {
        val now = timeProvider()
        val burstCount = synchronized(lock) {
            val key = "$roomId:$playerId"
            val q = connectionSwitchWindows.getOrPut(key) { ArrayDeque() }
            while (q.isNotEmpty() && now - q.first() > RECONNECT_WINDOW_MS) {
                q.removeFirst()
            }
            q.addLast(now)
            if (q.size >= RECONNECT_BURST_THRESHOLD) q.size else null
        }
        return if (burstCount != null) {
            recordSignal(
                roomId = roomId,
                matchSessionId = matchSessionId,
                playerId = playerId,
                playerName = playerName,
                eventType = AntiCheatEventType.RECONNECT_ABUSE,
                details = "Rapid disconnect/reconnect cycling ($burstCount switches in 15s, latest connected=$connected)",
                timestampMs = now
            )
        } else null
    }

    fun recordSignal(
        roomId: String,
        matchSessionId: String,
        playerId: String,
        playerName: String,
        eventType: AntiCheatEventType,
        details: String,
        timestampMs: Long = timeProvider(),
        extraSeverity: Int = 0
    ): SuspiciousActivityEvent {
        val event = SuspiciousActivityEvent(
            eventId = "AC-${randomHex(6)}",
            roomId = roomId,
            matchSessionId = matchSessionId.ifBlank { roomId },
            playerId = playerId.ifBlank { "UNKNOWN" },
            playerName = playerName.ifBlank { playerId.ifBlank { "Unknown Player" } },
            eventType = eventType,
            severityWeight = (eventType.defaultSeverityWeight + extraSeverity).coerceIn(1, 100),
            details = details.take(320),
            reviewStatus = SuspiciousReviewStatus.PENDING_REVIEW,
            reviewedBy = "",
            reviewNote = "",
            timestampMs = timestampMs
        )

        synchronized(lock) {
            events.add(0, event)
            if (events.size > MAX_STORED_EVENTS) {
                events.removeAt(events.lastIndex)
            }
            publishLocked()
        }
        onPersistEvent(event)
        return event
    }

    fun reviewEvent(
        eventId: String,
        reviewedBy: String,
        decision: SuspiciousReviewStatus,
        note: String
    ): SuspiciousActivityEvent? {
        val updated = synchronized(lock) {
            val idx = events.indexOfFirst { it.eventId == eventId }
            if (idx < 0) return@synchronized null
            val next = events[idx].copy(
                reviewStatus = decision,
                reviewedBy = reviewedBy.ifBlank { "ADMIN" },
                reviewNote = note.trim().take(240)
            )
            events[idx] = next
            publishLocked()
            next
        }
        if (updated != null) {
            onPersistEvent(updated)
        }
        return updated
    }

    fun getRoomRiskSummary(roomId: String): Pair<Int, Int> = synchronized(lock) {
        val roomEvents = events.filter { it.roomId == roomId && it.reviewStatus != SuspiciousReviewStatus.DISMISSED }
        if (roomEvents.isEmpty()) return 0 to 0
        val score = roomEvents.sumOf { ev ->
            if (ev.reviewStatus == SuspiciousReviewStatus.CONFIRMED_ABUSE) {
                (ev.severityWeight * 3) / 2
            } else {
                ev.severityWeight
            }
        }.coerceIn(0, 100)
        score to roomEvents.size
    }

    fun hasConfirmedAbuse(playerId: String): Boolean = synchronized(lock) {
        events.any { it.playerId == playerId && it.reviewStatus == SuspiciousReviewStatus.CONFIRMED_ABUSE }
    }

    fun getEventsForRoom(roomId: String): List<SuspiciousActivityEvent> = synchronized(lock) {
        events.filter { it.roomId == roomId }
    }

    private fun publishLocked() {
        val copy = events.toList()
        _suspiciousEvents.value = copy

        val grouped = copy.groupBy { it.playerId }
        val profiles = grouped.map { (playerId, list) ->
            val latest = list.maxByOrNull { it.timestampMs } ?: list.first()
            val pending = list.count { it.reviewStatus == SuspiciousReviewStatus.PENDING_REVIEW }
            val confirmed = list.count { it.reviewStatus == SuspiciousReviewStatus.CONFIRMED_ABUSE }
            val rawScore = list.sumOf { ev ->
                when (ev.reviewStatus) {
                    SuspiciousReviewStatus.DISMISSED -> 0
                    SuspiciousReviewStatus.CONFIRMED_ABUSE -> (ev.severityWeight * 3) / 2
                    SuspiciousReviewStatus.PENDING_REVIEW -> ev.severityWeight
                }
            }
            PlayerRiskProfile(
                playerId = playerId,
                playerName = latest.playerName,
                riskScore = rawScore.coerceIn(0, 100),
                totalSuspiciousEvents = list.size,
                pendingReviewCount = pending,
                confirmedAbuseCount = confirmed,
                lastFlagAtMs = latest.timestampMs,
                lastRoomId = latest.roomId,
                recentSignals = list.take(5).map { it.eventType }.distinct()
            )
        }.sortedByDescending { it.riskScore }

        _playerRiskProfiles.value = profiles
    }

    private fun randomHex(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02X".format(it) }
    }
}
