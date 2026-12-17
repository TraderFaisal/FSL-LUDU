package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppStrings
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.LudoViewModel

@Composable
fun LudoGameScreen(
    viewModel: LudoViewModel,
    onGameOver: () -> Unit,
    onOpenBoardStudio: () -> Unit = {},
    onOpenDiceStudio: () -> Unit = {},
    onOpenAiCoach: () -> Unit = {},
    onExitGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gameState by viewModel.gameState.collectAsState()
    val userProfile by viewModel.repository.userProfile.collectAsState()
    val unlockedBoards by viewModel.repository.unlockedBoards.collectAsState()
    val powerUps by viewModel.repository.powerUps.collectAsState()
    val strings = LocalAppStrings.current

    var showChatDialog by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var showBoardSwitcher by remember { mutableStateOf(false) }
    var showMatchStats by remember { mutableStateOf(false) }
    var showHowToPlay by remember { mutableStateOf(false) }

    var isSoundOn by remember { mutableStateOf(viewModel.soundManager.isSoundEnabled) }

    LaunchedEffect(gameState.isGameOver) {
        if (gameState.isGameOver) {
            onGameOver()
        }
    }

    val currentPlayer = gameState.currentPlayer
    val players = gameState.players
    val isSixBoard = gameState.isSixPlayerBoard

    val isHumanTurn = currentPlayer != null && !currentPlayer.isAI && !gameState.isAutoPilotEnabled
    val canHumanRoll = isHumanTurn &&
        gameState.gamePhase == GamePhase.WAITING_FOR_DICE_ROLL &&
        !gameState.isDiceRolling &&
        gameState.matchStatus == MatchStatus.ACTIVE
    val activeTheme = remember(userProfile.equippedBoardTheme) { BoardThemeCatalog.resolve(userProfile.equippedBoardTheme) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawGameBackdrop(isClassicRef = activeTheme.isReferenceClassic, fallbackTop = activeTheme.frameOuterColor, fallbackBottom = BackgroundDark)
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ludo_game_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
        // 1. Enhanced Top Control Bar (Zero Emojis — Animated Vector Icons)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.2.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                        .clickable { showExitConfirm = true }
                        .testTag("game_exit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = "Exit match",
                        tint = TextWhite,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.2.dp, Color(gameState.variant.badgeColorHex).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    AnimatedSemanticIcon(
                        iconKey = gameState.variant.icon,
                        tint = Color(gameState.variant.badgeColorHex),
                        size = 15.dp,
                        animated = true
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Column {
                        Text(
                            text = buildString {
                                append("${players.size}P ")
                                if (gameState.isTeamMode) append("TEAM ")
                                append(if (isSixBoard) "HEX" else gameState.variant.title.uppercase())
                            },
                            color = Color(gameState.variant.badgeColorHex),
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = buildString {
                                append("T${gameState.turnCount} • ")
                                append(if (gameState.roomId.isNotBlank()) gameState.roomId.take(12) else gameState.roomCode)
                                if (gameState.stakeCoins > 0) append(" • POT ${gameState.stakeCoins * players.size}")
                            },
                            color = Color(0xFFE2E8F0),
                            fontFamily = MonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Quick Utility Tools
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                TopToolIcon(
                    vector = Icons.Rounded.Undo,
                    label = "Undo",
                    isActive = gameState.canUndoLastMove,
                    enabled = gameState.canUndoLastMove && !gameState.isDiceRolling,
                    modifier = Modifier.testTag("in_game_undo_button")
                ) { viewModel.undoLastMove() }

                TopToolIcon(
                    vector = if (gameState.isFastDiceMode) Icons.Rounded.Bolt else Icons.Rounded.Speed,
                    label = "Speed",
                    isActive = gameState.isFastDiceMode,
                    modifier = Modifier.testTag("in_game_speed_toggle")
                ) { viewModel.toggleFastDiceSpeed() }

                TopToolIcon(
                    vector = Icons.Rounded.Palette,
                    label = "Boards",
                    modifier = Modifier.testTag("in_game_board_switch")
                ) { showBoardSwitcher = true }

                TopToolIcon(
                    vector = Icons.Rounded.Casino,
                    label = "Dice FX",
                    modifier = Modifier.testTag("in_game_dice_studio")
                ) { onOpenDiceStudio() }

                TopToolIcon(
                    vector = if (gameState.isAutoPilotEnabled) Icons.Rounded.SmartToy else Icons.Rounded.SportsEsports,
                    label = "Auto",
                    isActive = gameState.isAutoPilotEnabled,
                    modifier = Modifier.testTag("in_game_autopilot_toggle")
                ) { viewModel.toggleAutoPilot() }

                TopToolIcon(
                    vector = Icons.Rounded.Leaderboard,
                    label = "Log",
                    modifier = Modifier.testTag("in_game_stats_button")
                ) { showMatchStats = true }

                TopToolIcon(
                    vector = if (isSoundOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    label = "Sound",
                    isActive = !isSoundOn,
                    modifier = Modifier.testTag("in_game_sound_toggle")
                ) {
                    isSoundOn = !isSoundOn
                    viewModel.soundManager.isSoundEnabled = isSoundOn
                }

                TopToolIcon(
                    vector = Icons.Rounded.HelpOutline,
                    label = "Rules",
                    modifier = Modifier.testTag("in_game_rules_button")
                ) { showHowToPlay = true }

                TopToolIcon(
                    vector = Icons.Rounded.ChatBubbleOutline,
                    label = "Chat",
                    modifier = Modifier.testTag("in_game_chat_button")
                ) { showChatDialog = true }

                TopToolIcon(
                    vector = Icons.Rounded.AutoAwesome,
                    label = "AI",
                    modifier = Modifier.testTag("in_game_ai_coach")
                ) { onOpenAiCoach() }
            }
        }

        if (gameState.matchEnvironment == MatchEnvironment.PRIVATE_TESTING) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(AccentPurple.copy(alpha = 0.25f))
                    .border(1.dp, AccentPurple.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
                    .testTag("private_sandbox_banner")
            ) {
                Icon(Icons.Rounded.Science, contentDescription = null, tint = Color(0xFFD8B4FE), modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "PRIVATE TEST SANDBOX — ISOLATED FROM PUBLIC MATCHES",
                    color = Color(0xFFE9D5FF),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        if (gameState.isTeamMode) {
            TeamScoreboardBanner(
                players = players,
                tokensPerPlayer = if (gameState.variant == GameVariant.QUICK_BLITZ) 2 else 4,
                activeTeamId = currentPlayer?.teamId
            )
        }

        if (isSixBoard) {
            // 2. Top Players Row for 5-6P Hex Board
            val topColors = listOf(PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                topColors.forEach { c ->
                    val p = players.firstOrNull { it.color == c }
                    if (p != null) {
                        val isTurn = currentPlayer?.id == p.id
                        PlayerSeatWithDice(
                            player = p,
                            isCurrentTurn = isTurn,
                            isDiceRolling = gameState.isDiceRolling,
                            canRoll = canHumanRoll && isTurn,
                            turnTimeRemaining = gameState.turnTimerSeconds,
                            maxTurnTime = gameState.turnTimerMax,
                            recentReaction = gameState.recentReaction,
                            diceSkinName = userProfile.equippedDiceSkin,
                            diceColorName = userProfile.equippedDiceColor,
                            diceAnimName = userProfile.equippedDiceAnim,
                            isDoubleActive = gameState.isDoubleStepActive,
                            diceOnRight = true,
                            compact = true,
                            onRollClicked = { viewModel.rollDice() },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // 3. Action Banner + Smart Move Hint Strip
            ActionHintStrip(
                gameState = gameState,
                isHumanTurn = isHumanTurn,
                onSelectToken = { viewModel.selectTokenToMove(it) }
            )

            // 4. Hex Board
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .align(Alignment.CenterHorizontally)
            ) {
                LudoBoardCanvas(
                    players = players,
                    currentTurnPlayerColor = currentPlayer?.color,
                    selectableTokenIds = gameState.selectableTokenIds,
                    onTokenSelected = { tokenId -> viewModel.selectTokenToMove(tokenId) },
                    boardThemeName = userProfile.equippedBoardTheme,
                    tokenSkinName = userProfile.equippedTokenSkin,
                    movePreviews = if (isHumanTurn) gameState.movePreviews else emptyMap()
                )
            }

            // 5. Bottom Players Row for 5-6P Hex Board
            val bottomColors = listOf(PlayerColor.ORANGE, PlayerColor.PURPLE, PlayerColor.BLUE)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomColors.forEach { c ->
                    val p = players.firstOrNull { it.color == c }
                    if (p != null) {
                        val isTurn = currentPlayer?.id == p.id
                        PlayerSeatWithDice(
                            player = p,
                            isCurrentTurn = isTurn,
                            isDiceRolling = gameState.isDiceRolling,
                            canRoll = canHumanRoll && isTurn,
                            turnTimeRemaining = gameState.turnTimerSeconds,
                            maxTurnTime = gameState.turnTimerMax,
                            recentReaction = gameState.recentReaction,
                            diceSkinName = userProfile.equippedDiceSkin,
                            diceColorName = userProfile.equippedDiceColor,
                            diceAnimName = userProfile.equippedDiceAnim,
                            isDoubleActive = gameState.isDoubleStepActive,
                            diceOnRight = true,
                            compact = true,
                            onRollClicked = { viewModel.rollDice() },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            // Classic Reference 2-4P Arena: Action banner above, then Top Docks + Board + Bottom Docks tightly paired!
            ActionHintStrip(
                gameState = gameState,
                isHumanTurn = isHumanTurn,
                onSelectToken = { viewModel.selectTokenToMove(it) }
            )

            val topLeftPlayer = players.firstOrNull { it.color == PlayerColor.RED }
            val topRightPlayer = players.firstOrNull { it.color == PlayerColor.GREEN }
            val bottomLeftPlayer = players.firstOrNull { it.color == PlayerColor.BLUE }
            val bottomRightPlayer = players.firstOrNull { it.color == PlayerColor.YELLOW }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .align(Alignment.CenterHorizontally)
            ) {
                // Top Player Docks (Top-Left Red & Top-Right Green) directly above board corners
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val topLeftTurn = topLeftPlayer != null && currentPlayer?.id == topLeftPlayer.id
                    ReferenceCornerDockCard(
                        seatColor = PlayerColor.RED,
                        player = topLeftPlayer,
                        isCurrentTurn = topLeftTurn,
                        isDiceRolling = gameState.isDiceRolling,
                        canRoll = canHumanRoll && topLeftTurn,
                        turnTimeRemaining = gameState.turnTimerSeconds,
                        maxTurnTime = gameState.turnTimerMax,
                        recentReaction = gameState.recentReaction,
                        boardThemeName = userProfile.equippedBoardTheme,
                        tokenSkinName = userProfile.equippedTokenSkin,
                        diceSkinName = userProfile.equippedDiceSkin,
                        diceColorName = userProfile.equippedDiceColor,
                        diceAnimName = userProfile.equippedDiceAnim,
                        isDoubleActive = gameState.isDoubleStepActive,
                        isLeftDock = true,
                        onRollClicked = { viewModel.rollDice() },
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    val topRightTurn = topRightPlayer != null && currentPlayer?.id == topRightPlayer.id
                    ReferenceCornerDockCard(
                        seatColor = PlayerColor.GREEN,
                        player = topRightPlayer,
                        isCurrentTurn = topRightTurn,
                        isDiceRolling = gameState.isDiceRolling,
                        canRoll = canHumanRoll && topRightTurn,
                        turnTimeRemaining = gameState.turnTimerSeconds,
                        maxTurnTime = gameState.turnTimerMax,
                        recentReaction = gameState.recentReaction,
                        boardThemeName = userProfile.equippedBoardTheme,
                        tokenSkinName = userProfile.equippedTokenSkin,
                        diceSkinName = userProfile.equippedDiceSkin,
                        diceColorName = userProfile.equippedDiceColor,
                        diceAnimName = userProfile.equippedDiceAnim,
                        isDoubleActive = gameState.isDoubleStepActive,
                        isLeftDock = false,
                        onRollClicked = { viewModel.rollDice() },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Center Square Ludo Board
                LudoBoardCanvas(
                    players = players,
                    currentTurnPlayerColor = currentPlayer?.color,
                    selectableTokenIds = gameState.selectableTokenIds,
                    onTokenSelected = { tokenId -> viewModel.selectTokenToMove(tokenId) },
                    boardThemeName = userProfile.equippedBoardTheme,
                    tokenSkinName = userProfile.equippedTokenSkin,
                    movePreviews = if (isHumanTurn) gameState.movePreviews else emptyMap()
                )

                // Bottom Player Docks (Bottom-Left Blue & Bottom-Right Yellow) directly below board corners
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val bottomLeftTurn = bottomLeftPlayer != null && currentPlayer?.id == bottomLeftPlayer.id
                    ReferenceCornerDockCard(
                        seatColor = PlayerColor.BLUE,
                        player = bottomLeftPlayer,
                        isCurrentTurn = bottomLeftTurn,
                        isDiceRolling = gameState.isDiceRolling,
                        canRoll = canHumanRoll && bottomLeftTurn,
                        turnTimeRemaining = gameState.turnTimerSeconds,
                        maxTurnTime = gameState.turnTimerMax,
                        recentReaction = gameState.recentReaction,
                        boardThemeName = userProfile.equippedBoardTheme,
                        tokenSkinName = userProfile.equippedTokenSkin,
                        diceSkinName = userProfile.equippedDiceSkin,
                        diceColorName = userProfile.equippedDiceColor,
                        diceAnimName = userProfile.equippedDiceAnim,
                        isDoubleActive = gameState.isDoubleStepActive,
                        isLeftDock = true,
                        onRollClicked = { viewModel.rollDice() },
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    val bottomRightTurn = bottomRightPlayer != null && currentPlayer?.id == bottomRightPlayer.id
                    ReferenceCornerDockCard(
                        seatColor = PlayerColor.YELLOW,
                        player = bottomRightPlayer,
                        isCurrentTurn = bottomRightTurn,
                        isDiceRolling = gameState.isDiceRolling,
                        canRoll = canHumanRoll && bottomRightTurn,
                        turnTimeRemaining = gameState.turnTimerSeconds,
                        maxTurnTime = gameState.turnTimerMax,
                        recentReaction = gameState.recentReaction,
                        boardThemeName = userProfile.equippedBoardTheme,
                        tokenSkinName = userProfile.equippedTokenSkin,
                        diceSkinName = userProfile.equippedDiceSkin,
                        diceColorName = userProfile.equippedDiceColor,
                        diceAnimName = userProfile.equippedDiceAnim,
                        isDoubleActive = gameState.isDoubleStepActive,
                        isLeftDock = false,
                        onRollClicked = { viewModel.rollDice() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 6. Sleek Bottom Turn HUD + Tactical Power-Ups Dock (Now that every player has their own dice!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceCard)
                .border(
                    1.dp,
                    (currentPlayer?.color?.primaryColor ?: Color.White).copy(alpha = 0.35f),
                    RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text(
                    text = when {
                        gameState.isAutoPilotEnabled -> "AUTO-PILOT ACTIVE"
                        isHumanTurn && (gameState.mode == GameMode.PASS_AND_PLAY || gameState.mode == GameMode.TEAM_UP) ->
                            "${currentPlayer?.name?.uppercase()}'S TURN (${currentPlayer?.color?.title})"
                        isHumanTurn -> strings.yourTurn.uppercase()
                        else -> "${currentPlayer?.name ?: "AI"}'s Turn"
                    },
                    color = if (isHumanTurn) (currentPlayer?.color?.primaryColor ?: CoinGold) else TextWhite,
                    fontFamily = DisplayFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.ui.text.TextStyle(shadow = CrispUiTextShadow)
                )

                Text(
                    text = when {
                        gameState.isShieldSelectionActive -> "Tap a track token to Shield it"
                        canHumanRoll -> "Tap ${currentPlayer?.name}'s dice to roll!"
                        gameState.gamePhase == GamePhase.WAITING_FOR_TOKEN_SELECTION && isHumanTurn -> "Select a highlighted token"
                        else -> strings.waitingForOpponent
                    },
                    color = Color(0xFFE2E8F0),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                PowerUpChip(
                    vector = Icons.Rounded.Autorenew,
                    label = "Reroll",
                    count = powerUps.rerolls,
                    enabled = isHumanTurn && gameState.gamePhase == GamePhase.WAITING_FOR_TOKEN_SELECTION && powerUps.rerolls > 0,
                    isHighlighted = false,
                    testTag = "powerup_reroll"
                ) { viewModel.activateRerollPowerUp() }

                PowerUpChip(
                    vector = Icons.Rounded.Shield,
                    label = "Shield",
                    count = powerUps.shields,
                    enabled = isHumanTurn && powerUps.shields > 0,
                    isHighlighted = gameState.isShieldSelectionActive,
                    testTag = "powerup_shield"
                ) { viewModel.toggleShieldSelectionMode() }

                PowerUpChip(
                    vector = Icons.Rounded.Bolt,
                    label = "2x",
                    count = powerUps.doubleSteps,
                    enabled = isHumanTurn && gameState.gamePhase == GamePhase.WAITING_FOR_DICE_ROLL && !gameState.isDoubleStepActive && powerUps.doubleSteps > 0,
                    isHighlighted = gameState.isDoubleStepActive,
                    testTag = "powerup_double"
                ) { viewModel.activateDoubleStepPowerUp() }
            }
        }
        }

        // Admin Pause Barrier Overlay
        if (gameState.matchStatus == MatchStatus.PAUSED && !gameState.isGameOver) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.76f))
                    .clickable(enabled = false) {}
                    .testTag("match_paused_overlay")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceCard)
                        .border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(18.dp))
                        .padding(22.dp)
                ) {
                    Icon(Icons.Rounded.PauseCircle, contentDescription = "Match Paused", tint = Color(0xFFF59E0B), modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("MATCH PAUSED BY ADMIN", color = Color(0xFFF59E0B), fontFamily = DisplayFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Gameplay and turn timer are frozen until resumed by an administrator.", color = TextMuted, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(onClick = { showExitConfirm = true }) {
                        Text("Leave Match", color = TextWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (gameState.matchStatus == MatchStatus.CANCELLED && !gameState.isGameOver) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = SurfaceCard,
            title = { Text("MATCH CANCELLED", color = LudoRed, fontFamily = DisplayFontFamily, fontWeight = FontWeight.Black) },
            text = { Text(gameState.lastActionBanner ?: "This match was cancelled by an administrator.", color = TextWhite, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = onExitGame,
                    colors = ButtonDefaults.buttonColors(containerColor = LudoRed)
                ) {
                    Text("Return Home", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showChatDialog) {
        QuickChatDialog(
            onDismiss = { showChatDialog = false },
            onReactionSelected = { msg, iconKey -> viewModel.sendQuickReaction(msg, iconKey) }
        )
    }

    if (showBoardSwitcher) {
        QuickBoardSwitcherDialog(
            equippedBoardName = userProfile.equippedBoardTheme,
            unlockedBoards = unlockedBoards,
            isVip = userProfile.isVip,
            onSelectBoard = { theme -> viewModel.repository.equipBoardByName(theme.name) },
            onOpenFullStudio = onOpenBoardStudio,
            onDismiss = { showBoardSwitcher = false }
        )
    }

    if (showMatchStats) {
        MatchStatsAndLogDialog(
            gameState = gameState,
            onDismiss = { showMatchStats = false }
        )
    }

    if (showHowToPlay) {
        HowToPlayGuideDialog(onDismiss = { showHowToPlay = false })
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = SurfaceCard,
            title = { Text("Leave Match?", color = TextWhite, fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to quit the current Ludo game?", color = TextMuted) },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onExitGame()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LudoRed)
                ) {
                    Text("Leave", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Stay", color = PrimaryGold)
                }
            }
        )
    }
}

@Composable
private fun TopToolIcon(
    vector: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (isActive) AccentBlue.copy(alpha = 0.35f) else SurfaceCard.copy(alpha = if (enabled) 1f else 0.4f))
            .border(
                1.dp,
                if (isActive) SecondaryNeon else Color.White.copy(alpha = if (enabled) 0.14f else 0.04f),
                RoundedCornerShape(9.dp)
            )
            .clickable(enabled = enabled) { onClick() }
    ) {
        Icon(
            imageVector = vector,
            contentDescription = label,
            tint = when {
                !enabled -> Color.Gray
                isActive -> SecondaryNeon
                else -> TextWhite
            },
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun TeamScoreboardBanner(
    players: List<Player>,
    tokensPerPlayer: Int,
    activeTeamId: Int?
) {
    val teamAlphaPlayers = players.filter { it.teamId == 1 }
    val teamBravoPlayers = players.filter { it.teamId == 2 }
    val alphaDone = teamAlphaPlayers.sumOf { it.finishedTokensCount.coerceAtMost(tokensPerPlayer) }
    val alphaTarget = (teamAlphaPlayers.size * tokensPerPlayer).coerceAtLeast(1)
    val bravoDone = teamBravoPlayers.sumOf { it.finishedTokensCount.coerceAtMost(tokensPerPlayer) }
    val bravoTarget = (teamBravoPlayers.size * tokensPerPlayer).coerceAtLeast(1)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF071B3D).copy(alpha = 0.92f))
            .border(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag("team_scoreboard_banner")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "TEAM A: $alphaDone/$alphaTarget",
                color = if (activeTeamId == 1) Color(0xFF7DD3FC) else Color.White,
                fontFamily = DisplayFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                style = androidx.compose.ui.text.TextStyle(shadow = CrispUiTextShadow)
            )
        }

        Text(
            text = "VS",
            color = PrimaryGold,
            fontFamily = DisplayFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            style = androidx.compose.ui.text.TextStyle(shadow = CrispUiTextShadow)
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "TEAM B: $bravoDone/$bravoTarget",
                color = if (activeTeamId == 2) Color(0xFFFDA4AF) else Color.White,
                fontFamily = DisplayFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                style = androidx.compose.ui.text.TextStyle(shadow = CrispUiTextShadow)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = Color(0xFFFB7185),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun PowerUpChip(
    vector: ImageVector,
    label: String,
    count: Int,
    enabled: Boolean,
    isHighlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = when {
        isHighlighted -> AccentPurple.copy(alpha = 0.35f)
        enabled -> SurfaceDark
        else -> SurfaceDark.copy(alpha = 0.45f)
    }
    val borderCol = when {
        isHighlighted -> SecondaryNeon
        enabled -> PrimaryGold.copy(alpha = 0.45f)
        else -> Color.White.copy(alpha = 0.06f)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = vector,
            contentDescription = label,
            tint = if (enabled || isHighlighted) PrimaryGold else TextMuted.copy(alpha = 0.4f),
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = "$label($count)",
            color = if (enabled || isHighlighted) TextWhite else TextMuted.copy(alpha = 0.5f),
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ActionHintStrip(
    gameState: GameState,
    isHumanTurn: Boolean,
    onSelectToken: (Int) -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 24.dp)
    ) {
        if (gameState.movePreviews.isNotEmpty() && isHumanTurn) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                gameState.movePreviews.values.forEach { preview ->
                    val (hintIcon, tagText) = when {
                        preview.willCapture -> Icons.Rounded.FlashOn to "#${preview.tokenId + 1} CAPTURE"
                        preview.willFinish -> Icons.Rounded.EmojiEvents to "#${preview.tokenId + 1} HOME!"
                        preview.willUnlock -> Icons.Rounded.RocketLaunch to "#${preview.tokenId + 1} UNLOCK"
                        preview.willReachSafe -> Icons.Rounded.Shield to "#${preview.tokenId + 1} SAFE"
                        else -> Icons.Rounded.RadioButtonChecked to "MOVE #${preview.tokenId + 1}"
                    }
                    val pillColor = when {
                        preview.willCapture -> LudoRed
                        preview.willFinish -> CoinGold
                        preview.willReachSafe -> AccentEmerald
                        else -> SecondaryNeon
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pillColor.copy(alpha = 0.28f))
                            .border(1.dp, pillColor.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                            .clickable { onSelectToken(preview.tokenId) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = hintIcon,
                            contentDescription = null,
                            tint = pillColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = tagText,
                            color = TextWhite,
                            fontFamily = TitleFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        } else {
            AnimatedVisibility(
                visible = gameState.lastActionBanner != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    text = gameState.lastActionBanner ?: "",
                    color = PrimaryGold,
                    fontFamily = TitleFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = androidx.compose.ui.text.TextStyle(shadow = CrispUiTextShadow),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A1D3D).copy(alpha = 0.9f))
                        .border(1.2.dp, PrimaryGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private fun DrawScope.drawGameBackdrop(
    isClassicRef: Boolean,
    fallbackTop: Color,
    fallbackBottom: Color
) {
    if (isClassicRef) {
        // Signature royal ocean-blue gradient + diagonal mosaic dice/star tiles matching the reference screenshot
        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    Color(0xFF0C2E5D),
                    Color(0xFF164D92),
                    Color(0xFF12417D),
                    Color(0xFF0A244B)
                )
            ),
            size = size
        )
        val tile = 132f
        val cols = (size.width / tile).toInt() + 4
        val rows = (size.height / tile).toInt() + 4
        withTransform({
            rotate(degrees = -28f, pivot = Offset(size.width / 2f, size.height / 2f))
        }) {
            for (r in -2..rows) {
                for (c in -2..cols) {
                    val x = c * tile
                    val y = r * tile
                    val checker = ((r + c) and 1) == 0
                    val cardColor = if (checker) Color(0xFF38BDF8).copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.14f)
                    drawRoundRect(
                        color = cardColor,
                        topLeft = Offset(x + 8f, y + 8f),
                        size = Size(tile - 16f, tile - 16f),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    // Faint 4-pip dice motif on alternate tiles
                    if (checker) {
                        val pipCol = Color(0xFF061630).copy(alpha = 0.22f)
                        val p1 = tile * 0.34f
                        val p2 = tile * 0.66f
                        val pr = tile * 0.08f
                        drawCircle(pipCol, radius = pr, center = Offset(x + p1, y + p1))
                        drawCircle(pipCol, radius = pr, center = Offset(x + p2, y + p1))
                        drawCircle(pipCol, radius = pr, center = Offset(x + p1, y + p2))
                        drawCircle(pipCol, radius = pr, center = Offset(x + p2, y + p2))
                    } else {
                        drawOutlinedFivePointStar(
                            center = Offset(x + tile / 2f, y + tile / 2f),
                            radius = tile * 0.16f,
                            strokeColor = Color.White.copy(alpha = 0.08f),
                            strokeWidth = 2f
                        )
                    }
                }
            }
        }
    } else {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(fallbackTop.copy(alpha = 0.75f), fallbackBottom)
            ),
            size = size
        )
    }
}

