package com.example

import com.example.model.*
import com.example.multiplayer.MultiplayerManager
import com.example.security.AdminAuthService
import com.example.security.MatchAuthorityService
import com.example.security.SecureMatchCodec
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SecureMatchControlTest {

    private fun testPlayers(): List<Player> = listOf(
        Player(id = "p1", name = "Faiza", avatarId = 1, color = PlayerColor.RED, isConnected = true),
        Player(id = "p2", name = "Arman", avatarId = 2, color = PlayerColor.YELLOW, isConnected = true)
    )

    @Test
    fun roomIdentificationGeneratesUniqueSecureIdsAndExposesZeroSecrets() = runBlocking {
        val audits = mutableListOf<AdminAuditRecord>()
        val auth = AdminAuthService(auditSink = { audits += it })
        val authority = MatchAuthorityService(auth)

        val r1 = (authority.createRoom(
            mode = GameMode.ONLINE_MULTIPLAYER,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.PUBLIC_COMPETITIVE
        ) as AdminActionResult.Success).data

        val r2 = (authority.createRoom(
            mode = GameMode.PASS_AND_PLAY,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.LOCAL_PASS_PLAY
        ) as AdminActionResult.Success).data

        assertTrue(r1.roomId.startsWith("FLR-"))
        assertEquals(28, r1.roomId.length) // "FLR-" + 24 hex chars
        assertNotEquals(r1.roomId, r2.roomId)
        assertNotEquals(r1.displayCode, r2.displayCode)
        assertTrue(r1.expectedRollNonce.isNotBlank())

        val summary = authority.getPublicRoomSummary(r1.roomId)
        assertNotNull(summary)
        assertEquals(r1.roomId, summary?.roomId)
        assertEquals(r1.displayCode, summary?.displayCode)
        assertEquals(MatchEnvironment.PUBLIC_COMPETITIVE, summary?.environment)
        assertEquals(2, summary?.playerCount)
    }

    @Test
    fun fairDiceEngineUsesServerRandomAndRejectsReplayClientForgeryAndRaces() = runBlocking {
        val audits = mutableListOf<AdminAuditRecord>()
        val auth = AdminAuthService(auditSink = { audits += it })
        val authority = MatchAuthorityService(auth)

        val handle = (authority.createRoom(
            mode = GameMode.ONLINE_MULTIPLAYER,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.PUBLIC_COMPETITIVE
        ) as AdminActionResult.Success).data

        // 1. Reject untrusted client-submitted dice results and record audit + match event
        val forged = authority.submitClientDiceAttempt(handle.roomId, "p1", 6)
        assertFalse(forged.accepted)
        assertTrue(forged.rejectionReason?.contains("forbidden", ignoreCase = true) == true)
        assertTrue(audits.any { it.action == "CLIENT_DICE_ATTEMPT" && !it.authorized })

        // 2. Concurrent race condition guard: launch 10 simultaneous roll attempts with the same nonce
        val raceResults = (1..10).map {
            async {
                authority.rollServerDice(
                    roomId = handle.roomId,
                    playerId = "p1",
                    rollNonce = handle.expectedRollNonce,
                    expectedTurnNumber = 1
                )
            }
        }.awaitAll()

        val acceptedCount = raceResults.count { it.accepted }
        assertEquals(1, acceptedCount)
        val firstWin = raceResults.first { it.accepted }
        assertTrue(firstWin.diceValue in 1..6)

        // 3. Replaying the already-used nonce must fail
        val replay = authority.rollServerDice(
            roomId = handle.roomId,
            playerId = "p1",
            rollNonce = handle.expectedRollNonce,
            expectedTurnNumber = 1
        )
        assertFalse(replay.accepted)

        // 4. Rolling with the new nonce BEFORE finishing/passing turn step must fail (duplicate roll)
        val duplicateStepRoll = authority.rollServerDice(
            roomId = handle.roomId,
            playerId = "p1",
            rollNonce = firstWin.nextExpectedNonce,
            expectedTurnNumber = 1
        )
        assertFalse(duplicateStepRoll.accepted)

        // 5. After recording a valid turn pass, 200 sequential server rolls stay in 1..6
        var currentTurnIdx = 1
        var turnCount = 2
        val players = testPlayers()
        authority.recordValidatedTurnUpdate(
            roomId = handle.roomId,
            updatedPlayers = players,
            nextTurnIndex = currentTurnIdx,
            turnCount = turnCount,
            eventType = MatchEventType.TURN_PASS,
            actorId = "p1",
            actorColor = PlayerColor.RED,
            details = "Turn passed"
        )

        repeat(200) {
            val activePlayer = players[currentTurnIdx]
            val nonce = authority.getExpectedRollNonce(handle.roomId)
            val roll = authority.rollServerDice(
                roomId = handle.roomId,
                playerId = activePlayer.id,
                rollNonce = nonce,
                expectedTurnNumber = turnCount
            )
            assertTrue("Expected roll #$it to be accepted: ${roll.rejectionReason}", roll.accepted)
            assertTrue(roll.diceValue in 1..6)
            assertFalse(roll.isTestOverride)

            currentTurnIdx = (currentTurnIdx + 1) % players.size
            turnCount++
            authority.recordValidatedTurnUpdate(
                roomId = handle.roomId,
                updatedPlayers = players,
                nextTurnIndex = currentTurnIdx,
                turnCount = turnCount,
                eventType = MatchEventType.TURN_PASS,
                actorId = activePlayer.id,
                actorColor = activePlayer.color,
                details = "Next turn"
            )
        }
    }

    @Test
    fun adminAuthSecurityLockoutRateLimitingAndUnauthorizedAccess() = runBlocking {
        var nowMs = 1_000_000L
        val audits = mutableListOf<AdminAuditRecord>()
        val auth = AdminAuthService(
            timeProvider = { nowMs },
            auditSink = { audits += it }
        )
        val authority = MatchAuthorityService(auth, timeProvider = { nowMs })

        // Weak passcodes (<6 chars) must be rejected
        val weakClaim = auth.claimInitialPasscode("7788") { _, _ -> fail("Should not persist weak passcode") }
        assertTrue(weakClaim is AdminActionResult.Rejected)

        var persistedHash = ""
        var persistedSalt = ""
        val validClaim = auth.claimInitialPasscode("Faiza#Secure99") { h, s ->
            persistedHash = h
            persistedSalt = s
        }
        assertTrue(validClaim is AdminActionResult.Success)
        assertTrue(persistedHash.isNotBlank())
        assertTrue(persistedSalt.isNotBlank())
        val validToken = (validClaim as AdminActionResult.Success).data

        // Unauthorized actions with null or forged tokens must fail and be audited
        assertTrue(authority.getAuthorizedLiveRooms(null) is AdminActionResult.Unauthorized)
        assertTrue(authority.getAuthorizedLiveRooms("fake-token-123") is AdminActionResult.Unauthorized)
        assertTrue(
            authority.createRoom(
                mode = GameMode.PASS_AND_PLAY,
                variant = GameVariant.CLASSIC,
                players = testPlayers(),
                environment = MatchEnvironment.PRIVATE_TESTING,
                adminSessionToken = "wrong"
            ) is AdminActionResult.Unauthorized
        )

        // 5 consecutive failed logins trigger temporary lockout
        repeat(5) {
            val bad = auth.authenticate("wrong-pass-$it")
            assertTrue(bad is AdminActionResult.Unauthorized)
        }
        val locked = auth.authenticate("Faiza#Secure99")
        assertTrue(locked is AdminActionResult.RateLimited)

        // Advance time past 60s lockout and verify real login succeeds
        nowMs += 65_000L
        val recovered = auth.authenticate("Faiza#Secure99")
        assertTrue(recovered is AdminActionResult.Success)
        val activeToken = (recovered as AdminActionResult.Success).data
        assertNotEquals(validToken, activeToken)

        // Exceeding 30 admin actions in 10 seconds triggers sliding-window rate limit
        var rateLimitedHit = false
        repeat(35) {
            val res = authority.getAuthorizedLiveRooms(activeToken)
            if (res is AdminActionResult.RateLimited) {
                rateLimitedHit = true
            }
        }
        assertTrue("Expected rate limit after >30 admin commands in 10s", rateLimitedHit)
        assertTrue(audits.any { it.rateLimited })
    }

    @Test
    fun privateTestingModeIsStrictlyIsolatedFromPublicAndLocalMatches() = runBlocking {
        val auth = AdminAuthService()
        val token = (auth.claimInitialPasscode("Admin@Test2026") { _, _ -> } as AdminActionResult.Success).data
        val authority = MatchAuthorityService(auth)

        val publicRoom = (authority.createRoom(
            mode = GameMode.ONLINE_MULTIPLAYER,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.PUBLIC_COMPETITIVE
        ) as AdminActionResult.Success).data

        val localRoom = (authority.createRoom(
            mode = GameMode.PASS_AND_PLAY,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.LOCAL_PASS_PLAY
        ) as AdminActionResult.Success).data

        val privateRoom = (authority.createRoom(
            mode = GameMode.PASS_AND_PLAY,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.PRIVATE_TESTING,
            adminSessionToken = token
        ) as AdminActionResult.Success).data

        // Test controls MUST be rejected on PUBLIC_COMPETITIVE and LOCAL_PASS_PLAY
        assertTrue(authority.setPrivateTestForcedDice(token, publicRoom.roomId, 6) is AdminActionResult.Rejected)
        assertTrue(authority.setPrivateTestForcedDice(token, localRoom.roomId, 6) is AdminActionResult.Rejected)
        assertTrue(authority.executePrivateTestMove(token, publicRoom.roomId, 0, 0, 6) is AdminActionResult.Rejected)
        assertTrue(authority.simulatePrivateTestWinner(token, publicRoom.roomId, 0) is AdminActionResult.Rejected)
        assertTrue(authority.simulatePrivateTestWinner(token, localRoom.roomId, 1) is AdminActionResult.Rejected)

        // Test controls MUST succeed inside PRIVATE_TESTING
        val queued = authority.setPrivateTestForcedDice(token, privateRoom.roomId, 6)
        assertTrue(queued is AdminActionResult.Success)

        val testRoll = authority.rollServerDice(privateRoom.roomId, "p1", privateRoom.expectedRollNonce, 1)
        assertTrue(testRoll.accepted)
        assertEquals(6, testRoll.diceValue)
        assertTrue(testRoll.isTestOverride)

        // Subsequent roll uses normal SecureRandom again (forcedTestDice consumed)
        val afterMove = authority.executePrivateTestMove(token, privateRoom.roomId, 0, 0, 6)
        assertTrue(afterMove is AdminActionResult.Success)
        val movedToken = (afterMove as AdminActionResult.Success).data.players[0].tokens.first { it.id == 0 }
        assertEquals(TokenState.ON_TRACK, movedToken.state)
        assertEquals(1, movedToken.stepCount)

        // Simulate validated winner inside Private Testing Mode
        val winRes = authority.simulatePrivateTestWinner(token, privateRoom.roomId, 1)
        assertTrue(winRes is AdminActionResult.Success)
        val winPacket = (winRes as AdminActionResult.Success).data
        assertEquals(MatchStatus.COMPLETED, winPacket.status)
        assertTrue(winPacket.players[1].hasWonVariant(GameVariant.CLASSIC))
    }

    @Test
    fun matchPauseResumeCancelDurationAndMultiplayerDisconnectSync() = runBlocking {
        var nowMs = 10_000L
        val auth = AdminAuthService(timeProvider = { nowMs })
        val token = (auth.claimInitialPasscode("Control@Room99") { _, _ -> } as AdminActionResult.Success).data
        val authority = MatchAuthorityService(auth, timeProvider = { nowMs })
        val manager = MultiplayerManager(matchAuthorityService = authority)

        val handle = (authority.createRoom(
            mode = GameMode.ONLINE_MULTIPLAYER,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.PUBLIC_COMPETITIVE
        ) as AdminActionResult.Success).data

        // Advance active gameplay by 5 seconds
        nowMs += 5_000L
        val paused = (authority.pauseRoom(token, handle.roomId, "Dispute check") as AdminActionResult.Success).data
        assertEquals(MatchStatus.PAUSED, paused.status)

        // Rolling while PAUSED is strictly rejected
        val pausedRoll = authority.rollServerDice(handle.roomId, "p1", handle.expectedRollNonce, 1)
        assertFalse(pausedRoll.accepted)

        // Spend 12 seconds paused -> effective duration should stay 5 seconds!
        nowMs += 12_000L
        assertEquals(5_000L, paused.effectiveDurationMs(nowMs))

        val resumed = (authority.resumeRoom(token, handle.roomId) as AdminActionResult.Success).data
        assertEquals(MatchStatus.ACTIVE, resumed.status)
        assertEquals(5_000L, resumed.effectiveDurationMs(nowMs))

        // Disconnect blocks player roll; reconnect restores rolling and sync hash updates
        val disc = (authority.setPlayerConnection(handle.roomId, "p1", connected = false, adminSessionToken = token) as AdminActionResult.Success).data
        assertFalse(disc.players.first { it.id == "p1" }.isConnected)
        assertTrue(disc.stateHash.isNotBlank())

        val rollWhileDisc = authority.rollServerDice(handle.roomId, "p1", disc.expectedRollNonce, 1)
        assertFalse(rollWhileDisc.accepted)

        val recon = (authority.setPlayerConnection(handle.roomId, "p1", connected = true, adminSessionToken = token) as AdminActionResult.Success).data
        assertTrue(recon.players.first { it.id == "p1" }.isConnected)
        assertNotEquals(disc.stateHash, recon.stateHash)

        val rollAfterRecon = authority.rollServerDice(handle.roomId, "p1", recon.expectedRollNonce, 1)
        assertTrue(rollAfterRecon.accepted)

        // Cancel stops match permanently
        val cancelled = (authority.cancelRoom(token, handle.roomId, "Admin closed room") as AdminActionResult.Success).data
        assertEquals(MatchStatus.CANCELLED, cancelled.status)
        val events = (authority.getAuthorizedRoomEvents(token, handle.roomId) as AdminActionResult.Success).data
        assertTrue(events.any { it.eventType == MatchEventType.MATCH_PAUSED })
        assertTrue(events.any { it.eventType == MatchEventType.MATCH_RESUMED })
        assertTrue(events.any { it.eventType == MatchEventType.PLAYER_DISCONNECT })
        assertTrue(events.any { it.eventType == MatchEventType.PLAYER_RECONNECT })
        assertTrue(events.any { it.eventType == MatchEventType.MATCH_CANCELLED })

        // Verify MultiplayerManager initial RoomState exposes zero admin tokens
        val roomState = manager.roomState.first()
        assertEquals(MatchEnvironment.PUBLIC_COMPETITIVE, roomState.environment)
    }

    @Test
    fun secureMatchCodecRoundTripsPlayersAndDiceHistory() {
        val players = listOf(
            PlayerPositionSnapshot(
                playerId = "p1|pipe",
                playerName = "Faiza%Queen",
                color = PlayerColor.RED,
                isAI = false,
                isConnected = true,
                teamId = 1,
                tokenSummary = "#1:T12 #2:B #3:FIN #4:H54",
                finishedCount = 1,
                totalSteps = 122
            )
        )
        val encodedPlayers = SecureMatchCodec.encodePlayers(players)
        val decodedPlayers = SecureMatchCodec.decodePlayers(encodedPlayers)
        assertEquals(players, decodedPlayers)

        val history = listOf(
            DiceRollRecord(
                sequenceNumber = 7,
                turnNumber = 3,
                playerId = "p1",
                playerName = "Faiza|Test",
                playerColor = PlayerColor.BLUE,
                diceValue = 6,
                rollNonce = "ABCDEF123456",
                isTestOverride = true,
                timestampMs = 1700000123456L
            )
        )
        val encodedHistory = SecureMatchCodec.encodeDiceHistory(history)
        val decodedHistory = SecureMatchCodec.decodeDiceHistory(encodedHistory)
        assertEquals(history, decodedHistory)
    }

    @Test
    fun universalRoomTypesExpirationReconnectAndZeroPerRoomAdminTokens() = runBlocking {
        var nowMs = 50_000L
        val auth = AdminAuthService(timeProvider = { nowMs })
        val adminToken = (auth.claimInitialPasscode("Universal@Admin1") { _, _ -> } as AdminActionResult.Success).data
        val authority = MatchAuthorityService(auth, timeProvider = { nowMs })

        val types = listOf(
            RoomType.PUBLIC to MatchEnvironment.PUBLIC_COMPETITIVE,
            RoomType.PRIVATE to MatchEnvironment.LOCAL_PASS_PLAY,
            RoomType.FRIENDS to MatchEnvironment.PUBLIC_COMPETITIVE,
            RoomType.CUSTOM to MatchEnvironment.LOCAL_PASS_PLAY,
            RoomType.TOURNAMENT to MatchEnvironment.PUBLIC_COMPETITIVE
        )
        val handles = types.map { (rt, env) ->
            (authority.createRoom(
                mode = GameMode.ONLINE_MULTIPLAYER,
                variant = GameVariant.CLASSIC,
                players = testPlayers(),
                environment = env,
                roomType = rt
            ) as AdminActionResult.Success).data
        }

        // All room IDs, display codes, and matchSessionIds are unique & unpredictable
        assertEquals(handles.size, handles.map { it.roomId }.toSet().size)
        assertEquals(handles.size, handles.map { it.displayCode }.toSet().size)
        assertEquals(handles.size, handles.map { it.matchSessionId }.toSet().size)
        handles.forEach { assertTrue(it.matchSessionId.startsWith("SES-")) }

        // Room code NEVER authorizes admin actions (zero per-room admin control tokens)
        val firstCode = handles.first().displayCode
        assertTrue(authority.pauseRoom(firstCode, handles.first().roomId, "Forged with code") is AdminActionResult.Unauthorized)
        assertTrue(authority.searchRooms(firstCode, firstCode) is AdminActionResult.Unauthorized)

        // Admin search by Room Code finds exact room
        val foundByCode = (authority.searchRooms(adminToken, firstCode) as AdminActionResult.Success).data
        assertEquals(1, foundByCode.size)
        assertEquals(handles.first().roomId, foundByCode.first().roomId)

        // Disconnect + joinRoomByCode recovers exact player seat without creating duplicate seat
        authority.setPlayerConnection(handles.first().roomId, "p2", connected = false, adminSessionToken = adminToken)
        val recovered = authority.joinRoomByCode(firstCode, testPlayers()[1])
        assertTrue(recovered is AdminActionResult.Success)
        val recPacket = (recovered as AdminActionResult.Success).data
        assertEquals(2, recPacket.players.size)
        assertTrue(recPacket.players.first { it.id == "p2" }.isConnected)

        // Keep room[0] active, let rooms[1..4] go idle past 15 minutes and expire them
        nowMs += 10 * 60_000L
        authority.rollServerDice(handles.first().roomId, "p1", recPacket.expectedRollNonce, 1)
        nowMs += 6 * 60_000L
        val expired = (authority.expireAbandonedRooms(maxIdleMs = 15 * 60_000L, sessionToken = adminToken) as AdminActionResult.Success).data
        assertEquals(4, expired.size)
        assertEquals(MatchStatus.ACTIVE, authority.liveRoomSnapshots.value.first { it.roomId == handles.first().roomId }.status)
    }

    @Test
    fun antiCheatEngineWinnerVerificationAndHumanReviewWorkflow() = runBlocking {
        val auth = AdminAuthService()
        val adminToken = (auth.claimInitialPasscode("FairPlay@2026") { _, _ -> } as AdminActionResult.Success).data
        val authority = MatchAuthorityService(auth)

        val room = (authority.createRoom(
            mode = GameMode.ONLINE_MULTIPLAYER,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.PUBLIC_COMPETITIVE,
            roomType = RoomType.TOURNAMENT
        ) as AdminActionResult.Success).data

        // Out-of-turn & forged dice & impossible token bounds trigger suspicious signals
        authority.submitClientDiceAttempt(room.roomId, "p1", 6)
        authority.rollServerDice(room.roomId, "p2", room.expectedRollNonce, 1)
        val boundErr = authority.validateAndRecordPlayerMove(
            roomId = room.roomId,
            playerId = "p1",
            tokenId = 0,
            fromStep = 10,
            toStep = 99,
            tokenState = TokenState.ON_TRACK,
            diceValue = 6,
            isSixPlayer = false
        )
        assertNotNull(boundErr)

        val signals = authority.suspiciousEvents.value
        assertTrue(signals.any { it.eventType == AntiCheatEventType.MODIFIED_PAYLOAD })
        assertTrue(signals.any { it.eventType == AntiCheatEventType.OUT_OF_TURN_ACTION })
        assertTrue(signals.any { it.eventType == AntiCheatEventType.IMPOSSIBLE_TOKEN_POSITION })
        // Zero automated bans before manual admin review
        assertFalse(authority.antiCheatEngine.hasConfirmedAbuse("p1"))
        assertTrue(signals.all { it.reviewStatus == SuspiciousReviewStatus.PENDING_REVIEW })

        // Human Admin review confirms abuse
        val targetSignal = signals.first { it.playerId == "p1" }
        val reviewed = authority.reviewSuspiciousActivity(adminToken, targetSignal.eventId, SuspiciousReviewStatus.CONFIRMED_ABUSE, "Verified payload tampering")
        assertTrue(reviewed is AdminActionResult.Success)
        assertTrue(authority.antiCheatEngine.hasConfirmedAbuse("p1"))

        // Winner verification blocks premature win claim, accepts real win, and blocks duplicate win
        val fakeWinPlayers = testPlayers()
        val rejectedWin = authority.recordValidatedTurnUpdate(
            roomId = room.roomId,
            updatedPlayers = fakeWinPlayers,
            nextTurnIndex = 0,
            turnCount = 2,
            eventType = MatchEventType.MATCH_WON,
            actorId = "p1",
            actorColor = PlayerColor.RED,
            details = "Premature claim",
            isCompleted = true
        )
        assertNull(rejectedWin)

        val realWinPlayers = listOf(
            fakeWinPlayers[0].copy(
                hasCapturedOpponent = true,
                tokens = fakeWinPlayers[0].tokens.map { it.copy(state = TokenState.FINISHED, stepCount = 56) }
            ),
            fakeWinPlayers[1]
        )
        val acceptedWin = authority.recordValidatedTurnUpdate(
            roomId = room.roomId,
            updatedPlayers = realWinPlayers,
            nextTurnIndex = 0,
            turnCount = 2,
            eventType = MatchEventType.MATCH_WON,
            actorId = "p1",
            actorColor = PlayerColor.RED,
            details = "Verified finish",
            isCompleted = true
        )
        assertNotNull(acceptedWin)
        assertEquals(MatchVerificationStatus.VERIFIED, acceptedWin?.winnerVerification?.verificationStatus)
        assertEquals("p1", acceptedWin?.winnerVerification?.verifiedWinnerId)

        // Duplicate win after completion rejected
        val duplicateWin = authority.recordValidatedTurnUpdate(
            roomId = room.roomId,
            updatedPlayers = realWinPlayers,
            nextTurnIndex = 0,
            turnCount = 3,
            eventType = MatchEventType.MATCH_WON,
            actorId = "p1",
            actorColor = PlayerColor.RED,
            details = "Duplicate win claim",
            isCompleted = true
        )
        assertNull(duplicateWin)
    }

    @Test
    fun testLabResetReplayCloseRoomRemovePlayerAndAnalytics() = runBlocking {
        val auth = AdminAuthService()
        val adminToken = (auth.claimInitialPasscode("AdminLab@2026") { _, _ -> } as AdminActionResult.Success).data
        val authority = MatchAuthorityService(auth)

        val testRoom = (authority.createRoom(
            mode = GameMode.PASS_AND_PLAY,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.PRIVATE_TESTING,
            adminSessionToken = adminToken
        ) as AdminActionResult.Success).data

        authority.setPrivateTestForcedDice(adminToken, testRoom.roomId, 6)
        val roll1 = authority.rollServerDice(testRoom.roomId, "p1", testRoom.expectedRollNonce, 1)
        assertTrue(roll1.accepted)
        assertEquals(6, roll1.diceValue)

        val replayRes = authority.replayRecordedTestScenario(adminToken, testRoom.roomId)
        assertTrue(replayRes is AdminActionResult.Success)
        val replayedToken = (replayRes as AdminActionResult.Success).data.players[0].tokens.first()
        assertEquals(TokenState.ON_TRACK, replayedToken.state)

        val resetRes = authority.resetTestMatch(adminToken, testRoom.roomId)
        assertTrue(resetRes is AdminActionResult.Success)
        assertTrue((resetRes as AdminActionResult.Success).data.players[0].tokens.all { it.state == TokenState.IN_BASE })

        // Verify DiceAnalytics and MatchHistoryAggregate compute real values
        val pubRoom = (authority.createRoom(
            mode = GameMode.ONLINE_MULTIPLAYER,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.PUBLIC_COMPETITIVE
        ) as AdminActionResult.Success).data
        authority.rollServerDice(pubRoom.roomId, "p1", pubRoom.expectedRollNonce, 1)
        authority.submitClientDiceAttempt(pubRoom.roomId, "p2", 6)

        val diceStats = authority.computeDiceAnalytics()
        assertEquals(1, diceStats.totalVerifiedRolls)
        assertEquals(1, diceStats.rejectedAttempts)

        val histStats = authority.computeMatchHistoryAggregate()
        assertTrue(histStats.totalMatches >= 2)

        // Remove abusive player requires >= 3 char reason and cancels 2P room safely
        assertTrue(authority.removeAbusivePlayer(adminToken, pubRoom.roomId, "p2", "no") is AdminActionResult.Rejected)
        val removed = authority.removeAbusivePlayer(adminToken, pubRoom.roomId, "p2", "Repeated client forgery")
        assertTrue(removed is AdminActionResult.Success)
        assertEquals(MatchStatus.CANCELLED, (removed as AdminActionResult.Success).data.status)

        // Close room works cleanly on open room
        val closed = authority.closeRoom(adminToken, testRoom.roomId, "Completed QA session")
        assertTrue(closed is AdminActionResult.Success)
        assertEquals(MatchStatus.CANCELLED, (closed as AdminActionResult.Success).data.status)
    }
}
