package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.model.*
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.GamingButton
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VectorCoinIcon
import com.example.ui.components.VectorGemIcon
import com.example.ui.theme.*

@Composable
fun MissionsScreen(
    userProfile: UserProfile,
    missions: List<MissionItem>,
    powerUps: PowerUpInventory,
    onClaimMission: (String) -> Unit,
    onClaimAll: () -> Unit,
    onBuyPowerUp: (PowerUpType) -> Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var statusBanner by remember { mutableStateOf<String?>(null) }
    val readyCount = missions.count { it.isCompleted && !it.isClaimed }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("missions_screen")
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .clickable { onBack() }
                        .testTag("missions_back_button")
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
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            tint = PrimaryGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Quests & Power Armory",
                            color = TextWhite,
                            fontSize = 18.sp,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "Complete quests while playing to earn loot",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                VectorCoinIcon(size = 14.dp)
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${userProfile.coins}",
                    color = CoinGold,
                    fontSize = 12.sp,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (readyCount > 0) {
            Spacer(modifier = Modifier.height(12.dp))
            GamingButton(
                text = "CLAIM ALL READY ($readyCount)",
                icon = "GIFT",
                onClick = {
                    onClaimAll()
                    statusBanner = "Claimed all completed quest rewards!"
                },
                gradient = GoldGradient,
                textColor = TextDark,
                modifier = Modifier.fillMaxWidth(),
                testTag = "claim_all_missions_btn"
            )
        }

        if (statusBanner != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = statusBanner!!,
                color = AccentEmerald,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "ACTIVE MISSIONS",
            color = TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            missions.forEachIndexed { idx, mission ->
                val progress = (mission.currentProgress.toFloat() / mission.targetProgress.toFloat()).coerceIn(0f, 1f)
                StaggeredEntrance(index = idx) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceCard)
                            .border(
                                1.dp,
                                when {
                                    mission.isClaimed -> Color.White.copy(alpha = 0.05f)
                                    mission.isCompleted -> AccentEmerald.copy(alpha = 0.6f)
                                    else -> Color.White.copy(alpha = 0.08f)
                                },
                                RoundedCornerShape(16.dp)
                            )
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SurfaceDark)
                                ) {
                                    AnimatedSemanticIcon(
                                        iconKey = mission.icon,
                                        tint = if (mission.isCompleted) AccentEmerald else PrimaryGold,
                                        size = 22.dp
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = mission.title,
                                            color = TextWhite,
                                            fontSize = 14.sp,
                                            fontFamily = TitleFontFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = mission.period.label,
                                            color = SecondaryNeon,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(SecondaryNeon.copy(alpha = 0.14f))
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(text = mission.description, color = TextMuted, fontSize = 11.sp)
                                }
                            }

                            if (mission.isClaimed) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Claimed",
                                        tint = AccentEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "CLAIMED",
                                        color = AccentEmerald,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            } else if (mission.isCompleted) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AccentEmerald)
                                        .clickable {
                                            onClaimMission(mission.id)
                                            statusBanner = "Claimed +${mission.rewardCoins} Coins!"
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("claim_mission_${mission.id}")
                                ) {
                                    Text(
                                        text = "CLAIM",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            } else {
                                Text(
                                    text = "${mission.currentProgress}/${mission.targetProgress}",
                                    color = CoinGold,
                                    fontSize = 12.sp,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (mission.isCompleted) AccentEmerald else PrimaryGold,
                            trackColor = SurfaceDark
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                VectorCoinIcon(size = 13.dp)
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "+${mission.rewardCoins}",
                                    color = CoinGold,
                                    fontSize = 11.sp,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (mission.rewardGems > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    VectorGemIcon(size = 13.dp)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "+${mission.rewardGems}",
                                        color = GemCyan,
                                        fontSize = 11.sp,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            mission.rewardPowerUp?.let {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AnimatedSemanticIcon(iconKey = it.icon, tint = AccentPurple, size = 13.dp)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "+1 ${it.title}",
                                        color = AccentPurple,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Tactical Power-Up Armory
        Text(
            text = "TACTICAL POWER-UP ARMORY",
            color = TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PowerUpType.entries.forEachIndexed { idx, type ->
                val owned = powerUps.countFor(type)
                StaggeredEntrance(index = idx + 3) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceCard)
                            .border(1.dp, AccentPurple.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AccentPurple.copy(alpha = 0.16f))
                            ) {
                                AnimatedSemanticIcon(iconKey = type.icon, tint = AccentPurple, size = 22.dp)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${type.title} (Owned: $owned)",
                                    color = TextWhite,
                                    fontSize = 14.sp,
                                    fontFamily = TitleFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = type.description,
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(GoldGradient)
                                .clickable {
                                    val ok = onBuyPowerUp(type)
                                    statusBanner = if (ok) "Bought +2 ${type.title}!" else "Need 600 Coins!"
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("buy_powerup_${type.name.lowercase()}")
                        ) {
                            Text(
                                text = "+2 • 600",
                                color = TextDark,
                                fontSize = 11.sp,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            VectorCoinIcon(size = 12.dp, animated = false)
                        }
                    }
                }
            }
        }
    }
}
