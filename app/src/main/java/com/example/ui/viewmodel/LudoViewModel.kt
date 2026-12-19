package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiStreamChunk
import com.example.ai.LudoAiService
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.BengaliStrings
import com.example.core.localization.EnglishStrings
import com.example.core.sound.SoundManager
import com.example.data.repository.GameRepository
import com.example.engine.AIEngine
import com.example.engine.LudoEngine
import com.example.firebase.FirebaseConfigStatus
import com.example.model.*
import com.example.multiplayer.MultiplayerManager
import com.google.firebase.Firebase
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

class LudoViewModel(application: Application) : AndroidViewModel(application) {

    val repository = GameRepository(application)
    val soundManager = SoundManager(application)
    val multiplayerManager = MultiplayerManager(repository.matchAuthorityService)
    val snakeLudoController = com.example.engine.SnakeLudoController(repository, soundManager, viewModelScope)
    val aiService = LudoAiService()

    private val _currentLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    val strings: StateFlow<AppStrings> = _currentLanguage.map { lang ->
        if (lang == AppLanguage.BENGALI) BengaliStrings else EnglishStrings
    }.stateIn(viewModelScope, SharingStarted.Eagerly, EnglishStrings)

    private val _gameState = MutableStateFlow(GameState())
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    private val _playerChatMessages = MutableStateFlow<List<PlayerAiChatMessage>>(emptyList())
    val playerChatMessages: StateFlow<List<PlayerAiChatMessage>> = _playerChatMessages.asStateFlow()

    private val _playerAiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val playerAiState: StateFlow<AiUiState> = _playerAiState.asStateFlow()

    private val _adminAiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val adminAiState: StateFlow<AiUiState> = _adminAiState.asStateFlow()

    private val _adminAiDraft = MutableStateFlow<AiAdminDraftProposal?>(null)
    val adminAiDraft: StateFlow<AiAdminDraftProposal?> = _adminAiDraft.asStateFlow()

    private val _supportActionFeedback = MutableStateFlow<String?>(null)
    val supportActionFeedback: StateFlow<String?> = _supportActionFeedback.asStateFlow()

    private val _mfaVerifiedThisSession = MutableStateFlow(false)
    val mfaVerifiedThisSession: StateFlow<Boolean> = _mfaVerifiedThisSession.asStateFlow()

    private var timerJob: Job? = null
    private var aiTurnJob: Job? = null
    private var roomCreationJob: Job? = null
    private var aiStreamJob: Job? = null
    private var undoSnapshot: GameState? = null

    init {
        viewModelScope.launch {
            repository.matchAuthorityService.roomSyncBroadcast.collect { packet ->
                val cur = _gameState.value
                if (cur.roomId.isBlank() || packet.roomId != cur.roomId) return@collect

                val wasPaused = cur.matchStatus == MatchStatus.PAUSED
                val isNowPaused = packet.status == MatchStatus.PAUSED
                val isNowCancelled = packet.status == MatchStatus.CANCELLED
                val isNowCompleted = packet.status == MatchStatus.COMPLETED

                if (isNowPaused || isNowCancelled || isNowCompleted) {
                    timerJob?.cancel()
                    aiTurnJob?.cancel()
                }

                val syncedWinners = if (isNowCompleted && !cur.isGameOver) {
                    val won = packet.players.filter { it.hasWonVariant(cur.variant) }
                    if (won.isNotEmpty()) won else cur.winnersList
                } else cur.winnersList

                _gameState.value = cur.copy(
                    matchStatus = packet.status,
                    players = if (packet.players.isNotEmpty()) packet.players else cur.players,
                    expectedRollNonce = packet.expectedRollNonce.ifBlank { cur.expectedRollNonce },
                    winningTeamId = packet.winningTeamId ?: cur.winningTeamId,
                    winnersList = syncedWinners,
                    isGameOver = cur.isGameOver || isNowCompleted,
                    isDiceRolling = if (isNowPaused || isNowCancelled) false else cur.isDiceRolling,
                    gamePhase = when {
                        isNowCompleted -> GamePhase.GAME_OVER
                        else -> cur.gamePhase
                    },
                    lastActionBanner = packet.bannerMessage ?: cur.lastActionBanner
                )

                if (wasPaused && packet.status == MatchStatus.ACTIVE && !isNowCompleted) {
                    startTurnTimer()
                    val activeP = _gameState.value.currentPlayer
                    if (activeP != null && (activeP.isAI || _gameState.value.isAutoPilotEnabled) &&
                        _gameState.value.gamePhase == GamePhase.WAITING_FOR_DICE_ROLL
                    ) {
                        scheduleAIRoll()
                    }
                }
            }
        }
        startNewGame(GameMode.PLAY_WITH_AI, 4, AIDifficulty.MEDIUM)
    }

    fun setLanguage(lang: AppLanguage) {
        _currentLanguage.value = lang
    }

    private fun defaultEnvironmentForMode(mode: GameMode): MatchEnvironment {
        return when (mode) {
            GameMode.ONLINE_MULTIPLAYER, GameMode.TOURNAMENT -> MatchEnvironment.PUBLIC_COMPETITIVE
            else -> MatchEnvironment.LOCAL_PASS_PLAY
        }
    }

    fun startPrivateTestMatch(
        playerCount: Int = 4,
        variant: GameVariant = GameVariant.CLASSIC,
        isTeamMode: Boolean = false,
        adminSessionToken: String? = repository.adminAuthService.getActiveSessionTokenOrNull()
    ) {
        val clampedCount = playerCount.coerceIn(2, 6)
        val colors = PlayerColor.forPlayerCount(clampedCount)
        val testPlayers = colors.mapIndexed { idx, color ->
            val teamId = if (isTeamMode) {
                if (clampedCount <= 4) {
                    if (color == PlayerColor.BLUE || color == PlayerColor.GREEN) 1 else 2
                } else {
                    if (idx % 2 == 0) 1 else 2
                }
            } else null
            Player(
                id = "test_p_${idx + 1}",
                name = "Test ${color.title}",
                avatarId = idx + 1,
                color = color,
                isAI = false,
                tokens = (0..3).map { tIdx ->
                    if (variant == GameVariant.QUICK_BLITZ && tIdx == 0) {
                        Token(id = tIdx, color = color, tokenIndex = tIdx, state = TokenState.ON_TRACK, stepCount = 1)
                    } else {
                        Token(id = tIdx, color = color, tokenIndex = tIdx)
                    }
                },
                teamId = teamId,
                isConnected = true
            )
        }
        startNewGame(
            mode = if (isTeamMode) GameMode.TEAM_UP else GameMode.PASS_AND_PLAY,
            playerCount = clampedCount,
            variant = variant,
            customPlayers = testPlayers,
            stakeCoins = 0,
            isTeamMode = isTeamMode,
            environment = MatchEnvironment.PRIVATE_TESTING,
            adminSessionToken = adminSessionToken
        )
    }

    fun startNewGame(
        mode: GameMode,
        playerCount: Int = 4,
        aiDifficulty: AIDifficulty = AIDifficulty.MEDIUM,
        customPlayers: List<Player>? = null,
        variant: GameVariant = GameVariant.CLASSIC,
        humanPreferredColor: PlayerColor = PlayerColor.BLUE,
        customSeats: List<SeatConfig>? = null,
        stakeCoins: Int = 0,
        isTeamMode: Boolean = (mode == GameMode.TEAM_UP),
        environment: MatchEnvironment = defaultEnvironmentForMode(mode),
        adminSessionToken: String? = null
    ) {
        timerJob?.cancel()
        aiTurnJob?.cancel()
        roomCreationJob?.cancel()
        undoSnapshot = null

        val clampedCount = playerCount.coerceIn(2, 6)
        val defaultColors = PlayerColor.forPlayerCount(clampedCount)
        val orderedColors = if (defaultColors.contains(humanPreferredColor)) {
            listOf(humanPreferredColor) + defaultColors.filter { it != humanPreferredColor }
        } else {
            val oppColor = when (humanPreferredColor) {
                PlayerColor.RED -> PlayerColor.YELLOW
                PlayerColor.YELLOW -> PlayerColor.RED
                PlayerColor.GREEN -> PlayerColor.BLUE
                PlayerColor.BLUE -> PlayerColor.GREEN
                PlayerColor.PURPLE -> PlayerColor.GREEN
                PlayerColor.ORANGE -> PlayerColor.BLUE
            }
            if (clampedCount == 2) listOf(humanPreferredColor, oppColor)
            else listOf(humanPreferredColor) + PlayerColor.entries.filter { it != humanPreferredColor }.take(clampedCount - 1)
        }

        val userProfile = repository.userProfile.value

        if (stakeCoins > 0 && environment != MatchEnvironment.PRIVATE_TESTING && userProfile.coins >= stakeCoins) {
            repository.updateProfile { it.copy(coins = (it.coins - stakeCoins).coerceAtLeast(0)) }
        }

        fun createTokensForVariant(color: PlayerColor): List<Token> {
            return (0..3).map { idx ->
                if (variant == GameVariant.QUICK_BLITZ && idx == 0) {
                    Token(id = idx, color = color, tokenIndex = idx, state = TokenState.ON_TRACK, stepCount = 1)
                } else {
                    Token(id = idx, color = color, tokenIndex = idx)
                }
            }
        }

        fun assignTeamId(color: PlayerColor, idx: Int): Int? {
            if (!isTeamMode) return null
            return if (clampedCount <= 4) {
                if (color == PlayerColor.BLUE || color == PlayerColor.GREEN) 1 else 2
            } else {
                if (idx % 2 == 0) 1 else 2
            }
        }

        val players = customPlayers ?: when {
            customSeats != null && customSeats.isNotEmpty() -> {
                customSeats.mapIndexed { idx, seat ->
                    Player(
                        id = if (idx == 0 && !seat.isAI) userProfile.id else "p_$idx",
                        name = seat.name,
                        avatarId = seat.avatarId,
                        color = seat.color,
                        isAI = seat.isAI,
                        aiDifficulty = aiDifficulty,
                        tokens = createTokensForVariant(seat.color),
                        teamId = if (isTeamMode) (seat.teamId ?: assignTeamId(seat.color, idx)) else null
                    )
                }
            }
            mode == GameMode.PASS_AND_PLAY ||
                mode == GameMode.TEAM_UP ||
                mode == GameMode.CLASSIC_2P ||
                mode == GameMode.CLASSIC_3P ||
                mode == GameMode.CLASSIC_4P -> {
                defaultColors.mapIndexed { idx, color ->
                    Player(
                        id = if (idx == 0) userProfile.id else "p_$idx",
                        name = if (idx == 0) userProfile.username else "Player ${idx + 1}",
                        avatarId = if (idx == 0) userProfile.avatarId else idx + 1,
                        color = color,
                        isAI = false,
                        tokens = createTokensForVariant(color),
                        teamId = assignTeamId(color, idx)
                    )
                }
            }
            mode == GameMode.PLAY_WITH_AI -> {
                orderedColors.mapIndexed { idx, color ->
                    if (idx == 0) {
                        Player(
                            id = userProfile.id,
                            name = userProfile.username,
                            avatarId = userProfile.avatarId,
                            color = color,
                            isAI = false,
                            tokens = createTokensForVariant(color),
                            teamId = assignTeamId(color, idx)
                        )
                    } else {
                        val aiNames = listOf("AI Alpha", "AI Tiger", "AI Sultan", "AI Nova", "AI Titan")
                        Player(
                            id = "ai_$idx",
                            name = aiNames.getOrElse(idx - 1) { "AI Bot $idx" },
                            avatarId = idx + 1,
                            color = color,
                            isAI = true,
                            aiDifficulty = aiDifficulty,
                            tokens = createTokensForVariant(color),
                            teamId = assignTeamId(color, idx)
                        )
                    }
                }
            }
            else -> {
                orderedColors.mapIndexed { idx, color ->
                    if (idx == 0) {
                        Player(userProfile.id, userProfile.username, userProfile.avatarId, color, false, tokens = createTokensForVariant(color), teamId = assignTeamId(color, idx))
                    } else {
                        val opNames = listOf("Sarah_Queen", "Tanvir_King", "Alex_Pro", "Zara_Ace", "Rafi_X")
                        Player("op_$idx", opNames.getOrElse(idx - 1) { "Opponent $idx" }, idx + 1, color, true, AIDifficulty.HARD, tokens = createTokensForVariant(color), teamId = assignTeamId(color, idx))
                    }
                }
            }
        }

        val maxTurn = if (variant == GameVariant.QUICK_BLITZ) 20 else 30
        val firstPlayer = players.firstOrNull()
        val startBanner = when {
            environment == MatchEnvironment.PRIVATE_TESTING ->
                "PRIVATE TEST SANDBOX: Isolated from public matches & rewards."
            isTeamMode -> "TEAM MODE: Alpha vs Bravo! Teammates never capture each other."
            mode == GameMode.PASS_AND_PLAY && firstPlayer != null ->
                "${firstPlayer.name} (${firstPlayer.color.title}) goes first!"
            else -> "${variant.title} Started!"
        }

        val newGameId = "game_${System.currentTimeMillis()}_${(100..999).random()}"
        _gameState.value = GameState(
            gameId = newGameId,
            mode = mode,
            variant = variant,
            players = players,
            currentTurnPlayerIndex = 0,
            diceValue = 1,
            isDiceRolling = false,
            consecutiveSixes = 0,
            selectableTokenIds = emptySet(),
            gamePhase = GamePhase.WAITING_FOR_DICE_ROLL,
            turnTimerSeconds = maxTurn,
            turnTimerMax = maxTurn,
            winnersList = emptyList(),
            isGameOver = false,
            stakeCoins = if (environment == MatchEnvironment.PRIVATE_TESTING) 0 else stakeCoins,
            lastActionBanner = startBanner,
            canUndoLastMove = false,
            isTeamMode = isTeamMode,
            winningTeamId = null,
            matchEnvironment = environment,
            matchStatus = MatchStatus.ACTIVE,
            diceHistory = emptyList(),
            expectedRollNonce = "",
            matchStartedAtMs = System.currentTimeMillis()
        )

        roomCreationJob = viewModelScope.launch {
            val result = repository.matchAuthorityService.createRoom(
                mode = mode,
                variant = variant,
                players = players,
                environment = environment,
                isTeamMode = isTeamMode,
                initialStatus = MatchStatus.ACTIVE,
                adminSessionToken = adminSessionToken
            )
            if (result is AdminActionResult.Success) {
                val handle = result.data
                val cur = _gameState.value
                if (cur.gameId == newGameId) {
                    _gameState.value = cur.copy(
                        roomId = handle.roomId,
                        roomCode = handle.displayCode,
                        expectedRollNonce = handle.expectedRollNonce,
                        matchEnvironment = handle.environment,
                        matchStartedAtMs = handle.startedAtMs
                    )
                }
            } else if (environment == MatchEnvironment.PRIVATE_TESTING) {
                val reason = when (result) {
                    is AdminActionResult.Unauthorized -> result.reason
                    is AdminActionResult.RateLimited -> result.reason
                    is AdminActionResult.Rejected -> result.reason
                    else -> "Private testing room authorization failed."
                }
                val cur = _gameState.value
                if (cur.gameId == newGameId) {
                    _gameState.value = cur.copy(
                        matchStatus = MatchStatus.CANCELLED,
                        lastActionBanner = reason
                    )
                }
            }
        }

        startTurnTimer()

        if (firstPlayer != null && firstPlayer.isAI) {
            scheduleAIRoll()
        }
    }

    fun toggleFastDiceSpeed() {
        val current = _gameState.value
        val next = !current.isFastDiceMode
        _gameState.value = current.copy(
            isFastDiceMode = next,
            lastActionBanner = if (next) "2x Fast Dice Speed ON" else "Normal Dice Speed"
        )
    }

    fun undoLastMove() {
        val snapshot = undoSnapshot ?: return
        val current = _gameState.value
        if (current.isGameOver || current.isDiceRolling) return
        if (current.matchStatus == MatchStatus.PAUSED || current.matchStatus == MatchStatus.CANCELLED) return
        if (current.mode == GameMode.ONLINE_MULTIPLAYER || current.mode == GameMode.TOURNAMENT) return

        timerJob?.cancel()
        aiTurnJob?.cancel()
        undoSnapshot = null

        val restored = snapshot.copy(
            roomId = current.roomId,
            roomCode = current.roomCode,
            diceHistory = current.diceHistory,
            canUndoLastMove = false,
            isDiceRolling = false,
            lastActionBanner = "Last move undone! Pick again."
        )
        _gameState.value = restored

        viewModelScope.launch {
            if (current.roomId.isNotBlank()) {
                val sync = repository.matchAuthorityService.recordValidatedTurnUpdate(
                    roomId = current.roomId,
                    updatedPlayers = restored.players,
                    nextTurnIndex = restored.currentTurnPlayerIndex,
                    turnCount = restored.turnCount,
                    eventType = MatchEventType.TURN_PASS,
                    actorId = restored.currentPlayer?.id ?: "SYSTEM",
                    actorColor = restored.currentPlayer?.color ?: PlayerColor.BLUE,
                    details = "Undo step restored pre-move state"
                )
                if (sync != null && _gameState.value.roomId == current.roomId) {
                    _gameState.value = _gameState.value.copy(expectedRollNonce = sync.expectedRollNonce)
                }
            }
        }
        startTurnTimer()
    }

    fun toggleAutoPilot() {
        val current = _gameState.value
        if (current.matchStatus == MatchStatus.PAUSED || current.matchStatus == MatchStatus.CANCELLED) return
        val next = !current.isAutoPilotEnabled
        _gameState.value = current.copy(
            isAutoPilotEnabled = next,
            lastActionBanner = if (next) "Auto-Pilot Enabled" else "Manual Control Resumed"
        )
        val activePlayer = current.currentPlayer
        if (next && activePlayer != null && !activePlayer.isAI && !current.isGameOver) {
            if (current.gamePhase == GamePhase.WAITING_FOR_DICE_ROLL) {
                scheduleAIRoll()
            } else if (current.gamePhase == GamePhase.WAITING_FOR_TOKEN_SELECTION && current.selectableTokenIds.isNotEmpty()) {
                scheduleAITokenSelection(activePlayer, current.selectableTokenIds, current.effectiveDiceSteps())
            }
        }
    }

    private fun GameState.effectiveDiceSteps(): Int {
        return if (isDoubleStepActive) diceValue * 2 else diceValue
    }

    // ================= Tactical Power-Ups =================

    fun activateRerollPowerUp() {
        val current = _gameState.value
        if (current.matchStatus == MatchStatus.PAUSED || current.matchStatus == MatchStatus.CANCELLED) return
        val activePlayer = current.currentPlayer ?: return
        if (activePlayer.isAI || current.isGameOver) return
        if (current.gamePhase != GamePhase.WAITING_FOR_TOKEN_SELECTION) return
        if (!repository.consumePowerUp(PowerUpType.REROLL)) return

        viewModelScope.launch {
            val freshNonce = if (current.roomId.isNotBlank()) {
                repository.matchAuthorityService.allowBonusOrRerollStep(current.roomId)
            } else current.expectedRollNonce
            _gameState.value = _gameState.value.copy(
                gamePhase = GamePhase.WAITING_FOR_DICE_ROLL,
                selectableTokenIds = emptySet(),
                movePreviews = emptyMap(),
                expectedRollNonce = freshNonce.ifBlank { current.expectedRollNonce },
                lastActionBanner = "Lucky Reroll used! Roll again!"
            )
            startTurnTimer()
        }
    }

    fun activateDoubleStepPowerUp() {
        val current = _gameState.value
        if (current.matchStatus == MatchStatus.PAUSED || current.matchStatus == MatchStatus.CANCELLED) return
        val activePlayer = current.currentPlayer ?: return
        if (activePlayer.isAI || current.isGameOver) return
        if (current.gamePhase != GamePhase.WAITING_FOR_DICE_ROLL || current.isDoubleStepActive) return
        if (!repository.consumePowerUp(PowerUpType.DOUBLE_STEP)) return

        _gameState.value = current.copy(
            isDoubleStepActive = true,
            lastActionBanner = "Turbo 2x Armed! Next dice roll moves double!"
        )
    }

    fun toggleShieldSelectionMode() {
        val current = _gameState.value
        if (current.matchStatus == MatchStatus.PAUSED || current.matchStatus == MatchStatus.CANCELLED) return
        val activePlayer = current.currentPlayer ?: return
        if (activePlayer.isAI || current.isGameOver) return
        val trackTokens = activePlayer.tokens.filter { it.state == TokenState.ON_TRACK && !it.isShielded }
        if (trackTokens.isEmpty()) {
            _gameState.value = current.copy(lastActionBanner = "Need an unshielded token on track!")
            return
        }
        if (current.isShieldSelectionActive) {
            _gameState.value = current.copy(isShieldSelectionActive = false)
            return
        }
        if (repository.powerUps.value.shields <= 0) return
        _gameState.value = current.copy(
            isShieldSelectionActive = true,
            selectableTokenIds = trackTokens.map { it.id }.toSet(),
            lastActionBanner = "Tap a highlighted token on track to shield it!"
        )
    }

    fun applyShieldToToken(tokenId: Int) {
        val current = _gameState.value
        if (!current.isShieldSelectionActive) return
        if (!repository.consumePowerUp(PowerUpType.SHIELD)) {
            _gameState.value = current.copy(isShieldSelectionActive = false)
            return
        }
        val activeIndex = current.currentTurnPlayerIndex
        val updatedPlayers = current.players.mapIndexed { idx, p ->
            if (idx == activeIndex) {
                p.copy(tokens = p.tokens.map { t ->
                    if (t.id == tokenId) t.copy(isShielded = true) else t
                })
            } else p
        }
        val restoreSelectable = if (current.gamePhase == GamePhase.WAITING_FOR_TOKEN_SELECTION) {
            LudoEngine.getMovableTokenIds(
                player = updatedPlayers[activeIndex],
                diceValue = current.effectiveDiceSteps(),
                variant = current.variant,
                isSixPlayerBoard = current.isSixPlayerBoard
            )
        } else emptySet()

        _gameState.value = current.copy(
            players = updatedPlayers,
            isShieldSelectionActive = false,
            selectableTokenIds = restoreSelectable,
            lastActionBanner = "Token #${tokenId + 1} is now Shielded!"
        )
    }

    fun rollDice() {
        val initial = _gameState.value
        if (initial.gamePhase != GamePhase.WAITING_FOR_DICE_ROLL ||
            initial.isDiceRolling ||
            initial.isGameOver ||
            initial.matchStatus == MatchStatus.PAUSED ||
            initial.matchStatus == MatchStatus.CANCELLED
        ) {
            return
        }

        soundManager.playDiceRoll()

        viewModelScope.launch {
            roomCreationJob?.join()
            val current = _gameState.value
            if (current.gamePhase != GamePhase.WAITING_FOR_DICE_ROLL ||
                current.isDiceRolling ||
                current.isGameOver ||
                current.matchStatus == MatchStatus.PAUSED ||
                current.matchStatus == MatchStatus.CANCELLED
            ) {
                return@launch
            }
            val activePlayer = current.currentPlayer ?: return@launch

            _gameState.value = current.copy(isDiceRolling = true, isShieldSelectionActive = false)
            delay(if (current.isFastDiceMode) 160L else 480L)

            val postAnimState = _gameState.value
            if (postAnimState.matchStatus == MatchStatus.PAUSED || postAnimState.matchStatus == MatchStatus.CANCELLED) {
                _gameState.value = postAnimState.copy(isDiceRolling = false)
                return@launch
            }

            val rollResult = repository.matchAuthorityService.rollServerDice(
                roomId = postAnimState.roomId,
                playerId = activePlayer.id,
                rollNonce = postAnimState.expectedRollNonce,
                expectedTurnNumber = postAnimState.turnCount
            )

            if (!rollResult.accepted) {
                _gameState.value = _gameState.value.copy(
                    isDiceRolling = false,
                    expectedRollNonce = rollResult.nextExpectedNonce.ifBlank { postAnimState.expectedRollNonce },
                    lastActionBanner = rollResult.rejectionReason ?: "Dice roll rejected by server."
                )
                return@launch
            }

            val rolledValue = rollResult.diceValue
            val rollRecord = DiceRollRecord(
                sequenceNumber = rollResult.sequenceNumber,
                turnNumber = postAnimState.turnCount,
                playerId = activePlayer.id,
                playerName = activePlayer.name,
                playerColor = activePlayer.color,
                diceValue = rolledValue,
                rollNonce = rollResult.rollNonce,
                isTestOverride = rollResult.isTestOverride
            )
            val updatedDiceHistory = (listOf(rollRecord) + postAnimState.diceHistory).take(50)

            val isHuman = activePlayer.id == repository.userProfile.value.id || !activePlayer.isAI
            if (rolledValue == 6 && isHuman && postAnimState.matchEnvironment != MatchEnvironment.PRIVATE_TESTING) {
                repository.recordMissionProgress("m1", 1)
                repository.updateProfile { it.copy(sixesRolled = it.sixesRolled + 1) }
            }

            val updatedPlayersWithDice = _gameState.value.players.mapIndexed { idx, p ->
                if (idx == postAnimState.currentTurnPlayerIndex) p.copy(lastDiceValue = rolledValue) else p
            }

            val newConsecutiveSixes = if (rolledValue == 6) postAnimState.consecutiveSixes + 1 else 0
            val moveSteps = if (postAnimState.isDoubleStepActive) rolledValue * 2 else rolledValue

            // Check penalty for 3 consecutive sixes
            if (newConsecutiveSixes >= 3) {
                val historyItem = MoveHistoryItem(
                    playerColor = activePlayer.color,
                    diceValue = rolledValue,
                    actionDescription = "${activePlayer.name} rolled 3 consecutive 6s (forfeited)",
                    turnNumber = postAnimState.turnCount
                )
                _gameState.value = _gameState.value.copy(
                    players = updatedPlayersWithDice,
                    diceValue = rolledValue,
                    isDiceRolling = false,
                    consecutiveSixes = 0,
                    isDoubleStepActive = false,
                    totalRolls = postAnimState.totalRolls + 1,
                    totalSixesInMatch = postAnimState.totalSixesInMatch + 1,
                    diceHistory = updatedDiceHistory,
                    expectedRollNonce = rollResult.nextExpectedNonce,
                    moveHistory = (listOf(historyItem) + postAnimState.moveHistory).take(30),
                    lastActionBanner = "${activePlayer.name}: 3 Sixes in a row! Turn forfeited."
                )
                delay(if (postAnimState.isFastDiceMode) 500L else 1100L)
                passTurnToNextPlayer("${activePlayer.name} forfeited turn (three 6s)")
                return@launch
            }

            val movableIds = LudoEngine.getMovableTokenIds(
                player = activePlayer,
                diceValue = moveSteps,
                variant = postAnimState.variant,
                isSixPlayerBoard = postAnimState.isSixPlayerBoard
            )
            val sixIncrement = if (rolledValue == 6) 1 else 0

            if (movableIds.isEmpty()) {
                val historyItem = MoveHistoryItem(
                    playerColor = activePlayer.color,
                    diceValue = rolledValue,
                    actionDescription = "${activePlayer.name} rolled $rolledValue — no valid moves",
                    turnNumber = postAnimState.turnCount
                )
                _gameState.value = _gameState.value.copy(
                    players = updatedPlayersWithDice,
                    diceValue = rolledValue,
                    isDiceRolling = false,
                    consecutiveSixes = newConsecutiveSixes,
                    isDoubleStepActive = false,
                    selectableTokenIds = emptySet(),
                    movePreviews = emptyMap(),
                    totalRolls = postAnimState.totalRolls + 1,
                    totalSixesInMatch = postAnimState.totalSixesInMatch + sixIncrement,
                    diceHistory = updatedDiceHistory,
                    expectedRollNonce = rollResult.nextExpectedNonce,
                    moveHistory = (listOf(historyItem) + postAnimState.moveHistory).take(30),
                    gamePhase = GamePhase.WAITING_FOR_DICE_ROLL,
                    lastActionBanner = "${activePlayer.name} rolled $rolledValue${if (postAnimState.isDoubleStepActive) " (x2=$moveSteps)" else ""}. No valid moves."
                )
                delay(if (postAnimState.isFastDiceMode) 350L else 750L)
                passTurnToNextPlayer("${activePlayer.name} rolled $rolledValue — no valid moves")
            } else if (movableIds.size == 1 && !activePlayer.isAI && !postAnimState.isAutoPilotEnabled && !postAnimState.isDoubleStepActive) {
                _gameState.value = _gameState.value.copy(
                    players = updatedPlayersWithDice,
                    diceValue = rolledValue,
                    isDiceRolling = false,
                    consecutiveSixes = newConsecutiveSixes,
                    selectableTokenIds = movableIds,
                    totalRolls = postAnimState.totalRolls + 1,
                    totalSixesInMatch = postAnimState.totalSixesInMatch + sixIncrement,
                    diceHistory = updatedDiceHistory,
                    expectedRollNonce = rollResult.nextExpectedNonce,
                    gamePhase = GamePhase.WAITING_FOR_TOKEN_SELECTION
                )
                selectTokenToMove(movableIds.first())
            } else {
                val previews = LudoEngine.computeMovePreviews(
                    players = updatedPlayersWithDice,
                    activePlayerIndex = postAnimState.currentTurnPlayerIndex,
                    movableIds = movableIds,
                    diceValue = moveSteps,
                    isSixPlayerBoard = postAnimState.isSixPlayerBoard
                )
                _gameState.value = _gameState.value.copy(
                    players = updatedPlayersWithDice,
                    diceValue = rolledValue,
                    isDiceRolling = false,
                    consecutiveSixes = newConsecutiveSixes,
                    selectableTokenIds = movableIds,
                    movePreviews = previews,
                    totalRolls = postAnimState.totalRolls + 1,
                    totalSixesInMatch = postAnimState.totalSixesInMatch + sixIncrement,
                    diceHistory = updatedDiceHistory,
                    expectedRollNonce = rollResult.nextExpectedNonce,
                    gamePhase = GamePhase.WAITING_FOR_TOKEN_SELECTION
                )

                if (activePlayer.isAI || postAnimState.isAutoPilotEnabled) {
                    scheduleAITokenSelection(activePlayer, movableIds, moveSteps)
                }
            }
        }
    }

    fun selectTokenToMove(tokenId: Int) {
        val current = _gameState.value
        if (current.matchStatus == MatchStatus.PAUSED || current.matchStatus == MatchStatus.CANCELLED) return
        if (current.isShieldSelectionActive) {
            if (current.selectableTokenIds.contains(tokenId)) {
                applyShieldToToken(tokenId)
            }
            return
        }
        if (current.gamePhase != GamePhase.WAITING_FOR_TOKEN_SELECTION) return
        if (!current.selectableTokenIds.contains(tokenId)) return

        val activeIndex = current.currentTurnPlayerIndex
        val activePlayer = current.currentPlayer ?: return
        val selectedToken = activePlayer.tokens.firstOrNull { it.id == tokenId } ?: return
        val moveSteps = current.effectiveDiceSteps()
        val expectedToStep = if (selectedToken.state == TokenState.IN_BASE) 1 else selectedToken.stepCount + moveSteps

        val allowUndo = !activePlayer.isAI &&
            current.mode != GameMode.ONLINE_MULTIPLAYER &&
            current.mode != GameMode.TOURNAMENT &&
            current.matchEnvironment != MatchEnvironment.PRIVATE_TESTING
        undoSnapshot = if (allowUndo) current.copy(isDiceRolling = false) else null

        timerJob?.cancel()

        viewModelScope.launch {
            if (current.roomId.isNotBlank()) {
                val moveValidationError = repository.matchAuthorityService.validateAndRecordPlayerMove(
                    roomId = current.roomId,
                    playerId = activePlayer.id,
                    tokenId = tokenId,
                    fromStep = selectedToken.stepCount,
                    toStep = expectedToStep,
                    tokenState = selectedToken.state,
                    diceValue = moveSteps,
                    isSixPlayer = current.isSixPlayerBoard
                )
                if (moveValidationError != null) {
                    _gameState.value = current.copy(lastActionBanner = moveValidationError)
                    return@launch
                }
            }

            _gameState.value = current.copy(
                gamePhase = GamePhase.ANIMATING_MOVE,
                selectableTokenIds = emptySet(),
                movePreviews = emptyMap()
            )

            soundManager.playTokenMove()
            delay(if (current.isFastDiceMode) 120L else 320L)

            val outcome = LudoEngine.executeMove(
                players = current.players,
                activePlayerIndex = activeIndex,
                tokenId = tokenId,
                diceValue = moveSteps,
                variant = current.variant,
                isSixPlayerBoard = current.isSixPlayerBoard
            )

            if (outcome.capturedTokens.isNotEmpty()) {
                soundManager.playTokenCapture()
                if (!activePlayer.isAI && current.matchEnvironment != MatchEnvironment.PRIVATE_TESTING) {
                    repository.recordMissionProgress("m2", outcome.capturedTokens.size)
                }
            }

            val actionText = when {
                outcome.capturedTokens.isNotEmpty() -> "${activePlayer.name} captured ${outcome.capturedTokens.size} opponent token(s)!"
                outcome.blockedByShieldCount > 0 -> "${activePlayer.name} hit a Shielded token!"
                outcome.reachedHome -> "${activePlayer.name} reached HOME!"
                outcome.movedToken.stepCount == 1 -> "${activePlayer.name} unlocked Token #${tokenId + 1}"
                else -> "${activePlayer.name} moved Token #${tokenId + 1} ($moveSteps steps)"
            }

            var bannerText: String? = when {
                outcome.capturedTokens.isNotEmpty() -> actionText
                outcome.blockedByShieldCount > 0 -> "Shield blocked capture!"
                outcome.reachedHome -> "${activePlayer.name} reached HOME!"
                current.diceValue == 6 -> "${activePlayer.name} rolled a 6! Extra roll!"
                else -> null
            }

            val updatedWinners = current.winnersList.toMutableList()
            val updatedActivePlayer = outcome.updatedPlayers[activeIndex]
            var winningTeamId: Int? = current.winningTeamId

            if (outcome.isPlayerWinner && !updatedWinners.any { it.id == updatedActivePlayer.id }) {
                updatedWinners.add(updatedActivePlayer)
                soundManager.playVictory()
                bannerText = if (current.isTeamMode && updatedActivePlayer.teamId != null) {
                    val teamTag = if (updatedActivePlayer.teamId == 1) "TEAM ALPHA" else "TEAM BRAVO"
                    "$teamTag: ${updatedActivePlayer.name} finished!"
                } else {
                    "${updatedActivePlayer.name} FINISHED THE GAME!"
                }
            }

            val isGameOver = if (current.isTeamMode) {
                val teamWon = outcome.isPlayerWinner &&
                    LudoEngine.isTeamVictory(outcome.updatedPlayers, updatedActivePlayer, current.variant)
                if (teamWon) {
                    winningTeamId = updatedActivePlayer.teamId
                    val teamName = if (winningTeamId == 1) "TEAM ALPHA" else "TEAM BRAVO"
                    bannerText = "$teamName VICTORY!"
                }
                teamWon
            } else {
                updatedWinners.isNotEmpty() && (
                    current.mode == GameMode.PASS_AND_PLAY ||
                        updatedWinners.first().id == repository.userProfile.value.id ||
                        updatedWinners.size >= current.players.size - 1
                    )
            }

            if (isGameOver) {
                undoSnapshot = null
                if (current.matchEnvironment != MatchEnvironment.PRIVATE_TESTING) {
                    val userPlayer = outcome.updatedPlayers.find { it.id == repository.userProfile.value.id }
                    val userWon = if (current.isTeamMode && winningTeamId != null) {
                        userPlayer?.teamId == winningTeamId
                    } else {
                        updatedWinners.firstOrNull()?.id == repository.userProfile.value.id
                    }
                    val stakePool = if (current.stakeCoins > 0) current.stakeCoins * current.players.size else 0
                    val baseReward = if (userWon) {
                        when (current.variant) {
                            GameVariant.MASTER -> 1600
                            GameVariant.POWER_ARENA -> 1300
                            else -> 1000
                        }
                    } else 250
                    val rewardCoins = if (userWon) baseReward + stakePool else baseReward
                    val rewardXp = if (userWon) 350 else 80
                    val captures = current.totalCapturesInMatch + outcome.capturedTokens.size

                    repository.recordMatchResult(
                        won = userWon,
                        coinsEarned = rewardCoins,
                        xpEarned = rewardXp,
                        capturesCount = captures,
                        mode = "${if (current.isTeamMode) "Team Up " else ""}${current.mode.displayName} (${current.players.size}P)",
                        roomId = current.roomId.ifBlank { current.gameId },
                        roomType = RoomType.defaultFor(current.mode, current.matchEnvironment),
                        totalRolls = current.totalRolls,
                        durationMs = (System.currentTimeMillis() - current.matchStartedAtMs).coerceAtLeast(0L),
                        verificationStatus = MatchVerificationStatus.VERIFIED,
                        winnerSummary = bannerText ?: "${activePlayer.name} won"
                    )
                    repository.recordMissionProgress("m3", 1)
                    if (userWon) {
                        repository.recordMissionProgress("m4", 1)
                        repository.recordMissionProgress("m5", 1)
                    }
                }
            }

            val historyItem = MoveHistoryItem(
                playerColor = activePlayer.color,
                diceValue = current.diceValue,
                actionDescription = actionText,
                isCapture = outcome.capturedTokens.isNotEmpty(),
                turnNumber = current.turnCount
            )

            _gameState.value = _gameState.value.copy(
                players = outcome.updatedPlayers,
                winnersList = updatedWinners,
                isGameOver = isGameOver,
                winningTeamId = winningTeamId,
                isDoubleStepActive = false,
                totalCapturesInMatch = current.totalCapturesInMatch + outcome.capturedTokens.size,
                moveHistory = (listOf(historyItem) + current.moveHistory).take(30),
                gamePhase = if (isGameOver) GamePhase.GAME_OVER else GamePhase.WAITING_FOR_DICE_ROLL,
                lastActionBanner = bannerText,
                canUndoLastMove = allowUndo && !isGameOver
            )

            if (isGameOver) {
                if (current.roomId.isNotBlank()) {
                    repository.matchAuthorityService.recordValidatedTurnUpdate(
                        roomId = current.roomId,
                        updatedPlayers = outcome.updatedPlayers,
                        nextTurnIndex = activeIndex,
                        turnCount = current.turnCount,
                        eventType = MatchEventType.MATCH_WON,
                        actorId = activePlayer.id,
                        actorColor = activePlayer.color,
                        details = bannerText ?: "${activePlayer.name} won",
                        isCompleted = true,
                        winnerSummary = bannerText ?: "${activePlayer.name} won",
                        winningTeamId = winningTeamId,
                        captureDelta = outcome.capturedTokens.size,
                        fromStep = selectedToken.stepCount,
                        toStep = outcome.movedToken.stepCount
                    )
                }
            } else if (outcome.getsExtraTurn && !outcome.isPlayerWinner) {
                if (current.roomId.isNotBlank()) {
                    val sync = repository.matchAuthorityService.recordValidatedTurnUpdate(
                        roomId = current.roomId,
                        updatedPlayers = outcome.updatedPlayers,
                        nextTurnIndex = activeIndex,
                        turnCount = current.turnCount,
                        eventType = if (outcome.capturedTokens.isNotEmpty()) MatchEventType.CAPTURE else MatchEventType.TOKEN_MOVE,
                        actorId = activePlayer.id,
                        actorColor = activePlayer.color,
                        details = actionText,
                        captureDelta = outcome.capturedTokens.size,
                        fromStep = selectedToken.stepCount,
                        toStep = outcome.movedToken.stepCount
                    )
                    if (sync != null) {
                        _gameState.value = _gameState.value.copy(expectedRollNonce = sync.expectedRollNonce)
                    }
                }
                startTurnTimer()
                if (activePlayer.isAI || _gameState.value.isAutoPilotEnabled) {
                    scheduleAIRoll()
                }
            } else {
                passTurnToNextPlayer(actionText)
            }
        }
    }

    private fun passTurnToNextPlayer(auditDetails: String = "Turn passed") {
        val current = _gameState.value
        if (current.isGameOver || current.matchStatus == MatchStatus.PAUSED || current.matchStatus == MatchStatus.CANCELLED) return

        val nextIndex = LudoEngine.getNextPlayerIndex(current.players, current.currentTurnPlayerIndex, current.variant)
        val nextPlayer = current.players.getOrNull(nextIndex)
        val nextTurnCount = current.turnCount + 1
        val handoverBanner = if (current.mode == GameMode.PASS_AND_PLAY && nextPlayer != null && !nextPlayer.isAI) {
            "Pass device to ${nextPlayer.name} (${nextPlayer.color.title})"
        } else {
            current.lastActionBanner
        }

        _gameState.value = current.copy(
            currentTurnPlayerIndex = nextIndex,
            diceValue = 1,
            isDiceRolling = false,
            isDoubleStepActive = false,
            isShieldSelectionActive = false,
            selectableTokenIds = emptySet(),
            movePreviews = emptyMap(),
            consecutiveSixes = 0,
            turnCount = nextTurnCount,
            lastActionBanner = handoverBanner,
            gamePhase = GamePhase.WAITING_FOR_DICE_ROLL
        )

        if (current.roomId.isNotBlank()) {
            val actor = current.currentPlayer
            viewModelScope.launch {
                val sync = repository.matchAuthorityService.recordValidatedTurnUpdate(
                    roomId = current.roomId,
                    updatedPlayers = current.players,
                    nextTurnIndex = nextIndex,
                    turnCount = nextTurnCount,
                    eventType = MatchEventType.TURN_PASS,
                    actorId = actor?.id ?: "SYSTEM",
                    actorColor = actor?.color ?: PlayerColor.BLUE,
                    details = auditDetails
                )
                if (sync != null && _gameState.value.roomId == current.roomId) {
                    _gameState.value = _gameState.value.copy(expectedRollNonce = sync.expectedRollNonce)
                }
            }
        }

        startTurnTimer()

        if (nextPlayer != null) {
            if (!nextPlayer.isAI) {
                soundManager.playTurnAlert()
                if (_gameState.value.isAutoPilotEnabled) {
                    scheduleAIRoll()
                }
            } else {
                scheduleAIRoll()
            }
        }
    }

    private fun scheduleAIRoll() {
        aiTurnJob?.cancel()
        aiTurnJob = viewModelScope.launch {
            val fast = _gameState.value.isFastDiceMode
            delay(if (fast) 240L else Random.nextLong(650, 1150))
            val cur = _gameState.value
            if (cur.gamePhase == GamePhase.WAITING_FOR_DICE_ROLL &&
                !cur.isGameOver &&
                cur.matchStatus == MatchStatus.ACTIVE
            ) {
                rollDice()
            }
        }
    }

    private fun scheduleAITokenSelection(aiPlayer: Player, movableIds: Set<Int>, diceVal: Int) {
        aiTurnJob?.cancel()
        aiTurnJob = viewModelScope.launch {
            val current = _gameState.value
            delay(if (current.isFastDiceMode) 220L else Random.nextLong(550, 950))
            val cur = _gameState.value
            if (cur.gamePhase == GamePhase.WAITING_FOR_TOKEN_SELECTION &&
                !cur.isGameOver &&
                cur.matchStatus == MatchStatus.ACTIVE
            ) {
                val bestId = AIEngine.selectBestToken(
                    aiPlayer = aiPlayer,
                    allPlayers = cur.players,
                    movableTokenIds = movableIds,
                    diceValue = diceVal,
                    isSixPlayerBoard = cur.isSixPlayerBoard
                )
                if (bestId != -1) {
                    selectTokenToMove(bestId)
                }
            }
        }
    }

    private fun startTurnTimer() {
        timerJob?.cancel()
        val maxSec = _gameState.value.turnTimerMax
        _gameState.value = _gameState.value.copy(turnTimerSeconds = maxSec)

        timerJob = viewModelScope.launch {
            while (_gameState.value.turnTimerSeconds > 0 &&
                !_gameState.value.isGameOver &&
                _gameState.value.matchStatus == MatchStatus.ACTIVE
            ) {
                delay(1000)
                if (_gameState.value.matchStatus != MatchStatus.ACTIVE) return@launch
                val newTime = _gameState.value.turnTimerSeconds - 1
                _gameState.value = _gameState.value.copy(turnTimerSeconds = newTime)
            }

            if (_gameState.value.turnTimerSeconds <= 0 &&
                !_gameState.value.isGameOver &&
                _gameState.value.matchStatus == MatchStatus.ACTIVE
            ) {
                handleTurnTimeout()
            }
        }
    }

    private fun handleTurnTimeout() {
        val current = _gameState.value
        val activePlayer = current.currentPlayer ?: return

        if (current.gamePhase == GamePhase.WAITING_FOR_DICE_ROLL) {
            if (activePlayer.isAI || current.isAutoPilotEnabled) {
                rollDice()
            } else {
                passTurnToNextPlayer("${activePlayer.name} turn timed out")
            }
        } else if (current.gamePhase == GamePhase.WAITING_FOR_TOKEN_SELECTION) {
            val smartToken = AIEngine.selectBestToken(
                aiPlayer = activePlayer,
                allPlayers = current.players,
                movableTokenIds = current.selectableTokenIds,
                diceValue = current.effectiveDiceSteps(),
                isSixPlayerBoard = current.isSixPlayerBoard
            )
            if (smartToken != -1) {
                selectTokenToMove(smartToken)
            } else {
                passTurnToNextPlayer("${activePlayer.name} token selection timed out")
            }
        }
    }

    fun sendQuickReaction(message: String, emoji: String) {
        val userProfile = repository.userProfile.value
        val reaction = ChatReaction(userProfile.id, userProfile.username, message, emoji)
        _gameState.value = _gameState.value.copy(recentReaction = reaction)
        viewModelScope.launch {
            delay(3500)
            if (_gameState.value.recentReaction == reaction) {
                _gameState.value = _gameState.value.copy(recentReaction = null)
            }
        }
    }

    // ================= Auth Session & Cloud Lifecycle =================

    fun onAuthenticatedUser(user: FirebaseUser) {
        repository.bindAuthenticatedSession(user)
    }

    fun enterGuestMode() {
        aiStreamJob?.cancel()
        _playerChatMessages.value = emptyList()
        _playerAiState.value = AiUiState.Idle
        _adminAiState.value = AiUiState.Idle
        _adminAiDraft.value = null
        _mfaVerifiedThisSession.value = false
        repository.adminAuthService.revokeSession()
        repository.enterGuestMode()
    }

    fun exitGuestMode() {
        aiStreamJob?.cancel()
        _playerChatMessages.value = emptyList()
        _playerAiState.value = AiUiState.Idle
        repository.exitGuestMode()
    }

    fun prepareForSignOut() {
        aiStreamJob?.cancel()
        _playerChatMessages.value = emptyList()
        _playerAiState.value = AiUiState.Idle
        _adminAiState.value = AiUiState.Idle
        _adminAiDraft.value = null
        _mfaVerifiedThisSession.value = false
        repository.adminAuthService.revokeSession()
        repository.clearCloudSession()
    }

    fun markMfaVerified(verified: Boolean) {
        _mfaVerifiedThisSession.value = verified
    }

    fun consumeActionFeedback() {
        _supportActionFeedback.value = null
    }

    // ================= Player AI Coach (Firebase AI Logic) =================

    fun remainingAiQuota(uid: String): Int =
        if (repository.isGuestMode.value) {
            repository.guestAiQuotaRemaining()
        } else {
            aiService.remainingDailyQuota(uid, repository.appSettings.value)
        }

    fun clearPlayerAiChat() {
        aiStreamJob?.cancel()
        _playerChatMessages.value = emptyList()
        _playerAiState.value = AiUiState.Idle
    }

    fun sendPlayerAiMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return

        val isGuest = repository.isGuestMode.value
        val firebaseState = repository.refreshFirebaseConfigState()

        val userMsg = PlayerAiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = clean
        )
        _playerChatMessages.value = _playerChatMessages.value + userMsg

        if (!firebaseState.isAvailable) {
            _playerAiState.value = AiUiState.Error(
                "Live AI Coach is unavailable in this build (Firebase/cloud AI is not configured or offline). All local Ludo modes remain playable."
            )
            return
        }

        if (isGuest) {
            val (allowed, reason) = repository.consumeGuestAiQuota()
            if (!allowed) {
                _playerAiState.value = AiUiState.Error(
                    reason ?: GuestRestrictedFeature.AI_COACH_LIMIT.message
                )
                return
            }
        }

        val uid = if (isGuest) {
            "guest_local"
        } else {
            runCatching {
                if (FirebaseConfigStatus.isInitialized(getApplication())) Firebase.auth.currentUser?.uid else null
            }.getOrNull()
                ?: repository.cloudUserProfile.value?.uid
                ?: "anonymous"
        }

        val assistantMsgId = UUID.randomUUID().toString()
        val priorHistory: List<Content> = _playerChatMessages.value.dropLast(1).takeLast(8).map { msg ->
            content(role = if (msg.isUser) "user" else "model") { text(msg.text) }
        }
        _playerAiState.value = AiUiState.Loading

        val state = _gameState.value
        val activeP = state.currentPlayer
        val gameContext = "Mode=${state.mode.displayName}, Variant=${state.variant.title}, " +
            "TeamMode=${state.isTeamMode}, Players=${state.players.size}, " +
            "Turn=${state.turnCount}, Phase=${state.gamePhase.name}, " +
            "CurrentPlayer=${activeP?.name ?: "None"}(${activeP?.color?.title ?: "-"}), LastDice=${state.diceValue}"

        aiStreamJob?.cancel()
        aiStreamJob = viewModelScope.launch {
            try {
                aiService.streamPlayerAssistant(
                    userUid = uid,
                    userMessage = clean,
                    chatHistory = priorHistory,
                    gameContext = gameContext,
                    settings = repository.appSettings.value,
                    onLogUsage = { record ->
                        if (!isGuest) {
                            repository.firestoreRepo?.logAiUsage(record)
                        }
                    }
                ).collect { chunk ->
                    when (chunk) {
                        is AiStreamChunk.Delta -> {
                            _playerAiState.value = AiUiState.Streaming(chunk.accumulated)
                        }
                        is AiStreamChunk.Completed -> {
                            _playerAiState.value = AiUiState.Success(chunk.fullText, chunk.modelUsed)
                            val botMsg = PlayerAiChatMessage(
                                id = assistantMsgId,
                                isUser = false,
                                text = chunk.fullText,
                                modelUsed = chunk.modelUsed
                            )
                            _playerChatMessages.value = _playerChatMessages.value + botMsg
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _playerAiState.value = AiUiState.Error(
                    e.localizedMessage ?: "AI Coach could not respond right now. Check your internet connection."
                )
            }
        }
    }

    // ================= Admin AI Assistant (Strictly Advisory Drafts) =================

    fun clearAdminAiDraft() {
        _adminAiDraft.value = null
        _adminAiState.value = AiUiState.Idle
    }

    fun requestAdminAiDraft(kind: String, extraContext: String = "") {
        val uid = runCatching {
            if (FirebaseConfigStatus.isInitialized(getApplication())) Firebase.auth.currentUser?.uid else null
        }.getOrNull() ?: return
        val settings = repository.appSettings.value
        val summary = repository.realAnalyticsSummary.value
        val promptBody = when (kind) {
            "ANNOUNCEMENT" -> """
                Draft a concise, high-clarity Ludo player announcement for FSL Ludo.
                Context: ${extraContext.ifBlank { "Weekend tournament & bKash store update" }}
                Keep title under 60 chars and body under 280 chars.
            """.trimIndent()
            "ANALYTICS_SUMMARY" -> aiService.buildAnalyticsSummaryPrompt(summary) +
                if (extraContext.isNotBlank()) "\nFocus note: $extraContext" else ""
            "ERROR_ANALYSIS" -> {
                val recentErrors = repository.allAiUsageCloud.value
                    .filter { it.status == "ERROR" || it.status == "BLOCKED_QUOTA" }
                    .take(10)
                    .joinToString("\n") { "- [${it.feature}] ${it.model}: ${it.errorMessage}" }
                val syncErr = repository.cloudSyncError.value ?: "None"
                """
                    Analyze these real FSL Ludo operational errors and recommend next engineering checks.
                    Cloud Sync Error: $syncErr
                    AI Errors (${summary.aiErrorCount} total):
                    ${recentErrors.ifBlank { "No recent AI errors logged." }}
                    ${extraContext}
                """.trimIndent()
            }
            "SUSPICIOUS_REVIEW" -> {
                val flaggedUsers = repository.allUsersCloud.value
                    .filter { it.suspiciousFlags > 0 || it.statusEnum() != AccountStatus.ACTIVE }
                    .take(10)
                    .joinToString("\n") { "- ${it.displayName} (${it.email}): status=${it.accountStatus}, flags=${it.suspiciousFlags}" }
                val suspLogins = repository.loginActivitiesCloud.value
                    .filter { it.suspicious }
                    .take(10)
                    .joinToString("\n") { "- ${it.email}: ${it.reason}" }
                """
                    Review these real user safety & login anomalies and summarize recommended moderator actions (advisory only).
                    Flagged accounts:
                    ${flaggedUsers.ifBlank { "None" }}
                    Suspicious logins:
                    ${suspLogins.ifBlank { "None" }}
                    Open reports: ${summary.openReportsCount}
                    ${extraContext}
                """.trimIndent()
            }
            else -> extraContext.ifBlank { "Summarize current platform health." }
        }

        _adminAiState.value = AiUiState.Loading
        viewModelScope.launch {
            val res = aiService.generateAdminDraft(
                adminUid = uid,
                kind = kind,
                promptBody = promptBody,
                settings = settings,
                onLogUsage = { record -> repository.firestoreRepo?.logAiUsage(record) }
            )
            res.onSuccess { draft ->
                _adminAiDraft.value = draft
                _adminAiState.value = AiUiState.Success(draft.body, draft.modelUsed)
            }.onFailure { err ->
                _adminAiState.value = AiUiState.Error(err.localizedMessage ?: "Admin AI draft failed.")
            }
        }
    }

    fun triageSupportTicketWithAi(
        ticket: SupportTicket,
        onResult: (category: String, priority: String, suggestedReply: String) -> Unit
    ) {
        val uid = runCatching {
            if (FirebaseConfigStatus.isInitialized(getApplication())) Firebase.auth.currentUser?.uid else null
        }.getOrNull() ?: return
        _adminAiState.value = AiUiState.Loading
        viewModelScope.launch {
            val res = aiService.triageSupportTicket(
                actorUid = uid,
                subject = ticket.subject,
                message = ticket.message,
                settings = repository.appSettings.value,
                onLogUsage = { record -> repository.firestoreRepo?.logAiUsage(record) }
            )
            res.onSuccess { triage ->
                _adminAiState.value = AiUiState.Success(triage.suggestedReply, "AI Triage")
                onResult(triage.category, triage.priority, triage.suggestedReply)
            }.onFailure { err ->
                _adminAiState.value = AiUiState.Error(err.localizedMessage ?: "Ticket AI triage failed.")
            }
        }
    }

    fun applyConfirmedAnnouncementDraft(title: String, body: String) {
        val cleanTitle = title.trim().take(80)
        val cleanBody = body.trim().take(420)
        if (cleanBody.isBlank()) return
        val sessionToken = repository.adminAuthService.getActiveSessionTokenOrNull()
        repository.adminBroadcastNotification(
            title = cleanTitle.ifBlank { "Announcement" },
            message = cleanBody,
            type = "SYSTEM",
            sessionToken = sessionToken
        )
        viewModelScope.launch {
            val updated = repository.appSettings.value.copy(
                activeAnnouncement = if (cleanTitle.isNotBlank()) "$cleanTitle — $cleanBody".take(500) else cleanBody
            )
            repository.firestoreRepo?.saveAppSettings(updated)
            _adminAiDraft.value = null
            _supportActionFeedback.value = "Announcement published after admin confirmation."
        }
    }

    // ================= Cloud Admin Operations & Player Support =================

    fun saveCloudAppSettings(settings: AppSettingsCloud) {
        viewModelScope.launch {
            val res = repository.firestoreRepo?.saveAppSettings(settings)
            _supportActionFeedback.value = if (res?.isSuccess == true) {
                "Cloud settings saved & synced to live players."
            } else {
                res?.exceptionOrNull()?.localizedMessage ?: "Failed to save cloud settings."
            }
        }
    }

    fun publishMaintenanceMode(enabled: Boolean, message: String) {
        val updated = repository.appSettings.value.copy(
            maintenanceMode = enabled,
            maintenanceMessage = message.trim().ifBlank { "Scheduled maintenance in progress. Please check back shortly." }
        )
        saveCloudAppSettings(updated)
    }

    fun updateUserStatusByAdmin(
        targetUid: String,
        status: AccountStatus,
        reason: String,
        suspiciousFlags: Int,
        rateLimitedUntilMs: Long
    ) {
        viewModelScope.launch {
            val res = repository.firestoreRepo?.updateUserAccountByAdmin(
                targetUid = targetUid,
                status = status,
                reason = reason,
                suspiciousFlags = suspiciousFlags,
                rateLimitedUntilMs = rateLimitedUntilMs
            )
            _supportActionFeedback.value = if (res?.isSuccess == true) {
                "User updated to ${status.title}."
            } else {
                res?.exceptionOrNull()?.localizedMessage ?: "User update failed."
            }
        }
    }

    fun assignRbacRole(
        targetUid: String,
        targetEmail: String,
        targetDisplayName: String,
        newRole: UserRole,
        mfaEnabled: Boolean = false
    ) {
        if (!repository.isSuperAdminUser()) {
            _supportActionFeedback.value = "Only Verified Super Admin can modify RBAC roles."
            return
        }
        viewModelScope.launch {
            val res = repository.firestoreRepo?.assignAdminRole(
                targetUid = targetUid,
                targetEmail = targetEmail,
                targetDisplayName = targetDisplayName,
                newRole = newRole,
                mfaEnabled = mfaEnabled
            )
            _supportActionFeedback.value = if (res?.isSuccess == true) {
                "Assigned role ${newRole.title} to $targetDisplayName."
            } else {
                res?.exceptionOrNull()?.localizedMessage ?: "Role assignment failed."
            }
        }
    }

    fun updateSupportTicketByAdmin(
        ticketId: String,
        status: TicketStatus,
        adminReply: String,
        aiCategoryHint: String? = null
    ) {
        viewModelScope.launch {
            val res = repository.firestoreRepo?.updateSupportTicket(
                ticketId = ticketId,
                status = status,
                adminReply = adminReply,
                aiCategoryHint = aiCategoryHint
            )
            _supportActionFeedback.value = if (res?.isSuccess == true) {
                "Ticket marked ${status.label}."
            } else {
                res?.exceptionOrNull()?.localizedMessage ?: "Ticket update failed."
            }
        }
    }

    fun reviewUserReportByAdmin(reportId: String, status: String, note: String) {
        viewModelScope.launch {
            val res = repository.firestoreRepo?.updateUserReport(reportId, status, note)
            _supportActionFeedback.value = if (res?.isSuccess == true) {
                "Report marked $status."
            } else {
                res?.exceptionOrNull()?.localizedMessage ?: "Report update failed."
            }
        }
    }

    fun submitPlayerSupportTicket(subject: String, message: String, category: String = "General") {
        if (repository.isGuestMode.value || !repository.firebaseConfigState.value.isAvailable) {
            _supportActionFeedback.value = GuestRestrictedFeature.SUPPORT_TICKETS.message
            return
        }
        viewModelScope.launch {
            val res = repository.firestoreRepo?.submitSupportTicket(subject, message, category)
            _supportActionFeedback.value = if (res?.isSuccess == true) {
                "Support ticket submitted! Our team will respond shortly."
            } else {
                res?.exceptionOrNull()?.localizedMessage ?: "Could not submit ticket."
            }
        }
    }

    fun submitPlayerReport(targetUid: String, targetRoomId: String, reason: String, details: String) {
        if (repository.isGuestMode.value || !repository.firebaseConfigState.value.isAvailable) {
            _supportActionFeedback.value = GuestRestrictedFeature.SUPPORT_TICKETS.message
            return
        }
        viewModelScope.launch {
            val res = repository.firestoreRepo?.submitUserReport(targetUid, targetRoomId, reason, details)
            _supportActionFeedback.value = if (res?.isSuccess == true) {
                "Report submitted for moderator review."
            } else {
                res?.exceptionOrNull()?.localizedMessage ?: "Could not submit report."
            }
        }
    }

    // ================= Ultimate Owner Admin Panel Controls =================

    private fun handleOwnerResultMessage(res: AdminActionResult<*>, fallbackOk: String) {
        _supportActionFeedback.value = when (res) {
            is AdminActionResult.Success -> res.message ?: fallbackOk
            is AdminActionResult.Rejected -> res.reason
            is AdminActionResult.Unauthorized -> res.reason
            is AdminActionResult.RateLimited -> res.reason
        }
    }

    fun toggleRoomOwnerControl(roomId: String, enabled: Boolean) {
        val token = repository.adminAuthService.getActiveSessionTokenOrNull()
        viewModelScope.launch {
            val res = repository.matchAuthorityService.setRoomOwnerControlled(token, roomId, enabled)
            if (res is AdminActionResult.Success) {
                repository.recordOwnerAction(
                    action = if (enabled) "ENABLE_OWNER_CONTROL" else "DISABLE_OWNER_CONTROL",
                    targetType = "ROOM",
                    targetId = roomId,
                    roomId = roomId,
                    details = "Owner Control=${enabled}"
                )
            }
            handleOwnerResultMessage(res, "Updated Owner Control state.")
        }
    }

    fun ownerAssignPlayerColorAndUid(
        roomId: String,
        seatIndex: Int,
        newColor: PlayerColor,
        newUid: String?,
        newName: String?
    ) {
        val token = repository.adminAuthService.getActiveSessionTokenOrNull()
        viewModelScope.launch {
            val res = repository.matchAuthorityService.assignPlayerColorAndUid(
                sessionToken = token,
                roomId = roomId,
                seatIndex = seatIndex,
                newColor = newColor,
                newUid = newUid,
                newName = newName
            )
            if (res is AdminActionResult.Success) {
                repository.recordOwnerAction(
                    action = "ASSIGN_COLOR_UID",
                    targetType = "COLOR",
                    targetId = "$roomId#$seatIndex",
                    roomId = roomId,
                    details = "Seat #${seatIndex + 1} -> ${newColor.title} (uid=${newUid ?: "unchanged"}, name=${newName ?: "unchanged"})"
                )
            }
            handleOwnerResultMessage(res, "Player color & UID updated.")
        }
    }

    fun ownerApplyDiceControl(
        roomId: String,
        forcedNextDice: Int?,
        sequenceQueue: List<Int>,
        repeatTarget: Int?,
        repeatCount: Int,
        probabilityConfig: DiceProbabilityConfig?
    ) {
        val token = repository.adminAuthService.getActiveSessionTokenOrNull()
        viewModelScope.launch {
            val res = repository.matchAuthorityService.setOwnerDiceControl(
                sessionToken = token,
                roomId = roomId,
                forcedNextDice = forcedNextDice,
                sequenceQueue = sequenceQueue,
                repeatTarget = repeatTarget,
                repeatCount = repeatCount,
                probabilityConfig = probabilityConfig
            )
            if (res is AdminActionResult.Success) {
                repository.recordOwnerAction(
                    action = "APPLY_DICE_CONTROL",
                    targetType = "DICE",
                    targetId = roomId,
                    roomId = roomId,
                    details = res.data.diceControlSummary.ifBlank { "Cleared dice controls" }
                )
            }
            handleOwnerResultMessage(res, "Dice control applied.")
        }
    }

    fun ownerSetNextTurn(roomId: String, seatIndex: Int) {
        val token = repository.adminAuthService.getActiveSessionTokenOrNull()
        viewModelScope.launch {
            val res = repository.matchAuthorityService.setNextTurnOwner(token, roomId, seatIndex)
            if (res is AdminActionResult.Success) {
                repository.recordOwnerAction(
                    action = "SET_NEXT_TURN",
                    targetType = "ROOM",
                    targetId = "$roomId#$seatIndex",
                    roomId = roomId,
                    details = res.data.bannerMessage ?: "Turn updated"
                )
            }
            handleOwnerResultMessage(res, "Turn owner updated.")
        }
    }

    fun ownerControlToken(
        roomId: String,
        seatIndex: Int,
        tokenId: Int,
        action: OwnerTokenControlAction,
        moveSteps: Int = 1
    ) {
        val token = repository.adminAuthService.getActiveSessionTokenOrNull()
        viewModelScope.launch {
            val res = repository.matchAuthorityService.controlTokenState(
                sessionToken = token,
                roomId = roomId,
                seatIndex = seatIndex,
                tokenId = tokenId,
                action = action,
                moveSteps = moveSteps
            )
            if (res is AdminActionResult.Success) {
                repository.recordOwnerAction(
                    action = "TOKEN_${action.name}",
                    targetType = "ROOM",
                    targetId = "$roomId#$seatIndex#$tokenId",
                    roomId = roomId,
                    details = res.data.bannerMessage ?: action.label
                )
            }
            handleOwnerResultMessage(res, "Token updated.")
        }
    }

    fun ownerDeclareModifiedWinner(roomId: String, winnerSeatIndex: Int, reason: String) {
        val token = repository.adminAuthService.getActiveSessionTokenOrNull()
        viewModelScope.launch {
            val res = repository.matchAuthorityService.setOwnerModifiedWinner(
                sessionToken = token,
                roomId = roomId,
                winnerSeatIndex = winnerSeatIndex,
                reason = reason
            )
            if (res is AdminActionResult.Success) {
                repository.recordOwnerAction(
                    action = "DECLARE_OWNER_MODIFIED_WINNER",
                    targetType = "WINNER",
                    targetId = roomId,
                    roomId = roomId,
                    details = "${res.data.winnerSummary} ($reason)"
                )
            }
            handleOwnerResultMessage(res, "Winner recorded as Owner-Modified.")
        }
    }

    fun ownerUpsertStoreProduct(product: StoreProduct) {
        val res = repository.upsertStoreProduct(product)
        handleOwnerResultMessage(res, "Store product saved.")
    }

    fun ownerUpdateProductPrice(
        productId: String,
        newPrice: Int,
        newSalePrice: Int?,
        discountStartMs: Long,
        discountEndMs: Long,
        isActive: Boolean,
        availability: ProductAvailability,
        reason: String
    ) {
        val res = repository.updateStoreProductPrice(
            productId = productId,
            newPrice = newPrice,
            newSalePrice = newSalePrice,
            discountStartMs = discountStartMs,
            discountEndMs = discountEndMs,
            isActive = isActive,
            availability = availability,
            reason = reason
        )
        handleOwnerResultMessage(res, "Price updated.")
    }

    fun ownerRestoreProductPrice(historyRecord: ProductPriceHistoryRecord) {
        val res = repository.restorePreviousProductPrice(historyRecord)
        handleOwnerResultMessage(res, "Previous price restored.")
    }

    fun ownerDeleteStoreProduct(productId: String) {
        val res = repository.deleteStoreProduct(productId)
        handleOwnerResultMessage(res, "Product removed.")
    }

    fun ownerSaveMonetagSetting(setting: AdSettingRecord) {
        val res = repository.saveMonetagPlacement(setting)
        handleOwnerResultMessage(res, "Monetag setting saved.")
    }

    fun getMonetagPlacementConfig(placement: MonetagPlacement): AdSettingRecord? =
        repository.getMonetagPlacementConfig(placement)

    fun recordMonetagTrigger(placement: MonetagPlacement, clicked: Boolean, errorMessage: String? = null) {
        repository.recordMonetagTrigger(placement, clicked, errorMessage)
    }
}
