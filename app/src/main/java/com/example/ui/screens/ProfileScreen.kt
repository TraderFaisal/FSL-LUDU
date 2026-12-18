package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.localization.LocalAppStrings
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.GamingButton
import com.example.ui.theme.*

@Composable
fun ProfileScreen(
    userProfile: UserProfile,
    userRole: UserRole = UserRole.USER,
    userEmail: String = "",
    isGuestMode: Boolean = false,
    onUpgradeToGoogle: () -> Unit = {},
    onUpdateProfile: (username: String, avatarId: Int) -> Unit = { _, _ -> },
    onOpenHistory: () -> Unit = {},
    onOpenBoardStudio: () -> Unit = {},
    onOpenSupport: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val scrollState = rememberScrollState()
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val avatarKeys = listOf("CROWN", "STAR", "BOLT", "DICE", "FIRE", "TROPHY")
    val currentAvatarKey = avatarKeys.getOrElse((userProfile.avatarId - 1).coerceIn(0, 5)) { "CROWN" }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .verticalScroll(scrollState)
            .testTag("profile_screen")
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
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
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = strings.profile,
                    color = TextWhite,
                    fontSize = 20.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, PrimaryGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .clickable { showEditDialog = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("edit_profile_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit",
                    tint = PrimaryGold,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Edit", color = PrimaryGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // User Avatar & Rank Card
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SurfaceCard)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                .padding(18.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0F172A))
                    .border(2.5.dp, if (userProfile.isVip) PrimaryGold else AccentBlue, CircleShape)
            ) {
                AnimatedSemanticIcon(
                    iconKey = currentAvatarKey,
                    tint = if (userProfile.isVip) PrimaryGold else SecondaryNeon,
                    size = 40.dp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = userProfile.username,
                    color = TextWhite,
                    fontSize = 19.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
                if (userProfile.isVip) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "VIP",
                        color = TextDark,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(GoldGradient)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (isGuestMode) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "GUEST PLAYER • LOCAL DATA",
                    color = TextDark,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(PrimaryGold)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            } else if (userRole.isStaff()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = userRole.title.uppercase(),
                    color = TextDark,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(SecondaryNeon)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            if (!isGuestMode && userEmail.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = userEmail,
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontFamily = MonoFontFamily
                )
            }

            Text(
                text = "${userProfile.country} • Level ${userProfile.level}",
                color = CoinGold,
                fontSize = 12.sp,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Equipped cosmetics
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0F172A))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ProfileEquipBadge("Board", userProfile.equippedBoardTheme)
                ProfileEquipBadge("Dice", userProfile.equippedDiceColor)
                ProfileEquipBadge("Anim", userProfile.equippedDiceAnim)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Quick Action Row: Match History & Board Studio
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GamingButton(
                text = "MATCH HISTORY",
                icon = "HISTORY",
                onClick = onOpenHistory,
                gradient = FriendsGradient,
                modifier = Modifier.weight(1f),
                testTag = "profile_history_button"
            )
            GamingButton(
                text = "BOARD STUDIO",
                icon = "BOARD",
                onClick = onOpenBoardStudio,
                gradient = HeroBannerGradient,
                modifier = Modifier.weight(1f),
                testTag = "profile_studio_button"
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Win vs Loss visual breakdown bar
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
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "WIN / LOSS RATIO", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "${userProfile.wins}W - ${userProfile.losses}L (${userProfile.winRate}%)",
                    color = AccentEmerald,
                    fontSize = 12.sp,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (userProfile.winRate / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = AccentEmerald,
                trackColor = LudoRed.copy(alpha = 0.55f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "CAREER STATISTICS",
            color = TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("TOTAL MATCHES", "${userProfile.totalMatches}", "GAME", AccentBlue, Modifier.weight(1f))
            StatBox("TOTAL WINS", "${userProfile.wins}", "TROPHY", PrimaryGold, Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("WIN RATE", "${userProfile.winRate}%", "STATS", AccentEmerald, Modifier.weight(1f))
            StatBox("BEST STREAK", "${userProfile.longestStreak} W", "FIRE", LudoOrange, Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("TOKENS CAPTURED", "${userProfile.tokensCaptured}", "SWORD", AccentRose, Modifier.weight(1f))
            StatBox("SIXES ROLLED", "${userProfile.sixesRolled}", "DICE", SecondaryNeon, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isGuestMode) {
            Button(
                onClick = onUpgradeToGoogle,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGold,
                    contentColor = TextDark
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("profile_upgrade_google_btn")
            ) {
                Text(
                    text = "Sign in with Google to Sync & Unlock All Features",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenSupport,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("profile_support_btn")
                ) {
                    Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = SecondaryNeon, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Support", color = SecondaryNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LudoRed),
                    border = BorderStroke(1.dp, LudoRed.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("profile_delete_account_btn")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = LudoRed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Account", color = LudoRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = SurfaceCard,
            title = { Text("Delete Account?", color = LudoRed, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This permanently deletes your Google-linked FSL Ludo cloud profile and signs you out. This action cannot be undone.",
                    color = TextWhite,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LudoRed),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete Permanently", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }

    if (showEditDialog) {
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        var draftName by remember { mutableStateOf(userProfile.username) }
        var draftAvatar by remember { mutableIntStateOf(userProfile.avatarId) }

        Dialog(
            onDismissRequest = {
                focusManager.clearFocus()
                keyboardController?.hide()
                showEditDialog = false
            }
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceCard,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = PrimaryGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Customize Profile",
                            color = TextWhite,
                            fontSize = 18.sp,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        label = { Text("Player Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = "Choose Avatar Badge", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        avatarKeys.forEachIndexed { idx, iconKey ->
                            val id = idx + 1
                            val active = draftAvatar == id
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (active) AccentBlue.copy(alpha = 0.3f) else SurfaceDark)
                                    .border(if (active) 2.dp else 1.dp, if (active) PrimaryGold else SurfaceCardBorder, CircleShape)
                                    .clickable { draftAvatar = id }
                            ) {
                                AnimatedSemanticIcon(
                                    iconKey = iconKey,
                                    tint = if (active) PrimaryGold else TextMuted,
                                    size = 22.dp,
                                    animated = active
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    GamingButton(
                        text = "SAVE PROFILE",
                        icon = "CROWN",
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onUpdateProfile(draftName, draftAvatar)
                            showEditDialog = false
                        },
                        gradient = GoldGradient,
                        textColor = TextDark,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileEquipBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = TextMuted, fontSize = 10.sp)
        Text(text = value.take(12), color = AccentBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    iconKey: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = label, color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AnimatedSemanticIcon(iconKey = iconKey, tint = tint, size = 15.dp)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, color = TextWhite, fontSize = 16.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
        }
    }
}
