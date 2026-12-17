package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.GameState
import com.example.ui.theme.*

@Composable
fun QuickBoardSwitcherDialog(
    equippedBoardName: String,
    unlockedBoards: Set<String>,
    isVip: Boolean,
    onSelectBoard: (LudoBoardTheme) -> Unit,
    onOpenFullStudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeId = BoardThemeCatalog.resolve(equippedBoardName).id

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfaceCard,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 520.dp)
                .testTag("quick_board_switcher_dialog")
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VectorBoardMiniIcon(size = 24.dp, tint = SecondaryNeon)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "SWITCH LUDO BOARD",
                                color = TextWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Change board design live without pausing!",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(BoardThemeCatalog.allThemes, key = { it.id }) { theme ->
                        val isUnlocked = isVip || theme.priceCoins == 0 ||
                            unlockedBoards.contains(theme.name) || unlockedBoards.contains(theme.shopMatchName)
                        val isEquipped = theme.id == activeId

                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(theme.frameOuterColor, theme.boardSurfaceBottom)
                                    )
                                )
                                .border(
                                    width = if (isEquipped) 2.dp else 1.dp,
                                    color = if (isEquipped) PrimaryGold else theme.frameInnerBorder.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable(enabled = isUnlocked) {
                                    onSelectBoard(theme)
                                    onDismiss()
                                }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedSemanticIcon(
                                    iconKey = theme.icon,
                                    tint = theme.frameInnerBorder,
                                    size = 20.dp
                                )
                                Text(
                                    text = when {
                                        isEquipped -> "EQUIPPED"
                                        isUnlocked -> "READY"
                                        else -> "LOCKED"
                                    },
                                    color = when {
                                        isEquipped -> AccentEmerald
                                        isUnlocked -> SecondaryNeon
                                        else -> TextMuted
                                    },
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = theme.name,
                                color = Color.White,
                                fontFamily = TitleFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = theme.badge,
                                color = theme.frameInnerBorder,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                GamingButton(
                    text = "OPEN FULL BOARD STUDIO",
                    icon = "BOARD",
                    onClick = {
                        onDismiss()
                        onOpenFullStudio()
                    },
                    gradient = HeroBannerGradient,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun MatchStatsAndLogDialog(
    gameState: GameState,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfaceCard,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 520.dp)
                .testTag("match_stats_log_dialog")
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Leaderboard,
                            contentDescription = null,
                            tint = SecondaryNeon,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "MATCH TELEMETRY",
                            color = TextWhite,
                            fontFamily = DisplayFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close", tint = TextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MiniTelemetryCard("TURNS", "${gameState.turnCount}", "STAR", Modifier.weight(1f))
                    MiniTelemetryCard("ROLLS", "${gameState.totalRolls}", "DICE", Modifier.weight(1f))
                    MiniTelemetryCard("SIXES", "${gameState.totalSixesInMatch}", "FIRE", Modifier.weight(1f))
                    MiniTelemetryCard("CAPTURES", "${gameState.totalCapturesInMatch}", "SWORD", Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "LIVE MOVE HISTORY",
                    color = TextMuted,
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (gameState.moveHistory.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceDark)
                    ) {
                        Text(
                            text = "Roll the dice to start recording match events!",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        items(gameState.moveHistory) { item ->
                            val col = item.playerColor.primaryColor
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SurfaceDark)
                                    .border(
                                        1.dp,
                                        if (item.isCapture) LudoRed.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.05f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "T${item.turnNumber} • D${item.diceValue}",
                                    color = CoinGold,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = item.actionDescription,
                                    color = TextWhite,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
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
private fun MiniTelemetryCard(label: String, value: String, iconKey: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceDark)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        AnimatedSemanticIcon(iconKey = iconKey, tint = PrimaryGold, size = 16.dp)
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = value, color = TextWhite, fontFamily = MonoFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(text = label, color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HowToPlayGuideDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfaceCard,
            border = BorderStroke(1.dp, PrimaryGold.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 560.dp)
                .testTag("how_to_play_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = PrimaryGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "LUDO PRO GUIDE",
                            color = PrimaryGold,
                            fontFamily = DisplayFontFamily,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close", tint = TextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                GuideSectionCard("DICE", "Rolling & Unlocking", "Roll a 6 to bring a token out of your corner yard. Each player has their own personal animated dice right at their seat!")
                GuideSectionCard("SWORD", "Captures & Safe Zones", "Land on an opponent's token to send it back to base! Star/Emblem tiles on the track protect all tokens from capture.")
                GuideSectionCard("STAR", "Smart Move Previews", "When multiple tokens can move, glowing rings mark exact landing cells — Red for Capture, Green for Safe Zone, Gold for Home Finish.")
                GuideSectionCard("SHIELD", "Tactical Power-Ups", "Lucky Reroll lets you roll again. Token Shield protects a track token from capture. Turbo 2x doubles your next dice roll distance.")
                GuideSectionCard("BOLT", "Game Variants & 6P Hex", "Classic (4 tokens Home), Quick Blitz (1 starts out, 2 Home wins), Master Mode (capture 1 first), plus 5-6P Hexagonal Star Board!")

                Spacer(modifier = Modifier.height(12.dp))

                GamingButton(
                    text = "GOT IT — LET'S PLAY!",
                    onClick = onDismiss,
                    gradient = GoldGradient,
                    textColor = TextDark,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun GuideSectionCard(iconKey: String, title: String, body: String) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceDark)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        AnimatedSemanticIcon(iconKey = iconKey, tint = SecondaryNeon, size = 20.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(text = title, color = TextWhite, fontFamily = TitleFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(3.dp))
            Text(text = body, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
