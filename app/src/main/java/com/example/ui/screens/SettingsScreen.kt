package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.model.AdminActionResult
import com.example.model.AdminAuthStatus
import com.example.model.UserRole
import com.example.ui.components.AdminAuthDialog
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.theme.*

@Composable
fun SettingsScreen(
    soundManager: SoundManager,
    currentLanguage: AppLanguage,
    currentUserRole: UserRole = UserRole.USER,
    isEmailVerified: Boolean = false,
    isGuestMode: Boolean = false,
    isGoogleSignInReady: Boolean = true,
    requireMfa: Boolean = false,
    adminAuthStatus: AdminAuthStatus = AdminAuthStatus(),
    onClaimAdminPasscode: (String) -> AdminActionResult<String> = { AdminActionResult.Rejected("Unavailable") },
    onAuthenticateAdmin: (String) -> AdminActionResult<String> = { AdminActionResult.Unauthorized("Unavailable") },
    onLanguageChange: (AppLanguage) -> Unit,
    onOpenSupport: () -> Unit = {},
    onUpgradeToGoogle: () -> Unit = {},
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onNavigateToAdmin: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var soundEnabled by remember { mutableStateOf(soundManager.isSoundEnabled) }
    var vibrationEnabled by remember { mutableStateOf(soundManager.isVibrationEnabled) }
    var showAdminAuthDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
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
                    text = strings.settings,
                    color = TextWhite,
                    fontSize = 20.sp,
                    fontFamily = DisplayFontFamily,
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = SecondaryNeon,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(text = strings.sound, color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = "In-game dice, moves & victory tones", color = TextMuted, fontSize = 11.sp)
                        }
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = null,
                            tint = AccentPurple,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(text = strings.vibration, color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = "Haptic pulse on turns, rolls & captures", color = TextMuted, fontSize = 11.sp)
                        }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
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
                    AnimatedSemanticIcon(iconKey = "GB", tint = Color.White, size = 18.dp, animated = false)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "English",
                        color = if (currentLanguage == AppLanguage.ENGLISH) Color.White else TextWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Bengali
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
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
                    AnimatedSemanticIcon(iconKey = "BD", tint = Color.White, size = 18.dp, animated = false)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "বাংলা",
                        color = if (currentLanguage == AppLanguage.BENGALI) Color.White else TextWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // App Version, Support & Logout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AccentBlue.copy(alpha = 0.16f))
                    .border(1.dp, AccentBlue.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .clickable { onOpenSupport() }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("settings_support_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SupportAgent,
                    contentDescription = "Support",
                    tint = SecondaryNeon,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Player Support & Reports",
                    color = SecondaryNeon,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (isEmailVerified && currentUserRole.isStaff()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFE2136E).copy(alpha = 0.2f))
                        .border(1.dp, Color(0xFFE2136E).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .clickable {
                            if (!requireMfa && adminAuthStatus.isAuthenticated) {
                                onNavigateToAdmin()
                            } else {
                                showAdminAuthDialog = true
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("admin_panel_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = Color(0xFFE2136E),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Admin Control Center (${currentUserRole.title})",
                        color = Color(0xFFE2136E),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isGuestMode) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PrimaryGold.copy(alpha = 0.16f))
                        .border(1.dp, PrimaryGold.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .clickable { onUpgradeToGoogle() }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("settings_upgrade_google_btn")
                ) {
                    Text(
                        text = if (isGoogleSignInReady) {
                            "GUEST MODE • UPGRADE TO GOOGLE"
                        } else {
                            "GUEST MODE (LOCAL ONLY)"
                        },
                        color = PrimaryGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onLogout() }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("settings_logout_btn")
            ) {
                Text(
                    text = if (isGuestMode) "EXIT GUEST MODE" else "SIGN OUT (GOOGLE)",
                    color = LudoRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "FSL LUDO • Version 1.0.0 (Build 101)",
                color = TextMuted,
                fontSize = 11.sp
            )
        }
    }

    if (showAdminAuthDialog) {
        AdminAuthDialog(
            authStatus = adminAuthStatus,
            onClaimPasscode = onClaimAdminPasscode,
            onAuthenticate = onAuthenticateAdmin,
            onAuthenticated = {
                showAdminAuthDialog = false
                onNavigateToAdmin()
            },
            onDismiss = { showAdminAuthDialog = false }
        )
    }
}
