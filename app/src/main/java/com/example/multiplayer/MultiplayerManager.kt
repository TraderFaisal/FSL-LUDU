package com.example.multiplayer

import com.example.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RoomState(
    val roomCode: String = "FSL" + (100..999).random(),
    val hostId: String = "user_master",
    val players: List<Player> = emptyList(),
    val maxPlayers: Int = 4,
    val entryCoins: Int = 500,
    val isGameStarted: Boolean = false,
    val isSearchingMatch: Boolean = false,
    val chatMessages: List<ChatReaction> = emptyList(),
    val statusMessage: String = "Waiting for players..."
)

class MultiplayerManager {
    private val scope = CoroutineScope(Dispatchers.Default)

    private val _roomState = MutableStateFlow(RoomState())
    val roomState: StateFlow<RoomState> = _roomState.asStateFlow()

    fun createRoom(hostPlayer: Player, maxPlayers: Int = 4, entryFee: Int = 500): String {
        val code = "FSL" + (100..999).random()
        val colors = PlayerColor.forPlayerCount(maxPlayers)
        val hostWithColor = hostPlayer.copy(color = colors[0], isReady = true)

        _roomState.value = RoomState(
            roomCode = code,
            hostId = hostPlayer.id,
            players = listOf(hostWithColor),
            maxPlayers = maxPlayers,
            entryCoins = entryFee,
            isGameStarted = false,
            isSearchingMatch = false,
            statusMessage = "Room created! Share code $code with friends."
        )

        // Automatically simulate other players joining room over time if not private
        simulateOnlinePlayersJoining(maxPlayers, colors)

        return code
    }

    fun joinRoom(code: String, joiningPlayer: Player): Boolean {
        val current = _roomState.value
        val colors = PlayerColor.forPlayerCount(current.maxPlayers)
        val nextColorIndex = current.players.size

        if (nextColorIndex < current.maxPlayers) {
            val playerWithColor = joiningPlayer.copy(color = colors[nextColorIndex], isReady = true)
            _roomState.value = current.copy(
                players = current.players + playerWithColor,
                statusMessage = "${joiningPlayer.name} joined the room!"
            )
            return true
        }
        return false
    }

    fun startQuickMatchmaking(player: Player, onMatched: (List<Player>) -> Unit) {
        _roomState.value = RoomState(
            isSearchingMatch = true,
            statusMessage = "Searching for global opponents..."
        )

        scope.launch {
            delay(1500)
            val colors = PlayerColor.forPlayerCount(4)
            val p1 = player.copy(color = colors[0], isReady = true)
            val p2 = Player("ai_2", "Sultana_King", 2, colors[1], isAI = true, aiDifficulty = AIDifficulty.HARD)
            val p3 = Player("ai_3", "Tanvir_Star", 3, colors[2], isAI = true, aiDifficulty = AIDifficulty.MEDIUM)
            val p4 = Player("ai_4", "Zubair_Champ", 4, colors[3], isAI = true, aiDifficulty = AIDifficulty.HARD)

            val matchedPlayers = listOf(p1, p2, p3, p4)
            _roomState.value = RoomState(
                roomCode = "MATCH" + (1000..9999).random(),
                players = matchedPlayers,
                maxPlayers = 4,
                isGameStarted = true,
                isSearchingMatch = false,
                statusMessage = "Match Found! Starting Game..."
            )
            delay(800)
            onMatched(matchedPlayers)
        }
    }

    private fun simulateOnlinePlayersJoining(maxPlayers: Int, colors: List<PlayerColor>) {
        scope.launch {
            val mockNames = listOf("Sarah_LudoQueen", "Alex_ProGamer", "Rahim_Challenger", "QueenOfDice")
            for (i in 1 until maxPlayers) {
                delay(2000L * i)
                val current = _roomState.value
                if (current.players.size < maxPlayers && !current.isGameStarted) {
                    val newP = Player(
                        id = "online_$i",
                        name = mockNames.getOrElse(i - 1) { "Player_$i" },
                        avatarId = (i % 5) + 1,
                        color = colors[current.players.size],
                        isAI = true,
                        aiDifficulty = AIDifficulty.HARD,
                        isReady = true
                    )
                    _roomState.value = current.copy(
                        players = current.players + newP,
                        statusMessage = "${newP.name} joined the room!"
                    )
                }
            }
        }
    }

    fun sendChatReaction(sender: Player, message: String, emoji: String) {
        val reaction = ChatReaction(sender.id, sender.name, message, emoji)
        val current = _roomState.value
        _roomState.value = current.copy(
            chatMessages = (current.chatMessages + reaction).takeLast(10)
        )
    }

    fun toggleReady(playerId: String) {
        val current = _roomState.value
        val updated = current.players.map {
            if (it.id == playerId) it.copy(isReady = !it.isReady) else it
        }
        _roomState.value = current.copy(players = updated)
    }
}
