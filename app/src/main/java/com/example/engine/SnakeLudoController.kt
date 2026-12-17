package com.example.engine

import com.example.core.sound.SoundManager
import com.example.data.repository.GameRepository
import com.example.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

class SnakeLudoController(
    private val repository: GameRepository,
    private val soundManager: SoundManager,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(SnakeLudoState())
    val state: StateFlow<SnakeLudoState> = _state.asStateFlow()

    private var aiJob: Job? = null
    private var roomCreationJob: Job? = null

    init {
        scope.launch {
            repository.matchAuthorityService.roomSyncBroadcast.collect { packet ->
                val cur = _state.value
                if (cur.roomId.isBlank() || packet.roomId != cur.roomId) return@collect

                val wasPaused = cur.matchStatus == MatchStatus.PAUSED
                if (packet.status == MatchStatus.PAUSED ||
                    packet.status == MatchStatus.CANCELLED ||
                    packet.status == MatchStatus.COMPLETED
                ) {
                    aiJob?.cancel()
                }
                _state.value = cur.copy(
                    matchStatus = packet.status,
                    expectedRollNonce = packet.expectedRollNonce.ifBlank { cur.expectedRollNonce },
                    isDiceRolling = if (packet.status == MatchStatus.PAUSED || packet.status == MatchStatus.CANCELLED) false else cur.isDiceRolling,
                    isGameOver = cur.isGameOver || packet.status == MatchStatus.COMPLETED,
                    lastEventBanner = packet.bannerMessage ?: cur.lastEventBanner
                )
                if (wasPaused && packet.status == MatchStatus.ACTIVE && !cur.isGameOver) {
                    val active = _state.value.currentPlayer
                    if (active != null && (active.isAI || _state.value.isAutoPilot)) {
                        scheduleAIRoll()
                    }
                }
            }
        }
    }

    private fun SnakeLudoPlayer.toAuthorityPlayer(): Player {
        return Player(
            id = id,
            name = name,
            avatarId = avatarId,
            color = color,
            isAI = isAI,
            tokens = listOf(
                Token(
                    id = 0,
                    color = color,
                    tokenIndex = 0,
                    state = if (position == 0) TokenState.IN_BASE else if (position >= 100) TokenState.FINISHED else TokenState.ON_TRACK,
                    stepCount = position
                )
            ),
            lastDiceValue = lastDiceValue,
            isConnected = true
        )
    }

    fun startNewGame(
        mode: GameMode,
        playerCount: Int = 2,
        ruleVariant: SnakeLudoRuleVariant = SnakeLudoRuleVariant.CLASSIC_EXACT,
        customSeats: List<SeatConfig>? = null,
        stakeCoins: Int = 0
    ) {
        aiJob?.cancel()
        roomCreationJob?.cancel()
        val count = playerCount.coerceIn(2, 4)
        val colors = PlayerColor.forPlayerCount(count)
        val user = repository.userProfile.value

        if (stakeCoins > 0 && user.coins >= stakeCoins) {
            repository.updateProfile { it.copy(coins = (it.coins - stakeCoins).coerceAtLeast(0)) }
        }

        val players = if (customSeats != null && customSeats.isNotEmpty()) {
            customSeats.take(4).mapIndexed { idx, seat ->
                SnakeLudoPlayer(
                    id = if (idx == 0 && !seat.isAI) user.id else "snk_p_$idx",
                    name = seat.name,
                    color = seat.color,
                    isAI = seat.isAI,
                    avatarId = seat.avatarId
                )
            }
        } else {
            colors.mapIndexed { idx, color ->
                val isAiSeat = when (mode) {
                    GameMode.PLAY_WITH_AI, GameMode.ONLINE_MULTIPLAYER -> idx != 0
                    else -> false
                }
                val defaultName = when {
                    idx == 0 -> user.username
                    mode == GameMode.PLAY_WITH_AI -> listOf("Cobra AI", "Viper AI", "Python AI").getOrElse(idx - 1) { "Bot $idx" }
                    mode == GameMode.ONLINE_MULTIPLAYER -> listOf("Nadia_BD", "Rafi_King", "Zara_Ace").getOrElse(idx - 1) { "Player ${idx + 1}" }
                    else -> "Player ${idx + 1}"
                }
                SnakeLudoPlayer(
                    id = if (idx == 0 && !isAiSeat) user.id else "snk_p_$idx",
                    name = defaultName,
                    color = color,
                    isAI = isAiSeat,
                    avatarId = if (idx == 0) user.avatarId else idx + 1
                )
            }
        }

        val environment = if (mode == GameMode.ONLINE_MULTIPLAYER || mode == GameMode.TOURNAMENT) {
            MatchEnvironment.PUBLIC_COMPETITIVE
        } else {
            MatchEnvironment.LOCAL_PASS_PLAY
        }
        val newGameId = "snake_${System.currentTimeMillis()}_${(100..999).random()}"
        val first = players.firstOrNull()
        _state.value = SnakeLudoState(
            gameId = newGameId,
            mode = mode,
            ruleVariant = ruleVariant,
            players = players,
            currentTurnIndex = 0,
            ladders = SnakeLudoEngine.DEFAULT_LADDERS,
            snakes = SnakeLudoEngine.DEFAULT_SNAKES,
            lastEventBanner = if (first != null) "${first.name} starts! Tap dice to roll." else "Snakes & Ladders Ready!",
            isFastMode = ruleVariant == SnakeLudoRuleVariant.TURBO_LADDER,
            stakeCoins = stakeCoins,
            moveLog = listOf("Match started (${players.size}P • ${ruleVariant.title})"),
            matchEnvironment = environment,
            matchStatus = MatchStatus.ACTIVE
        )

        roomCreationJob = scope.launch {
            val result = repository.matchAuthorityService.createRoom(
                mode = mode,
                variant = GameVariant.CLASSIC,
                players = players.map { it.toAuthorityPlayer() },
                environment = environment,
                isTeamMode = false,
                initialStatus = MatchStatus.ACTIVE
            )
            if (result is AdminActionResult.Success) {
                val handle = result.data
                val cur = _state.value
                if (cur.gameId == newGameId) {
                    _state.value = cur.copy(
                        roomId = handle.roomId,
                        displayCode = handle.displayCode,
                        expectedRollNonce = handle.expectedRollNonce
                    )
                }
            }
        }

        if (first != null && first.isAI) {
            scheduleAIRoll()
        }
    }

    fun toggleFastMode() {
        val cur = _state.value
        val next = !cur.isFastMode
        _state.value = cur.copy(
            isFastMode = next,
            lastEventBanner = if (next) "2x Turbo Speed Active" else "Normal Animation Speed"
        )
    }

    fun toggleAutoPilot() {
        val cur = _state.value
        if (cur.matchStatus == MatchStatus.PAUSED || cur.matchStatus == MatchStatus.CANCELLED) return
        val next = !cur.isAutoPilot
        _state.value = cur.copy(
            isAutoPilot = next,
            lastEventBanner = if (next) "Auto-Pilot ON" else "Manual Control Resumed"
        )
        val active = cur.currentPlayer
        if (next && active != null && !active.isAI && !cur.isGameOver && !cur.isDiceRolling && !cur.isAnimatingMove) {
            scheduleAIRoll()
        }
    }

    fun rollDice() {
        val initial = _state.value
        if (initial.isDiceRolling ||
            initial.isAnimatingMove ||
            initial.isGameOver ||
            initial.matchStatus == MatchStatus.PAUSED ||
            initial.matchStatus == MatchStatus.CANCELLED
        ) return

        soundManager.playDiceRoll()

        scope.launch {
            roomCreationJob?.join()
            val cur = _state.value
            if (cur.isDiceRolling ||
                cur.isAnimatingMove ||
                cur.isGameOver ||
                cur.matchStatus == MatchStatus.PAUSED ||
                cur.matchStatus == MatchStatus.CANCELLED
            ) return@launch

            val activeIdx = cur.currentTurnIndex
            val activePlayer = cur.currentPlayer ?: return@launch

            _state.value = cur.copy(
                isDiceRolling = true,
                activeHighlightLadder = null,
                activeHighlightSnake = null
            )

            delay(if (cur.isFastMode) 160L else 460L)

            val postAnim = _state.value
            if (postAnim.matchStatus == MatchStatus.PAUSED || postAnim.matchStatus == MatchStatus.CANCELLED) {
                _state.value = postAnim.copy(isDiceRolling = false)
                return@launch
            }

            val rollResult = repository.matchAuthorityService.rollServerDice(
                roomId = postAnim.roomId,
                playerId = activePlayer.id,
                rollNonce = postAnim.expectedRollNonce,
                expectedTurnNumber = postAnim.turnCount
            )
            if (!rollResult.accepted) {
                _state.value = _state.value.copy(
                    isDiceRolling = false,
                    expectedRollNonce = rollResult.nextExpectedNonce.ifBlank { postAnim.expectedRollNonce },
                    lastEventBanner = rollResult.rejectionReason ?: "Roll rejected by server."
                )
                return@launch
            }

            val rolled = rollResult.diceValue

            if (rolled == 6 && !activePlayer.isAI) {
                repository.recordMissionProgress("m1", 1)
                repository.updateProfile { it.copy(sixesRolled = it.sixesRolled + 1) }
            }

            val updatedDicePlayers = _state.value.players.mapIndexed { idx, p ->
                if (idx == activeIdx) p.copy(lastDiceValue = rolled) else p
            }

            val newConsecSixes = if (rolled == 6) _state.value.consecutiveSixes + 1 else 0
            if (newConsecSixes >= 3) {
                val msg = "${activePlayer.name} rolled three 6s! Turn skipped."
                _state.value = _state.value.copy(
                    players = updatedDicePlayers,
                    diceValue = rolled,
                    isDiceRolling = false,
                    consecutiveSixes = 0,
                    totalRolls = _state.value.totalRolls + 1,
                    expectedRollNonce = rollResult.nextExpectedNonce,
                    lastEventType = SnakeEventType.NONE,
                    lastEventBanner = msg,
                    moveLog = (listOf(msg) + _state.value.moveLog).take(30)
                )
                delay(if (_state.value.isFastMode) 350L else 850L)
                passTurn(msg)
                return@launch
            }

            _state.value = _state.value.copy(
                players = updatedDicePlayers,
                diceValue = rolled,
                isDiceRolling = false,
                isAnimatingMove = true,
                consecutiveSixes = newConsecSixes,
                expectedRollNonce = rollResult.nextExpectedNonce,
                totalRolls = _state.value.totalRolls + 1
            )

            val outcome = SnakeLudoEngine.resolveMove(
                player = activePlayer.copy(lastDiceValue = rolled),
                diceRoll = rolled,
                ruleVariant = _state.value.ruleVariant,
                ladders = _state.value.ladders,
                snakes = _state.value.snakes
            )

            val stepDelay = if (_state.value.isFastMode) 55L else 125L
            if (outcome.landedPos != outcome.startPos) {
                val stepRange = if (outcome.startPos + rolled <= 100) {
                    ((outcome.startPos + 1)..outcome.landedPos).toList()
                } else {
                    ((outcome.startPos + 1)..100).toList() + (99 downTo outcome.landedPos).toList()
                }
                for (sq in stepRange) {
                    val hopPlayers = _state.value.players.mapIndexed { idx, p ->
                        if (idx == activeIdx) p.copy(position = sq) else p
                    }
                    _state.value = _state.value.copy(players = hopPlayers)
                    soundManager.playTokenMove()
                    delay(stepDelay)
                }
            }

            val hitLadder = _state.value.ladders.firstOrNull { it.bottom == outcome.landedPos }
            val hitSnake = _state.value.snakes.firstOrNull { it.head == outcome.landedPos }

            if (hitLadder != null) {
                _state.value = _state.value.copy(
                    activeHighlightLadder = hitLadder,
                    lastEventType = SnakeEventType.LADDER,
                    lastEventBanner = "${activePlayer.name} climbs Ladder ${hitLadder.bottom} -> ${hitLadder.top}!"
                )
                delay(if (_state.value.isFastMode) 220L else 480L)
            } else if (hitSnake != null) {
                soundManager.playTokenCapture()
                _state.value = _state.value.copy(
                    activeHighlightSnake = hitSnake,
                    lastEventType = SnakeEventType.SNAKE,
                    lastEventBanner = "Oh no! Snake bit ${activePlayer.name}: ${hitSnake.head} -> ${hitSnake.tail}!"
                )
                delay(if (_state.value.isFastMode) 240L else 540L)
            }

            val finalPlayers = _state.value.players.mapIndexed { idx, _ ->
                if (idx == activeIdx) outcome.updatedPlayer else _state.value.players[idx]
            }

            val banner = when (outcome.eventType) {
                SnakeEventType.WIN -> "${activePlayer.name} REACHED 100 & WINS!"
                SnakeEventType.LADDER -> "${activePlayer.name} climbed Ladder ${hitLadder?.bottom} -> ${hitLadder?.top}!"
                SnakeEventType.SNAKE -> "Snake Slide! ${activePlayer.name}: ${hitSnake?.head} -> ${hitSnake?.tail}"
                SnakeEventType.OVERSHOOT -> "${activePlayer.name} rolled $rolled (need ${100 - outcome.startPos} for 100)"
                SnakeEventType.SIX_BONUS -> "${activePlayer.name} rolled a 6! Bonus roll!"
                else -> "${activePlayer.name} moved to tile #${outcome.finalPos}"
            }

            val updatedWinners = if (outcome.isWin) {
                _state.value.winners + outcome.updatedPlayer
            } else _state.value.winners

            if (outcome.isWin) {
                soundManager.playVictory()
                val userWon = outcome.updatedPlayer.id == repository.userProfile.value.id
                val stakePool = if (_state.value.stakeCoins > 0) _state.value.stakeCoins * finalPlayers.size else 0
                val rewardCoins = if (userWon) 900 + stakePool else 200
                val rewardXp = if (userWon) 300 else 75
                repository.recordMatchResult(
                    won = userWon,
                    coinsEarned = rewardCoins,
                    xpEarned = rewardXp,
                    capturesCount = outcome.updatedPlayer.laddersClimbed,
                    mode = "Snakes & Ladders (${finalPlayers.size}P)"
                )
                repository.recordMissionProgress("m3", 1)
                if (userWon) {
                    repository.recordMissionProgress("m4", 1)
                    repository.recordMissionProgress("m5", 1)
                }
            }

            _state.value = _state.value.copy(
                players = finalPlayers,
                isAnimatingMove = false,
                activeHighlightLadder = null,
                activeHighlightSnake = null,
                lastEventType = outcome.eventType,
                lastEventBanner = banner,
                winners = updatedWinners,
                isGameOver = outcome.isWin,
                moveLog = (listOf("T${_state.value.turnCount}: $banner") + _state.value.moveLog).take(30)
            )

            if (outcome.isWin) {
                if (_state.value.roomId.isNotBlank()) {
                    repository.matchAuthorityService.recordValidatedTurnUpdate(
                        roomId = _state.value.roomId,
                        updatedPlayers = finalPlayers.map { it.toAuthorityPlayer() },
                        nextTurnIndex = activeIdx,
                        turnCount = _state.value.turnCount,
                        eventType = MatchEventType.MATCH_WON,
                        actorId = activePlayer.id,
                        actorColor = activePlayer.color,
                        details = banner,
                        isCompleted = true,
                        winnerSummary = banner
                    )
                }
            } else if (outcome.getsExtraTurn) {
                if (_state.value.roomId.isNotBlank()) {
                    val sync = repository.matchAuthorityService.recordValidatedTurnUpdate(
                        roomId = _state.value.roomId,
                        updatedPlayers = finalPlayers.map { it.toAuthorityPlayer() },
                        nextTurnIndex = activeIdx,
                        turnCount = _state.value.turnCount,
                        eventType = MatchEventType.TOKEN_MOVE,
                        actorId = activePlayer.id,
                        actorColor = activePlayer.color,
                        details = banner
                    )
                    if (sync != null) {
                        _state.value = _state.value.copy(expectedRollNonce = sync.expectedRollNonce)
                    }
                }
                val refreshed = _state.value.currentPlayer
                if (refreshed != null && (refreshed.isAI || _state.value.isAutoPilot)) {
                    scheduleAIRoll()
                }
            } else {
                delay(if (_state.value.isFastMode) 180L else 420L)
                passTurn(banner)
            }
        }
    }

    private fun passTurn(auditDetails: String = "Turn passed") {
        val cur = _state.value
        if (cur.isGameOver || cur.players.isEmpty() || cur.matchStatus == MatchStatus.PAUSED || cur.matchStatus == MatchStatus.CANCELLED) return
        val nextIdx = (cur.currentTurnIndex + 1) % cur.players.size
        val nextPlayer = cur.players[nextIdx]
        val nextTurnCount = cur.turnCount + 1

        _state.value = cur.copy(
            currentTurnIndex = nextIdx,
            consecutiveSixes = 0,
            turnCount = nextTurnCount,
            lastEventBanner = if (cur.mode == GameMode.PASS_AND_PLAY && !nextPlayer.isAI) {
                "Pass to ${nextPlayer.name} — tap dice!"
            } else {
                "${nextPlayer.name}'s turn"
            }
        )

        if (cur.roomId.isNotBlank()) {
            val actor = cur.currentPlayer
            scope.launch {
                val sync = repository.matchAuthorityService.recordValidatedTurnUpdate(
                    roomId = cur.roomId,
                    updatedPlayers = cur.players.map { it.toAuthorityPlayer() },
                    nextTurnIndex = nextIdx,
                    turnCount = nextTurnCount,
                    eventType = MatchEventType.TURN_PASS,
                    actorId = actor?.id ?: "SYSTEM",
                    actorColor = actor?.color ?: PlayerColor.BLUE,
                    details = auditDetails
                )
                if (sync != null && _state.value.roomId == cur.roomId) {
                    _state.value = _state.value.copy(expectedRollNonce = sync.expectedRollNonce)
                }
            }
        }

        if (!nextPlayer.isAI) {
            soundManager.playTurnAlert()
        }
        if (nextPlayer.isAI || _state.value.isAutoPilot) {
            scheduleAIRoll()
        }
    }

    private fun scheduleAIRoll() {
        aiJob?.cancel()
        aiJob = scope.launch {
            delay(if (_state.value.isFastMode) 220L else Random.nextLong(550, 950))
            val cur = _state.value
            if (!cur.isGameOver && !cur.isDiceRolling && !cur.isAnimatingMove && cur.matchStatus == MatchStatus.ACTIVE) {
                rollDice()
            }
        }
    }

    fun cancelJobs() {
        aiJob?.cancel()
        roomCreationJob?.cancel()
    }
}
