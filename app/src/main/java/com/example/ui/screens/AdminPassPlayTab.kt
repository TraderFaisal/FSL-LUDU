package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PassPlayAdminControl
import com.example.model.PassPlayControlMode
import com.example.model.PlayerColor
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.VectorCrownIcon
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun AdminPassPlayControlTab(
    control: PassPlayAdminControl,
    onUpdateControl: (PassPlayAdminControl) -> Unit,
    modifier: Modifier = Modifier
) {
    val isManualControl = control.controlMode == PassPlayControlMode.ADMIN_CONTROLLED

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_pass_play_control_tab")
    ) {
        // 1. Mode Switcher: Auto Random vs Admin Win/Lose Control
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(
                        1.dp,
                        if (isManualControl) Color(0xFFE2136E).copy(alpha = 0.6f) else AccentEmerald.copy(alpha = 0.45f),
                        RoundedCornerShape(16.dp)
                    )
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = CoinGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pass & Play Outcome Controller",
                        color = CoinGold,
                        fontSize = 15.sp,
                        fontFamily = TitleFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = "Keep Auto Random for fair random dice for all players, or enable Admin Control to decide who wins or loses.",
                    color = TextMuted,
                    fontSize = 11.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PassPlayControlMode.entries.forEach { mode ->
                        val active = control.controlMode == mode
                        val accent = if (mode == PassPlayControlMode.AUTO_RANDOM) AccentEmerald else Color(0xFFE2136E)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) accent.copy(alpha = 0.18f) else SurfaceDark)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) accent else Color.White.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onUpdateControl(control.copy(controlMode = mode))
                                }
                                .padding(12.dp)
                                .testTag("admin_pp_mode_${mode.name.lowercase()}")
                        ) {
                            RadioButton(
                                selected = active,
                                onClick = { onUpdateControl(control.copy(controlMode = mode)) },
                                colors = RadioButtonDefaults.colors(selectedColor = accent)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = mode.title,
                                    color = if (active) Color.White else TextMuted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = mode.subtitle,
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Favored Winner & Unlucky Loser Selector
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VectorCrownIcon(size = 15.dp, tint = AccentEmerald)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Select Favored Winner (2-6 Players)",
                        color = AccentEmerald,
                        fontSize = 13.sp,
                        fontFamily = TitleFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "This player/color receives boosted 6s, captures, and finishing rolls.",
                    color = TextMuted,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                ColorChoiceGrid(
                    selectedColor = control.favoredWinnerColor,
                    allowNone = true,
                    noneLabel = "None",
                    onSelect = { chosen ->
                        val adjustedLose = if (chosen != null && control.loseNerfedColor == chosen) null else control.loseNerfedColor
                        onUpdateControl(
                            control.copy(
                                controlMode = if (chosen != null) PassPlayControlMode.ADMIN_CONTROLLED else control.controlMode,
                                favoredWinnerColor = chosen,
                                loseNerfedColor = adjustedLose
                            )
                        )
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingDown,
                        contentDescription = null,
                        tint = LudoRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Select Unlucky / Losing Seat (Optional)",
                        color = LudoRed,
                        fontSize = 13.sp,
                        fontFamily = TitleFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "This player/color receives low rolls and avoids captures.",
                    color = TextMuted,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                ColorChoiceGrid(
                    selectedColor = control.loseNerfedColor,
                    allowNone = true,
                    noneLabel = "No Nerf",
                    onSelect = { chosen ->
                        val adjustedWin = if (chosen != null && control.favoredWinnerColor == chosen) null else control.favoredWinnerColor
                        onUpdateControl(
                            control.copy(
                                controlMode = if (chosen != null) PassPlayControlMode.ADMIN_CONTROLLED else control.controlMode,
                                loseNerfedColor = chosen,
                                favoredWinnerColor = adjustedWin
                            )
                        )
                    }
                )
            }
        }

        // 3. Win Control Strength & Scope
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = TextWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Control Strength", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(text = "${control.winBiasStrength}%", color = PrimaryGold, fontSize = 14.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.ExtraBold)
                }
                Slider(
                    value = control.winBiasStrength.toFloat(),
                    onValueChange = {
                        onUpdateControl(control.copy(winBiasStrength = it.roundToInt().coerceIn(40, 100)))
                    },
                    valueRange = 40f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = PrimaryGold,
                        activeTrackColor = Color(0xFFE2136E)
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Apply to AI & Offline Modes Too", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(text = "When OFF, only Pass & Play uses admin control.", color = TextMuted, fontSize = 10.sp)
                    }
                    Switch(
                        checked = control.applyToAllOfflineModes,
                        onCheckedChange = { onUpdateControl(control.copy(applyToAllOfflineModes = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFFE2136E))
                    )
                }
            }
        }

        // 4. Instant Next-Roll Override (Force Exact Dice 1-6)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedSemanticIcon(iconKey = "DICE", tint = SecondaryNeon, size = 16.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Force Next Dice Number (1-Tap Override)",
                        color = SecondaryNeon,
                        fontSize = 13.sp,
                        fontFamily = TitleFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Lock an exact number for the very next dice roll (auto-clears after 1 roll).",
                    color = TextMuted,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf<Int?>(null, 1, 2, 3, 4, 5, 6).forEach { num ->
                        val active = control.forcedNextDice == num
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) SecondaryNeon else SurfaceDark)
                                .border(
                                    1.dp,
                                    if (active) Color.White else Color.White.copy(alpha = 0.1f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onUpdateControl(control.copy(forcedNextDice = num)) }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = num?.toString() ?: "Auto",
                                color = if (active) TextDark else TextWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        // 5. Quick Reset to Fair Random
        item {
            OutlinedButton(
                onClick = {
                    onUpdateControl(PassPlayAdminControl(controlMode = PassPlayControlMode.AUTO_RANDOM))
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Autorenew,
                        contentDescription = null,
                        tint = AccentEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Reset to 100% Fair Auto Random Mode",
                        color = AccentEmerald,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorChoiceGrid(
    selectedColor: PlayerColor?,
    allowNone: Boolean,
    noneLabel: String,
    onSelect: (PlayerColor?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PlayerColor.entries.chunked(3).forEach { rowColors ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowColors.forEach { color ->
                    val active = selectedColor == color
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) color.primaryColor.copy(alpha = 0.25f) else SurfaceDark)
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) color.primaryColor else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelect(color) }
                            .padding(vertical = 9.dp, horizontal = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(color.primaryColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = color.title,
                            color = if (active) Color.White else TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        if (allowNone) {
            val noneActive = selectedColor == null
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (noneActive) AccentBlue.copy(alpha = 0.25f) else SurfaceDark)
                    .border(1.dp, if (noneActive) AccentBlue else Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                    .clickable { onSelect(null) }
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = noneLabel,
                    color = if (noneActive) Color.White else TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
