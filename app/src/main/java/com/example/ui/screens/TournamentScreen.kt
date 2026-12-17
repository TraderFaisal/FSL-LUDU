package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppStrings
import com.example.model.TournamentItem
import com.example.ui.components.GamingButton
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VectorCoinIcon
import com.example.ui.theme.*

@Composable
fun TournamentScreen(
    tournaments: List<TournamentItem>,
    onJoinTournament: (TournamentItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .testTag("tournament_screen")
    ) {
        // High Density Header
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
                text = strings.tournament,
                color = TextWhite,
                fontSize = 20.sp,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(tournaments) { idx, tourney ->
                StaggeredEntrance(index = idx) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceCard)
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    text = tourney.title,
                                    color = TextWhite,
                                    fontSize = 15.sp,
                                    fontFamily = TitleFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${tourney.type} • Starts in ${tourney.startsInMinutes}m",
                                    color = AccentBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF0F172A))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "Trophy",
                                    tint = CoinGold,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0F172A))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(text = "ENTRY FEE", color = TextMuted, fontSize = 10.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    VectorCoinIcon(size = 13.dp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = "${tourney.entryFee}", color = CoinGold, fontSize = 13.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column {
                                Text(text = "PRIZE POOL", color = TextMuted, fontSize = 10.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    VectorCoinIcon(size = 13.dp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = "${tourney.prizePool}", color = CoinGold, fontSize = 13.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Black)
                                }
                            }
                            Column {
                                Text(text = "PLAYERS", color = TextMuted, fontSize = 10.sp)
                                Text(text = "${tourney.registeredPlayers}/${tourney.maxPlayers}", color = TextWhite, fontSize = 13.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        GamingButton(
                            text = "REGISTER & PLAY",
                            icon = "TROPHY",
                            onClick = { onJoinTournament(tourney) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "tournament_register_btn_${tourney.id}"
                        )
                    }
                }
            }
        }
    }
}
