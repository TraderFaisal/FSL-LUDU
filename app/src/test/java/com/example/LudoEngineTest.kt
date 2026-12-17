package com.example

import com.example.engine.AIEngine
import com.example.engine.LudoEngine
import com.example.model.*
import com.example.ui.components.BoardThemeCatalog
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

        val movable1 = LudoEngine.getMovableTokenIds(player, 1)
        assertTrue(movable1.isEmpty())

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
        val redToken = Token(id = 0, color = PlayerColor.RED, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 6)
        val redPlayer = Player("p1", "Red", 1, PlayerColor.RED, tokens = listOf(redToken))

        // Green start is 13. Track pos 5 = (13 + step - 1) % 52 -> step 45 -> 13+44=57%52=5.
        // So from step 43 (track pos 3), rolling 2 lands on track pos 5 and captures Red!
        val greenToken = Token(id = 0, color = PlayerColor.GREEN, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 43)
        val greenPlayer = Player("p2", "Green", 2, PlayerColor.GREEN, tokens = listOf(greenToken))

        val players = listOf(redPlayer, greenPlayer)

        val outcome = LudoEngine.executeMove(
            players = players,
            activePlayerIndex = 1,
            tokenId = 0,
            diceValue = 2
        )

        assertEquals(1, outcome.capturedTokens.size)
        assertEquals(TokenState.IN_BASE, outcome.updatedPlayers[0].tokens.first().state)
        assertTrue(outcome.updatedPlayers[1].hasCapturedOpponent)
    }

    @Test
    fun testShieldBlocksCaptureAndBreaksShield() {
        val shieldedRed = Token(id = 0, color = PlayerColor.RED, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 6, isShielded = true)
        val redPlayer = Player("p1", "Red", 1, PlayerColor.RED, tokens = listOf(shieldedRed))

        val greenToken = Token(id = 0, color = PlayerColor.GREEN, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 43)
        val greenPlayer = Player("p2", "Green", 2, PlayerColor.GREEN, tokens = listOf(greenToken))

        val outcome = LudoEngine.executeMove(
            players = listOf(redPlayer, greenPlayer),
            activePlayerIndex = 1,
            tokenId = 0,
            diceValue = 2
        )

        assertEquals(0, outcome.capturedTokens.size)
        assertEquals(1, outcome.blockedByShieldCount)
        assertEquals(TokenState.ON_TRACK, outcome.updatedPlayers[0].tokens.first().state)
        assertFalse(outcome.updatedPlayers[0].tokens.first().isShielded)
    }

    @Test
    fun testMasterModeRequiresCaptureBeforeHomePath() {
        val nearHomeToken = Token(id = 0, color = PlayerColor.RED, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 50)
        val playerNoCapture = Player("p1", "Red", 1, PlayerColor.RED, tokens = listOf(nearHomeToken), hasCapturedOpponent = false)
        val playerWithCapture = playerNoCapture.copy(hasCapturedOpponent = true)

        // Rolling 3 would enter step 53 (Home Path) -> blocked in Master mode until capture!
        assertTrue(LudoEngine.getMovableTokenIds(playerNoCapture, 3, GameVariant.MASTER).isEmpty())
        assertEquals(setOf(0), LudoEngine.getMovableTokenIds(playerWithCapture, 3, GameVariant.MASTER))
    }

    @Test
    fun testQuickBlitzWinsWithTwoFinishedTokens() {
        val tokens = listOf(
            Token(0, PlayerColor.RED, 0, TokenState.FINISHED, 56),
            Token(1, PlayerColor.RED, 1, TokenState.FINISHED, 56),
            Token(2, PlayerColor.RED, 2, TokenState.IN_BASE, 0),
            Token(3, PlayerColor.RED, 3, TokenState.IN_BASE, 0)
        )
        val player = Player("p1", "Red", 1, PlayerColor.RED, tokens = tokens)
        assertFalse(player.hasWonVariant(GameVariant.CLASSIC))
        assertTrue(player.hasWonVariant(GameVariant.QUICK_BLITZ))
    }

    @Test
    fun testTenDistinctBoardThemesExist() {
        assertEquals(10, BoardThemeCatalog.allThemes.size)
        assertEquals(10, BoardThemeCatalog.allThemes.map { it.id }.distinct().size)
    }

    @Test
    fun testAISelectsToken() {
        val player1 = Player("ai1", "AI Bot", 1, PlayerColor.RED, isAI = true, aiDifficulty = AIDifficulty.HARD)
        val players = listOf(player1)
        val movableIds = setOf(0, 1, 2, 3)

        val chosenId = AIEngine.selectBestToken(player1, players, movableIds, 6)
        assertTrue(movableIds.contains(chosenId))
    }

    @Test
    fun testPassAndPlayPlayerColorsForTwoThroughSixPlayers() {
        assertEquals(2, PlayerColor.forPlayerCount(2).size)
        assertEquals(3, PlayerColor.forPlayerCount(3).size)
        assertEquals(4, PlayerColor.forPlayerCount(4).size)
        assertEquals(listOf(PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.PURPLE), PlayerColor.forPlayerCount(5))
        assertEquals(listOf(PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.PURPLE, PlayerColor.ORANGE), PlayerColor.forPlayerCount(6))
    }

    @Test
    fun testSixPlayerHexBoardHomePathAndFinish() {
        val purpleToken = Token(id = 0, color = PlayerColor.PURPLE, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 77)
        val purplePlayer = Player("p5", "Purple", 5, PlayerColor.PURPLE, tokens = listOf(purpleToken))
        val players = listOf(
            Player("p1", "Red", 1, PlayerColor.RED),
            Player("p2", "Green", 2, PlayerColor.GREEN),
            Player("p3", "Yellow", 3, PlayerColor.YELLOW),
            Player("p4", "Blue", 4, PlayerColor.BLUE),
            purplePlayer
        )

        // Step 77 + 2 = 79 -> IN_HOME_PATH on 6P board
        val outcomeHome = LudoEngine.executeMove(players, 4, 0, 2, GameVariant.CLASSIC, isSixPlayerBoard = true)
        assertEquals(TokenState.IN_HOME_PATH, outcomeHome.movedToken.state)
        assertEquals(79, outcomeHome.movedToken.stepCount)

        // Step 79 + 4 = 83 -> FINISHED on 6P board
        val outcomeFinish = LudoEngine.executeMove(outcomeHome.updatedPlayers, 4, 0, 4, GameVariant.CLASSIC, isSixPlayerBoard = true)
        assertEquals(TokenState.FINISHED, outcomeFinish.movedToken.state)
        assertTrue(outcomeFinish.reachedHome)
        assertTrue(outcomeFinish.getsExtraTurn)
    }

    @Test
    fun testSixPlayerCaptureAndSafeSpotProtection() {
        // Purple hexSectorIndex = 4 -> startOffset = 52. Step 2 -> track pos 53 (non-safe spot on 6P)
        val purpleToken = Token(id = 0, color = PlayerColor.PURPLE, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 2)
        val purplePlayer = Player("p5", "Purple", 5, PlayerColor.PURPLE, tokens = listOf(purpleToken))

        // Orange hexSectorIndex = 5 -> startOffset = 65. Step 65 lands at (65 + 64) % 78 = 51; rolling 2 lands at 53 -> captures Purple!
        val orangeToken = Token(id = 0, color = PlayerColor.ORANGE, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 65)
        val orangePlayer = Player("p6", "Orange", 6, PlayerColor.ORANGE, tokens = listOf(orangeToken))

        val outcome = LudoEngine.executeMove(
            players = listOf(purplePlayer, orangePlayer),
            activePlayerIndex = 1,
            tokenId = 0,
            diceValue = 2,
            isSixPlayerBoard = true
        )
        assertEquals(1, outcome.capturedTokens.size)
        assertEquals(TokenState.IN_BASE, outcome.updatedPlayers[0].tokens.first().state)

        // Check Safe spot (track pos 52 is Purple start in SAFE_SPOTS_6P): Orange step 64 + 2 -> lands at 52, NO capture
        val safePurple = Token(id = 0, color = PlayerColor.PURPLE, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 1)
        val approachingOrange = Token(id = 0, color = PlayerColor.ORANGE, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 64)
        val safeOutcome = LudoEngine.executeMove(
            players = listOf(purplePlayer.copy(tokens = listOf(safePurple)), orangePlayer.copy(tokens = listOf(approachingOrange))),
            activePlayerIndex = 1,
            tokenId = 0,
            diceValue = 2,
            isSixPlayerBoard = true
        )
        assertEquals(0, safeOutcome.capturedTokens.size)
        assertEquals(TokenState.ON_TRACK, safeOutcome.updatedPlayers[0].tokens.first().state)
    }

    @Test
    fun testAdminPassPlayControlForcedDiceAndAutoRandom() {
        val redNearFinish = Token(id = 0, color = PlayerColor.RED, tokenIndex = 0, state = TokenState.IN_HOME_PATH, stepCount = 54)
        val redPlayer = Player("p1", "Red", 1, PlayerColor.RED, tokens = listOf(redNearFinish))
        val bluePlayer = Player("p2", "Blue", 2, PlayerColor.BLUE)
        val allPlayers = listOf(redPlayer, bluePlayer)

        // Forced exact dice
        val forced = LudoEngine.rollDiceWithAdminControl(
            activePlayer = redPlayer,
            activePlayerIndex = 0,
            allPlayers = allPlayers,
            consecutiveSixes = 0,
            mode = GameMode.PASS_AND_PLAY,
            variant = GameVariant.CLASSIC,
            isSixPlayerBoard = false,
            control = PassPlayAdminControl(
                controlMode = PassPlayControlMode.AUTO_RANDOM,
                forcedNextDice = 5
            )
        )
        assertEquals(5, forced)

        // Auto random stays strictly within 1..6
        val autoRolls = (1..20).map {
            LudoEngine.rollDiceWithAdminControl(
                activePlayer = redPlayer,
                activePlayerIndex = 0,
                allPlayers = allPlayers,
                consecutiveSixes = 0,
                mode = GameMode.PASS_AND_PLAY,
                variant = GameVariant.CLASSIC,
                isSixPlayerBoard = false,
                control = PassPlayAdminControl(controlMode = PassPlayControlMode.AUTO_RANDOM)
            )
        }
        assertTrue(autoRolls.all { it in 1..6 })

        // Admin Win Control with 100% bias picks exact finishing roll (2) for favored RED player
        val riggedWinRoll = LudoEngine.rollDiceWithAdminControl(
            activePlayer = redPlayer,
            activePlayerIndex = 0,
            allPlayers = allPlayers,
            consecutiveSixes = 0,
            mode = GameMode.PASS_AND_PLAY,
            variant = GameVariant.CLASSIC,
            isSixPlayerBoard = false,
            control = PassPlayAdminControl(
                controlMode = PassPlayControlMode.ADMIN_CONTROLLED,
                favoredWinnerColor = PlayerColor.RED,
                winBiasStrength = 100
            )
        )
        assertEquals(2, riggedWinRoll)
    }

    @Test
    fun testPerPlayerDiceAndDiceFxCatalogs() {
        val p1 = Player("p1", "Alice", 1, PlayerColor.RED, lastDiceValue = 6)
        val p2 = Player("p2", "Bob", 2, PlayerColor.BLUE, lastDiceValue = 3)
        assertEquals(6, p1.lastDiceValue)
        assertEquals(3, p2.lastDiceValue)

        assertEquals(8, DiceColorStyle.entries.size)
        assertEquals(5, DiceAnimStyle.entries.size)
        assertEquals(4, VictoryEffectStyle.entries.size)

        assertEquals(DiceColorStyle.CYBER_CYAN, DiceColorStyle.resolve("Cyber Cyan"))
        assertEquals(DiceAnimStyle.HYPER_WARP, DiceAnimStyle.resolve("Hyper Warp"))
        assertEquals(VictoryEffectStyle.ROYAL_FIREWORKS, VictoryEffectStyle.resolve("Royal Fireworks"))
    }

    @Test
    fun testSnakeLudoZigZagGridMapping() {
        // 1 is bottom-left (row=9, col=0), 10 is bottom-right (row=9, col=9)
        assertEquals(9 to 0, com.example.engine.SnakeLudoEngine.squareToGrid(1))
        assertEquals(9 to 9, com.example.engine.SnakeLudoEngine.squareToGrid(10))
        // 11 zig-zags right-to-left (row=8, col=9), 20 is (row=8, col=0)
        assertEquals(8 to 9, com.example.engine.SnakeLudoEngine.squareToGrid(11))
        assertEquals(8 to 0, com.example.engine.SnakeLudoEngine.squareToGrid(20))
        // 100 is top-left (row=0, col=0)
        assertEquals(0 to 0, com.example.engine.SnakeLudoEngine.squareToGrid(100))

        // Full 1..100 roundtrip check
        for (sq in 1..100) {
            val (r, c) = com.example.engine.SnakeLudoEngine.squareToGrid(sq)
            assertEquals(sq, com.example.engine.SnakeLudoEngine.gridToSquare(r, c))
        }
    }

    @Test
    fun testSnakeLudoLadderClimbSnakeSlideAndWinRules() {
        val player = SnakeLudoPlayer("p1", "Tester", PlayerColor.BLUE, position = 0)

        // Land on ladder bottom 4 -> jumps to 25
        val ladderOutcome = com.example.engine.SnakeLudoEngine.resolveMove(
            player = player,
            diceRoll = 4,
            ruleVariant = SnakeLudoRuleVariant.CLASSIC_EXACT
        )
        assertEquals(25, ladderOutcome.finalPos)
        assertEquals(SnakeEventType.LADDER, ladderOutcome.eventType)
        assertEquals(1, ladderOutcome.updatedPlayer.laddersClimbed)

        // Land on snake head 27 from 25 rolling 2 -> slides to 5
        val snakeOutcome = com.example.engine.SnakeLudoEngine.resolveMove(
            player = ladderOutcome.updatedPlayer,
            diceRoll = 2,
            ruleVariant = SnakeLudoRuleVariant.CLASSIC_EXACT
        )
        assertEquals(5, snakeOutcome.finalPos)
        assertEquals(SnakeEventType.SNAKE, snakeOutcome.eventType)
        assertEquals(1, snakeOutcome.updatedPlayer.snakesBitten)

        // Overshoot 100 in CLASSIC_EXACT stays put; BOUNCE_100 bounces back
        val nearEnd = player.copy(position = 98)
        val exactStay = com.example.engine.SnakeLudoEngine.resolveMove(nearEnd, 5, SnakeLudoRuleVariant.CLASSIC_EXACT)
        assertEquals(98, exactStay.finalPos)
        assertEquals(SnakeEventType.OVERSHOOT, exactStay.eventType)
        assertFalse(exactStay.isWin)

        val bounce = com.example.engine.SnakeLudoEngine.resolveMove(nearEnd, 5, SnakeLudoRuleVariant.BOUNCE_100)
        assertEquals(97, bounce.finalPos) // 98 + 5 = 103 -> 100 - 3 = 97

        // Exact roll onto 100 wins!
        val win = com.example.engine.SnakeLudoEngine.resolveMove(nearEnd, 2, SnakeLudoRuleVariant.CLASSIC_EXACT)
        assertEquals(100, win.finalPos)
        assertTrue(win.isWin)
        assertEquals(SnakeEventType.WIN, win.eventType)
    }

    @Test
    fun testTeamModeNoFriendlyFireAndTeamVictory() {
        // Blue start = 39; step 15 -> track pos (39 + 14) % 52 = 1
        // Green start = 13; step 39 -> track pos (13 + 38) % 52 = 51; rolling 2 lands on track pos 1!
        val blueToken = Token(id = 0, color = PlayerColor.BLUE, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 15)
        val bluePlayer = Player("p1", "Blue", 1, PlayerColor.BLUE, tokens = listOf(blueToken), teamId = 1)

        val greenToken = Token(id = 0, color = PlayerColor.GREEN, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 39)
        val greenTeammate = Player("p2", "Green", 2, PlayerColor.GREEN, tokens = listOf(greenToken), teamId = 1)

        // Opponent Red at track pos 1 -> Red start = 0; step 2 -> track pos 1
        val redToken = Token(id = 0, color = PlayerColor.RED, tokenIndex = 0, state = TokenState.ON_TRACK, stepCount = 2)
        val redOpponent = Player("p3", "Red", 3, PlayerColor.RED, tokens = listOf(redToken), teamId = 2)

        // 1. Teammates (Blue + Green both Team 1) share track pos 1 safely without friendly capture; opponent Red IS captured!
        val outcome = LudoEngine.executeMove(
            players = listOf(bluePlayer, greenTeammate, redOpponent),
            activePlayerIndex = 1,
            tokenId = 0,
            diceValue = 2
        )
        assertEquals(1, outcome.capturedTokens.size)
        assertEquals(PlayerColor.RED, outcome.capturedTokens.first().color)
        assertEquals(TokenState.ON_TRACK, outcome.updatedPlayers[0].tokens.first().state)
        assertEquals(TokenState.IN_BASE, outcome.updatedPlayers[2].tokens.first().state)

        // 2. Team Victory requires ALL teammates in that teamId to finish
        val finishedTokens = (0..3).map { Token(it, PlayerColor.BLUE, it, TokenState.FINISHED, 56) }
        val partialWinTeam = listOf(
            bluePlayer.copy(tokens = finishedTokens),
            greenTeammate // not finished yet
        )
        assertFalse(LudoEngine.isTeamVictory(partialWinTeam, partialWinTeam[0], GameVariant.CLASSIC))

        val fullWinTeam = listOf(
            bluePlayer.copy(tokens = finishedTokens),
            greenTeammate.copy(tokens = (0..3).map { Token(it, PlayerColor.GREEN, it, TokenState.FINISHED, 56) })
        )
        assertTrue(LudoEngine.isTeamVictory(fullWinTeam, fullWinTeam[0], GameVariant.CLASSIC))
    }
}

