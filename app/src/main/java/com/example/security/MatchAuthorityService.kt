package com.example.security

import com.example.engine.LudoEngine
import com.example.model.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow

/**
 * Trusted server-side Match Authority, Universal Room Engine & Fair Dice Engine.
 *
 * Security invariants:
 * 1. Cryptographically random Room ID (FLR-...), Match Session ID (SES-...), and collision-free Room Code.
 * 2. ZERO separate per-room admin tokens: all privileged commands authenticate exclusively through
 *    the existing AdminAuthService + Google RBAC session.
 * 3. Exclusive server-side SecureRandom(1..6) dice generation with single-use rollNonce replay protection,
 *    turn ownership, connection guard, and per-room Mutex concurrency guards.
 * 4. Strict isolation between competitive/local rooms and PRIVATE_TESTING sandboxes.
 * 5. Integrated WinnerVerificationEngine and AntiCheatEngine with real-time analytics.
 */
class MatchAuthorityService(
    private val adminAuth: AdminAuthService,
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val persistRoomCallback: (AdminRoomSnapshot) -> Unit = {},
    private val persistEventCallback: (MatchEventRecord) -> Unit = {},
    val antiCheatEngine: AntiCheatEngine = AntiCheatEngine(timeProvider = timeProvider)
) {
    private val secureRandom = SecureRandom()
    private val rooms = ConcurrentHashMap<String, InternalRoomState>()

    private val _liveRoomSnapshots = MutableStateFlow<List<AdminRoomSnapshot>>(emptyList())
    val liveRoomSnapshots: StateFlow<List<AdminRoomSnapshot>> = _liveRoomSnapshots.asStateFlow()

    private val _roomEventsFeed = MutableStateFlow<List<MatchEventRecord>>(emptyList())
    val roomEventsFeed: StateFlow<List<MatchEventRecord>> = _roomEventsFeed.asStateFlow()

    private val _roomSyncBroadcast = MutableSharedFlow<RoomSyncPacket>(extraBufferCapacity = 64)
    val roomSyncBroadcast: SharedFlow<RoomSyncPacket> = _roomSyncBroadcast.asSharedFlow()

    val suspiciousEvents: StateFlow<List<SuspiciousActivityEvent>> = antiCheatEngine.suspiciousEvents
    val playerRiskProfiles: StateFlow<List<PlayerRiskProfile>> = antiCheatEngine.playerRiskProfiles

    data class CreatedRoomHandle(
        val roomId: String,
        val displayCode: String,
        val expectedRollNonce: String,
        val environment: MatchEnvironment,
        val startedAtMs: Long,
        val matchSessionId: String = roomId,
        val roomType: RoomType = RoomType.PUBLIC
    )

    data class RoomSyncPacket(
        val roomId: String,
        val status: MatchStatus,
        val sequenceNumber: Int,
        val currentTurnIndex: Int,
        val expectedRollNonce: String,
        val stateHash: String,
        val players: List<Player>,
        val lastRoll: DiceRollRecord? = null,
        val winnerSummary: String? = null,
        val isTeamMode: Boolean = false,
        val winningTeamId: Int? = null,
        val bannerMessage: String? = null,
        val matchSessionId: String = roomId,
        val winnerVerification: MatchVerificationRecord? = null
    )

    private class InternalRoomState(
        val roomId: String,
        val matchSessionId: String,
        val displayCode: String,
        val mode: GameMode,
        val variant: GameVariant,
        val environment: MatchEnvironment,
        val roomType: RoomType,
        val startedAtMs: Long,
        var lastActivityAtMs: Long = startedAtMs,
        var endedAtMs: Long? = null,
        var pausedDurationMs: Long = 0L,
        var pauseStartedAtMs: Long? = null,
        var status: MatchStatus = MatchStatus.ACTIVE,
        var players: List<Player>,
        val initialPlayersSnapshot: List<Player> = players.map { p ->
            p.copy(tokens = p.tokens.map { it.copy() })
        },
        var currentTurnIndex: Int = 0,
        var turnCount: Int = 1,
        var totalRolls: Int = 0,
        var expectedRollNonce: String,
        var hasRolledThisStep: Boolean = false,
        var sequenceNumber: Int = 0,
        var winnerSummary: String? = null,
        var cancellationReason: String? = null,
        var isTeamMode: Boolean = false,
        var winningTeamId: Int? = null,
        var forcedTestDice: Int? = null,
        var isOwnerControlled: Boolean = false,
        val diceSequenceQueue: MutableList<Int> = mutableListOf(),
        var repeatRollTarget: Int? = null,
        var repeatRemaining: Int = 0,
        var diceProbabilityConfig: DiceProbabilityConfig = DiceProbabilityConfig(),
        var winnerVerification: MatchVerificationRecord? = null,
        val captureCounts: MutableMap<String, Int> = mutableMapOf(),
        val diceHistory: MutableList<DiceRollRecord> = mutableListOf(),
        val events: MutableList<MatchEventRecord> = mutableListOf(),
        val usedNonces: MutableSet<String> = mutableSetOf(),
        val mutex: Mutex = Mutex()
    )

    private fun isOwnerControlPermittedLocked(room: InternalRoomState): Boolean =
        room.environment != MatchEnvironment.PUBLIC_COMPETITIVE &&
            (room.environment == MatchEnvironment.PRIVATE_TESTING ||
                room.environment == MatchEnvironment.LOCAL_PASS_PLAY ||
                room.isOwnerControlled)

    private fun rollWeightedSecureDice(cfg: DiceProbabilityConfig): Int {
        val sample = secureRandom.nextInt(100)
        var cumulative = 0
        for (face in 1..6) {
            cumulative += cfg.weightFor(face)
            if (sample < cumulative) return face
        }
        return 6
    }

    fun hydratePersistedHistory(
        persistedRooms: List<AdminRoomSnapshot>,
        persistedEvents: List<MatchEventRecord>,
        persistedSuspicious: List<SuspiciousActivityEvent> = emptyList()
    ) {
        if (rooms.isEmpty() && persistedRooms.isNotEmpty()) {
            _liveRoomSnapshots.value = persistedRooms
        }
        if (_roomEventsFeed.value.isEmpty() && persistedEvents.isNotEmpty()) {
            _roomEventsFeed.value = persistedEvents
        }
        if (persistedSuspicious.isNotEmpty()) {
            antiCheatEngine.hydrateEvents(persistedSuspicious)
        }
    }

    /**
     * Generates a unique, unpredictable room code not currently active on another room.
     */
    fun generateUniqueDisplayCode(): String {
        val activeCodes = rooms.values
            .filter { !it.status.isTerminal() }
            .mapTo(HashSet()) { it.displayCode }
        var candidate: String
        var attempts = 0
        do {
            candidate = "FSL" + randomAlnum(6)
            attempts++
        } while (attempts < 32 && activeCodes.contains(candidate))
        return candidate
    }

    /**
     * Creates an authoritative room with a cryptographically random Room ID, Match Session ID,
     * and collision-free Room Join Code. No per-room admin tokens are ever generated or stored.
     */
    suspend fun createRoom(
        mode: GameMode,
        variant: GameVariant,
        players: List<Player>,
        environment: MatchEnvironment,
        isTeamMode: Boolean = false,
        initialStatus: MatchStatus = MatchStatus.ACTIVE,
        adminSessionToken: String? = null,
        roomType: RoomType = RoomType.defaultFor(mode, environment),
        preferredDisplayCode: String? = null,
        isOwnerControlled: Boolean = false
    ): AdminActionResult<CreatedRoomHandle> {
        if (environment == MatchEnvironment.PUBLIC_COMPETITIVE && isOwnerControlled) {
            return AdminActionResult.Rejected("Public competitive matches cannot enable Owner Control mode.")
        }
        if (environment == MatchEnvironment.PRIVATE_TESTING || roomType == RoomType.PRIVATE_TEST || isOwnerControlled) {
            val authGate = authorizeWithEscalationLog(
                adminSessionToken,
                if (isOwnerControlled) "CREATE_OWNER_CONTROLLED_ROOM" else "CREATE_PRIVATE_TEST_ROOM",
                null
            )
            authGate.asFailureOrNull()?.let { return it }
        }

        val now = timeProvider()
        val roomId = "FLR-" + randomHex(12)
        val matchSessionId = "SES-" + randomHex(8)
        val resolvedCode = preferredDisplayCode
            ?.trim()
            ?.uppercase()
            ?.takeIf { code ->
                code.length >= 6 && rooms.values.none { it.displayCode == code && !it.status.isTerminal() }
            }
            ?: generateUniqueDisplayCode()
        val initialNonce = randomHex(16)
        val resolvedRoomType = if (environment == MatchEnvironment.PRIVATE_TESTING) RoomType.PRIVATE_TEST else roomType

        val internal = InternalRoomState(
            roomId = roomId,
            matchSessionId = matchSessionId,
            displayCode = resolvedCode,
            mode = mode,
            variant = variant,
            environment = environment,
            roomType = resolvedRoomType,
            startedAtMs = now,
            lastActivityAtMs = now,
            status = initialStatus,
            players = players,
            expectedRollNonce = initialNonce,
            isTeamMode = isTeamMode,
            isOwnerControlled = isOwnerControlled || environment == MatchEnvironment.PRIVATE_TESTING
        )

        internal.mutex.withLock {
            appendEventLocked(
                room = internal,
                eventType = MatchEventType.ROOM_CREATED,
                actorId = players.firstOrNull()?.id ?: "SYSTEM",
                actorColor = players.firstOrNull()?.color?.name ?: "SYSTEM",
                diceValue = null,
                rollNonce = initialNonce,
                details = "Room $resolvedCode [${resolvedRoomType.badgeText}] created in ${environment.title} (${players.size}P ${variant.title})"
            )
            rooms[roomId] = internal
        }

        if (environment == MatchEnvironment.PRIVATE_TESTING) {
            adminAuth.logAuthorizedAction("CREATE_PRIVATE_TEST_ROOM", roomId, "Private testing sandbox initialized (${players.size}P)")
        }

        publishAndPersist(internal)
        return AdminActionResult.Success(
            CreatedRoomHandle(
                roomId = roomId,
                displayCode = resolvedCode,
                expectedRollNonce = initialNonce,
                environment = environment,
                startedAtMs = now,
                matchSessionId = matchSessionId,
                roomType = resolvedRoomType
            )
        )
    }

    /**
     * Joins an active/waiting room by Room Code, or cleanly recovers a temporarily disconnected player's seat.
     */
    suspend fun joinRoomByCode(code: String, joiningPlayer: Player): AdminActionResult<RoomSyncPacket> {
        val normalized = code.trim().uppercase()
        if (normalized.isBlank()) return AdminActionResult.Rejected("Room code is required.")
        val room = rooms.values.firstOrNull { it.displayCode.equals(normalized, ignoreCase = true) && !it.status.isTerminal() }
            ?: return AdminActionResult.Rejected("No active room found for code $normalized.")

        val packet = room.mutex.withLock {
            room.lastActivityAtMs = timeProvider()
            val existingIdx = room.players.indexOfFirst { it.id == joiningPlayer.id }
            if (existingIdx >= 0) {
                room.players = room.players.mapIndexed { idx, p ->
                    if (idx == existingIdx) p.copy(isConnected = true, isDisconnected = false) else p
                }
                val ev = appendEventLocked(
                    room = room,
                    eventType = MatchEventType.PLAYER_RECONNECT,
                    actorId = joiningPlayer.id,
                    actorColor = room.players[existingIdx].color.name,
                    diceValue = null,
                    rollNonce = room.expectedRollNonce,
                    details = "${joiningPlayer.name} recovered seat in ${room.displayCode}"
                )
                return@withLock RoomSyncPacket(
                    roomId = room.roomId,
                    status = room.status,
                    sequenceNumber = room.sequenceNumber,
                    currentTurnIndex = room.currentTurnIndex,
                    expectedRollNonce = room.expectedRollNonce,
                    stateHash = ev.stateHash,
                    players = room.players,
                    isTeamMode = room.isTeamMode,
                    winningTeamId = room.winningTeamId,
                    bannerMessage = "${joiningPlayer.name} reconnected & synced state",
                    matchSessionId = room.matchSessionId
                )
            }

            if (room.players.size >= 6) {
                return@withLock null
            }

            val palette = PlayerColor.forPlayerCount((room.players.size + 1).coerceIn(2, 6))
            val usedColors = room.players.mapTo(HashSet()) { it.color }
            val assignedColor = palette.firstOrNull { !usedColors.contains(it) } ?: PlayerColor.entries[room.players.size % PlayerColor.entries.size]
            val seat = joiningPlayer.copy(
                color = assignedColor,
                isReady = true,
                isConnected = true,
                isDisconnected = false,
                tokens = (0..3).map { Token(id = it, color = assignedColor, tokenIndex = it) }
            )
            room.players = room.players + seat
            val ev = appendEventLocked(
                room = room,
                eventType = MatchEventType.TEST_ACTION,
                actorId = seat.id,
                actorColor = seat.color.name,
                diceValue = null,
                rollNonce = room.expectedRollNonce,
                details = "${seat.name} joined room ${room.displayCode}"
            )
            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = room.expectedRollNonce,
                stateHash = ev.stateHash,
                players = room.players,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "${seat.name} joined ${room.displayCode}",
                matchSessionId = room.matchSessionId
            )
        } ?: return AdminActionResult.Rejected("Room ${room.displayCode} is already full.")

        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return AdminActionResult.Success(packet, "Joined room ${room.displayCode}")
    }

    /**
     * Authoritative server-side dice roll using java.security.SecureRandom.
     * Prevents client forgery, duplicate rolls in the same turn step, nonce replay, and race conditions.
     */
    suspend fun rollServerDice(
        roomId: String,
        playerId: String,
        rollNonce: String,
        expectedTurnNumber: Int? = null
    ): AuthoritativeRollResult {
        val room = rooms[roomId] ?: return AuthoritativeRollResult(
            accepted = false,
            roomId = roomId,
            diceValue = 1,
            rollNonce = rollNonce,
            nextExpectedNonce = "",
            sequenceNumber = 0,
            stateHash = "",
            rejectionReason = "Room not found."
        )

        val actorName = room.players.firstOrNull { it.id == playerId }?.name ?: playerId
        antiCheatEngine.recordActionFrequencyCheck(roomId, room.matchSessionId, playerId, actorName)

        var flagSignal: AntiCheatEventType? = null
        var flagDetails = ""

        val (result, syncPacket) = room.mutex.withLock {
            room.lastActivityAtMs = timeProvider()
            if (room.status != MatchStatus.ACTIVE) {
                flagSignal = AntiCheatEventType.INVALID_STATE_TRANSITION
                flagDetails = "Attempted dice roll while room status=${room.status.label}"
                return@withLock AuthoritativeRollResult(
                    accepted = false,
                    roomId = roomId,
                    diceValue = 1,
                    rollNonce = rollNonce,
                    nextExpectedNonce = room.expectedRollNonce,
                    sequenceNumber = room.sequenceNumber,
                    stateHash = computeStateHashLocked(room),
                    rejectionReason = "Match is ${room.status.label}. Rolling is disabled.",
                    matchSessionId = room.matchSessionId
                ) to null
            }

            val currentPlayer = room.players.getOrNull(room.currentTurnIndex)
                ?: return@withLock AuthoritativeRollResult(
                    accepted = false,
                    roomId = roomId,
                    diceValue = 1,
                    rollNonce = rollNonce,
                    nextExpectedNonce = room.expectedRollNonce,
                    sequenceNumber = room.sequenceNumber,
                    stateHash = computeStateHashLocked(room),
                    rejectionReason = "No active player at turn index.",
                    matchSessionId = room.matchSessionId
                ) to null

            if (currentPlayer.id != playerId) {
                flagSignal = AntiCheatEventType.OUT_OF_TURN_ACTION
                flagDetails = "Player $playerId attempted dice roll during ${currentPlayer.id}'s turn"
                return@withLock AuthoritativeRollResult(
                    accepted = false,
                    roomId = roomId,
                    diceValue = 1,
                    rollNonce = rollNonce,
                    nextExpectedNonce = room.expectedRollNonce,
                    sequenceNumber = room.sequenceNumber,
                    stateHash = computeStateHashLocked(room),
                    rejectionReason = "Turn ownership mismatch: expected ${currentPlayer.id}.",
                    matchSessionId = room.matchSessionId
                ) to null
            }

            if (!currentPlayer.isConnected) {
                flagSignal = AntiCheatEventType.INVALID_STATE_TRANSITION
                flagDetails = "Disconnected player ${currentPlayer.name} attempted roll"
                return@withLock AuthoritativeRollResult(
                    accepted = false,
                    roomId = roomId,
                    diceValue = 1,
                    rollNonce = rollNonce,
                    nextExpectedNonce = room.expectedRollNonce,
                    sequenceNumber = room.sequenceNumber,
                    stateHash = computeStateHashLocked(room),
                    rejectionReason = "Player ${currentPlayer.name} is disconnected.",
                    matchSessionId = room.matchSessionId
                ) to null
            }

            if (expectedTurnNumber != null && expectedTurnNumber != room.turnCount) {
                flagSignal = AntiCheatEventType.REPEATED_INVALID_DICE
                flagDetails = "Stale turn roll attempt ($expectedTurnNumber != ${room.turnCount})"
                return@withLock AuthoritativeRollResult(
                    accepted = false,
                    roomId = roomId,
                    diceValue = 1,
                    rollNonce = rollNonce,
                    nextExpectedNonce = room.expectedRollNonce,
                    sequenceNumber = room.sequenceNumber,
                    stateHash = computeStateHashLocked(room),
                    rejectionReason = "Stale turn number ($expectedTurnNumber != ${room.turnCount}).",
                    matchSessionId = room.matchSessionId
                ) to null
            }

            if (room.hasRolledThisStep || room.usedNonces.contains(rollNonce) || rollNonce != room.expectedRollNonce) {
                flagSignal = AntiCheatEventType.DUPLICATE_MOVE_REQUEST
                flagDetails = "Blocked nonce replay or duplicate roll in turn ${room.turnCount}"
                return@withLock AuthoritativeRollResult(
                    accepted = false,
                    roomId = roomId,
                    diceValue = 1,
                    rollNonce = rollNonce,
                    nextExpectedNonce = room.expectedRollNonce,
                    sequenceNumber = room.sequenceNumber,
                    stateHash = computeStateHashLocked(room),
                    rejectionReason = "Replay or duplicate roll blocked.",
                    matchSessionId = room.matchSessionId
                ) to null
            }

            room.usedNonces.add(rollNonce)
            room.hasRolledThisStep = true

            // Strictly isolate any owner dice overrides / weighted distributions to non-public rooms only!
            var overrideSourceLabel: String? = null
            val overrideDice = if (isOwnerControlPermittedLocked(room)) {
                val queued = room.diceSequenceQueue.firstOrNull()?.takeIf { it in 1..6 }
                if (queued != null) {
                    room.diceSequenceQueue.removeAt(0)
                    overrideSourceLabel = "OWNER QUEUE"
                    queued
                } else {
                    val forced = room.forcedTestDice?.takeIf { it in 1..6 }
                    if (forced != null) {
                        room.forcedTestDice = null
                        overrideSourceLabel = "OWNER NEXT DICE"
                        forced
                    } else if (room.repeatRemaining > 0 && room.repeatRollTarget in 1..6) {
                        val rep = room.repeatRollTarget!!
                        room.repeatRemaining--
                        if (room.repeatRemaining <= 0) room.repeatRollTarget = null
                        overrideSourceLabel = "OWNER REPEAT (${room.repeatRemaining} left)"
                        rep
                    } else null
                }
            } else null

            val usedWeightedProb = overrideDice == null &&
                isOwnerControlPermittedLocked(room) &&
                room.isOwnerControlled &&
                !room.diceProbabilityConfig.isPaused &&
                !room.diceProbabilityConfig.isUniform() &&
                room.diceProbabilityConfig.isValid()

            val rolledValue = when {
                overrideDice != null -> overrideDice
                usedWeightedProb -> rollWeightedSecureDice(room.diceProbabilityConfig)
                else -> (secureRandom.nextInt(6) + 1)
            }
            val isControlledOutcome = overrideDice != null || usedWeightedProb
            room.totalRolls++

            room.players = room.players.mapIndexed { idx, p ->
                if (idx == room.currentTurnIndex) p.copy(lastDiceValue = rolledValue) else p
            }

            val nextNonce = randomHex(16)
            room.expectedRollNonce = nextNonce

            val event = appendEventLocked(
                room = room,
                eventType = MatchEventType.DICE_ROLL,
                actorId = currentPlayer.id,
                actorColor = currentPlayer.color.name,
                diceValue = rolledValue,
                rollNonce = rollNonce,
                details = when {
                    overrideDice != null -> "${overrideSourceLabel ?: "OWNER OVERRIDE"}: ${currentPlayer.name} rolled $rolledValue"
                    usedWeightedProb -> "OWNER WEIGHTED (${room.diceProbabilityConfig.presetName}): ${currentPlayer.name} rolled $rolledValue"
                    else -> "Server SecureRandom: ${currentPlayer.name} rolled $rolledValue"
                },
                validationStatus = if (isControlledOutcome) DiceValidationStatus.TEST_OVERRIDE.label else DiceValidationStatus.VERIFIED.label
            )

            val rollRecord = DiceRollRecord(
                sequenceNumber = event.sequenceNumber,
                turnNumber = room.turnCount,
                playerId = currentPlayer.id,
                playerName = currentPlayer.name,
                playerColor = currentPlayer.color,
                diceValue = rolledValue,
                rollNonce = rollNonce,
                isTestOverride = overrideDice != null,
                timestampMs = event.timestampMs,
                eventId = event.eventId,
                roomId = room.roomId,
                matchId = room.matchSessionId,
                validationStatus = if (overrideDice != null) DiceValidationStatus.TEST_OVERRIDE else DiceValidationStatus.VERIFIED
            )
            room.diceHistory.add(0, rollRecord)
            if (room.diceHistory.size > 60) {
                room.diceHistory.removeAt(room.diceHistory.lastIndex)
            }

            val stateHash = event.stateHash
            val packet = RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = nextNonce,
                stateHash = stateHash,
                players = room.players,
                lastRoll = rollRecord,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                matchSessionId = room.matchSessionId
            )

            AuthoritativeRollResult(
                accepted = true,
                roomId = roomId,
                diceValue = rolledValue,
                rollNonce = rollNonce,
                nextExpectedNonce = nextNonce,
                sequenceNumber = event.sequenceNumber,
                stateHash = stateHash,
                isTestOverride = overrideDice != null,
                matchSessionId = room.matchSessionId,
                eventId = event.eventId
            ) to packet
        }

        if (flagSignal != null) {
            antiCheatEngine.recordSignal(
                roomId = roomId,
                matchSessionId = room.matchSessionId,
                playerId = playerId,
                playerName = actorName,
                eventType = flagSignal!!,
                details = flagDetails
            )
            publishAndPersist(room)
        }

        if (syncPacket != null) {
            publishAndPersist(room)
            _roomSyncBroadcast.tryEmit(syncPacket)
        }
        return result
    }

    /**
     * Explicit security trap: clients are NEVER permitted to dictate dice values.
     * Any attempt is immediately rejected, logged to anti-cheat, and written to the match audit timeline.
     */
    suspend fun submitClientDiceAttempt(
        roomId: String,
        playerId: String,
        claimedDiceValue: Int
    ): AuthoritativeRollResult {
        val room = rooms[roomId]
        val playerName = room?.players?.firstOrNull { it.id == playerId }?.name ?: playerId
        if (room != null) {
            room.mutex.withLock {
                room.lastActivityAtMs = timeProvider()
                appendEventLocked(
                    room = room,
                    eventType = MatchEventType.CLIENT_DICE_REJECTED,
                    actorId = playerId,
                    actorColor = room.players.firstOrNull { it.id == playerId }?.color?.name ?: "UNKNOWN",
                    diceValue = claimedDiceValue,
                    rollNonce = null,
                    details = "Rejected untrusted client dice submission ($claimedDiceValue)",
                    validationStatus = DiceValidationStatus.REJECTED_FORGERY.label
                )
            }
            antiCheatEngine.recordSignal(
                roomId = roomId,
                matchSessionId = room.matchSessionId,
                playerId = playerId,
                playerName = playerName,
                eventType = AntiCheatEventType.MODIFIED_PAYLOAD,
                details = "Client attempted forged dice value ($claimedDiceValue)"
            )
            publishAndPersist(room)
        }
        adminAuth.logDeniedAction("CLIENT_DICE_ATTEMPT", roomId, playerId, "Untrusted client dice value $claimedDiceValue rejected")
        return AuthoritativeRollResult(
            accepted = false,
            roomId = roomId,
            diceValue = 0,
            rollNonce = "",
            nextExpectedNonce = room?.expectedRollNonce ?: "",
            sequenceNumber = room?.sequenceNumber ?: 0,
            stateHash = "",
            rejectionReason = "Client-submitted dice results are strictly forbidden. Use server roll.",
            matchSessionId = room?.matchSessionId ?: ""
        )
    }

    /**
     * Validates token movement bounds and turn ownership before engine state commit.
     * Returns null when valid, or rejection reason while logging Anti-Cheat telemetry.
     */
    suspend fun validateAndRecordPlayerMove(
        roomId: String,
        playerId: String,
        tokenId: Int,
        fromStep: Int,
        toStep: Int,
        tokenState: TokenState,
        diceValue: Int,
        isSixPlayer: Boolean,
        isSnakeBoard: Boolean = false
    ): String? {
        val room = rooms[roomId]
        val playerName = room?.players?.firstOrNull { it.id == playerId }?.name ?: playerId
        val sessionId = room?.matchSessionId ?: roomId

        if (room != null) {
            val activePlayer = room.players.getOrNull(room.currentTurnIndex)
            if (activePlayer != null && activePlayer.id != playerId) {
                val reason = "Out-of-turn move blocked for $playerName (expected ${activePlayer.name})."
                antiCheatEngine.recordSignal(
                    roomId = roomId,
                    matchSessionId = sessionId,
                    playerId = playerId,
                    playerName = playerName,
                    eventType = AntiCheatEventType.OUT_OF_TURN_ACTION,
                    details = reason
                )
                publishAndPersist(room)
                return reason
            }
        }

        val boundError = WinnerVerificationEngine.validateMoveBounds(
            isSixPlayerBoard = isSixPlayer,
            fromStep = fromStep,
            toStep = toStep,
            tokenState = tokenState,
            diceValue = diceValue,
            isSnakeBoard = isSnakeBoard
        )
        if (boundError != null) {
            antiCheatEngine.recordSignal(
                roomId = roomId,
                matchSessionId = sessionId,
                playerId = playerId,
                playerName = playerName,
                eventType = AntiCheatEventType.IMPOSSIBLE_TOKEN_POSITION,
                details = "Token #${tokenId + 1}: $boundError"
            )
            if (room != null) {
                publishAndPersist(room)
            }
            return boundError
        }
        return null
    }

    /**
     * Records a validated engine state update (token move, capture, turn pass, or validated win)
     * and rotates the single-use roll nonce for the next roll step.
     */
    suspend fun recordValidatedTurnUpdate(
        roomId: String,
        updatedPlayers: List<Player>,
        nextTurnIndex: Int,
        turnCount: Int,
        eventType: MatchEventType,
        actorId: String,
        actorColor: PlayerColor,
        details: String,
        isCompleted: Boolean = false,
        winnerSummary: String? = null,
        winningTeamId: Int? = null,
        captureDelta: Int = 0,
        fromStep: Int? = null,
        toStep: Int? = null
    ): RoomSyncPacket? {
        val room = rooms[roomId] ?: return null
        val packet = room.mutex.withLock {
            if (room.status == MatchStatus.CANCELLED) return@withLock null
            val now = timeProvider()
            room.lastActivityAtMs = now
            if (captureDelta > 0 || eventType == MatchEventType.CAPTURE) {
                room.captureCounts[actorId] = (room.captureCounts[actorId] ?: 0) + captureDelta.coerceAtLeast(1)
            }

            if (isCompleted) {
                val verificationRes = WinnerVerificationEngine.verifyMatchCompletion(
                    roomId = room.roomId,
                    matchSessionId = room.matchSessionId,
                    variant = room.variant,
                    players = updatedPlayers,
                    isTeamMode = room.isTeamMode,
                    totalRolls = room.totalRolls,
                    durationMs = (now - room.startedAtMs - room.pausedDurationMs).coerceAtLeast(0L),
                    stateHash = computeStateHashLocked(room),
                    alreadyCompleted = room.status == MatchStatus.COMPLETED,
                    verifiedAtMs = now,
                    requestedWinningTeamId = winningTeamId
                )
                if (verificationRes is AdminActionResult.Rejected) {
                    antiCheatEngine.recordSignal(
                        roomId = room.roomId,
                        matchSessionId = room.matchSessionId,
                        playerId = actorId,
                        playerName = updatedPlayers.firstOrNull { it.id == actorId }?.name ?: actorId,
                        eventType = AntiCheatEventType.INVALID_STATE_TRANSITION,
                        details = verificationRes.reason
                    )
                    return@withLock null
                }
                val verifiedRecord = (verificationRes as AdminActionResult.Success).data
                room.winnerVerification = verifiedRecord
                room.status = MatchStatus.COMPLETED
                room.endedAtMs = now
                room.winnerSummary = winnerSummary ?: verifiedRecord.verifiedWinnerName?.let { "$it Won" }
                room.winningTeamId = verifiedRecord.winningTeamId ?: winningTeamId
            }

            room.players = updatedPlayers
            room.currentTurnIndex = nextTurnIndex.coerceIn(0, (updatedPlayers.size - 1).coerceAtLeast(0))
            room.turnCount = turnCount
            room.hasRolledThisStep = false
            val nextNonce = randomHex(16)
            room.expectedRollNonce = nextNonce

            val event = appendEventLocked(
                room = room,
                eventType = eventType,
                actorId = actorId,
                actorColor = actorColor.name,
                diceValue = null,
                rollNonce = nextNonce,
                details = details,
                fromStep = fromStep,
                toStep = toStep
            )

            if (isCompleted && room.winnerVerification != null) {
                appendEventLocked(
                    room = room,
                    eventType = MatchEventType.WINNER_VERIFIED,
                    actorId = actorId,
                    actorColor = actorColor.name,
                    diceValue = null,
                    rollNonce = null,
                    details = room.winnerVerification!!.verificationNotes
                )
            }

            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = nextNonce,
                stateHash = event.stateHash,
                players = room.players,
                winnerSummary = room.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = details,
                matchSessionId = room.matchSessionId,
                winnerVerification = room.winnerVerification
            )
        } ?: return null

        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return packet
    }

    suspend fun allowBonusOrRerollStep(roomId: String): String {
        val room = rooms[roomId] ?: return ""
        return room.mutex.withLock {
            room.lastActivityAtMs = timeProvider()
            room.hasRolledThisStep = false
            val nextNonce = randomHex(16)
            room.expectedRollNonce = nextNonce
            nextNonce
        }
    }

    // ================= Admin-Authorized Room Controls =================

    suspend fun pauseRoom(
        sessionToken: String?,
        roomId: String,
        reason: String = "Paused by Admin"
    ): AdminActionResult<AdminRoomSnapshot> {
        val gate = authorizeWithEscalationLog(sessionToken, "PAUSE_ROOM", roomId)
        gate.asFailureOrNull()?.let { return it }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val snapshot = room.mutex.withLock {
            if (room.status != MatchStatus.ACTIVE && room.status != MatchStatus.WAITING) {
                return@withLock null
            }
            val now = timeProvider()
            room.status = MatchStatus.PAUSED
            room.pauseStartedAtMs = now
            room.lastActivityAtMs = now
            appendEventLocked(
                room = room,
                eventType = MatchEventType.MATCH_PAUSED,
                actorId = "ADMIN",
                actorColor = "SYSTEM",
                diceValue = null,
                rollNonce = null,
                details = reason
            )
            snapshotLocked(room)
        } ?: return AdminActionResult.Rejected("Room is not active and cannot be paused.")

        adminAuth.logAuthorizedAction("PAUSE_ROOM", roomId, reason)
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(
            RoomSyncPacket(
                roomId = room.roomId,
                status = MatchStatus.PAUSED,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = room.expectedRollNonce,
                stateHash = room.events.lastOrNull()?.stateHash ?: "",
                players = room.players,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "Match paused by Admin: $reason",
                matchSessionId = room.matchSessionId
            )
        )
        return AdminActionResult.Success(snapshot, "Match paused.")
    }

    suspend fun resumeRoom(
        sessionToken: String?,
        roomId: String
    ): AdminActionResult<AdminRoomSnapshot> {
        val gate = authorizeWithEscalationLog(sessionToken, "RESUME_ROOM", roomId)
        gate.asFailureOrNull()?.let { return it }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val snapshot = room.mutex.withLock {
            if (room.status != MatchStatus.PAUSED) {
                return@withLock null
            }
            val now = timeProvider()
            val pauseStart = room.pauseStartedAtMs
            if (pauseStart != null) {
                room.pausedDurationMs += (now - pauseStart).coerceAtLeast(0L)
            }
            room.pauseStartedAtMs = null
            room.status = MatchStatus.ACTIVE
            room.lastActivityAtMs = now
            appendEventLocked(
                room = room,
                eventType = MatchEventType.MATCH_RESUMED,
                actorId = "ADMIN",
                actorColor = "SYSTEM",
                diceValue = null,
                rollNonce = null,
                details = "Match resumed by Admin"
            )
            snapshotLocked(room)
        } ?: return AdminActionResult.Rejected("Room is not paused.")

        adminAuth.logAuthorizedAction("RESUME_ROOM", roomId, "Match resumed")
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(
            RoomSyncPacket(
                roomId = room.roomId,
                status = MatchStatus.ACTIVE,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = room.expectedRollNonce,
                stateHash = room.events.lastOrNull()?.stateHash ?: "",
                players = room.players,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "Match resumed by Admin",
                matchSessionId = room.matchSessionId
            )
        )
        return AdminActionResult.Success(snapshot, "Match resumed.")
    }

    suspend fun cancelRoom(
        sessionToken: String?,
        roomId: String,
        reason: String = "Cancelled by Admin"
    ): AdminActionResult<AdminRoomSnapshot> {
        val gate = authorizeWithEscalationLog(sessionToken, "CANCEL_ROOM", roomId)
        gate.asFailureOrNull()?.let { return it }

        val cleanReason = reason.trim().ifBlank { "Cancelled by Admin" }
        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val snapshot = room.mutex.withLock {
            if (room.status == MatchStatus.COMPLETED || room.status == MatchStatus.CANCELLED) {
                return@withLock null
            }
            val now = timeProvider()
            val pauseStart = room.pauseStartedAtMs
            if (pauseStart != null) {
                room.pausedDurationMs += (now - pauseStart).coerceAtLeast(0L)
                room.pauseStartedAtMs = null
            }
            room.status = MatchStatus.CANCELLED
            room.endedAtMs = now
            room.lastActivityAtMs = now
            room.cancellationReason = cleanReason
            room.winnerSummary = "Cancelled: $cleanReason"
            appendEventLocked(
                room = room,
                eventType = MatchEventType.MATCH_CANCELLED,
                actorId = "ADMIN",
                actorColor = "SYSTEM",
                diceValue = null,
                rollNonce = null,
                details = cleanReason
            )
            snapshotLocked(room)
        } ?: return AdminActionResult.Rejected("Match already finished or cancelled.")

        adminAuth.logAuthorizedAction("CANCEL_ROOM", roomId, cleanReason)
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(
            RoomSyncPacket(
                roomId = room.roomId,
                status = MatchStatus.CANCELLED,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = room.expectedRollNonce,
                stateHash = room.events.lastOrNull()?.stateHash ?: "",
                players = room.players,
                winnerSummary = snapshot.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "Match cancelled by Admin: $cleanReason",
                matchSessionId = room.matchSessionId
            )
        )
        return AdminActionResult.Success(snapshot, "Match cancelled.")
    }

    suspend fun closeRoom(
        sessionToken: String?,
        roomId: String,
        reason: String = "Closed by Admin"
    ): AdminActionResult<AdminRoomSnapshot> {
        val gate = authorizeWithEscalationLog(sessionToken, "CLOSE_ROOM", roomId)
        gate.asFailureOrNull()?.let { return it }

        val cleanReason = reason.trim().ifBlank { "Closed by Admin" }
        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val snapshot = room.mutex.withLock {
            if (room.status.isTerminal()) {
                return@withLock null
            }
            val now = timeProvider()
            room.status = MatchStatus.CANCELLED
            room.endedAtMs = now
            room.lastActivityAtMs = now
            room.cancellationReason = cleanReason
            room.winnerSummary = "Room Closed: $cleanReason"
            appendEventLocked(
                room = room,
                eventType = MatchEventType.ROOM_CLOSED,
                actorId = "ADMIN",
                actorColor = "SYSTEM",
                diceValue = null,
                rollNonce = null,
                details = "Room closed by Admin: $cleanReason"
            )
            snapshotLocked(room)
        } ?: return AdminActionResult.Rejected("Room is already closed or completed.")

        adminAuth.logAuthorizedAction("CLOSE_ROOM", roomId, cleanReason)
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(
            RoomSyncPacket(
                roomId = room.roomId,
                status = MatchStatus.CANCELLED,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = room.expectedRollNonce,
                stateHash = room.events.lastOrNull()?.stateHash ?: "",
                players = room.players,
                winnerSummary = snapshot.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "Room closed: $cleanReason",
                matchSessionId = room.matchSessionId
            )
        )
        return AdminActionResult.Success(snapshot, "Room closed.")
    }

    suspend fun removeAbusivePlayer(
        sessionToken: String?,
        roomId: String,
        playerId: String,
        reason: String
    ): AdminActionResult<AdminRoomSnapshot> {
        val gate = authorizeWithEscalationLog(sessionToken, "REMOVE_ABUSIVE_PLAYER", roomId)
        gate.asFailureOrNull()?.let { return it }

        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return AdminActionResult.Rejected("Provide a clear reason (min 3 chars) to remove a player.")
        }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val snapshot = room.mutex.withLock {
            val target = room.players.firstOrNull { it.id == playerId } ?: return@withLock null
            val remaining = room.players.filterNot { it.id == playerId }
            val now = timeProvider()
            room.lastActivityAtMs = now
            room.players = remaining

            if (remaining.size < 2 && !room.status.isTerminal()) {
                room.status = MatchStatus.CANCELLED
                room.endedAtMs = now
                room.cancellationReason = "Ended after removing ${target.name}: $cleanReason"
                room.winnerSummary = room.cancellationReason
                room.currentTurnIndex = 0
            } else if (remaining.isNotEmpty()) {
                room.currentTurnIndex = room.currentTurnIndex.coerceIn(0, remaining.lastIndex)
            }

            appendEventLocked(
                room = room,
                eventType = MatchEventType.PLAYER_REMOVED,
                actorId = target.id,
                actorColor = target.color.name,
                diceValue = null,
                rollNonce = room.expectedRollNonce,
                details = "Removed ${target.name} (${target.id}): $cleanReason"
            )
            snapshotLocked(room)
        } ?: return AdminActionResult.Rejected("Player $playerId not found in room $roomId.")

        adminAuth.logAuthorizedAction("REMOVE_ABUSIVE_PLAYER", roomId, "Removed $playerId: $cleanReason")
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(
            RoomSyncPacket(
                roomId = room.roomId,
                status = snapshot.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = room.expectedRollNonce,
                stateHash = room.events.lastOrNull()?.stateHash ?: "",
                players = room.players,
                winnerSummary = snapshot.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "Player removed by Admin ($cleanReason)",
                matchSessionId = room.matchSessionId
            )
        )
        return AdminActionResult.Success(snapshot, "Player removed from room.")
    }

    suspend fun expireAbandonedRooms(
        maxIdleMs: Long = 15 * 60_000L,
        sessionToken: String? = null
    ): AdminActionResult<List<AdminRoomSnapshot>> {
        if (sessionToken != null) {
            val gate = authorizeWithEscalationLog(sessionToken, "EXPIRE_ABANDONED_ROOMS", null)
            gate.asFailureOrNull()?.let { return it }
        }
        val now = timeProvider()
        val expiredSnapshots = mutableListOf<AdminRoomSnapshot>()
        val expiredRooms = mutableListOf<InternalRoomState>()

        for (room in rooms.values) {
            val snap = room.mutex.withLock {
                if (!room.status.isTerminal() && (now - room.lastActivityAtMs) >= maxIdleMs) {
                    room.status = MatchStatus.CANCELLED
                    room.endedAtMs = now
                    room.cancellationReason = "Auto-expired due to inactivity"
                    room.winnerSummary = "Expired (Abandoned)"
                    appendEventLocked(
                        room = room,
                        eventType = MatchEventType.ROOM_EXPIRED,
                        actorId = "SYSTEM",
                        actorColor = "SYSTEM",
                        diceValue = null,
                        rollNonce = null,
                        details = "Room ${room.displayCode} auto-expired after ${(now - room.lastActivityAtMs) / 1000L}s idle"
                    )
                    snapshotLocked(room)
                } else null
            }
            if (snap != null) {
                expiredSnapshots += snap
                expiredRooms += room
            }
        }

        for (room in expiredRooms) {
            publishAndPersist(room)
        }
        if (sessionToken != null && expiredSnapshots.isNotEmpty()) {
            adminAuth.logAuthorizedAction("EXPIRE_ABANDONED_ROOMS", null, "Expired ${expiredSnapshots.size} abandoned rooms")
        }
        return AdminActionResult.Success(expiredSnapshots, "Expired ${expiredSnapshots.size} abandoned rooms.")
    }

    // ================= Isolated Private Admin Testing Mode =================

    suspend fun setPrivateTestForcedDice(
        sessionToken: String?,
        roomId: String,
        diceValue: Int?
    ): AdminActionResult<AdminRoomSnapshot> {
        val gate = authorizeWithEscalationLog(sessionToken, "TEST_FORCE_DICE", roomId)
        gate.asFailureOrNull()?.let { return it }

        if (diceValue != null && diceValue !in 1..6) {
            return AdminActionResult.Rejected("Forced dice must be between 1 and 6.")
        }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val resultSnapshot = room.mutex.withLock {
            if (room.environment != MatchEnvironment.PRIVATE_TESTING) {
                return@withLock null
            }
            room.lastActivityAtMs = timeProvider()
            room.forcedTestDice = diceValue
            appendEventLocked(
                room = room,
                eventType = MatchEventType.TEST_ACTION,
                actorId = "ADMIN_TEST",
                actorColor = "SANDBOX",
                diceValue = diceValue,
                rollNonce = null,
                details = if (diceValue != null) "Private Test Lab queued next dice = $diceValue" else "Cleared queued test dice"
            )
            snapshotLocked(room)
        }

        if (resultSnapshot == null) {
            adminAuth.logDeniedAction("TEST_FORCE_DICE", roomId, "ADMIN", "Blocked attempt to override dice on non-testing room")
            return AdminActionResult.Rejected("Dice override is strictly forbidden outside Private Testing Mode.")
        }

        adminAuth.logAuthorizedAction("TEST_FORCE_DICE", roomId, "Forced next test dice = $diceValue")
        publishAndPersist(room)
        return AdminActionResult.Success(resultSnapshot, "Test dice configured.")
    }

    suspend fun executePrivateTestMove(
        sessionToken: String?,
        roomId: String,
        playerIndex: Int,
        tokenId: Int,
        steps: Int
    ): AdminActionResult<RoomSyncPacket> {
        val gate = authorizeWithEscalationLog(sessionToken, "TEST_MOVE_TOKEN", roomId)
        gate.asFailureOrNull()?.let { return it }

        if (steps !in 1..6) return AdminActionResult.Rejected("Test move steps must be 1..6.")
        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")

        val packet = room.mutex.withLock {
            if (room.environment != MatchEnvironment.PRIVATE_TESTING) {
                return@withLock null
            }
            if (playerIndex !in room.players.indices) return@withLock null
            val targetPlayer = room.players[playerIndex]
            if (!LudoEngine.canTokenMove(
                    token = targetPlayer.tokens.firstOrNull { it.id == tokenId } ?: return@withLock null,
                    diceValue = steps,
                    playerHasCaptured = targetPlayer.hasCapturedOpponent,
                    variant = room.variant,
                    isSixPlayerBoard = room.players.size > 4
                )
            ) {
                return@withLock null
            }

            val now = timeProvider()
            room.lastActivityAtMs = now
            val outcome = LudoEngine.executeMove(
                players = room.players,
                activePlayerIndex = playerIndex,
                tokenId = tokenId,
                diceValue = steps,
                variant = room.variant,
                isSixPlayerBoard = room.players.size > 4
            )
            room.players = outcome.updatedPlayers
            if (outcome.capturedTokens.isNotEmpty()) {
                room.captureCounts[targetPlayer.id] = (room.captureCounts[targetPlayer.id] ?: 0) + outcome.capturedTokens.size
            }
            room.hasRolledThisStep = false
            val nextNonce = randomHex(16)
            room.expectedRollNonce = nextNonce

            val isTeamWin = room.isTeamMode && LudoEngine.isTeamVictory(room.players, room.players[playerIndex], room.variant)
            val isCompleted = if (room.isTeamMode) isTeamWin else outcome.isPlayerWinner
            if (isCompleted) {
                room.status = MatchStatus.COMPLETED
                room.endedAtMs = now
                room.winningTeamId = if (room.isTeamMode) room.players[playerIndex].teamId else null
                room.winnerSummary = if (room.isTeamMode) {
                    "Test Team ${room.winningTeamId} Won"
                } else {
                    "${targetPlayer.name} Won (Private Test)"
                }
                val vRes = WinnerVerificationEngine.verifyMatchCompletion(
                    roomId = room.roomId,
                    matchSessionId = room.matchSessionId,
                    variant = room.variant,
                    players = room.players,
                    isTeamMode = room.isTeamMode,
                    totalRolls = room.totalRolls,
                    durationMs = (now - room.startedAtMs).coerceAtLeast(0L),
                    stateHash = computeStateHashLocked(room),
                    alreadyCompleted = false,
                    verifiedAtMs = now,
                    requestedWinningTeamId = room.winningTeamId
                )
                if (vRes is AdminActionResult.Success) {
                    room.winnerVerification = vRes.data
                }
            }

            val event = appendEventLocked(
                room = room,
                eventType = if (isCompleted) MatchEventType.MATCH_WON else MatchEventType.TEST_ACTION,
                actorId = targetPlayer.id,
                actorColor = targetPlayer.color.name,
                diceValue = steps,
                rollNonce = nextNonce,
                details = "Private Test Move: ${targetPlayer.name} Token #${tokenId + 1} moved +$steps"
            )

            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = nextNonce,
                stateHash = event.stateHash,
                players = room.players,
                winnerSummary = room.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "Test Lab moved ${targetPlayer.name} Token #${tokenId + 1} (+$steps)",
                matchSessionId = room.matchSessionId,
                winnerVerification = room.winnerVerification
            )
        }

        if (packet == null) {
            return AdminActionResult.Rejected("Move rejected (room must be Private Testing Mode and move must be legal).")
        }

        adminAuth.logAuthorizedAction("TEST_MOVE_TOKEN", roomId, "Moved seat #$playerIndex token #$tokenId by $steps")
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return AdminActionResult.Success(packet, "Private test move executed.")
    }

    suspend fun simulatePrivateTestWinner(
        sessionToken: String?,
        roomId: String,
        winnerPlayerIndex: Int
    ): AdminActionResult<RoomSyncPacket> {
        val gate = authorizeWithEscalationLog(sessionToken, "TEST_SIMULATE_WINNER", roomId)
        gate.asFailureOrNull()?.let { return it }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val packet = room.mutex.withLock {
            if (room.environment != MatchEnvironment.PRIVATE_TESTING) return@withLock null
            if (winnerPlayerIndex !in room.players.indices) return@withLock null
            val target = room.players[winnerPlayerIndex]
            val maxStep = if (room.players.size > 4) 83 else 56
            val now = timeProvider()
            room.lastActivityAtMs = now

            val targetTeam = if (room.isTeamMode) target.teamId else null
            val updatedPlayers = room.players.mapIndexed { idx, p ->
                val shouldFinish = idx == winnerPlayerIndex || (targetTeam != null && p.teamId == targetTeam)
                if (shouldFinish) {
                    p.copy(
                        tokens = p.tokens.map { it.copy(state = TokenState.FINISHED, stepCount = maxStep) },
                        hasCapturedOpponent = true
                    )
                } else p
            }

            val vRes = WinnerVerificationEngine.verifyMatchCompletion(
                roomId = room.roomId,
                matchSessionId = room.matchSessionId,
                variant = room.variant,
                players = updatedPlayers,
                isTeamMode = room.isTeamMode,
                totalRolls = room.totalRolls,
                durationMs = (now - room.startedAtMs).coerceAtLeast(0L),
                stateHash = computeStateHashLocked(room),
                alreadyCompleted = false,
                verifiedAtMs = now,
                requestedWinningTeamId = targetTeam
            )
            if (vRes !is AdminActionResult.Success) return@withLock null

            room.players = updatedPlayers
            room.status = MatchStatus.COMPLETED
            room.endedAtMs = now
            room.winningTeamId = targetTeam
            room.winnerVerification = vRes.data
            room.winnerSummary = if (targetTeam != null) {
                "Simulated Team ${if (targetTeam == 1) "Alpha" else "Bravo"} Victory"
            } else {
                "Simulated Winner: ${target.name}"
            }

            val event = appendEventLocked(
                room = room,
                eventType = MatchEventType.MATCH_WON,
                actorId = target.id,
                actorColor = target.color.name,
                diceValue = null,
                rollNonce = null,
                details = "Private Test Lab simulated win for ${target.name}"
            )

            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = room.expectedRollNonce,
                stateHash = event.stateHash,
                players = room.players,
                winnerSummary = room.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = room.winnerSummary,
                matchSessionId = room.matchSessionId,
                winnerVerification = room.winnerVerification
            )
        }

        if (packet == null) {
            return AdminActionResult.Rejected("Winner simulation is allowed ONLY in Private Testing Mode.")
        }

        adminAuth.logAuthorizedAction("TEST_SIMULATE_WINNER", roomId, "Simulated winner seat #$winnerPlayerIndex")
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return AdminActionResult.Success(packet, "Winner scenario simulated.")
    }

    suspend fun resetTestMatch(
        sessionToken: String?,
        roomId: String
    ): AdminActionResult<RoomSyncPacket> {
        val gate = authorizeWithEscalationLog(sessionToken, "TEST_RESET_MATCH", roomId)
        gate.asFailureOrNull()?.let { return it }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val packet = room.mutex.withLock {
            if (room.environment != MatchEnvironment.PRIVATE_TESTING) return@withLock null
            val now = timeProvider()
            room.lastActivityAtMs = now
            room.status = MatchStatus.ACTIVE
            room.endedAtMs = null
            room.pauseStartedAtMs = null
            room.pausedDurationMs = 0L
            room.currentTurnIndex = 0
            room.turnCount = 1
            room.totalRolls = 0
            room.hasRolledThisStep = false
            room.winnerSummary = null
            room.cancellationReason = null
            room.winningTeamId = null
            room.forcedTestDice = null
            room.winnerVerification = null
            room.captureCounts.clear()
            room.diceHistory.clear()
            val nextNonce = randomHex(16)
            room.expectedRollNonce = nextNonce
            room.players = room.initialPlayersSnapshot.map { p ->
                p.copy(
                    isConnected = true,
                    isDisconnected = false,
                    hasCapturedOpponent = false,
                    tokens = p.tokens.map { Token(id = it.id, color = p.color, tokenIndex = it.tokenIndex) }
                )
            }

            val ev = appendEventLocked(
                room = room,
                eventType = MatchEventType.TEST_RESET,
                actorId = "ADMIN_TEST",
                actorColor = "SANDBOX",
                diceValue = null,
                rollNonce = nextNonce,
                details = "Private Test Lab reset room ${room.displayCode} to initial state"
            )

            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = 0,
                expectedRollNonce = nextNonce,
                stateHash = ev.stateHash,
                players = room.players,
                winnerSummary = null,
                isTeamMode = room.isTeamMode,
                winningTeamId = null,
                bannerMessage = "Test Sandbox Reset Complete",
                matchSessionId = room.matchSessionId
            )
        } ?: return AdminActionResult.Rejected("Reset is strictly restricted to Private Testing Mode.")

        adminAuth.logAuthorizedAction("TEST_RESET_MATCH", roomId, "Reset Private Testing sandbox")
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return AdminActionResult.Success(packet, "Test match reset.")
    }

    suspend fun replayRecordedTestScenario(
        sessionToken: String?,
        roomId: String
    ): AdminActionResult<RoomSyncPacket> {
        val gate = authorizeWithEscalationLog(sessionToken, "TEST_REPLAY_SCENARIO", roomId)
        gate.asFailureOrNull()?.let { return it }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val result: Pair<RoomSyncPacket?, String?> = room.mutex.withLock {
            if (room.environment != MatchEnvironment.PRIVATE_TESTING) {
                return@withLock null to "Replay is strictly restricted to Private Testing Mode."
            }
            val recordedRolls = room.diceHistory.reversed()
            if (recordedRolls.isEmpty()) {
                return@withLock null to "No recorded dice sequence yet to replay. Roll or queue dice first."
            }

            val now = timeProvider()
            room.lastActivityAtMs = now
            room.players = room.initialPlayersSnapshot.map { p ->
                p.copy(
                    isConnected = true,
                    isDisconnected = false,
                    hasCapturedOpponent = false,
                    tokens = p.tokens.map { Token(id = it.id, color = p.color, tokenIndex = it.tokenIndex) }
                )
            }
            room.status = MatchStatus.ACTIVE
            room.endedAtMs = null
            room.winnerSummary = null
            room.winnerVerification = null
            room.captureCounts.clear()
            room.currentTurnIndex = 0
            room.turnCount = 1
            room.totalRolls = 0

            val isSixPlayer = room.players.size > 4
            var replayedMoves = 0
            for (rec in recordedRolls) {
                room.totalRolls++
                val idx = room.players.indexOfFirst { it.id == rec.playerId }.takeIf { it >= 0 } ?: room.currentTurnIndex
                val active = room.players[idx]
                val movable = LudoEngine.getMovableTokenIds(active, rec.diceValue, room.variant, isSixPlayer)
                val tokenId = movable.firstOrNull()
                if (tokenId != null) {
                    val outcome = LudoEngine.executeMove(room.players, idx, tokenId, rec.diceValue, room.variant, isSixPlayer)
                    room.players = outcome.updatedPlayers
                    if (outcome.capturedTokens.isNotEmpty()) {
                        room.captureCounts[active.id] = (room.captureCounts[active.id] ?: 0) + outcome.capturedTokens.size
                    }
                    replayedMoves++
                    if (!outcome.getsExtraTurn && !outcome.isPlayerWinner) {
                        room.currentTurnIndex = (idx + 1) % room.players.size
                        room.turnCount++
                    }
                } else {
                    room.currentTurnIndex = (idx + 1) % room.players.size
                    room.turnCount++
                }
            }

            val nextNonce = randomHex(16)
            room.expectedRollNonce = nextNonce
            val ev = appendEventLocked(
                room = room,
                eventType = MatchEventType.TEST_REPLAY,
                actorId = "ADMIN_TEST",
                actorColor = "SANDBOX",
                diceValue = null,
                rollNonce = nextNonce,
                details = "Replayed ${recordedRolls.size} recorded rolls ($replayedMoves token moves executed)"
            )

            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = nextNonce,
                stateHash = ev.stateHash,
                players = room.players,
                winnerSummary = room.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "Replayed ${recordedRolls.size} test rolls ($replayedMoves moves)",
                matchSessionId = room.matchSessionId
            ) to null
        }

        val packet = result.first ?: return AdminActionResult.Rejected(result.second ?: "Replay unavailable.")
        adminAuth.logAuthorizedAction("TEST_REPLAY_SCENARIO", roomId, packet.bannerMessage ?: "Replayed scenario")
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return AdminActionResult.Success(packet, "Test scenario replayed.")
    }

    // ================= Disconnect / Reconnect Sync =================

    suspend fun setPlayerConnection(
        roomId: String,
        playerId: String,
        connected: Boolean,
        adminSessionToken: String? = null
    ): AdminActionResult<RoomSyncPacket> {
        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        if (adminSessionToken != null) {
            val gate = authorizeWithEscalationLog(
                adminSessionToken,
                if (connected) "TEST_RECONNECT_PLAYER" else "TEST_DISCONNECT_PLAYER",
                roomId
            )
            gate.asFailureOrNull()?.let { return it }
        }

        var playerNameForCheat = playerId
        val packet = room.mutex.withLock {
            val target = room.players.firstOrNull { it.id == playerId } ?: return@withLock null
            playerNameForCheat = target.name
            room.lastActivityAtMs = timeProvider()
            room.players = room.players.map {
                if (it.id == playerId) it.copy(isConnected = connected, isDisconnected = !connected) else it
            }
            val event = appendEventLocked(
                room = room,
                eventType = if (connected) MatchEventType.PLAYER_RECONNECT else MatchEventType.PLAYER_DISCONNECT,
                actorId = target.id,
                actorColor = target.color.name,
                diceValue = null,
                rollNonce = room.expectedRollNonce,
                details = "${target.name} (${target.id}) ${if (connected) "reconnected & synced" else "disconnected"}"
            )

            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = room.expectedRollNonce,
                stateHash = event.stateHash,
                players = room.players,
                winnerSummary = room.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "${target.name} ${if (connected) "reconnected!" else "disconnected!"}",
                matchSessionId = room.matchSessionId
            )
        } ?: return AdminActionResult.Rejected("Player not found in room.")

        if (adminSessionToken == null) {
            antiCheatEngine.recordConnectionSwitch(
                roomId = roomId,
                matchSessionId = room.matchSessionId,
                playerId = playerId,
                playerName = playerNameForCheat,
                connected = connected
            )
        } else {
            adminAuth.logAuthorizedAction(
                if (connected) "TEST_RECONNECT_PLAYER" else "TEST_DISCONNECT_PLAYER",
                roomId,
                "Player $playerId connected=$connected"
            )
        }

        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return AdminActionResult.Success(packet, if (connected) "Player reconnected" else "Player disconnected")
    }

    // ================= Owner Game Control System (Non-Public Rooms Only) =================

    suspend fun setRoomOwnerControlled(
        sessionToken: String?,
        roomId: String,
        enabled: Boolean
    ): AdminActionResult<AdminRoomSnapshot> {
        val gate = authorizeWithEscalationLog(sessionToken, "OWNER_TOGGLE_ROOM_CONTROL", roomId)
        gate.asFailureOrNull()?.let { return it }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val result: Pair<AdminRoomSnapshot?, String?> = room.mutex.withLock {
            if (room.environment == MatchEnvironment.PUBLIC_COMPETITIVE) {
                return@withLock null to "Public competitive matches are locked to Fair-Play mode and cannot enable Owner Control."
            }
            room.lastActivityAtMs = timeProvider()
            room.isOwnerControlled = enabled
            if (!enabled) {
                room.forcedTestDice = null
                room.diceSequenceQueue.clear()
                room.repeatRollTarget = null
                room.repeatRemaining = 0
                room.diceProbabilityConfig = DiceProbabilityConfig()
            }
            appendEventLocked(
                room = room,
                eventType = MatchEventType.TEST_ACTION,
                actorId = "OWNER_ADMIN",
                actorColor = "SYSTEM",
                diceValue = null,
                rollNonce = room.expectedRollNonce,
                details = "Owner Control mode ${if (enabled) "ENABLED" else "DISABLED"} on room ${room.displayCode}"
            )
            snapshotLocked(room) to null
        }

        val snap = result.first ?: run {
            adminAuth.logDeniedAction("OWNER_TOGGLE_ROOM_CONTROL", roomId, "OWNER", result.second ?: "Denied")
            return AdminActionResult.Rejected(result.second ?: "Cannot toggle Owner Control.")
        }

        adminAuth.logAuthorizedAction("OWNER_TOGGLE_ROOM_CONTROL", roomId, "enabled=$enabled")
        publishAndPersist(room)
        return AdminActionResult.Success(snap, "Owner Control ${if (enabled) "enabled" else "disabled"}.")
    }

    suspend fun assignPlayerColorAndUid(
        sessionToken: String?,
        roomId: String,
        seatIndex: Int,
        newColor: PlayerColor,
        newUid: String? = null,
        newName: String? = null
    ): AdminActionResult<RoomSyncPacket> {
        val gate = authorizeWithEscalationLog(sessionToken, "OWNER_COLOR_UID_ASSIGN", roomId)
        gate.asFailureOrNull()?.let { return it }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val result: Pair<RoomSyncPacket?, String?> = room.mutex.withLock {
            if (!isOwnerControlPermittedLocked(room)) {
                return@withLock null to "Color & UID reassignment is disabled on public competitive rooms."
            }
            if (seatIndex !in room.players.indices) {
                return@withLock null to "Seat #$seatIndex out of range."
            }
            val currentPlayer = room.players[seatIndex]
            val conflictingIdx = room.players.indexOfFirst { it.color == newColor && it.id != currentPlayer.id }
            val resolvedUid = newUid?.trim()?.takeIf { it.isNotBlank() } ?: currentPlayer.id
            val resolvedName = newName?.trim()?.takeIf { it.isNotBlank() } ?: currentPlayer.name
            val uidConflict = room.players.indexOfFirst { it.id == resolvedUid && it.id != currentPlayer.id }
            if (uidConflict >= 0) {
                return@withLock null to "Duplicate UID '$resolvedUid' already bound to seat #${uidConflict + 1}."
            }

            room.lastActivityAtMs = timeProvider()
            val oldColor = currentPlayer.color
            room.players = room.players.mapIndexed { idx, p ->
                when (idx) {
                    seatIndex -> p.copy(
                        id = resolvedUid,
                        name = resolvedName,
                        color = newColor,
                        tokens = p.tokens.map { it.copy(color = newColor) }
                    )
                    conflictingIdx -> p.copy(
                        color = oldColor,
                        tokens = p.tokens.map { it.copy(color = oldColor) }
                    )
                    else -> p
                }
            }

            val ev = appendEventLocked(
                room = room,
                eventType = MatchEventType.TEST_ACTION,
                actorId = resolvedUid,
                actorColor = newColor.name,
                diceValue = null,
                rollNonce = room.expectedRollNonce,
                details = if (conflictingIdx >= 0) {
                    "Owner swapped colors: Seat #${seatIndex + 1} ($resolvedName) -> ${newColor.title}, Seat #${conflictingIdx + 1} -> ${oldColor.title}"
                } else {
                    "Owner assigned Seat #${seatIndex + 1} ($resolvedName / $resolvedUid) -> ${newColor.title}"
                }
            )

            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = room.expectedRollNonce,
                stateHash = ev.stateHash,
                players = room.players,
                winnerSummary = room.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "Owner updated ${resolvedName} -> ${newColor.title}",
                matchSessionId = room.matchSessionId
            ) to null
        }

        val packet = result.first ?: return AdminActionResult.Rejected(result.second ?: "Color assignment failed.")
        adminAuth.logAuthorizedAction("OWNER_COLOR_UID_ASSIGN", roomId, packet.bannerMessage ?: "Color updated")
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return AdminActionResult.Success(packet, "Color & player assignment updated.")
    }

    suspend fun setOwnerDiceControl(
        sessionToken: String?,
        roomId: String,
        forcedNextDice: Int?,
        sequenceQueue: List<Int> = emptyList(),
        repeatTarget: Int? = null,
        repeatCount: Int = 0,
        probabilityConfig: DiceProbabilityConfig? = null
    ): AdminActionResult<AdminRoomSnapshot> {
        val gate = authorizeWithEscalationLog(sessionToken, "OWNER_DICE_CONTROL", roomId)
        gate.asFailureOrNull()?.let { return it }

        if (forcedNextDice != null && forcedNextDice !in 1..6) {
            return AdminActionResult.Rejected("Next dice value must be between 1 and 6.")
        }
        if (sequenceQueue.any { it !in 1..6 }) {
            return AdminActionResult.Rejected("Dice sequence queue values must be between 1 and 6.")
        }
        if (repeatTarget != null && repeatTarget !in 1..6) {
            return AdminActionResult.Rejected("Repeated dice target must be between 1 and 6.")
        }
        if (probabilityConfig != null && !probabilityConfig.isValid()) {
            return AdminActionResult.Rejected(
                "Dice probability weights must total exactly 100% (currently ${probabilityConfig.totalPercent()}%)."
            )
        }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val result: Pair<AdminRoomSnapshot?, String?> = room.mutex.withLock {
            if (!isOwnerControlPermittedLocked(room)) {
                return@withLock null to "Owner dice control is strictly blocked on public competitive matches."
            }
            room.lastActivityAtMs = timeProvider()
            room.isOwnerControlled = true
            room.forcedTestDice = forcedNextDice
            room.diceSequenceQueue.clear()
            room.diceSequenceQueue.addAll(sequenceQueue.take(16))
            room.repeatRollTarget = repeatTarget?.takeIf { repeatCount > 0 }
            room.repeatRemaining = if (repeatTarget != null) repeatCount.coerceIn(0, 12) else 0
            if (probabilityConfig != null) {
                room.diceProbabilityConfig = probabilityConfig
            }

            val summary = buildString {
                if (forcedNextDice != null) append("next=$forcedNextDice ")
                if (room.diceSequenceQueue.isNotEmpty()) append("queue=${room.diceSequenceQueue.joinToString(",")} ")
                if (room.repeatRemaining > 0 && room.repeatRollTarget != null) append("repeat=${room.repeatRollTarget}x${room.repeatRemaining} ")
                if (probabilityConfig != null) append("weights=[${probabilityConfig.summaryText()}]")
            }.trim().ifBlank { "Cleared dice overrides to uniform" }

            appendEventLocked(
                room = room,
                eventType = MatchEventType.TEST_ACTION,
                actorId = "OWNER_ADMIN",
                actorColor = "SYSTEM",
                diceValue = forcedNextDice,
                rollNonce = room.expectedRollNonce,
                details = "Owner Dice Control: $summary"
            )
            snapshotLocked(room) to null
        }

        val snap = result.first ?: return AdminActionResult.Rejected(result.second ?: "Dice control rejected.")
        adminAuth.logAuthorizedAction("OWNER_DICE_CONTROL", roomId, snap.diceControlSummary.ifBlank { "Configured dice control" })
        publishAndPersist(room)
        return AdminActionResult.Success(snap, "Owner dice & probability controls updated.")
    }

    suspend fun setNextTurnOwner(
        sessionToken: String?,
        roomId: String,
        seatIndex: Int
    ): AdminActionResult<RoomSyncPacket> {
        val gate = authorizeWithEscalationLog(sessionToken, "OWNER_SET_TURN", roomId)
        gate.asFailureOrNull()?.let { return it }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val result: Pair<RoomSyncPacket?, String?> = room.mutex.withLock {
            if (!isOwnerControlPermittedLocked(room)) {
                return@withLock null to "Turn override is disabled on public competitive rooms."
            }
            if (seatIndex !in room.players.indices) {
                return@withLock null to "Invalid player seat index."
            }
            if (room.status.isTerminal()) {
                return@withLock null to "Match is already terminal."
            }
            room.lastActivityAtMs = timeProvider()
            room.currentTurnIndex = seatIndex
            room.hasRolledThisStep = false
            val nextNonce = randomHex(16)
            room.expectedRollNonce = nextNonce
            val active = room.players[seatIndex]
            val ev = appendEventLocked(
                room = room,
                eventType = MatchEventType.TURN_PASS,
                actorId = active.id,
                actorColor = active.color.name,
                diceValue = null,
                rollNonce = nextNonce,
                details = "Owner set next turn to ${active.name} (${active.color.title})"
            )
            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = nextNonce,
                stateHash = ev.stateHash,
                players = room.players,
                winnerSummary = room.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "Owner assigned turn to ${active.name}",
                matchSessionId = room.matchSessionId
            ) to null
        }

        val packet = result.first ?: return AdminActionResult.Rejected(result.second ?: "Turn override failed.")
        adminAuth.logAuthorizedAction("OWNER_SET_TURN", roomId, packet.bannerMessage ?: "Turn updated")
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return AdminActionResult.Success(packet, "Turn updated.")
    }

    suspend fun controlTokenState(
        sessionToken: String?,
        roomId: String,
        seatIndex: Int,
        tokenId: Int,
        action: OwnerTokenControlAction,
        moveSteps: Int = 1
    ): AdminActionResult<RoomSyncPacket> {
        val gate = authorizeWithEscalationLog(sessionToken, "OWNER_TOKEN_CONTROL", roomId)
        gate.asFailureOrNull()?.let { return it }

        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val result: Pair<RoomSyncPacket?, String?> = room.mutex.withLock {
            if (!isOwnerControlPermittedLocked(room)) {
                return@withLock null to "Token control is blocked on public competitive matches."
            }
            if (seatIndex !in room.players.indices) {
                return@withLock null to "Invalid player seat."
            }
            if (room.status.isTerminal()) {
                return@withLock null to "Match is already ${room.status.label}."
            }
            val targetPlayer = room.players[seatIndex]
            val token = targetPlayer.tokens.firstOrNull { it.id == tokenId }
                ?: return@withLock null to "Token #${tokenId + 1} not found."
            val isSixPlayer = room.players.size > 4 || room.players.any { it.color.ordinal >= 4 }
            val isSnakeBoard = room.players.all { it.tokens.size == 1 }
            val maxStep = WinnerVerificationEngine.maxStepForBoard(isSixPlayer, isSnakeBoard)
            val safeSpots = if (isSixPlayer) GameState.SAFE_SPOTS_6P else GameState.SAFE_SPOTS
            val trackLen = if (isSixPlayer) 78 else 52
            val startOffset = if (isSixPlayer) targetPlayer.color.hexSectorIndex * 13 else targetPlayer.color.startIndex
            val homeStart = if (isSixPlayer) 78 else 52

            val updatedToken: Token = when (action) {
                OwnerTokenControlAction.RELEASE -> {
                    if (token.state != TokenState.IN_BASE) {
                        return@withLock null to "Token #${tokenId + 1} is already released."
                    }
                    token.copy(state = TokenState.ON_TRACK, stepCount = 1)
                }
                OwnerTokenControlAction.MOVE_STEP -> {
                    val steps = moveSteps.coerceIn(1, 6)
                    val newStep = if (token.state == TokenState.IN_BASE) 1 else (token.stepCount + steps).coerceAtMost(maxStep)
                    val newState = when {
                        newStep >= maxStep -> TokenState.FINISHED
                        !isSnakeBoard && newStep >= homeStart -> TokenState.IN_HOME_PATH
                        else -> TokenState.ON_TRACK
                    }
                    token.copy(state = newState, stepCount = newStep)
                }
                OwnerTokenControlAction.SAFE_ZONE -> {
                    if (isSnakeBoard) {
                        val nextSafe = (token.stepCount + 1).coerceAtMost(100)
                        token.copy(state = if (nextSafe == 100) TokenState.FINISHED else TokenState.ON_TRACK, stepCount = nextSafe, isShielded = true)
                    } else {
                        var candidate = if (token.stepCount < 1) 1 else token.stepCount
                        var foundSafeStep: Int? = null
                        for (s in candidate until homeStart) {
                            val trackPos = (startOffset + (s - 1)) % trackLen
                            if (safeSpots.contains(trackPos) && s >= candidate) {
                                foundSafeStep = s
                                break
                            }
                        }
                        if (foundSafeStep != null) {
                            token.copy(state = TokenState.ON_TRACK, stepCount = foundSafeStep)
                        } else {
                            token.copy(state = TokenState.IN_HOME_PATH, stepCount = homeStart)
                        }
                    }
                }
                OwnerTokenControlAction.FINISH -> {
                    token.copy(state = TokenState.FINISHED, stepCount = maxStep)
                }
                OwnerTokenControlAction.RESET -> {
                    token.copy(state = TokenState.IN_BASE, stepCount = 0, isShielded = false)
                }
            }

            val now = timeProvider()
            room.lastActivityAtMs = now
            room.players = room.players.mapIndexed { idx, p ->
                if (idx == seatIndex) {
                    p.copy(tokens = p.tokens.map { if (it.id == tokenId) updatedToken else it })
                } else p
            }
            val nextNonce = randomHex(16)
            room.expectedRollNonce = nextNonce

            val ev = appendEventLocked(
                room = room,
                eventType = MatchEventType.TEST_ACTION,
                actorId = targetPlayer.id,
                actorColor = targetPlayer.color.name,
                diceValue = if (action == OwnerTokenControlAction.MOVE_STEP) moveSteps else null,
                rollNonce = nextNonce,
                details = "Owner Token Control [${action.label}]: ${targetPlayer.name} Token #${tokenId + 1} (${token.stepCount} -> ${updatedToken.stepCount})",
                fromStep = token.stepCount,
                toStep = updatedToken.stepCount
            )

            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = nextNonce,
                stateHash = ev.stateHash,
                players = room.players,
                winnerSummary = room.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = "Owner ${action.label}: ${targetPlayer.name} #${tokenId + 1}",
                matchSessionId = room.matchSessionId
            ) to null
        }

        val packet = result.first ?: return AdminActionResult.Rejected(result.second ?: "Token control failed.")
        adminAuth.logAuthorizedAction("OWNER_TOKEN_CONTROL", roomId, packet.bannerMessage ?: "Token updated")
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return AdminActionResult.Success(packet, "Token state updated.")
    }

    suspend fun setOwnerModifiedWinner(
        sessionToken: String?,
        roomId: String,
        winnerSeatIndex: Int,
        reason: String
    ): AdminActionResult<RoomSyncPacket> {
        val gate = authorizeWithEscalationLog(sessionToken, "OWNER_MODIFIED_WINNER", roomId)
        gate.asFailureOrNull()?.let { return it }

        val cleanReason = reason.trim().ifBlank { "Explicit Owner Admin decision" }
        val room = rooms[roomId] ?: return AdminActionResult.Rejected("Room not found.")
        val result: Pair<RoomSyncPacket?, String?> = room.mutex.withLock {
            if (!isOwnerControlPermittedLocked(room)) {
                return@withLock null to "Owner Winner Override is strictly forbidden on public competitive matches."
            }
            if (room.status == MatchStatus.COMPLETED || room.status == MatchStatus.CANCELLED) {
                return@withLock null to "Match is already ${room.status.label}."
            }
            if (winnerSeatIndex !in room.players.indices) {
                return@withLock null to "Invalid winner seat index."
            }

            val target = room.players[winnerSeatIndex]
            val isSixPlayer = room.players.size > 4 || room.players.any { it.color.ordinal >= 4 }
            val isSnakeBoard = room.players.all { it.tokens.size == 1 }
            val maxStep = WinnerVerificationEngine.maxStepForBoard(isSixPlayer, isSnakeBoard)
            val now = timeProvider()
            room.lastActivityAtMs = now

            val targetTeam = if (room.isTeamMode) target.teamId else null
            val updatedPlayers = room.players.mapIndexed { idx, p ->
                val isWinner = idx == winnerSeatIndex || (targetTeam != null && p.teamId == targetTeam)
                if (isWinner) {
                    p.copy(
                        tokens = p.tokens.map { it.copy(state = TokenState.FINISHED, stepCount = maxStep) },
                        hasCapturedOpponent = true
                    )
                } else p
            }

            val vRes = WinnerVerificationEngine.verifyMatchCompletion(
                roomId = room.roomId,
                matchSessionId = room.matchSessionId,
                variant = room.variant,
                players = updatedPlayers,
                isTeamMode = room.isTeamMode,
                totalRolls = room.totalRolls,
                durationMs = (now - room.startedAtMs - room.pausedDurationMs).coerceAtLeast(0L),
                stateHash = computeStateHashLocked(room),
                alreadyCompleted = false,
                verifiedAtMs = now,
                requestedWinningTeamId = targetTeam,
                verificationStatus = MatchVerificationStatus.OWNER_MODIFIED,
                customNotes = "Owner-Modified Result — Explicit Owner Override ($cleanReason)"
            )
            if (vRes !is AdminActionResult.Success) {
                return@withLock null to ((vRes as? AdminActionResult.Rejected)?.reason ?: "Validation failed")
            }

            room.players = updatedPlayers
            room.status = MatchStatus.COMPLETED
            room.endedAtMs = now
            room.winningTeamId = targetTeam
            room.winnerVerification = vRes.data
            room.winnerSummary = if (targetTeam != null) {
                "Owner-Modified: Team ${if (targetTeam == 1) "Alpha" else "Bravo"} Won"
            } else {
                "Owner-Modified: ${target.name} (${target.color.title}) Won"
            }

            val event = appendEventLocked(
                room = room,
                eventType = MatchEventType.MATCH_WON,
                actorId = target.id,
                actorColor = target.color.name,
                diceValue = null,
                rollNonce = room.expectedRollNonce,
                details = "OWNER-MODIFIED WINNER: ${target.name} ($cleanReason)",
                validationStatus = MatchVerificationStatus.OWNER_MODIFIED.name
            )

            RoomSyncPacket(
                roomId = room.roomId,
                status = room.status,
                sequenceNumber = room.sequenceNumber,
                currentTurnIndex = room.currentTurnIndex,
                expectedRollNonce = room.expectedRollNonce,
                stateHash = event.stateHash,
                players = room.players,
                winnerSummary = room.winnerSummary,
                isTeamMode = room.isTeamMode,
                winningTeamId = room.winningTeamId,
                bannerMessage = room.winnerSummary,
                matchSessionId = room.matchSessionId,
                winnerVerification = room.winnerVerification
            ) to null
        }

        val packet = result.first ?: return AdminActionResult.Rejected(result.second ?: "Winner assignment failed.")
        adminAuth.logAuthorizedAction("OWNER_MODIFIED_WINNER", roomId, "${packet.winnerSummary} ($cleanReason)")
        publishAndPersist(room)
        _roomSyncBroadcast.tryEmit(packet)
        return AdminActionResult.Success(packet, "Winner recorded as Owner-Modified.")
    }

    // ================= Authorized Queries, Search & Real Analytics =================

    fun getAuthorizedLiveRooms(sessionToken: String?): AdminActionResult<List<AdminRoomSnapshot>> {
        val gate = authorizeWithEscalationLog(sessionToken, "VIEW_LIVE_ROOMS", null)
        gate.asFailureOrNull()?.let { return it }
        return AdminActionResult.Success(_liveRoomSnapshots.value)
    }

    fun searchRooms(
        sessionToken: String?,
        query: String = "",
        statusFilter: MatchStatus? = null,
        typeFilter: RoomType? = null,
        environmentFilter: MatchEnvironment? = null
    ): AdminActionResult<List<AdminRoomSnapshot>> {
        val gate = authorizeWithEscalationLog(sessionToken, "SEARCH_ROOMS", null)
        gate.asFailureOrNull()?.let { return it }

        val q = query.trim().lowercase()
        val filtered = _liveRoomSnapshots.value.filter { r ->
            val matchesStatus = statusFilter == null || r.status == statusFilter
            val matchesType = typeFilter == null || r.roomType == typeFilter
            val matchesEnv = environmentFilter == null || r.environment == environmentFilter
            val matchesQuery = q.isBlank() ||
                r.displayCode.lowercase().contains(q) ||
                r.roomId.lowercase().contains(q) ||
                r.matchSessionId.lowercase().contains(q) ||
                r.players.any { p -> p.playerName.lowercase().contains(q) || p.playerId.lowercase().contains(q) }
            matchesStatus && matchesType && matchesEnv && matchesQuery
        }
        return AdminActionResult.Success(filtered)
    }

    fun getAuthorizedRoomEvents(sessionToken: String?, roomId: String): AdminActionResult<List<MatchEventRecord>> {
        val gate = authorizeWithEscalationLog(sessionToken, "VIEW_ROOM_EVENTS", roomId)
        gate.asFailureOrNull()?.let { return it }
        val memEvents = rooms[roomId]?.events?.toList()
        val list = if (memEvents != null) memEvents else _roomEventsFeed.value.filter { it.roomId == roomId }
        return AdminActionResult.Success(list)
    }

    fun reviewSuspiciousActivity(
        sessionToken: String?,
        eventId: String,
        decision: SuspiciousReviewStatus,
        note: String,
        reviewerIdentity: String = "ADMIN"
    ): AdminActionResult<SuspiciousActivityEvent> {
        val gate = authorizeWithEscalationLog(sessionToken, "REVIEW_ANTI_CHEAT", eventId)
        gate.asFailureOrNull()?.let { return it }

        val updated = antiCheatEngine.reviewEvent(eventId, reviewerIdentity, decision, note)
            ?: return AdminActionResult.Rejected("Suspicious event $eventId not found.")
        adminAuth.logAuthorizedAction("REVIEW_ANTI_CHEAT", updated.roomId, "Marked $eventId -> ${decision.name}: $note")
        rooms[updated.roomId]?.let { r ->
            // Refresh published risk score on room snapshot
            val updatedSnaps = _liveRoomSnapshots.value.map { snap ->
                if (snap.roomId == r.roomId) {
                    val (riskScore, suspCount) = antiCheatEngine.getRoomRiskSummary(r.roomId)
                    snap.copy(riskScore = riskScore, suspiciousCount = suspCount)
                } else snap
            }
            _liveRoomSnapshots.value = updatedSnaps
        }
        return AdminActionResult.Success(updated, "Review recorded.")
    }

    fun computeDiceAnalytics(roomsOverride: List<AdminRoomSnapshot> = _liveRoomSnapshots.value): DiceAnalyticsSummary {
        val allRolls = roomsOverride.flatMap { it.diceHistory }
        val verified = allRolls.filter { !it.isTestOverride && it.validationStatus == DiceValidationStatus.VERIFIED }
        val testOverrides = allRolls.count { it.isTestOverride || it.validationStatus == DiceValidationStatus.TEST_OVERRIDE }
        val rejected = _roomEventsFeed.value.count { it.eventType == MatchEventType.CLIENT_DICE_REJECTED }

        val counts = (1..6).associateWith { face -> verified.count { it.diceValue == face } }
        val total = verified.size
        val sixRatePct = if (total > 0) (counts[6]!! * 100f) / total else 0f
        val chiSq = if (total >= 6) {
            val expected = total / 6.0
            (1..6).sumOf { face ->
                val diff = counts[face]!! - expected
                (diff * diff) / expected
            }.toFloat()
        } else 0f

        val fairness = when {
            total < 30 -> "FAIR (INSUFFICIENT SAMPLE: $total)"
            chiSq <= 15.09f -> "FAIR (CHI-SQ %.2f)".format(chiSq)
            else -> "REVIEW RECOMMENDED (CHI-SQ %.2f)".format(chiSq)
        }
        return DiceAnalyticsSummary(
            totalVerifiedRolls = total,
            testOverrideRolls = testOverrides,
            rejectedAttempts = rejected,
            distributionByFace = counts,
            sixRatePct = sixRatePct,
            chiSquareDeviation = chiSq,
            fairnessStatus = fairness
        )
    }

    fun computeMatchHistoryAggregate(
        nowMs: Long = timeProvider(),
        roomsOverride: List<AdminRoomSnapshot> = _liveRoomSnapshots.value
    ): MatchHistoryAggregate {
        val dayCutoff = nowMs - 24 * 60 * 60_000L
        val weekCutoff = nowMs - 7 * 24 * 60 * 60_000L
        val monthCutoff = nowMs - 30 * 24 * 60 * 60_000L

        val completed = roomsOverride.count { it.status == MatchStatus.COMPLETED }
        val cancelled = roomsOverride.count { it.status == MatchStatus.CANCELLED }
        val suspicious = roomsOverride.count { it.suspiciousCount > 0 || it.riskScore >= 20 }
        val daily = roomsOverride.count { it.startedAtMs >= dayCutoff }
        val weekly = roomsOverride.count { it.startedAtMs >= weekCutoff }
        val monthly = roomsOverride.count { it.startedAtMs >= monthCutoff }

        val durations = roomsOverride.map { it.effectiveDurationMs(nowMs) }.filter { it > 0L }
        val avgDuration = if (durations.isNotEmpty()) durations.sum() / durations.size else 0L

        val topPlayers = roomsOverride
            .flatMap { it.players }
            .filter { !it.isAI }
            .groupingBy { it.playerName.ifBlank { it.playerId } }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        return MatchHistoryAggregate(
            totalMatches = roomsOverride.size,
            completedMatches = completed,
            cancelledMatches = cancelled,
            suspiciousMatches = suspicious,
            dailyMatches = daily,
            weeklyMatches = weekly,
            monthlyMatches = monthly,
            averageDurationMs = avgDuration,
            topActivePlayers = topPlayers
        )
    }

    /**
     * Publicly safe view — contains zero admin credentials or sensitive internals.
     */
    fun getPublicRoomSummary(roomId: String): PublicRoomSummary? {
        val room = rooms[roomId] ?: return null
        return PublicRoomSummary(
            roomId = room.roomId,
            displayCode = room.displayCode,
            environment = room.environment,
            status = room.status,
            playerCount = room.players.size,
            turnCount = room.turnCount,
            matchSessionId = room.matchSessionId,
            roomType = room.roomType
        )
    }

    fun getRoomStartPlayers(roomId: String): List<Player> = rooms[roomId]?.players ?: emptyList()

    fun getExpectedRollNonce(roomId: String): String = rooms[roomId]?.expectedRollNonce ?: ""

    private fun authorizeWithEscalationLog(
        sessionToken: String?,
        actionName: String,
        targetRoomId: String?
    ): AdminActionResult<Unit> {
        val res = adminAuth.authorizeAction(sessionToken, actionName, targetRoomId)
        if (res is AdminActionResult.Unauthorized) {
            val sessionId = targetRoomId?.let { rooms[it]?.matchSessionId } ?: (targetRoomId ?: "GLOBAL")
            antiCheatEngine.recordSignal(
                roomId = targetRoomId ?: "SYSTEM",
                matchSessionId = sessionId,
                playerId = "UNTRUSTED",
                playerName = "Unauthorized Caller",
                eventType = AntiCheatEventType.ADMIN_ESCALATION_ATTEMPT,
                details = "Rejected $actionName: ${res.reason}"
            )
        }
        return res
    }

    private fun appendEventLocked(
        room: InternalRoomState,
        eventType: MatchEventType,
        actorId: String,
        actorColor: String,
        diceValue: Int?,
        rollNonce: String?,
        details: String,
        validationStatus: String = "VERIFIED",
        fromStep: Int? = null,
        toStep: Int? = null
    ): MatchEventRecord {
        room.sequenceNumber++
        val stateHash = computeStateHashLocked(room)
        val record = MatchEventRecord(
            roomId = room.roomId,
            sequenceNumber = room.sequenceNumber,
            eventType = eventType,
            actorId = actorId,
            actorColor = actorColor,
            diceValue = diceValue,
            rollNonce = rollNonce,
            stateHash = stateHash,
            details = details,
            timestampMs = timeProvider(),
            eventId = "EVT-${room.roomId.takeLast(6)}-${room.sequenceNumber}",
            matchSessionId = room.matchSessionId,
            validationStatus = validationStatus,
            fromStep = fromStep,
            toStep = toStep
        )
        room.events.add(0, record)
        if (room.events.size > 120) {
            room.events.removeAt(room.events.lastIndex)
        }
        persistEventCallback(record)
        return record
    }

    private fun computeStateHashLocked(room: InternalRoomState): String {
        val raw = buildString {
            append(room.roomId).append('|')
            append(room.matchSessionId).append('|')
            append(room.sequenceNumber).append('|')
            append(room.status.name).append('|')
            append(room.turnCount).append('|')
            append(room.currentTurnIndex).append('|')
            room.players.forEach { p ->
                append(p.id).append(':').append(p.isConnected).append(':')
                p.tokens.forEach { t -> append(t.state.ordinal).append(',').append(t.stepCount).append(';') }
            }
        }
        return sha256Hex(raw).take(16)
    }

    private fun snapshotLocked(room: InternalRoomState): AdminRoomSnapshot {
        val curP = room.players.getOrNull(room.currentTurnIndex)
        val isSixPlayer = room.players.size > 4 || room.players.any { it.color.ordinal >= 4 }
        val safeSpots = if (isSixPlayer) GameState.SAFE_SPOTS_6P else GameState.SAFE_SPOTS
        val playerSnapshots = room.players.map { p ->
            val summary = p.tokens.joinToString(" ") { t ->
                val code = when (t.state) {
                    TokenState.IN_BASE -> "B"
                    TokenState.ON_TRACK -> "T${t.stepCount}"
                    TokenState.IN_HOME_PATH -> "H${t.stepCount}"
                    TokenState.FINISHED -> "FIN"
                }
                "#${t.id + 1}:$code"
            }
            val safeCount = p.tokens.count { t ->
                t.state == TokenState.IN_HOME_PATH ||
                    (t.state == TokenState.ON_TRACK && safeSpots.contains(t.trackPositionForBoard(isSixPlayer)))
            }
            PlayerPositionSnapshot(
                playerId = p.id,
                playerName = p.name,
                color = p.color,
                isAI = p.isAI,
                isConnected = p.isConnected,
                teamId = p.teamId,
                tokenSummary = summary,
                finishedCount = p.finishedTokensCount,
                totalSteps = p.tokens.sumOf { it.stepCount },
                capturedCount = room.captureCounts[p.id] ?: 0,
                safeZoneTokens = safeCount
            )
        }
        val (riskScore, suspCount) = antiCheatEngine.getRoomRiskSummary(room.roomId)
        return AdminRoomSnapshot(
            roomId = room.roomId,
            displayCode = room.displayCode,
            mode = room.mode,
            variant = room.variant,
            environment = room.environment,
            status = room.status,
            players = playerSnapshots,
            currentTurnIndex = room.currentTurnIndex,
            currentTurnPlayerId = curP?.id ?: "-",
            currentTurnPlayerName = curP?.name ?: "-",
            turnCount = room.turnCount,
            totalRolls = room.totalRolls,
            diceHistory = room.diceHistory.toList(),
            startedAtMs = room.startedAtMs,
            endedAtMs = room.endedAtMs,
            pausedDurationMs = room.pausedDurationMs,
            pauseStartedAtMs = room.pauseStartedAtMs,
            winnerSummary = room.winnerSummary,
            isTeamMode = room.isTeamMode,
            winningTeamId = room.winningTeamId,
            forcedTestDice = room.forcedTestDice,
            matchSessionId = room.matchSessionId,
            roomType = room.roomType,
            lastActivityAtMs = room.lastActivityAtMs,
            winnerVerification = room.winnerVerification,
            riskScore = riskScore,
            suspiciousCount = suspCount,
            cancellationReason = room.cancellationReason,
            isOwnerControlled = room.isOwnerControlled,
            diceControlActive = room.forcedTestDice != null ||
                room.diceSequenceQueue.isNotEmpty() ||
                room.repeatRemaining > 0 ||
                (!room.diceProbabilityConfig.isPaused && !room.diceProbabilityConfig.isUniform()),
            diceControlSummary = buildString {
                if (room.forcedTestDice != null) append("Next:${room.forcedTestDice} ")
                if (room.diceSequenceQueue.isNotEmpty()) append("Queue:${room.diceSequenceQueue.joinToString(",")} ")
                if (room.repeatRemaining > 0 && room.repeatRollTarget != null) append("Repeat:${room.repeatRollTarget}x${room.repeatRemaining} ")
                if (!room.diceProbabilityConfig.isPaused && !room.diceProbabilityConfig.isUniform()) append("Prob:${room.diceProbabilityConfig.presetName}")
            }.trim(),
            diceProbabilityConfig = room.diceProbabilityConfig
        )
    }

    private suspend fun publishAndPersist(changedRoom: InternalRoomState) {
        val snap = changedRoom.mutex.withLock { snapshotLocked(changedRoom) }
        persistRoomCallback(snap)

        val merged = buildList {
            add(snap)
            _liveRoomSnapshots.value.filterTo(this) { it.roomId != snap.roomId }
        }.sortedByDescending { it.startedAtMs }.take(60)
        _liveRoomSnapshots.value = merged

        val latestEvents = changedRoom.mutex.withLock { changedRoom.events.take(20) }
        if (latestEvents.isNotEmpty()) {
            val combinedEvents = (latestEvents + _roomEventsFeed.value)
                .distinctBy { "${it.roomId}:${it.sequenceNumber}" }
                .sortedByDescending { it.timestampMs }
                .take(250)
            _roomEventsFeed.value = combinedEvents
        }
    }

    private fun randomHex(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02X".format(it) }
    }

    private fun randomAlnum(length: Int): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(length) {
            repeat(length) {
                append(chars[secureRandom.nextInt(chars.length)])
            }
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
