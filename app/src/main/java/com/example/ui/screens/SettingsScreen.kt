package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.sound.SoundManager
import com.example.ui.theme.*

@Composable
fun SettingsScreen(
    soundManager: SoundManager,
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var soundEnabled by remember { mutableStateOf(soundManager.isSoundEnabled) }
    var vibrationEnabled by remember { mutableStateOf(soundManager.isVibrationEnabled) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .padding(16.dp)
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            // High Density Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                        .clickable { onBack() }
                ) {
                    Text(
                        text = "◀",
                        color = TextWhite,
                        fontSize = 14.sp
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = strings.settings,
                    color = TextWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Audio & Haptics Section
            Text(
                text = "AUDIO & FEEDBACK",
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Sound Effects Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "🔊 " + strings.sound, color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(text = "In-game dice, moves & victory tones", color = TextMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = soundEnabled,
                        onCheckedChange = {
                            soundEnabled = it
                            soundManager.isSoundEnabled = it
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AccentBlue,
                            uncheckedThumbColor = TextMuted,
                            uncheckedTrackColor = Color(0xFF0F172A)
                        ),
                        modifier = Modifier.testTag("sound_toggle_switch")
                    )
                }

                // Vibration Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = "📳 " + strings.vibration, color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(text = "Haptic pulse on turns, rolls & captures", color = TextMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = vibrationEnabled,
                        onCheckedChange = {
                            vibrationEnabled = it
                            soundManager.isVibrationEnabled = it
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AccentBlue,
                            uncheckedThumbColor = TextMuted,
                            uncheckedTrackColor = Color(0xFF0F172A)
                        ),
                        modifier = Modifier.testTag("vibration_toggle_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Language Section
            Text(
                text = "LANGUAGE / ভাষা",
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // English
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (currentLanguage == AppLanguage.ENGLISH) AccentBlue else SurfaceCard)
                        .border(
                            1.dp,
                            if (currentLanguage == AppLanguage.ENGLISH) Color.White.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onLanguageChange(AppLanguage.ENGLISH) }
                        .padding(vertical = 12.dp)
                        .testTag("lang_english_btn")
                ) {
                    Text(
                        text = "🇬🇧 English",
                        color = if (currentLanguage == AppLanguage.ENGLISH) Color.White else TextWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Bengali
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (currentLanguage == AppLanguage.BENGALI) AccentBlue else SurfaceCard)
                        .border(
                            1.dp,
                            if (currentLanguage == AppLanguage.BENGALI) Color.White.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onLanguageChange(AppLanguage.BENGALI) }
                        .padding(vertical = 12.dp)
                        .testTag("lang_bengali_btn")
                ) {
                    Text(
                        text = "🇧🇩 বাংলা",
                        color = if (currentLanguage == AppLanguage.BENGALI) Color.White else TextWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // App Version & Logout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "LOGOUT ACCOUNT",
                color = LudoRed,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onLogout() }
                    .padding(8.dp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "FSL LUDO • Version 1.0.0 (Build 101)",
                color = TextMuted,
                fontSize = 11.sp
            )
        }
    }
}
