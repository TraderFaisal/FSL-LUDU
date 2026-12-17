package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

private val AdminBkashPink = Color(0xFFE2136E)

@Composable
fun AdminAiControlSectionTab(
    appSettings: AppSettingsCloud,
    aiUsage: List<AiUsageRecord>,
    adminAiState: AiUiState,
    adminAiDraft: AiAdminDraftProposal?,
    onSaveAiSettings: (AppSettingsCloud) -> Unit,
    onGenerateDraft: (kind: String, context: String) -> Unit,
    onConfirmPublishAnnouncement: (title: String, body: String) -> Unit,
    onClearDraft: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm:ss", Locale.getDefault()) }

    var aiEnabled by remember(appSettings.aiEnabled) { mutableStateOf(appSettings.aiEnabled) }
    var aiModel by remember(appSettings.aiModel) { mutableStateOf(appSettings.aiModel) }
    var systemInstruction by remember(appSettings.aiSystemInstruction) { mutableStateOf(appSettings.aiSystemInstruction) }
    var dailyQuota by remember(appSettings.aiDailyUserQuota) { mutableStateOf(appSettings.aiDailyUserQuota.toString()) }
    var perMinLimit by remember(appSettings.aiRateLimitPerMinute) { mutableStateOf(appSettings.aiRateLimitPerMinute.toString()) }

    var extraPromptNote by remember { mutableStateOf("") }
    var draftTitle by remember(adminAiDraft) { mutableStateOf(adminAiDraft?.title ?: "") }
    var draftBody by remember(adminAiDraft) { mutableStateOf(adminAiDraft?.body ?: "") }

    val successCount = aiUsage.count { it.status == "SUCCESS" || it.status == "FALLBACK_SUCCESS" }
    val errorCount = aiUsage.count { it.status == "ERROR" || it.status == "BLOCKED_QUOTA" }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_ai_control_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, SecondaryNeon.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("FIREBASE AI LOGIC CONTROL CENTER", color = SecondaryNeon, fontSize = 14.sp, fontWeight = FontWeight.Black)
                Text("Powered by Firebase AI Logic + App Check. Zero client API keys.", color = TextMuted, fontSize = 11.sp)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable AI Features Globally", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = aiEnabled,
                        onCheckedChange = { aiEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AccentEmerald)
                    )
                }

                Text("Primary Model", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite").forEach { model ->
                        val active = aiModel == model
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) AccentBlue else SurfaceDark)
                                .clickable { aiModel = model }
                                .padding(horizontal = 8.dp)
                        ) {
                            Text(model, color = if (active) Color.White else TextMuted, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dailyQuota,
                        onValueChange = { dailyQuota = it.filter { c -> c.isDigit() } },
                        label = { Text("Daily User Quota") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = perMinLimit,
                        onValueChange = { perMinLimit = it.filter { c -> c.isDigit() } },
                        label = { Text("Rate Limit / min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = systemInstruction,
                    onValueChange = { systemInstruction = it },
                    label = { Text("Player AI Coach System Instruction") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onSaveAiSettings(
                            appSettings.copy(
                                aiEnabled = aiEnabled,
                                aiModel = aiModel,
                                aiSystemInstruction = systemInstruction.trim(),
                                aiDailyUserQuota = dailyQuota.toIntOrNull() ?: appSettings.aiDailyUserQuota,
                                aiRateLimitPerMinute = perMinLimit.toIntOrNull() ?: appSettings.aiRateLimitPerMinute
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Save AI Configuration", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Admin AI Draft Studio (Human-in-the-loop)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, AccentPurple.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("ADMIN AI ASSISTANT STUDIO (ADVISORY ONLY)", color = AccentPurple, fontSize = 13.sp, fontWeight = FontWeight.Black)
                Text("AI prepares drafts grounded in real DB data. Nothing is published or changed unless you explicitly confirm.", color = TextMuted, fontSize = 10.sp)

                OutlinedTextField(
                    value = extraPromptNote,
                    onValueChange = { extraPromptNote = it },
                    label = { Text("Optional context or topic") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(
                        "ANNOUNCEMENT" to "Draft Announcement",
                        "ANALYTICS_SUMMARY" to "Summarize Analytics",
                        "ERROR_ANALYSIS" to "Analyze Errors",
                        "SUSPICIOUS_REVIEW" to "Suspicious Activity"
                    ).forEach { (kind, label) ->
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                onGenerateDraft(kind, extraPromptNote)
                            },
                            enabled = adminAiState !is AiUiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (adminAiState is AiUiState.Loading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentPurple)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating structured AI draft...", color = AccentPurple, fontSize = 12.sp)
                    }
                } else if (adminAiState is AiUiState.Error) {
                    Text(adminAiState.message, color = LudoRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                if (adminAiDraft != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceDark)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("AI Draft (${adminAiDraft.kind}) • Model: ${adminAiDraft.modelUsed}", color = PrimaryGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = draftTitle,
                            onValueChange = { draftTitle = it },
                            label = { Text("Draft Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draftBody,
                            onValueChange = { draftBody = it },
                            label = { Text("Draft Body") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onClearDraft, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Text("Discard", color = TextMuted)
                            }
                            if (adminAiDraft.kind == "ANNOUNCEMENT") {
                                Button(
                                    onClick = { onConfirmPublishAnnouncement(draftTitle, draftBody) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AdminBkashPink),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Confirm & Publish", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("AI USAGE LOGS (${aiUsage.size} total • $successCount ok • $errorCount errors)", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        items(aiUsage.take(30)) { rec ->
            val ok = rec.status == "SUCCESS" || rec.status == "FALLBACK_SUCCESS"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceCard)
                    .border(1.dp, if (ok) AccentEmerald.copy(alpha = 0.3f) else LudoRed.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${rec.feature} • ${rec.status}", color = if (ok) AccentEmerald else LudoRed, fontFamily = MonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("${rec.latencyMs}ms • ${rec.tokenEstimate} tok", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                }
                Text("${rec.model} • ${fmt.format(Date(rec.timestampMs.coerceAtLeast(1L)))}", color = TextMuted, fontSize = 10.sp)
                if (rec.errorMessage.isNotBlank()) {
                    Text(rec.errorMessage, color = LudoRed, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun AdminAdsManagementTab(
    appSettings: AppSettingsCloud,
    onSaveAdsSettings: (AppSettingsCloud) -> Unit
) {
    var adsEnabled by remember(appSettings.adsEnabled) { mutableStateOf(appSettings.adsEnabled) }
    var bannerEnabled by remember(appSettings.adBannerEnabled) { mutableStateOf(appSettings.adBannerEnabled) }
    var rewardedEnabled by remember(appSettings.adRewardedEnabled) { mutableStateOf(appSettings.adRewardedEnabled) }
    var cooldown by remember(appSettings.adInterstitialCooldownSec) { mutableStateOf(appSettings.adInterstitialCooldownSec.toString()) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_ads_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, SurfaceCardBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("ADS & MONETIZATION CONFIGURATION", color = PrimaryGold, fontSize = 14.sp, fontWeight = FontWeight.Black)
                Text("Real Ad Revenue: ৳0 (no external AdMob unit attached; only verified BDT store revenue is reported).", color = TextMuted, fontSize = 11.sp)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable Ads System", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Switch(checked = adsEnabled, onCheckedChange = { adsEnabled = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Lobby Banner Slot", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Switch(checked = bannerEnabled, onCheckedChange = { bannerEnabled = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Rewarded Coin Video Slot", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Switch(checked = rewardedEnabled, onCheckedChange = { rewardedEnabled = it })
                }

                OutlinedTextField(
                    value = cooldown,
                    onValueChange = { cooldown = it.filter { c -> c.isDigit() } },
                    label = { Text("Interstitial Cooldown (seconds)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onSaveAdsSettings(
                            appSettings.copy(
                                adsEnabled = adsEnabled,
                                adBannerEnabled = bannerEnabled,
                                adRewardedEnabled = rewardedEnabled,
                                adInterstitialCooldownSec = cooldown.toIntOrNull() ?: appSettings.adInterstitialCooldownSec
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AdminBkashPink),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Save Ads Settings", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AdminAppSettingsSectionTab(
    appSettings: AppSettingsCloud,
    adminConfig: AdminConfig,
    onSaveAllSettings: (AppSettingsCloud, AdminConfig) -> Unit
) {
    var snakeEnabled by remember(appSettings.snakeLudoEnabled) { mutableStateOf(appSettings.snakeLudoEnabled) }
    var teamEnabled by remember(appSettings.teamModeEnabled) { mutableStateOf(appSettings.teamModeEnabled) }
    var tourneyEnabled by remember(appSettings.tournamentEnabled) { mutableStateOf(appSettings.tournamentEnabled) }
    var onlineEnabled by remember(appSettings.onlineMultiplayerEnabled) { mutableStateOf(appSettings.onlineMultiplayerEnabled) }
    var paidPlans by remember(appSettings.paidPlansEnabled) { mutableStateOf(appSettings.paidPlansEnabled) }
    var manualBdt by remember(appSettings.manualPaymentBdtEnabled) { mutableStateOf(appSettings.manualPaymentBdtEnabled) }
    var languages by remember(appSettings.supportedLanguages) { mutableStateOf(appSettings.supportedLanguages) }
    var appVersion by remember(appSettings.appVersion) { mutableStateOf(appSettings.appVersion) }
    var minVersion by remember(appSettings.minSupportedVersion) { mutableStateOf(appSettings.minSupportedVersion) }

    var bkashNum by remember(adminConfig.bkashNumber) { mutableStateOf(adminConfig.bkashNumber) }
    var nagadNum by remember(adminConfig.nagadNumber) { mutableStateOf(adminConfig.nagadNumber) }
    var rocketNum by remember(adminConfig.rocketNumber) { mutableStateOf(adminConfig.rocketNumber) }
    var autoApprove by remember(adminConfig.isAutoApprove) { mutableStateOf(adminConfig.isAutoApprove) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_app_settings_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, AccentBlue.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("APPLICATION FEATURE FLAGS", color = PrimaryGold, fontSize = 14.sp, fontWeight = FontWeight.Black)
                SettingToggleRow("Snake Ludo Mode", snakeEnabled) { snakeEnabled = it }
                SettingToggleRow("Team Up Mode (2v2 / 3v3)", teamEnabled) { teamEnabled = it }
                SettingToggleRow("Tournament Mode", tourneyEnabled) { tourneyEnabled = it }
                SettingToggleRow("Online Multiplayer", onlineEnabled) { onlineEnabled = it }
                SettingToggleRow("Paid VIP Plans", paidPlans) { paidPlans = it }
                SettingToggleRow("Manual bKash / BDT Store", manualBdt) { manualBdt = it }
                SettingToggleRow("Auto-Approve Simulation (Testing)", autoApprove) { autoApprove = it }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, SurfaceCardBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("VERSION, LANGUAGES & PAYMENT NUMBERS", color = CoinGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = languages, onValueChange = { languages = it }, label = { Text("Supported Languages") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = appVersion, onValueChange = { appVersion = it }, label = { Text("App Version") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minVersion, onValueChange = { minVersion = it }, label = { Text("Min Version") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = bkashNum, onValueChange = { bkashNum = it }, label = { Text("bKash Receiver") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nagadNum, onValueChange = { nagadNum = it }, label = { Text("Nagad Receiver") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = rocketNum, onValueChange = { rocketNum = it }, label = { Text("Rocket Receiver") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Button(
                    onClick = {
                        val nextCloud = appSettings.copy(
                            snakeLudoEnabled = snakeEnabled,
                            teamModeEnabled = teamEnabled,
                            tournamentEnabled = tourneyEnabled,
                            onlineMultiplayerEnabled = onlineEnabled,
                            paidPlansEnabled = paidPlans,
                            manualPaymentBdtEnabled = manualBdt,
                            supportedLanguages = languages.trim(),
                            appVersion = appVersion.trim(),
                            minSupportedVersion = minVersion.trim(),
                            bkashNumber = bkashNum.trim(),
                            nagadNumber = nagadNum.trim(),
                            rocketNumber = rocketNum.trim()
                        )
                        val nextLocal = adminConfig.copy(
                            bkashNumber = bkashNum.trim(),
                            nagadNumber = nagadNum.trim(),
                            rocketNumber = rocketNum.trim(),
                            paidPlansEnabled = paidPlans,
                            manualPaymentBdtEnabled = manualBdt,
                            isAutoApprove = autoApprove
                        )
                        onSaveAllSettings(nextCloud, nextLocal)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AdminBkashPink),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Save All App Settings", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AdminSupportTicketsTab(
    tickets: List<SupportTicket>,
    onTriageWithAi: (SupportTicket, onResult: (String, String, String) -> Unit) -> Unit,
    onUpdateTicket: (ticketId: String, status: TicketStatus, adminReply: String, aiCategoryHint: String?) -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm", Locale.getDefault()) }
    var filter by remember { mutableStateOf<TicketStatus?>(null) }
    var activeTicket by remember { mutableStateOf<SupportTicket?>(null) }
    var replyText by remember { mutableStateOf("") }
    var aiCategory by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf(TicketStatus.RESOLVED) }

    val filtered = remember(tickets, filter) {
        if (filter == null) tickets else tickets.filter { it.statusEnum() == filter }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_support_tickets_tab")
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                TicketFilterPill("All (${tickets.size})", filter == null) { filter = null }
                TicketStatus.entries.forEach { st ->
                    TicketFilterPill("${st.label} (${tickets.count { it.statusEnum() == st }})", filter == st) { filter = st }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceCard).padding(20.dp)) {
                    Text("No support tickets in this queue.", color = TextMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(filtered, key = { it.docId.ifBlank { "${it.timestampMs}_${it.subject}" } }) { ticket ->
                val st = ticket.statusEnum()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceCardBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ticket.subject, color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(st.label.uppercase(), color = PrimaryGold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    Text("${ticket.userName} (${ticket.userEmail}) • ${ticket.category}", color = SecondaryNeon, fontSize = 10.sp)
                    Text(ticket.message, color = TextMuted, fontSize = 11.sp)
                    if (ticket.aiCategoryHint.isNotBlank()) {
                        Text("AI Hint: ${ticket.aiCategoryHint}", color = AccentPurple, fontSize = 10.sp)
                    }
                    if (ticket.adminReply.isNotBlank()) {
                        Text("Reply: ${ticket.adminReply}", color = AccentEmerald, fontSize = 11.sp)
                    }
                    Text(fmt.format(Date(ticket.timestampMs.coerceAtLeast(1L))), color = TextMuted, fontSize = 9.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onTriageWithAi(ticket) { cat, pri, suggested ->
                                    activeTicket = ticket
                                    aiCategory = "$cat ($pri)"
                                    replyText = suggested
                                    selectedStatus = TicketStatus.IN_REVIEW
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("AI Triage Draft", color = AccentPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                activeTicket = ticket
                                replyText = ticket.adminReply
                                aiCategory = ticket.aiCategoryHint
                                selectedStatus = TicketStatus.RESOLVED
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Reply & Update", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (activeTicket != null) {
        val t = activeTicket!!
        AlertDialog(
            onDismissRequest = { activeTicket = null },
            containerColor = SurfaceCard,
            title = { Text("Respond: ${t.subject}", color = TextWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (aiCategory.isNotBlank()) {
                        Text("AI Triage: $aiCategory", color = AccentPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        label = { Text("Admin Reply") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        TicketStatus.entries.forEach { st ->
                            TicketFilterPill(st.label, selectedStatus == st) { selectedStatus = st }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateTicket(t.docId, selectedStatus, replyText, aiCategory.ifBlank { null })
                        activeTicket = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Save Reply")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeTicket = null }) { Text("Cancel", color = TextMuted) }
            }
        )
    }
}

@Composable
fun AdminMaintenanceSectionTab(
    appSettings: AppSettingsCloud,
    onPublishMaintenance: (Boolean, String) -> Unit
) {
    var enabled by remember(appSettings.maintenanceMode) { mutableStateOf(appSettings.maintenanceMode) }
    var message by remember(appSettings.maintenanceMessage) { mutableStateOf(appSettings.maintenanceMessage) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_maintenance_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.5.dp, if (enabled) Color(0xFFF59E0B) else AccentEmerald, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("APPLICATION MAINTENANCE MODE", color = PrimaryGold, fontSize = 15.sp, fontWeight = FontWeight.Black)
                Text(
                    text = "When active, standard players see the maintenance notice overlay and cannot start new matches. Verified Admins keep full access.",
                    color = TextMuted,
                    fontSize = 11.sp
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (enabled) "Maintenance Mode ON" else "App Live (Maintenance OFF)", color = if (enabled) Color(0xFFF59E0B) else AccentEmerald, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Maintenance Message shown to players") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { onPublishMaintenance(enabled, message) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (enabled) Color(0xFFF59E0B) else AccentEmerald),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (enabled) "Activate Maintenance Mode" else "Publish Live Status", color = if (enabled) TextDark else Color.White, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TicketFilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) AdminBkashPink else SurfaceDark)
            .border(1.dp, if (selected) AdminBkashPink else SurfaceCardBorder, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, color = if (selected) Color.White else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
