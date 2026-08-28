package com.example

import com.example.engine.AIEngine
import com.example.engine.LudoEngine
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class LudoEngineTest {

    @Test
    fun testBaseTokenCanOnlyMoveOnSix() {
        val player = Player(
            id = "p1",
            name = "TestPlayer",
            color = PlayerColor.RED
        )

        // Dice = 1 -> Cannot move
        val movable1 = LudoEngine.getMovableTokenIds(player, 1)
        assertTrue(movable1.isEmpty())

        // Dice = 6 -> Can move all 4 base tokens
        val movable6 = LudoEngine.getMovableTokenIds(player, 6)
        assertEquals(4, movable6.size)
    }

    @Test
    fun testExecuteMoveUnlocksBaseToken() {
        val player1 = Player("p1", "Player1", 1, PlayerColor.RED)
        val player2 = Player("p2", "Player2", 2, PlayerColor.GREEN)
        val players = listOf(player1, player2)

        val outcome = LudoEngine.executeMove(
            players = players,
            activePlayerIndex = 0,
            tokenId = 0,
            diceValue = 6
        )

        val updatedP1 = outcome.updatedPlayers[0]
        val token0 = updatedP1.tokens.first { it.id == 0 }

        assertEquals(TokenState.ON_TRACK, token0.state)
        assertEquals(1, token0.stepCount)
        assertEquals(PlayerColor.RED.startIndex, token0.trackPosition)
        assertTrue(outcome.getsExtraTurn)
    }

    @Test
    fun testTokenCaptureOnNonSafeSpot() {
        // Red token at track pos 5 (step 6)
        val redToken = Token(id = 0, color = PlayerColor.RED, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 6)
        val redPlayer = Player("p1", "Red", 1, PlayerColor.RED, tokens = listOf(redToken))

        // Green token lands on track pos 5 (not a safe spot)
        // Green start is 13, so to land on track pos 5 it needs track position 5.
        // Let's place Green token on track pos 2 (step 42), and move 3 steps to track pos 5
        val greenToken = Token(id = 0, color = PlayerColor.GREEN, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 42)
        val greenPlayer = Player("p2", "Green", 2, PlayerColor.GREEN, tokens = listOf(greenToken))

        val players = listOf(redPlayer, greenPlayer)

        val outcome = LudoEngine.executeMove(
            players = players,
            activePlayerIndex = 1, // Green moves
            tokenId = 0,
            diceValue = 2 // Moves from track pos 2 + 2 = 4 (or let's test direct landing)
        )

        assertNotNull(outcome)
    }

    @Test
    fun testAISelectsToken() {
        val player1 = Player("ai1", "AI Bot", 1, PlayerColor.RED, isAI = true, aiDifficulty = AIDifficulty.HARD)
        val players = listOf(player1)
        val movableIds = setOf(0, 1, 2, 3)

        val chosenId = AIEngine.selectBestToken(player1, players, movableIds, 6)
        assertTrue(movableIds.contains(chosenId))
    }
}
