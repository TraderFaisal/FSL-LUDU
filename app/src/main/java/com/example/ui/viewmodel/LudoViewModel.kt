package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.BengaliStrings
import com.example.core.localization.EnglishStrings
import com.example.core.sound.SoundManager
import com.example.data.repository.GameRepository
import com.example.engine.AIEngine
import com.example.engine.LudoEngine
import com.example.model.*
import com.example.multiplayer.MultiplayerManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.random.Random

class LudoViewModel(application: Application) : AndroidViewModel(application) {

    val repository = GameRepository(application)
    val soundManager = SoundManager(application)
    val multiplayerManager = MultiplayerManager()

    private val _currentLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    val strings: StateFlow<AppStrings> = _currentLanguage.map { lang ->
        if (lang == AppLanguage.BENGALI) BengaliStrings else EnglishStrings
    }.stateIn(viewModelScope, SharingStarted.Eagerly, EnglishStrings)

    private val _gameState = MutableStateFlow(GameState())
    val gameState: StateFlow<GameState> = _gameState.asStateFlow()

    private var timerJob: Job? = null
    private var aiTurnJob: Job? = null

    init {
        // Start with default AI game setup ready
        startNewGame(GameMode.PLAY_WITH_AI, 4, AIDifficulty.MEDIUM)
    }

    fun setLanguage(lang: AppLanguage) {
        _currentLanguage.value = lang
    }

    fun startNewGame(
        mode: GameMode,
        playerCount: Int = 4,
        aiDifficulty: AIDifficulty = AIDifficulty.MEDIUM,
        customPlayers: List<Player>? = null
    ) {
        timerJob?.cancel()
        aiTurnJob?.cancel()

        val colors = PlayerColor.forPlayerCount(playerCount)
        val userProfile = repository.userProfile.value

        val players = customPlayers ?: when (mode) {
            GameMode.CLASSIC_2P, GameMode.CLASSIC_3P, GameMode.CLASSIC_4P -> {
                colors.mapIndexed { idx, color ->
                    Player(
                        id = "p_$idx",
                        name = if (idx == 0) userProfile.username else "Player ${color.title}",
                        avatarId = idx + 1,
                        color = color,
                        isAI = false
                    )
                }
            }
            GameMode.PLAY_WITH_AI -> {
                colors.mapIndexed { idx, color ->
                    if (idx == 0) {
                        Player(
                            id = userProfile.id,
                            name = userProfile.username,
                            avatarId = userProfile.avatarId,
                            color = color,
                            isAI = false
                        )
                    } else {
                        val aiNames = listOf("AI Alpha", "AI Tiger", "AI Sultan")
                        Player(
                            id = "ai_$idx",
                            name = aiNames.getOrElse(idx - 1) { "AI Bot $idx" },
                            avatarId = idx + 1,
                            color = color,
                            isAI = true,
                            aiDifficulty = aiDifficulty
                        )
                    }
                }
            }
            GameMode.ONLINE_MULTIPLAYER, GameMode.TOURNAMENT -> {
                colors.mapIndexed { idx, color ->
                    if (idx == 0) {
                        Player(userProfile.id, userProfile.username, userProfile.avatarId, color, false)
                    } else {
                        val opNames = listOf("Sarah_Queen", "Tanvir_King", "Alex_Pro")
                        Player("op_$idx", opNames.getOrElse(idx - 1) { "Opponent $idx" }, idx + 1, color, true, AIDifficulty.HARD)
                    }
                }
            }
        }

        _gameState.value = GameState(
            mode = mode,
            players = players,
            currentTurnPlayerIndex = 0,
            diceValue = 1,
            isDiceRolling = false,
            consecutiveSixes = 0,
            selectableTokenIds = emptySet(),
            gamePhase = GamePhase.WAITING_FOR_DICE_ROLL,
            turnTimerSeconds = 30,
            turnTimerMax = 30,
            winnersList = emptyList(),
            isGameOver = false
        )

        startTurnTimer()
    }

    fun rollDice() {
        val current = _gameState.value
        if (current.gamePhase != GamePhase.WAITING_FOR_DICE_ROLL || current.isDiceRolling || current.isGameOver) {
            return
        }

        val activePlayer = current.currentPlayer ?: return
        soundManager.playDiceRoll()

        viewModelScope.launch {
            _gameState.value = current.copy(isDiceRolling = true)
            // Roll animation delay
            delay(500)

            val rolledValue = Random.nextInt(1, 7)
            val newConsecutiveSixes = if (rolledValue == 6) current.consecutiveSixes + 1 else 0

            // Check penalty for 3 consecutive sixes
            if (newConsecutiveSixes >= 3) {
                _gameState.value = _gameState.value.copy(
                    diceValue = rolledValue,
                    isDiceRolling = false,
                    consecutiveSixes = 0,
                    lastActionBanner = "${activePlayer.name}: 3 Sixes in a row! Turn forfeited."
                )
                delay(1200)
                passTurnToNextPlayer()
                return@launch
            }

            val movableIds = LudoEngine.getMovableTokenIds(activePlayer, rolledValue)

            if (movableIds.isEmpty()) {
                _gameState.value = _gameState.value.copy(
                    diceValue = rolledValue,
                    isDiceRolling = false,
                    consecutiveSixes = newConsecutiveSixes,
                    selectableTokenIds = emptySet(),
                    gamePhase = GamePhase.WAITING_FOR_DICE_ROLL,
                    lastActionBanner = "Rolled $rolledValue. No valid moves."
                )
                delay(800)
                passTurnToNextPlayer()
            } else if (movableIds.size == 1 && !activePlayer.isAI) {
                // Auto move if only 1 choice for smooth gameplay
                _gameState.value = _gameState.value.copy(
                    diceValue = rolledValue,
                    isDiceRolling = false,
                    consecutiveSixes = newConsecutiveSixes,
                    selectableTokenIds = movableIds,
                    gamePhase = GamePhase.WAITING_FOR_TOKEN_SELECTION
                )
                selectTokenToMove(movableIds.first())
            } else {
                _gameState.value = _gameState.value.copy(
                    diceValue = rolledValue,
                    isDiceRolling = false,
                    consecutiveSixes = newConsecutiveSixes,
                    selectableTokenIds = movableIds,
                    gamePhase = GamePhase.WAITING_FOR_TOKEN_SELECTION
                )

                if (activePlayer.isAI) {
                    scheduleAITokenSelection(activePlayer, movableIds, rolledValue)
                }
            }
        }
    }

    fun selectTokenToMove(tokenId: Int) {
        val current = _gameState.value
        if (current.gamePhase != GamePhase.WAITING_FOR_TOKEN_SELECTION) return
        if (!current.selectableTokenIds.contains(tokenId)) return

        val activeIndex = current.currentTurnPlayerIndex
        val activePlayer = current.currentPlayer ?: return

        timerJob?.cancel()

        viewModelScope.launch {
            _gameState.value = current.copy(
                gamePhase = GamePhase.ANIMATING_MOVE,
                selectableTokenIds = emptySet()
            )

            soundManager.playTokenMove()
            delay(350)

            val outcome = LudoEngine.executeMove(
                players = current.players,
                activePlayerIndex = activeIndex,
                tokenId = tokenId,
                diceValue = current.diceValue
            )

            if (outcome.capturedTokens.isNotEmpty()) {
                soundManager.playTokenCapture()
            }

            var bannerText: String? = null
            if (outcome.capturedTokens.isNotEmpty()) {
                bannerText = "⚔️ ${activePlayer.name} captured ${outcome.capturedTokens.size} token(s)!"
            } else if (outcome.reachedHome) {
                bannerText = "🎉 ${activePlayer.name} reached HOME!"
            } else if (current.diceValue == 6) {
                bannerText = "🎲 ${activePlayer.name} rolled a 6! Extra roll!"
            }

            val updatedWinners = current.winnersList.toMutableList()
            if (outcome.isPlayerWinner && !updatedWinners.any { it.id == activePlayer.id }) {
                updatedWinners.add(activePlayer)
                soundManager.playVictory()
                bannerText = "👑 ${activePlayer.name} FINISHED THE GAME!"
            }

            // Check game over (if 1 player remains or user won)
            val isGameOver = updatedWinners.isNotEmpty() && (
                updatedWinners.first().id == repository.userProfile.value.id ||
                updatedWinners.size >= current.players.size - 1
            )

            if (isGameOver) {
                val userWon = updatedWinners.firstOrNull()?.id == repository.userProfile.value.id
                val rewardCoins = if (userWon) 1000 else 250
                val rewardXp = if (userWon) 300 else 75
                val captures = current.players.firstOrNull { it.id == repository.userProfile.value.id }
                    ?.tokens?.count { it.state == TokenState.FINISHED } ?: 0

                repository.recordMatchResult(
                    won = userWon,
                    coinsEarned = rewardCoins,
                    xpEarned = rewardXp,
                    capturesCount = captures,
                    mode = current.mode.displayName
                )
            }

            _gameState.value = _gameState.value.copy(
                players = outcome.updatedPlayers,
                winnersList = updatedWinners,
                isGameOver = isGameOver,
                gamePhase = if (isGameOver) GamePhase.GAME_OVER else GamePhase.WAITING_FOR_DICE_ROLL,
                lastActionBanner = bannerText
            )

            if (!isGameOver) {
                if (outcome.getsExtraTurn && !outcome.isPlayerWinner) {
                    // Extra turn for same player
                    startTurnTimer()
                    if (activePlayer.isAI) {
                        scheduleAIRoll()
                    }
                } else {
                    passTurnToNextPlayer()
                }
            }
        }
    }

    private fun passTurnToNextPlayer() {
        val current = _gameState.value
        if (current.isGameOver) return

        val nextIndex = LudoEngine.getNextPlayerIndex(current.players, current.currentTurnPlayerIndex)
        _gameState.value = current.copy(
            currentTurnPlayerIndex = nextIndex,
            diceValue = 1,
            isDiceRolling = false,
            selectableTokenIds = emptySet(),
            consecutiveSixes = 0,
            gamePhase = GamePhase.WAITING_FOR_DICE_ROLL
        )

        startTurnTimer()

        val nextPlayer = _gameState.value.currentPlayer
        if (nextPlayer != null) {
            if (!nextPlayer.isAI) {
                soundManager.playTurnAlert()
            } else {
                scheduleAIRoll()
            }
        }
    }

    private fun scheduleAIRoll() {
        aiTurnJob?.cancel()
        aiTurnJob = viewModelScope.launch {
            delay(Random.nextLong(700, 1300))
            if (_gameState.value.gamePhase == GamePhase.WAITING_FOR_DICE_ROLL && !_gameState.value.isGameOver) {
                rollDice()
            }
        }
    }

    private fun scheduleAITokenSelection(aiPlayer: Player, movableIds: Set<Int>, diceVal: Int) {
        aiTurnJob?.cancel()
        aiTurnJob = viewModelScope.launch {
            delay(Random.nextLong(600, 1100))
            if (_gameState.value.gamePhase == GamePhase.WAITING_FOR_TOKEN_SELECTION && !_gameState.value.isGameOver) {
                val bestId = AIEngine.selectBestToken(aiPlayer, _gameState.value.players, movableIds, diceVal)
                if (bestId != -1) {
                    selectTokenToMove(bestId)
                }
            }
        }
    }

    private fun startTurnTimer() {
        timerJob?.cancel()
        _gameState.value = _gameState.value.copy(turnTimerSeconds = 30)

        timerJob = viewModelScope.launch {
            while (_gameState.value.turnTimerSeconds > 0 && !_gameState.value.isGameOver) {
                delay(1000)
                val newTime = _gameState.value.turnTimerSeconds - 1
                _gameState.value = _gameState.value.copy(turnTimerSeconds = newTime)
            }

            // Timeout -> Auto roll or auto move or skip
            if (_gameState.value.turnTimerSeconds <= 0 && !_gameState.value.isGameOver) {
                handleTurnTimeout()
            }
        }
    }

    private fun handleTurnTimeout() {
        val current = _gameState.value
        val activePlayer = current.currentPlayer ?: return

        if (current.gamePhase == GamePhase.WAITING_FOR_DICE_ROLL) {
            if (activePlayer.isAI) {
                rollDice()
            } else {
                passTurnToNextPlayer()
            }
        } else if (current.gamePhase == GamePhase.WAITING_FOR_TOKEN_SELECTION) {
            val randomToken = current.selectableTokenIds.randomOrNull()
            if (randomToken != null) {
                selectTokenToMove(randomToken)
            } else {
                passTurnToNextPlayer()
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
}
