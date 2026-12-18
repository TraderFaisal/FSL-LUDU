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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MatchRecordEntity
import com.example.model.UserProfile
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VectorCoinIcon
import com.example.ui.components.VectorDiceMiniIcon
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MatchHistoryScreen(
    userProfile: UserProfile,
    matches: List<MatchRecordEntity>,
    isGuestMode: Boolean = false,
    guestHistoryLimit: Int = 10,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM • hh:mm a", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .testTag("match_history_screen")
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    .clickable { onBack() }
                    .testTag("history_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TextWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedSemanticIcon(iconKey = "HISTORY", tint = PrimaryGold, size = 19.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Match History & Logs",
                        color = TextWhite,
                        fontSize = 19.sp,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = if (isGuestMode) {
                        "Guest Mode • Last $guestHistoryLimit Local Matches"
                    } else {
                        "Career Record • ${userProfile.winRate}% Win Rate"
                    },
                    color = if (isGuestMode) PrimaryGold else SecondaryNeon,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Career Summary Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HistorySummaryChip("PLAYED", "${userProfile.totalMatches}", "GAME", AccentBlue, Modifier.weight(1f))
            HistorySummaryChip("WINS", "${userProfile.wins}", "TROPHY", PrimaryGold, Modifier.weight(1f))
            HistorySummaryChip("STREAK", "${userProfile.longestStreak}", "FIRE", LudoOrange, Modifier.weight(1f))
            HistorySummaryChip("CAPTURES", "${userProfile.tokensCaptured}", "SWORD", AccentRose, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "RECENT MATCHES (${matches.size})",
            color = TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (matches.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                    .padding(24.dp)
            ) {
                VectorDiceMiniIcon(size = 48.dp, tint = PrimaryGold)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "No Completed Matches Yet",
                    color = TextWhite,
                    fontSize = 16.sp,
                    fontFamily = TitleFontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Finish a match in Classic, Quick Blitz, Master, or Power Arena to see detailed match analytics here!",
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                itemsIndexed(matches, key = { _, record -> record.id }) { idx, record ->
                    val won = record.rank == 1
                    StaggeredEntrance(index = idx) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceCard)
                                .border(
                                    1.dp,
                                    if (won) AccentEmerald.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.07f),
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (won) AccentEmerald.copy(alpha = 0.2f) else SurfaceDark)
                                ) {
                                    AnimatedSemanticIcon(
                                        iconKey = if (won) "TROPHY" else "GAME",
                                        tint = if (won) PrimaryGold else TextMuted,
                                        size = 24.dp
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (won) "VICTORY • 1st Place" else "Rank #${record.rank}",
                                        color = if (won) AccentEmerald else TextWhite,
                                        fontSize = 14.sp,
                                        fontFamily = TitleFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = record.mode,
                                        color = TextMuted,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = dateFormat.format(Date(record.timestamp)),
                                        color = TextMuted.copy(alpha = 0.75f),
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "+${record.coinsEarned}",
                                        color = CoinGold,
                                        fontSize = 12.sp,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    VectorCoinIcon(size = 12.dp)
                                }
                                Text(
                                    text = "+${record.xpEarned} XP",
                                    color = SecondaryNeon,
                                    fontSize = 11.sp,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${record.tokensCaptured} captures",
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySummaryChip(
    label: String,
    value: String,
    iconKey: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 4.dp)
    ) {
        AnimatedSemanticIcon(iconKey = iconKey, tint = tint, size = 18.dp)
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = value, color = TextWhite, fontSize = 15.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.ExtraBold)
        Text(text = label, color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}
