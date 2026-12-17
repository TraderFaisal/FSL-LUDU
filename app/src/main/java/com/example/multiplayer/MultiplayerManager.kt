package com.example.multiplayer

import com.example.model.*
import com.example.security.MatchAuthorityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

data class RoomState(
    val roomId: String = "",
    val matchSessionId: String = "",
    val roomCode: String = "",
    val roomType: RoomType = RoomType.PUBLIC,
    val hostId: String = "user_master",
    val players: List<Player> = emptyList(),
    val maxPlayers: Int = 4,
    val entryCoins: Int = 500,
    val environment: MatchEnvironment = MatchEnvironment.PUBLIC_COMPETITIVE,
    val expectedRollNonce: String = "",
    val stateHash: String = "",
    val isGameStarted: Boolean = false,
    val isSearchingMatch: Boolean = false,
    val isSocketConnected: Boolean = false,
    val chatMessages: List<ChatReaction> = emptyList(),
    val statusMessage: String = "Waiting for players..."
)

class MultiplayerManager(
    private val matchAuthorityService: MatchAuthorityService? = null,
    private val remoteWsEndpoint: String? = null
) {
    private val scope = CoroutineScope(Dispatchers.Default)
    private val okHttpClient by lazy {
        OkHttpClient.Builder()
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }
    private var activeWebSocket: WebSocket? = null

    private val _roomState = MutableStateFlow(RoomState())
    val roomState: StateFlow<RoomState> = _roomState.asStateFlow()

    init {
        if (matchAuthorityService != null) {
            scope.launch {
                matchAuthorityService.roomSyncBroadcast.collect { packet ->
                    val current = _roomState.value
                    if (current.roomId.isNotBlank() && packet.roomId == current.roomId) {
                        _roomState.value = current.copy(
                            players = packet.players,
                            expectedRollNonce = packet.expectedRollNonce,
                            stateHash = packet.stateHash,
                            statusMessage = packet.bannerMessage ?: current.statusMessage
                        )
                        broadcastSyncPacketOverSocket(packet)
                    }
                }
            }
        }
    }

    fun createRoom(
        hostPlayer: Player,
        maxPlayers: Int = 4,
        entryFee: Int = 500,
        roomType: RoomType = RoomType.PRIVATE,
        variant: GameVariant = GameVariant.CLASSIC
    ): String {
        val colors = PlayerColor.forPlayerCount(maxPlayers)
        val hostWithColor = hostPlayer.copy(color = colors[0], isReady = true, isConnected = true)
        val reservedCode = matchAuthorityService?.generateUniqueDisplayCode() ?: ("FSL" + (100000..999999).random())
        val mode = if (roomType == RoomType.TOURNAMENT) GameMode.TOURNAMENT else GameMode.ONLINE_MULTIPLAYER

        _roomState.value = RoomState(
            roomId = "",
            matchSessionId = "",
            roomCode = reservedCode,
            roomType = roomType,
            hostId = hostPlayer.id,
            players = listOf(hostWithColor),
            maxPlayers = maxPlayers,
            entryCoins = entryFee,
            environment = MatchEnvironment.PUBLIC_COMPETITIVE,
            isGameStarted = false,
            isSearchingMatch = false,
            statusMessage = "Creating secure ${roomType.title}..."
        )

        scope.launch {
            val handle = (matchAuthorityService?.createRoom(
                mode = mode,
                variant = variant,
                players = listOf(hostWithColor),
                environment = MatchEnvironment.PUBLIC_COMPETITIVE,
                initialStatus = MatchStatus.WAITING,
                roomType = roomType,
                preferredDisplayCode = reservedCode
            ) as? AdminActionResult.Success)?.data

            val resolvedCode = handle?.displayCode ?: reservedCode
            val resolvedRoomId = handle?.roomId ?: ""
            _roomState.value = _roomState.value.copy(
                roomId = resolvedRoomId,
                matchSessionId = handle?.matchSessionId ?: resolvedRoomId,
                roomCode = resolvedCode,
                roomType = handle?.roomType ?: roomType,
                expectedRollNonce = handle?.expectedRollNonce ?: "",
                statusMessage = "Secure ${roomType.badgeText} Room $resolvedCode ready!"
            )
            connectSyncSocketIfConfigured(resolvedRoomId)
            simulateOnlinePlayersJoining(maxPlayers, colors)
        }

        return reservedCode
    }

    fun joinRoom(code: String, joiningPlayer: Player): Boolean {
        val normalized = code.trim().uppercase()
        val current = _roomState.value
        val colors = PlayerColor.forPlayerCount(current.maxPlayers)
        val nextColorIndex = current.players.size

        if (matchAuthorityService != null && normalized.isNotBlank()) {
            scope.launch {
                val res = matchAuthorityService.joinRoomByCode(normalized, joiningPlayer)
                if (res is AdminActionResult.Success) {
                    val pkt = res.data
                    _roomState.value = _roomState.value.copy(
                        roomId = pkt.roomId,
                        matchSessionId = pkt.matchSessionId,
                        roomCode = normalized,
                        players = pkt.players,
                        expectedRollNonce = pkt.expectedRollNonce,
                        stateHash = pkt.stateHash,
                        statusMessage = pkt.bannerMessage ?: "${joiningPlayer.name} joined $normalized"
                    )
                }
            }
        }

        if (nextColorIndex < current.maxPlayers) {
            val existingIdx = current.players.indexOfFirst { it.id == joiningPlayer.id }
            if (existingIdx >= 0) {
                _roomState.value = current.copy(
                    roomCode = normalized.ifBlank { current.roomCode },
                    players = current.players.mapIndexed { i, p ->
                        if (i == existingIdx) p.copy(isConnected = true, isDisconnected = false) else p
                    },
                    statusMessage = "${joiningPlayer.name} reconnected to room!"
                )
                return true
            }
            val playerWithColor = joiningPlayer.copy(color = colors[nextColorIndex], isReady = true, isConnected = true)
            _roomState.value = current.copy(
                roomCode = normalized.ifBlank { current.roomCode },
                players = current.players + playerWithColor,
                statusMessage = "${joiningPlayer.name} joined the room!"
            )
            return true
        }
        return false
    }

    fun startQuickMatchmaking(
        player: Player,
        roomType: RoomType = RoomType.PUBLIC,
        onMatched: (List<Player>) -> Unit
    ) {
        _roomState.value = RoomState(
            roomType = roomType,
            isSearchingMatch = true,
            statusMessage = "Searching for opponents..."
        )

        scope.launch {
            delay(1200)
            val colors = PlayerColor.forPlayerCount(4)
            val p1 = player.copy(color = colors[0], isReady = true, isConnected = true)
            val p2 = Player("ai_2", "Sultana_King", 2, colors[1], isAI = true, aiDifficulty = AIDifficulty.HARD, isConnected = true)
            val p3 = Player("ai_3", "Tanvir_Star", 3, colors[2], isAI = true, aiDifficulty = AIDifficulty.MEDIUM, isConnected = true)
            val p4 = Player("ai_4", "Zubair_Champ", 4, colors[3], isAI = true, aiDifficulty = AIDifficulty.HARD, isConnected = true)

            val matchedPlayers = listOf(p1, p2, p3, p4)
            val handle = (matchAuthorityService?.createRoom(
                mode = if (roomType == RoomType.TOURNAMENT) GameMode.TOURNAMENT else GameMode.ONLINE_MULTIPLAYER,
                variant = GameVariant.CLASSIC,
                players = matchedPlayers,
                environment = MatchEnvironment.PUBLIC_COMPETITIVE,
                initialStatus = MatchStatus.ACTIVE,
                roomType = roomType
            ) as? AdminActionResult.Success)?.data

            _roomState.value = RoomState(
                roomId = handle?.roomId ?: "",
                matchSessionId = handle?.matchSessionId ?: "",
                roomCode = handle?.displayCode ?: (matchAuthorityService?.generateUniqueDisplayCode() ?: "FSL994210"),
                roomType = handle?.roomType ?: roomType,
                players = matchedPlayers,
                maxPlayers = 4,
                environment = MatchEnvironment.PUBLIC_COMPETITIVE,
                expectedRollNonce = handle?.expectedRollNonce ?: "",
                isGameStarted = true,
                isSearchingMatch = false,
                statusMessage = "Secure Match Ready!"
            )
            delay(600)
            onMatched(matchedPlayers)
        }
    }

    fun disconnectPlayer(playerId: String) {
        val current = _roomState.value
        val updated = current.players.map {
            if (it.id == playerId) it.copy(isConnected = false, isDisconnected = true) else it
        }
        _roomState.value = current.copy(
            players = updated,
            statusMessage = "Player $playerId disconnected"
        )
        val rid = current.roomId
        if (rid.isNotBlank() && matchAuthorityService != null) {
            scope.launch {
                matchAuthorityService.setPlayerConnection(rid, playerId, connected = false)
            }
        }
    }

    fun reconnectPlayer(playerId: String) {
        val current = _roomState.value
        val updated = current.players.map {
            if (it.id == playerId) it.copy(isConnected = true, isDisconnected = false) else it
        }
        _roomState.value = current.copy(
            players = updated,
            statusMessage = "Player $playerId reconnected & synced"
        )
        val rid = current.roomId
        if (rid.isNotBlank() && matchAuthorityService != null) {
            scope.launch {
                matchAuthorityService.setPlayerConnection(rid, playerId, connected = true)
            }
        }
    }

    private fun simulateOnlinePlayersJoining(maxPlayers: Int, colors: List<PlayerColor>) {
        scope.launch {
            val mockNames = listOf("Sarah_LudoQueen", "Alex_ProGamer", "Rahim_Challenger", "QueenOfDice")
            for (i in 1 until maxPlayers) {
                delay(1600L * i)
                val current = _roomState.value
                if (current.players.size < maxPlayers && !current.isGameStarted) {
                    val newP = Player(
                        id = "online_$i",
                        name = mockNames.getOrElse(i - 1) { "Player_$i" },
                        avatarId = (i % 5) + 1,
                        color = colors[current.players.size],
                        isAI = true,
                        aiDifficulty = AIDifficulty.HARD,
                        isReady = true,
                        isConnected = true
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

    private fun connectSyncSocketIfConfigured(roomId: String) {
        val endpoint = remoteWsEndpoint?.takeIf { it.startsWith("ws://") || it.startsWith("wss://") } ?: return
        if (roomId.isBlank()) return
        activeWebSocket?.close(1000, "Switching room")
        val req = Request.Builder().url("$endpoint?roomId=$roomId").build()
        activeWebSocket = okHttpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _roomState.value = _roomState.value.copy(isSocketConnected = true)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _roomState.value = _roomState.value.copy(isSocketConnected = false)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _roomState.value = _roomState.value.copy(isSocketConnected = false)
            }
        })
    }

    private fun broadcastSyncPacketOverSocket(packet: MatchAuthorityService.RoomSyncPacket) {
        val ws = activeWebSocket ?: return
        val payload = "${packet.roomId}|${packet.matchSessionId}|${packet.sequenceNumber}|${packet.status.name}|${packet.currentTurnIndex}|${packet.stateHash}"
        ws.send(payload)
    }
}
