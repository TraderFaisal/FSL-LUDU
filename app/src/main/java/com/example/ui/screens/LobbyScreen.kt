package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AdSettingRecord
import com.example.model.MonetagPlacement
import com.example.model.Player
import com.example.multiplayer.MultiplayerManager
import com.example.ui.components.GamingButton
import com.example.ui.components.MonetagAdSlotBanner
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VectorCoinIcon
import com.example.ui.components.VectorCrownIcon
import com.example.ui.theme.*

@Composable
fun LobbyScreen(
    multiplayerManager: MultiplayerManager,
    monetagConfig: AdSettingRecord? = null,
    onMonetagTriggered: (MonetagPlacement, Boolean, String?) -> Unit = { _, _, _ -> },
    onStartGame: (List<Player>) -> Unit,
    onLeaveLobby: () -> Unit,
    modifier: Modifier = Modifier
) {
    val roomState by multiplayerManager.roomState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .testTag("lobby_screen"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            // Header with Leave
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onLeaveLobby() }
                        .padding(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Leave",
                        tint = LudoRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "LEAVE",
                        color = LudoRed,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "MULTIPLAYER LOBBY",
                    color = TextWhite,
                    fontSize = 16.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold
                )
            }

            // Room Code Display Banner
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCard)
                    .border(1.5.dp, PrimaryGold, RoundedCornerShape(18.dp))
                    .padding(18.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "SHARE ROOM CODE WITH FRIENDS", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = roomState.roomCode,
                        color = PrimaryGold,
                        fontSize = 32.sp,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 4.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VectorCoinIcon(size = 14.dp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Entry: ${roomState.entryCoins}  |  ",
                            color = SecondaryNeon,
                            fontSize = 12.sp,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = PrimaryGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Prize: ${roomState.entryCoins * roomState.maxPlayers}",
                            color = PrimaryGold,
                            fontSize = 12.sp,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "PLAYERS (${roomState.players.size}/${roomState.maxPlayers})",
                color = TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Player Slots Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                (0 until roomState.maxPlayers).forEach { slotIndex ->
                    val player = roomState.players.getOrNull(slotIndex)

                    StaggeredEntrance(index = slotIndex) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (player != null) SurfaceCard else SurfaceDark)
                                .border(
                                    1.dp,
                                    if (player != null) PrimaryGold.copy(alpha = 0.4f) else SurfaceCardBorder,
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(12.dp)
                        ) {
                            if (player != null) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(player.color.primaryColor.copy(alpha = 0.3f))
                                        .border(1.5.dp, player.color.primaryColor, CircleShape)
                                ) {
                                    VectorCrownIcon(size = 20.dp, tint = PrimaryGold)
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = player.name,
                                        color = TextWhite,
                                        fontSize = 15.sp,
                                        fontFamily = TitleFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Color: ${player.color.title}",
                                        color = player.color.primaryColor,
                                        fontSize = 12.sp
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (player.isReady) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Ready",
                                            tint = LudoGreen,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = if (player.isReady) "READY" else "WAITING...",
                                        color = if (player.isReady) LudoGreen else TextMuted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.05f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = TextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Text(
                                    text = "Waiting for player to join...",
                                    color = TextMuted,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = roomState.statusMessage,
                color = SecondaryNeon,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Host Start Button + Optional Pre-Match Monetag Slot
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (monetagConfig != null) {
                MonetagAdSlotBanner(
                    config = monetagConfig,
                    onTriggered = onMonetagTriggered
                )
            }
            GamingButton(
                text = "START MATCH (${roomState.players.size} Players)",
                icon = "GAME",
                onClick = {
                    onStartGame(roomState.players)
                },
                enabled = roomState.players.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                testTag = "lobby_start_match_btn"
            )
        }
    }
}
