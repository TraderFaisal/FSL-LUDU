package com.example.security

import com.example.model.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OwnerAdminControlsTest {

    private fun testPlayers(): List<Player> = listOf(
        Player(id = "p1", name = "Faiza", avatarId = 1, color = PlayerColor.RED, isConnected = true),
        Player(id = "p2", name = "Arman", avatarId = 2, color = PlayerColor.YELLOW, isConnected = true)
    )

    private fun createAuthorizedAuthority(): Pair<MatchAuthorityService, String> {
        val auth = AdminAuthService()
        val token = (auth.claimInitialPasscode("Owner@Secret2026") { _, _ -> } as AdminActionResult.Success).data
        return MatchAuthorityService(auth) to token
    }

    @Test
    fun diceProbabilityConfig_enforcesExact100PercentTotalAndNonNegativeWeights() {
        assertTrue(DiceProbabilityConfig.FAIR_UNIFORM.isValid())
        assertTrue(DiceProbabilityConfig.HIGH_SIX_30.isValid())
        assertTrue(DiceProbabilityConfig.CLUTCH_FIVE_SIX.isValid())
        assertTrue(DiceProbabilityConfig.AGGRESSIVE_START.isValid())

        val under100 = DiceProbabilityConfig(10, 10, 10, 10, 10, 10)
        assertFalse(under100.isValid())
        assertEquals(60, under100.totalPercent())

        val over100 = DiceProbabilityConfig(20, 20, 20, 20, 20, 10)
        assertFalse(over100.isValid())
        assertEquals(110, over100.totalPercent())

        val negative = DiceProbabilityConfig(-10, 30, 20, 20, 20, 20)
        assertFalse(negative.isValid())

        val customValid = DiceProbabilityConfig(0, 0, 0, 0, 0, 100, presetName = "Always 6")
        assertTrue(customValid.isValid())
    }

    @Test
    fun publicCompetitiveRooms_strictlyRejectAllOwnerControlOverrides() = runBlocking {
        val (authority, token) = createAuthorizedAuthority()
        val pubRoom = (authority.createRoom(
            mode = GameMode.ONLINE_MULTIPLAYER,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.PUBLIC_COMPETITIVE,
            roomType = RoomType.PUBLIC
        ) as AdminActionResult.Success).data

        assertTrue(authority.setRoomOwnerControlled(token, pubRoom.roomId, true) is AdminActionResult.Rejected)
        assertTrue(authority.setOwnerDiceControl(token, pubRoom.roomId, forcedNextDice = 6) is AdminActionResult.Rejected)
        assertTrue(authority.assignPlayerColorAndUid(token, pubRoom.roomId, 0, PlayerColor.BLUE) is AdminActionResult.Rejected)
        assertTrue(authority.setNextTurnOwner(token, pubRoom.roomId, 1) is AdminActionResult.Rejected)
        assertTrue(authority.controlTokenState(token, pubRoom.roomId, 0, 0, OwnerTokenControlAction.RELEASE) is AdminActionResult.Rejected)
        assertTrue(authority.setOwnerModifiedWinner(token, pubRoom.roomId, 0, "Should reject") is AdminActionResult.Rejected)
    }

    @Test
    fun ownerDiceControl_supportsForcedNextQueueRepeatAndWeightedProbability() = runBlocking {
        val (authority, token) = createAuthorizedAuthority()
        val players = testPlayers()
        val room = (authority.createRoom(
            mode = GameMode.PASS_AND_PLAY,
            variant = GameVariant.CLASSIC,
            players = players,
            environment = MatchEnvironment.LOCAL_PASS_PLAY,
            roomType = RoomType.PRIVATE
        ) as AdminActionResult.Success).data

        // Invalid weights must be rejected
        val invalidWeights = authority.setOwnerDiceControl(
            sessionToken = token,
            roomId = room.roomId,
            forcedNextDice = null,
            probabilityConfig = DiceProbabilityConfig(50, 10, 10, 10, 10, 0)
        )
        assertTrue(invalidWeights is AdminActionResult.Rejected)

        // Configure forcedNextDice=6, sequenceQueue=[4, 2], repeatTarget=5 x2, and 100% weight on face 3
        val configured = authority.setOwnerDiceControl(
            sessionToken = token,
            roomId = room.roomId,
            forcedNextDice = 6,
            sequenceQueue = listOf(4, 2),
            repeatTarget = 5,
            repeatCount = 2,
            probabilityConfig = DiceProbabilityConfig(0, 0, 100, 0, 0, 0, presetName = "Force 3")
        )
        assertTrue(configured is AdminActionResult.Success)
        val snap = (configured as AdminActionResult.Success).data
        assertTrue(snap.isOwnerControlled)
        assertTrue(snap.diceControlActive)

        // Roll 1 -> sequenceQueue[0] (4)
        val r1 = authority.rollServerDice(room.roomId, "p1", authority.getExpectedRollNonce(room.roomId), 1)
        assertTrue(r1.accepted)
        assertEquals(4, r1.diceValue)

        // Advance turn to p2, Roll 2 -> sequenceQueue[1] (2)
        authority.recordValidatedTurnUpdate(room.roomId, players, 1, 2, MatchEventType.TURN_PASS, "p1", PlayerColor.RED, "Pass")
        val r2 = authority.rollServerDice(room.roomId, "p2", authority.getExpectedRollNonce(room.roomId), 2)
        assertTrue(r2.accepted)
        assertEquals(2, r2.diceValue)

        // Roll 3 -> forcedNextDice (6)
        authority.recordValidatedTurnUpdate(room.roomId, players, 0, 3, MatchEventType.TURN_PASS, "p2", PlayerColor.YELLOW, "Pass")
        val r3 = authority.rollServerDice(room.roomId, "p1", authority.getExpectedRollNonce(room.roomId), 3)
        assertTrue(r3.accepted)
        assertEquals(6, r3.diceValue)

        // Roll 4 -> repeat #1 (5)
        authority.recordValidatedTurnUpdate(room.roomId, players, 1, 4, MatchEventType.TURN_PASS, "p1", PlayerColor.RED, "Pass")
        val r4 = authority.rollServerDice(room.roomId, "p2", authority.getExpectedRollNonce(room.roomId), 4)
        assertTrue(r4.accepted)
        assertEquals(5, r4.diceValue)

        // Roll 5 -> repeat #2 (5)
        authority.recordValidatedTurnUpdate(room.roomId, players, 0, 5, MatchEventType.TURN_PASS, "p2", PlayerColor.YELLOW, "Pass")
        val r5 = authority.rollServerDice(room.roomId, "p1", authority.getExpectedRollNonce(room.roomId), 5)
        assertTrue(r5.accepted)
        assertEquals(5, r5.diceValue)

        // Roll 6 -> weighted probability (100% face 3)
        authority.recordValidatedTurnUpdate(room.roomId, players, 1, 6, MatchEventType.TURN_PASS, "p1", PlayerColor.RED, "Pass")
        val r6 = authority.rollServerDice(room.roomId, "p2", authority.getExpectedRollNonce(room.roomId), 6)
        assertTrue(r6.accepted)
        assertEquals(3, r6.diceValue)
    }

    @Test
    fun ownerColorUidTurnTokenAndModifiedWinnerControls_workEndToEnd() = runBlocking {
        val (authority, token) = createAuthorizedAuthority()
        val room = (authority.createRoom(
            mode = GameMode.PASS_AND_PLAY,
            variant = GameVariant.CLASSIC,
            players = testPlayers(),
            environment = MatchEnvironment.PRIVATE_TESTING,
            roomType = RoomType.PRIVATE_TEST,
            adminSessionToken = token
        ) as AdminActionResult.Success).data

        // 1. Color swap when assigning conflicting color + UID/Name update
        val swapped = authority.assignPlayerColorAndUid(
            sessionToken = token,
            roomId = room.roomId,
            seatIndex = 0,
            newColor = PlayerColor.YELLOW,
            newUid = "owner_vip_1",
            newName = "Faisal Owner"
        )
        assertTrue(swapped is AdminActionResult.Success)
        val swappedPlayers = (swapped as AdminActionResult.Success).data.players
        assertEquals("owner_vip_1", swappedPlayers[0].id)
        assertEquals("Faisal Owner", swappedPlayers[0].name)
        assertEquals(PlayerColor.YELLOW, swappedPlayers[0].color)
        assertEquals(PlayerColor.RED, swappedPlayers[1].color)

        // Duplicate UID bound to another seat must reject
        val dupUid = authority.assignPlayerColorAndUid(
            sessionToken = token,
            roomId = room.roomId,
            seatIndex = 1,
            newColor = PlayerColor.BLUE,
            newUid = "owner_vip_1"
        )
        assertTrue(dupUid is AdminActionResult.Rejected)

        // 2. Next turn assignment
        val turnRes = authority.setNextTurnOwner(token, room.roomId, 1)
        assertTrue(turnRes is AdminActionResult.Success)
        assertEquals(1, (turnRes as AdminActionResult.Success).data.currentTurnIndex)

        // 3. Token controls: RELEASE -> MOVE_STEP -> SAFE_ZONE -> FINISH -> RESET
        val released = authority.controlTokenState(token, room.roomId, 0, 0, OwnerTokenControlAction.RELEASE)
        assertTrue(released is AdminActionResult.Success)
        assertEquals(TokenState.ON_TRACK, (released as AdminActionResult.Success).data.players[0].tokens[0].state)
        assertEquals(1, released.data.players[0].tokens[0].stepCount)

        val moved = authority.controlTokenState(token, room.roomId, 0, 0, OwnerTokenControlAction.MOVE_STEP, moveSteps = 5)
        assertTrue(moved is AdminActionResult.Success)
        assertEquals(6, (moved as AdminActionResult.Success).data.players[0].tokens[0].stepCount)

        val safe = authority.controlTokenState(token, room.roomId, 0, 0, OwnerTokenControlAction.SAFE_ZONE)
        assertTrue(safe is AdminActionResult.Success)
        assertTrue((safe as AdminActionResult.Success).data.players[0].tokens[0].stepCount >= 6)

        val finished = authority.controlTokenState(token, room.roomId, 0, 0, OwnerTokenControlAction.FINISH)
        assertTrue(finished is AdminActionResult.Success)
        assertEquals(TokenState.FINISHED, (finished as AdminActionResult.Success).data.players[0].tokens[0].state)

        val reset = authority.controlTokenState(token, room.roomId, 0, 0, OwnerTokenControlAction.RESET)
        assertTrue(reset is AdminActionResult.Success)
        assertEquals(TokenState.IN_BASE, (reset as AdminActionResult.Success).data.players[0].tokens[0].state)
        assertEquals(0, reset.data.players[0].tokens[0].stepCount)

        // 4. Owner-Modified Winner marks match COMPLETED + OWNER_MODIFIED
        val winRes = authority.setOwnerModifiedWinner(
            sessionToken = token,
            roomId = room.roomId,
            winnerSeatIndex = 0,
            reason = "QA verification winner"
        )
        assertTrue(winRes is AdminActionResult.Success)
        val winPacket = (winRes as AdminActionResult.Success).data
        assertEquals(MatchStatus.COMPLETED, winPacket.status)
        assertEquals(MatchVerificationStatus.OWNER_MODIFIED, winPacket.winnerVerification?.verificationStatus)
        assertEquals("owner_vip_1", winPacket.winnerVerification?.verifiedWinnerId)
    }

    @Test
    fun storeProduct_effectivePriceHandlesActiveExpiredAndInactiveSales() {
        val now = 1_700_000_000_000L
        val activeSaleProduct = StoreProduct(
            id = "vip_30",
            name = "Royalty VIP",
            description = "30 days VIP",
            category = "PAID_PLANS",
            basePriceBdt = 300,
            currentPrice = 300,
            salePrice = 199,
            discountPercent = 34,
            discountStartMs = now - 60_000L,
            discountEndMs = now + 3_600_000L,
            minAllowedPrice = 50,
            maxAllowedPrice = 2000,
            isActive = true,
            availability = ProductAvailability.ACTIVE
        )
        assertTrue(activeSaleProduct.hasActiveSale(now))
        assertEquals(199, activeSaleProduct.effectivePriceBdt(now))

        // Expired discount reverts to currentPrice
        val afterExpiry = now + 7_200_000L
        assertFalse(activeSaleProduct.hasActiveSale(afterExpiry))
        assertEquals(300, activeSaleProduct.effectivePriceBdt(afterExpiry))

        // Disabled product uses currentPrice (not sale)
        val disabled = activeSaleProduct.copy(isActive = false)
        assertEquals(300, disabled.effectivePriceBdt(now))
    }

    @Test
    fun monetagPlacements_coverOnlyNonGameplayScreens() {
        val placements = MonetagPlacement.entries.map { it.name }.toSet()
        assertTrue(placements.contains("HOME"))
        assertTrue(placements.contains("LOBBY"))
        assertTrue(placements.contains("STORE"))
        assertTrue(placements.contains("MATCH_RESULT"))
        assertTrue(placements.contains("REWARD"))
        assertFalse(placements.any { it.contains("GAMEPLAY") || it.contains("BOARD") || it.contains("SNAKE") })
    }
}
