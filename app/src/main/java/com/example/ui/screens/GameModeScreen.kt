package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppStrings
import com.example.model.*
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.CrispUiTextShadow
import com.example.ui.components.GamingButton
import com.example.ui.components.HowToPlayGuideDialog
import com.example.ui.components.VectorCoinIcon
import com.example.ui.theme.*

@Composable
fun GameModeScreen(
    initialMode: String, // "ai", "friends", "pass_play", or "team"
    userCoins: Int = 1000,
    defaultPlayerName: String = "Player 1",
    passPlayControl: PassPlayAdminControl = PassPlayAdminControl(),
    maxPlayersAllowed: Int = 6,
    teamModeEnabled: Boolean = true,
    onStartGame: (
        mode: GameMode,
        playerCount: Int,
        difficulty: AIDifficulty,
        variant: GameVariant,
        preferredColor: PlayerColor,
        seatConfigs: List<SeatConfig>?,
        stakeCoins: Int,
        isTeamMode: Boolean
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val isAI = initialMode == "ai"
    val isPassPlay = initialMode == "pass_play" || initialMode == "friends" || initialMode == "team"
    val effectiveMaxPlayers = maxPlayersAllowed.coerceIn(2, 6)

    var selectedPlayers by remember(effectiveMaxPlayers) { mutableIntStateOf(minOf(4, effectiveMaxPlayers)) }
    var enableTeamMode by remember(teamModeEnabled) { mutableStateOf(teamModeEnabled && initialMode == "team") }
    var selectedDifficulty by remember { mutableStateOf(AIDifficulty.MEDIUM) }
    var selectedVariant by remember { mutableStateOf(GameVariant.CLASSIC) }
    var selectedColor by remember { mutableStateOf(PlayerColor.BLUE) }
    var selectedStake by remember { mutableIntStateOf(0) }
    var showRulesGuide by remember { mutableStateOf(false) }

    // Custom seat configs for 2..6 players in Pass & Play
    val seatNames = remember {
        mutableStateMapOf(
            0 to defaultPlayerName,
            1 to "Player 2",
            2 to "Player 3",
            3 to "Player 4",
            4 to "Player 5",
            5 to "Player 6"
        )
    }
    val seatIsBot = remember {
        mutableStateMapOf(
            0 to false,
            1 to false,
            2 to false,
            3 to false,
            4 to false,
            5 to false
        )
    }
    // Per-seat team assignment (1 = TEAM ALPHA, 2 = TEAM BRAVO)
    val seatTeams = remember {
        mutableStateMapOf<Int, Int>()
    }

    val activeColors = remember(selectedPlayers, selectedColor, isPassPlay) {
        val base = PlayerColor.forPlayerCount(selectedPlayers)
        if (!isPassPlay && base.contains(selectedColor)) {
            listOf(selectedColor) + base.filter { it != selectedColor }
        } else if (!isPassPlay) {
            listOf(selectedColor) + base.filter { it != selectedColor }.take(selectedPlayers - 1)
        } else {
            base
        }
    }

    // Keep default balanced team assignments synced when player count or team toggle changes
    LaunchedEffect(selectedPlayers, enableTeamMode) {
        if (enableTeamMode) {
            if (selectedPlayers != 4 && selectedPlayers != 6) {
                selectedPlayers = if (selectedPlayers >= 5) 6 else 4
            }
            val colors = PlayerColor.forPlayerCount(selectedPlayers)
            colors.forEachIndexed { idx, color ->
                val defaultTeam = if (selectedPlayers == 4) {
                    if (color == PlayerColor.BLUE || color == PlayerColor.GREEN) 1 else 2
                } else {
                    if (idx % 2 == 0) 1 else 2
                }
                seatTeams[idx] = defaultTeam
            }
        }
    }

    val playerCounts = when {
        isPassPlay && enableTeamMode -> listOf(4, 6).filter { it <= effectiveMaxPlayers }.ifEmpty { listOf(effectiveMaxPlayers) }
        isPassPlay -> (2..effectiveMaxPlayers).toList()
        else -> (2..minOf(4, effectiveMaxPlayers)).toList()
    }
    val stakeOptions = listOf(0, 500, 2000, 5000)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A162D), BackgroundDark, Color(0xFF070F1F))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .testTag("game_mode_screen"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            // Top Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceCard)
                            .border(1.2.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                            .clickable { onBack() }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TextWhite,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = when {
                                enableTeamMode -> "TEAM UP PASS & PLAY"
                                initialMode == "pass_play" -> strings.passAndPlay.uppercase()
                                initialMode == "friends" -> strings.playWithFriends.uppercase()
                                else -> strings.playWithAI.uppercase()
                            },
                            color = TextWhite,
                            fontSize = 18.sp,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Black,
                            style = TextStyle(shadow = CrispUiTextShadow)
                        )
                        if (isPassPlay) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AnimatedSemanticIcon(
                                    iconKey = "DICE",
                                    tint = AccentEmerald,
                                    size = 13.dp
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Fair SecureRandom Dice Active",
                                    color = AccentEmerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCard)
                        .border(1.2.dp, PrimaryGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable { showRulesGuide = true }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .testTag("mode_rules_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HelpOutline,
                        contentDescription = "Rules",
                        tint = PrimaryGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "RULES",
                        color = PrimaryGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // Quick Pro Presets + Team Mode Toggle for Pass & Play
            if (isPassPlay && teamModeEnabled) {
                Text(
                    text = "PRO MATCH PRESETS",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 12.dp)
                ) {
                    PresetPill(
                        label = "2v2 TEAM",
                        isActive = enableTeamMode && selectedPlayers == 4,
                        accent = Color(0xFF38BDF8),
                        testTag = "preset_2v2_team"
                    ) {
                        enableTeamMode = true
                        selectedPlayers = 4
                    }
                    PresetPill(
                        label = "3v3 HEX TEAM",
                        isActive = enableTeamMode && selectedPlayers == 6,
                        accent = LudoPurpleLight,
                        testTag = "preset_3v3_team"
                    ) {
                        enableTeamMode = true
                        selectedPlayers = 6
                    }
                    PresetPill(
                        label = "4P SOLO",
                        isActive = !enableTeamMode && selectedPlayers == 4,
                        accent = PrimaryGold,
                        testTag = "preset_4p_solo"
                    ) {
                        enableTeamMode = false
                        selectedPlayers = 4
                    }
                    PresetPill(
                        label = "6P HEX SOLO",
                        isActive = !enableTeamMode && selectedPlayers == 6,
                        accent = AccentEmerald,
                        testTag = "preset_6p_solo"
                    ) {
                        enableTeamMode = false
                        selectedPlayers = 6
                    }
                }

                // Team Mode Switch Card
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (enableTeamMode) {
                                Brush.horizontalGradient(listOf(Color(0xFF0E3A6A), Color(0xFF1E1B4B)))
                            } else {
                                Brush.horizontalGradient(listOf(SurfaceCard, SurfaceCard))
                            }
                        )
                        .border(
                            width = if (enableTeamMode) 1.5.dp else 1.dp,
                            color = if (enableTeamMode) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            enableTeamMode = !enableTeamMode
                            if (enableTeamMode && selectedPlayers != 4 && selectedPlayers != 6) {
                                selectedPlayers = if (selectedPlayers >= 5) 6 else 4
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("team_mode_toggle_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (enableTeamMode) Color(0xFF38BDF8).copy(alpha = 0.24f) else SurfaceDark
                                )
                                .border(
                                    1.2.dp,
                                    if (enableTeamMode) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.14f),
                                    RoundedCornerShape(11.dp)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = "Team Mode",
                                tint = if (enableTeamMode) Color(0xFF38BDF8) else PrimaryGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "TEAM MODE (2v2 / 3v3)",
                                color = TextWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = if (enableTeamMode) {
                                    "Teammates share squares safely — No friendly capture!"
                                } else {
                                    "Partner up across the board in 2v2 or 3v3 teams"
                                },
                                color = if (enableTeamMode) Color(0xFF7DD3FC) else Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 14.sp
                            )
                        }
                    }

                    Switch(
                        checked = enableTeamMode,
                        onCheckedChange = { checked ->
                            enableTeamMode = checked
                            if (checked && selectedPlayers != 4 && selectedPlayers != 6) {
                                selectedPlayers = if (selectedPlayers >= 5) 6 else 4
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF0284C7),
                            uncheckedThumbColor = Color(0xFFCBD5E1),
                            uncheckedTrackColor = SurfaceDark
                        ),
                        modifier = Modifier.testTag("team_mode_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            // 1. Select Number of Players
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (enableTeamMode) "TEAM FORMAT" else "SELECT PLAYERS",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
                if (selectedPlayers >= 5) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Hexagon,
                            contentDescription = null,
                            tint = LudoPurpleLight,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (enableTeamMode) "6-Player 3v3 Hex" else "6-Player Hex Board",
                            color = LudoPurpleLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                playerCounts.forEach { count ->
                    val isSelected = selectedPlayers == count
                    val isHex = count >= 5
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                when {
                                    isSelected && isHex -> LudoPurple
                                    isSelected -> AccentBlue
                                    else -> SurfaceCard
                                }
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedPlayers = count }
                            .padding(vertical = 11.dp)
                            .testTag("player_count_btn_$count")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (enableTeamMode) {
                                    if (count == 4) "2 vs 2" else "3 vs 3"
                                } else "$count",
                                color = Color.White,
                                fontSize = if (enableTeamMode) 16.sp else 18.sp,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = when {
                                    enableTeamMode && isHex -> "6P Hex"
                                    enableTeamMode -> "4P Classic"
                                    isHex -> "Hex P"
                                    else -> "Players"
                                },
                                color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Select Game Variant
            Text(
                text = strings.gameVariant.uppercase(),
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(vertical = 5.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GameVariant.entries.chunked(2).forEach { rowVariants ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowVariants.forEach { variant ->
                            val active = selectedVariant == variant
                            val accent = Color(variant.badgeColorHex)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) accent.copy(alpha = 0.22f) else SurfaceCard)
                                    .border(
                                        width = if (active) 1.6.dp else 1.dp,
                                        color = if (active) accent else Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedVariant = variant }
                                    .padding(11.dp)
                                    .testTag("variant_card_${variant.name.lowercase()}")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AnimatedSemanticIcon(
                                        iconKey = variant.icon,
                                        tint = accent,
                                        size = 18.dp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = variant.title,
                                        color = if (active) accent else TextWhite,
                                        fontSize = 13.sp,
                                        fontFamily = TitleFontFamily,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = variant.subtitle,
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3. Pass & Play Custom Player Seats (Names + Team Swap + Human/Bot Toggle) OR Color Pick (AI)
            if (isPassPlay) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (enableTeamMode) "TEAM ROSTER ($selectedPlayers SEATS)" else "PLAYER SEATS ($selectedPlayers SEATS)",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = if (enableTeamMode) "Tap Team Badge to Swap" else "Tap to mix Humans & Bots",
                        color = SecondaryNeon,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeColors.forEachIndexed { idx, color ->
                        val isBot = seatIsBot[idx] ?: false
                        val nameVal = seatNames[idx] ?: "Player ${idx + 1}"
                        val defaultTeam = if (selectedPlayers == 4) {
                            if (color == PlayerColor.BLUE || color == PlayerColor.GREEN) 1 else 2
                        } else {
                            if (idx % 2 == 0) 1 else 2
                        }
                        val seatTeam = seatTeams[idx] ?: defaultTeam
                        val teamColor = if (seatTeam == 1) Color(0xFF38BDF8) else Color(0xFFFB7185)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceCard)
                                .border(
                                    1.2.dp,
                                    if (enableTeamMode) teamColor.copy(alpha = 0.55f) else color.primaryColor.copy(alpha = 0.45f),
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(color.primaryColor)
                                    .border(1.5.dp, Color.White, CircleShape)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = if (color == PlayerColor.YELLOW) Color.Black else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedTextField(
                                value = nameVal,
                                onValueChange = { updated ->
                                    if (updated.length <= 14) seatNames[idx] = updated
                                },
                                singleLine = true,
                                textStyle = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 13.sp),
                                label = {
                                    Text(
                                        text = "${color.title} Seat",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = TextWhite,
                                    unfocusedTextColor = TextWhite,
                                    focusedBorderColor = color.primaryColor,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                                    focusedLabelColor = color.primaryColor,
                                    unfocusedLabelColor = Color(0xFFCBD5E1)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("seat_name_input_$idx")
                            )

                            if (enableTeamMode) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(teamColor.copy(alpha = 0.22f))
                                        .border(1.2.dp, teamColor, RoundedCornerShape(10.dp))
                                        .clickable {
                                            seatTeams[idx] = if (seatTeam == 1) 2 else 1
                                        }
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                        .testTag("seat_team_toggle_$idx")
                                ) {
                                    Text(
                                        text = if (seatTeam == 1) "T-A" else "T-B",
                                        color = teamColor,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isBot) AccentPurple.copy(alpha = 0.28f) else AccentEmerald.copy(alpha = 0.22f))
                                    .border(
                                        1.2.dp,
                                        if (isBot) AccentPurple else AccentEmerald,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        seatIsBot[idx] = !isBot
                                        if (!isBot && (seatNames[idx]?.startsWith("Player") == true)) {
                                            seatNames[idx] = "Bot ${color.title}"
                                        } else if (isBot && (seatNames[idx]?.startsWith("Bot") == true)) {
                                            seatNames[idx] = "Player ${idx + 1}"
                                        }
                                    }
                                    .padding(horizontal = 9.dp, vertical = 10.dp)
                                    .testTag("seat_bot_toggle_$idx")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isBot) Icons.Rounded.SmartToy else Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = if (isBot) AccentPurple else AccentEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = if (isBot) "Bot" else "Human",
                                        color = if (isBot) AccentPurple else AccentEmerald,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Choose Your Token Color (AI mode)
                Text(
                    text = strings.chooseYourColor.uppercase(),
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )

                val pickableColors = listOf(PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pickableColors.forEach { color ->
                        val active = selectedColor == color
                        val swatch = color.primaryColor
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) swatch.copy(alpha = 0.25f) else SurfaceCard)
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) swatch else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedColor = color }
                                .padding(vertical = 10.dp)
                                .testTag("color_pick_${color.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(1.5.dp, Color.White, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = color.title,
                                color = if (active) Color.White else Color(0xFFCBD5E1),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // 4. Match Stake / Prize Pool Selector
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "MATCH ENTRY STAKE",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
                if (selectedStake > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = PrimaryGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Pool: ${selectedStake * selectedPlayers}",
                            color = PrimaryGold,
                            fontSize = 12.sp,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        VectorCoinIcon(size = 13.dp)
                    }
                } else {
                    Text(
                        text = "Free Friendly Match",
                        color = PrimaryGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stakeOptions.forEach { stake ->
                    val canAfford = stake == 0 || userCoins >= stake
                    val active = selectedStake == stake
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) PrimaryGold.copy(alpha = 0.25f) else SurfaceCard)
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) PrimaryGold else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable(enabled = canAfford) { selectedStake = stake }
                            .padding(vertical = 10.dp)
                            .testTag("stake_btn_$stake")
                    ) {
                        if (stake == 0) {
                            Text(
                                text = "Free",
                                color = if (active) PrimaryGold else TextWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "$stake",
                                    color = when {
                                        !canAfford -> TextMuted.copy(alpha = 0.45f)
                                        active -> PrimaryGold
                                        else -> TextWhite
                                    },
                                    fontSize = 12.sp,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Black
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                VectorCoinIcon(size = 12.dp, animated = active)
                            }
                        }
                    }
                }
            }

            // 5. Select AI Difficulty (if AI mode or any Bot seat is enabled)
            val hasBots = isAI || (0 until selectedPlayers).any { seatIsBot[it] == true }
            if (hasBots) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "BOT DIFFICULTY",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(
                        Triple(AIDifficulty.EASY, strings.easy, LudoGreen),
                        Triple(AIDifficulty.MEDIUM, strings.medium, PrimaryGold),
                        Triple(AIDifficulty.HARD, strings.hard, LudoRed)
                    ).forEach { (diff, label, dotColor) ->
                        val isSelected = selectedDifficulty == diff
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) dotColor.copy(alpha = 0.22f) else SurfaceCard)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) dotColor else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedDifficulty = diff }
                                .padding(vertical = 11.dp)
                                .testTag("ai_diff_btn_${diff.name.lowercase()}")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                        .border(1.5.dp, Color.White, CircleShape)
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = label,
                                    color = if (isSelected) dotColor else TextWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Start Button
        val startCtaLabel = when {
            isPassPlay && enableTeamMode -> "START ${selectedPlayers / 2}v${selectedPlayers / 2} TEAM MATCH"
            isPassPlay -> "START ${selectedPlayers}P PASS & PLAY"
            else -> "START ${selectedVariant.title.uppercase()}"
        }
        GamingButton(
            text = startCtaLabel,
            icon = if (selectedPlayers >= 5) "HEX" else selectedVariant.icon,
            onClick = {
                val mode = when {
                    isAI -> GameMode.PLAY_WITH_AI
                    enableTeamMode -> GameMode.TEAM_UP
                    else -> GameMode.PASS_AND_PLAY
                }
                val seats = if (isPassPlay) {
                    activeColors.mapIndexed { idx, color ->
                        val defaultTeam = if (selectedPlayers == 4) {
                            if (color == PlayerColor.BLUE || color == PlayerColor.GREEN) 1 else 2
                        } else {
                            if (idx % 2 == 0) 1 else 2
                        }
                        SeatConfig(
                            color = color,
                            name = seatNames[idx]?.trim()?.ifBlank { "Player ${idx + 1}" } ?: "Player ${idx + 1}",
                            isAI = seatIsBot[idx] ?: false,
                            avatarId = idx + 1,
                            teamId = if (enableTeamMode) (seatTeams[idx] ?: defaultTeam) else null
                        )
                    }
                } else null
                onStartGame(
                    mode,
                    selectedPlayers,
                    selectedDifficulty,
                    selectedVariant,
                    selectedColor,
                    seats,
                    selectedStake,
                    isPassPlay && enableTeamMode
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            testTag = "start_game_button"
        )
    }

    if (showRulesGuide) {
        HowToPlayGuideDialog(onDismiss = { showRulesGuide = false })
    }
}

@Composable
private fun PresetPill(
    label: String,
    isActive: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isActive) accent.copy(alpha = 0.26f) else SurfaceCard)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = if (isActive) accent else TextWhite,
            fontFamily = DisplayFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black
        )
    }
}
