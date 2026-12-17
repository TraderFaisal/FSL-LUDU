package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppStrings
import com.example.model.Player
import com.example.model.PlayerColor
import com.example.model.UserProfile
import com.example.multiplayer.MultiplayerManager
import com.example.ui.components.GamingButton
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VectorCoinIcon
import com.example.ui.components.VectorCrownIcon
import com.example.ui.theme.*

@Composable
fun OnlineMultiplayerScreen(
    userProfile: UserProfile,
    multiplayerManager: MultiplayerManager,
    onRoomCreatedOrJoined: () -> Unit,
    onQuickMatchFound: (List<Player>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var joinCodeInput by remember { mutableStateOf("") }
    var selectedFee by remember { mutableIntStateOf(500) }
    var selectedPlayers by remember { mutableIntStateOf(4) }
    var isSearching by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .testTag("online_multiplayer_screen"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                        .clickable { onBack() }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = strings.onlineMultiplayer,
                    color = TextWhite,
                    fontSize = 20.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold
                )
            }

            StaggeredEntrance(index = 0) {
                // Quick Random Matchmaking
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                            )
                        )
                        .border(1.dp, AccentBlue, RoundedCornerShape(16.dp))
                        .clickable {
                            isSearching = true
                            val hostPlayer = Player(userProfile.id, userProfile.username, userProfile.avatarId, PlayerColor.RED)
                            multiplayerManager.startQuickMatchmaking(hostPlayer) { matched ->
                                onQuickMatchFound(matched)
                            }
                        }
                        .padding(16.dp)
                        .testTag("quick_match_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentBlue.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = AccentBlue,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSearching) "SEARCHING OPPONENTS..." else "QUICK MATCHMAKING",
                                color = AccentBlue,
                                fontSize = 15.sp,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = if (isSearching) "Finding high-rank players..." else "Instant 4-player global multiplayer match",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            StaggeredEntrance(index = 1) {
                // Create Room Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VectorCrownIcon(size = 18.dp, tint = CoinGold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.createRoom,
                            color = CoinGold,
                            fontSize = 15.sp,
                            fontFamily = TitleFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(text = "Select Entry Fee", color = TextMuted, fontSize = 11.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(500, 1000, 2500).forEach { fee ->
                            val isSelected = selectedFee == fee
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) AccentBlue else Color(0xFF0F172A))
                                    .border(
                                        1.dp,
                                        if (isSelected) AccentBlue else Color.White.copy(alpha = 0.06f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { selectedFee = fee }
                                    .padding(vertical = 10.dp)
                            ) {
                                VectorCoinIcon(size = 13.dp, animated = isSelected)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$fee",
                                    color = if (isSelected) Color.White else TextWhite,
                                    fontSize = 12.sp,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    GamingButton(
                        text = "CREATE ROOM (FSL)",
                        icon = "CROWN",
                        onClick = {
                            val host = Player(userProfile.id, userProfile.username, userProfile.avatarId, PlayerColor.RED)
                            multiplayerManager.createRoom(host, selectedPlayers, selectedFee)
                            onRoomCreatedOrJoined()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "create_room_btn"
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            StaggeredEntrance(index = 2) {
                // Join Room Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VpnKey,
                            contentDescription = null,
                            tint = AccentEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.joinRoom,
                            color = AccentEmerald,
                            fontSize = 15.sp,
                            fontFamily = TitleFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = joinCodeInput,
                        onValueChange = { joinCodeInput = it.uppercase() },
                        placeholder = { Text("e.g. FSL123", color = TextMuted, fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite,
                            focusedBorderColor = AccentEmerald,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.1f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_code_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    GamingButton(
                        text = "JOIN BY CODE",
                        icon = "BOLT",
                        onClick = {
                            val joiningP = Player(userProfile.id, userProfile.username, userProfile.avatarId, PlayerColor.YELLOW)
                            multiplayerManager.joinRoom(joinCodeInput, joiningP)
                            onRoomCreatedOrJoined()
                        },
                        gradient = Brush.horizontalGradient(listOf(Color(0xFF10B981), Color(0xFF059669))),
                        textColor = Color.White,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "join_room_btn"
                    )
                }
            }
        }
    }
}
