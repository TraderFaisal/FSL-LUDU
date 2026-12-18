package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

private val BkashPinkAccent = Color(0xFFE2136E)

@Composable
fun AdminOverviewSectionTab(
    summary: RealAnalyticsSummary,
    appSettings: AppSettingsCloud,
    cloudSyncError: String?,
    recentCloudLogs: List<AdminActivityCloudLog>,
    recentLocalLogs: List<AdminAuditRecord>,
    ownerActions: List<OwnerActionAuditRecord> = emptyList(),
    onQuickNavigate: (String) -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm", Locale.getDefault()) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_overview_tab")
    ) {
        item {
            // Live Application Status Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(
                        1.2.dp,
                        if (appSettings.maintenanceMode) Color(0xFFF59E0B) else AccentEmerald.copy(alpha = 0.5f),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (appSettings.maintenanceMode) Color(0xFFF59E0B) else AccentEmerald)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (appSettings.maintenanceMode) "MAINTENANCE MODE ACTIVE" else "LIVE APPLICATION OPERATIONAL",
                            color = if (appSettings.maintenanceMode) Color(0xFFF59E0B) else AccentEmerald,
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "v${appSettings.appVersion} • DB Sync: ${if (cloudSyncError == null) "Connected" else "Attention Needed"} • AI: ${if (appSettings.aiEnabled) "Online (${appSettings.aiModel})" else "Disabled"}",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
                OutlinedButton(
                    onClick = { onQuickNavigate("MAINTENANCE") },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (appSettings.maintenanceMode) "Resume Live" else "Maintenance", color = PrimaryGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // KPI Grid Row 1: Users
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminKpiCard("Registered Users", "${summary.totalUsers}", "Active: ${summary.activeUsers}", AccentBlue, Modifier.weight(1f))
                AdminKpiCard("Online (15m)", "${summary.onlineUsersEstimate}", "DAU: ${summary.dauCount}", AccentEmerald, Modifier.weight(1f))
            }
        }

        // KPI Grid Row 2: Rooms & Matches
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminKpiCard("Ludo Rooms", "${summary.totalRooms}", "Active: ${summary.activeRooms}", PrimaryGold, Modifier.weight(1f))
                AdminKpiCard("Completed Matches", "${summary.completedMatches}", "Rate: ${summary.matchCompletionRatePct}%", SecondaryNeon, Modifier.weight(1f))
            }
        }

        // KPI Grid Row 3: Store, Purchases, Revenue & AI
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminKpiCard("Owner Controlled", "${summary.ownerControlledMatches}", "Non-public matches", NeonGreenGlow, Modifier.weight(1f))
                AdminKpiCard("Store & Sales", "${summary.storeProductsCount} items", "Purchases: ${summary.totalPurchasesCount}", AccentEmerald, Modifier.weight(1f))
            }
        }

        // KPI Grid Row 4: Revenue, Monetag & AI
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminKpiCard("BDT Revenue", "৳${summary.approvedRevenueBdt}", "${summary.pendingOrdersCount} pending orders", BkashPinkAccent, Modifier.weight(1f))
                AdminKpiCard("Monetag Ads", summary.monetagStatus, "AI Calls: ${summary.totalAiCalls}", AccentPurple, Modifier.weight(1f))
            }
        }

        // Security & Support Alerts
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminKpiCard("Open Tickets", "${summary.openTicketsCount}", "Reports: ${summary.openReportsCount}", Color(0xFFF59E0B), Modifier.weight(1f))
                AdminKpiCard("Security Alerts", "${summary.suspiciousEventsCount}", "Restricted: ${summary.suspendedOrBannedUsers}", LudoRed, Modifier.weight(1f))
            }
        }

        // Quick Actions
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                QuickAdminPill("Dice Control", NeonGreenPrimary) { onQuickNavigate("DICE_CONTROL") }
                QuickAdminPill("Color & UID", NeonGreenPrimary) { onQuickNavigate("COLOR_CONTROL") }
                QuickAdminPill("Winner Mgmt", PrimaryGold) { onQuickNavigate("WINNER_MGMT") }
                QuickAdminPill("Store Products", AccentEmerald) { onQuickNavigate("STORE_MGMT") }
                QuickAdminPill("Price Editor", PrimaryGold) { onQuickNavigate("PRICE_MGMT") }
                QuickAdminPill("Monetag Ads", AccentBlue) { onQuickNavigate("MONETAG_ADS") }
                QuickAdminPill("Payment Orders (${summary.pendingOrdersCount})", BkashPinkAccent) { onQuickNavigate("ORDERS") }
                QuickAdminPill("Manage Users", AccentBlue) { onQuickNavigate("USERS") }
                QuickAdminPill("Rooms Dir", NeonGreenPrimary) { onQuickNavigate("LUDO_ROOMS") }
                QuickAdminPill("Room Search", SecondaryNeon) { onQuickNavigate("ROOM_SEARCH") }
                QuickAdminPill("Live Monitor", AccentEmerald) { onQuickNavigate("LIVE_MONITOR") }
                QuickAdminPill("Anti-Cheat (${summary.suspiciousEventsCount})", LudoRed) { onQuickNavigate("ANTI_CHEAT") }
                QuickAdminPill("AI Studio", AccentPurple) { onQuickNavigate("AI_CONTROL") }
                QuickAdminPill("Support (${summary.openTicketsCount})", PrimaryGold) { onQuickNavigate("SUPPORT_TICKETS") }
            }
        }

        // Recent Activities (Real Logs)
        item {
            Text("RECENT ADMIN ACTIVITIES", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        if (ownerActions.isNotEmpty()) {
            item {
                Text("RECENT OWNER CONTROL ACTIONS", color = NeonGreenGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            items(ownerActions.take(6), key = { it.id }) { act ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, GlassBorderGreen.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${act.action} (${act.targetType})", color = NeonGreenGlow, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(fmt.format(Date(act.timestampMs.coerceAtLeast(1L))), color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                    }
                    Text(act.details, color = TextWhite, fontSize = 11.sp)
                }
            }
        }

        if (recentCloudLogs.isEmpty() && recentLocalLogs.isEmpty() && ownerActions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCard)
                        .padding(16.dp)
                ) {
                    Text("No admin activity events recorded yet.", color = TextMuted, fontSize = 12.sp)
                }
            }
        } else if (recentCloudLogs.isNotEmpty()) {
            items(recentCloudLogs.take(8), key = { it.docId.ifBlank { "${it.timestampMs}_${it.action}" } }) { log ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceCardBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, color = PrimaryGold, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(fmt.format(Date(log.timestampMs.coerceAtLeast(1L))), color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                    }
                    Text(log.details, color = TextWhite, fontSize = 11.sp)
                    Text("${log.actorEmail.ifBlank { log.actorUid }} (${log.actorRole})", color = TextMuted, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
fun AdminDatabaseSectionTab(
    usersCount: Int,
    adminsCount: Int,
    roomsCount: Int,
    matchesCount: Int,
    ordersCount: Int,
    ticketsCount: Int,
    reportsCount: Int,
    aiUsageCount: Int,
    auditLogsCount: Int,
    loginActivityCount: Int,
    storeProductsCount: Int = 0,
    priceHistoryCount: Int = 0,
    adSettingsCount: Int = 0,
    ownerActionsCount: Int = 0,
    cloudSyncError: String?,
    onClearError: () -> Unit
) {
    val collections = remember(
        usersCount, adminsCount, roomsCount, matchesCount, ordersCount, ticketsCount,
        reportsCount, aiUsageCount, auditLogsCount, loginActivityCount,
        storeProductsCount, priceHistoryCount, adSettingsCount, ownerActionsCount
    ) {
        listOf(
            Triple("users", usersCount, "Player profiles, roles, economy & status"),
            Triple("admins", adminsCount, "RBAC staff privilege directory"),
            Triple("rooms", roomsCount, "Public, Friends, Pass & Play, and Test Sandbox rooms"),
            Triple("matches", matchesCount, "Completed match records & telemetry"),
            Triple("products", storeProductsCount, "Owner Store product catalog & pricing rules"),
            Triple("product_price_history", priceHistoryCount, "Immutable price change & restore audit"),
            Triple("ad_settings", adSettingsCount, "Monetag non-gameplay placements & cooldowns"),
            Triple("owner_actions", ownerActionsCount, "Immutable Owner Admin control audit trail"),
            Triple("payment_orders", ordersCount, "Manual bKash / Nagad / Rocket BDT orders"),
            Triple("support_tickets", ticketsCount, "Player support requests & admin replies"),
            Triple("user_reports", reportsCount, "Abuse & suspicious match reports"),
            Triple("ai_usage", aiUsageCount, "Firebase AI Logic latency, model & token telemetry"),
            Triple("admin_activity_logs", auditLogsCount, "Immutable administrative audit trail"),
            Triple("login_activity", loginActivityCount, "Google Sign-In session & anomaly events"),
            Triple("app_settings", 1, "Global feature flags, AI config & maintenance mode")
        )
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_database_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassSurfaceCard)
                    .border(1.dp, if (cloudSyncError == null) NeonGreenPrimary else LudoRed, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("DATABASE HEALTH & SYNC STATUS", color = NeonGreenGlow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (cloudSyncError == null) "Firestore Named DB + Room SQLite v5 Cache: Healthy" else "Last Sync Notice: $cloudSyncError",
                    color = if (cloudSyncError == null) NeonGreenGlow else LudoRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (cloudSyncError != null) {
                    OutlinedButton(onClick = onClearError, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Clear Sync Notice", color = TextWhite, fontSize = 11.sp)
                    }
                }
            }
        }

        items(collections) { (name, count, desc) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, SurfaceCardBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, color = SecondaryNeon, fontFamily = MonoFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(desc, color = TextMuted, fontSize = 11.sp)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceDark)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("$count docs", color = TextWhite, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AdminAnalyticsSectionTab(
    summary: RealAnalyticsSummary
) {
    val chartBars = remember(summary) {
        listOf(
            Triple("Users", summary.totalUsers.toFloat(), AccentBlue),
            Triple("DAU", summary.dauCount.toFloat(), AccentEmerald),
            Triple("Rooms", summary.totalRooms.toFloat(), PrimaryGold),
            Triple("Matches", summary.completedMatches.toFloat(), SecondaryNeon),
            Triple("AI Calls", summary.totalAiCalls.toFloat(), AccentPurple),
            Triple("Tickets", summary.openTicketsCount.toFloat(), Color(0xFFF59E0B))
        )
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_analytics_tab")
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminKpiCard("DAU", "${summary.dauCount}", "Last 24h", AccentEmerald, Modifier.weight(1f))
                AdminKpiCard("WAU", "${summary.wauCount}", "Last 7d", AccentBlue, Modifier.weight(1f))
                AdminKpiCard("MAU", "${summary.mauCount}", "Last 30d", AccentPurple, Modifier.weight(1f))
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminKpiCard("New Users (7d)", "${summary.newRegistrations7d}", "Real registrations", PrimaryGold, Modifier.weight(1f))
                AdminKpiCard("Match Completion", "${summary.matchCompletionRatePct}%", "${summary.completedMatches} completed", SecondaryNeon, Modifier.weight(1f))
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminKpiCard("Approved BDT", "৳${summary.approvedRevenueBdt}", "Verified orders only", BkashPinkAccent, Modifier.weight(1f))
                AdminKpiCard("AI Token Est.", "${summary.aiEstimatedTokens}", "Avg ${summary.aiAvgLatencyMs}ms", AccentPurple, Modifier.weight(1f))
            }
        }

        // Real Canvas Bar Chart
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
                Text("REAL-TIME PLATFORM VOLUME CHART", color = PrimaryGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Computed strictly from Firestore & Room collections (zero synthetic metrics).", color = TextMuted, fontSize = 10.sp)

                val maxVal = chartBars.maxOfOrNull { it.second }?.coerceAtLeast(1f) ?: 1f
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceDark)
                        .padding(12.dp)
                ) {
                    val barCount = chartBars.size
                    val slotWidth = size.width / barCount
                    val barWidth = slotWidth * 0.55f
                    chartBars.forEachIndexed { idx, (_, value, color) ->
                        val ratio = (value / maxVal).coerceIn(0f, 1f)
                        val barHeight = (size.height - 10f) * ratio
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = size.height - barHeight
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight.coerceAtLeast(4f)),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    chartBars.forEach { (label, value, color) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${value.toInt()}", color = color, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(label, color = TextMuted, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminActivityLogsSectionTab(
    cloudLogs: List<AdminActivityCloudLog>,
    localLogs: List<AdminAuditRecord>
) {
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm:ss", Locale.getDefault()) }
    var search by remember { mutableStateOf("") }
    var showLocal by remember { mutableStateOf(false) }

    val filteredCloud = remember(cloudLogs, search) {
        if (search.isBlank()) cloudLogs
        else cloudLogs.filter {
            it.action.contains(search, true) || it.details.contains(search, true) || it.actorEmail.contains(search, true)
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_activity_logs_tab")
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChipButton("Cloud Audit (${cloudLogs.size})", !showLocal) { showLocal = false }
                FilterChipButton("Local Engine (${localLogs.size})", showLocal) { showLocal = true }
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filter logs by action, actor, or details...", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (!showLocal) {
            items(filteredCloud, key = { it.docId.ifBlank { "${it.timestampMs}_${it.action}" } }) { log ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceCardBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${log.action} • ${log.actorRole}", color = AccentEmerald, fontFamily = MonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(fmt.format(Date(log.timestampMs.coerceAtLeast(1L))), color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                    }
                    Text(log.details, color = TextWhite, fontSize = 11.sp)
                    Text("Actor: ${log.actorEmail.ifBlank { log.actorUid }} | Target: ${log.targetId}", color = TextMuted, fontSize = 9.sp)
                }
            }
        } else {
            items(localLogs.take(100)) { log ->
                val color = if (log.rateLimited) Color(0xFFF59E0B) else if (log.authorized) AccentEmerald else LudoRed
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, color = color, fontFamily = MonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(fmt.format(Date(log.timestampMs)), color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                    }
                    Text(log.details, color = TextWhite, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(title.uppercase(), color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, color = accent, fontFamily = MonoFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text(subtitle, color = TextWhite, fontSize = 10.sp)
    }
}

@Composable
private fun QuickAdminPill(label: String, accent: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FilterChipButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) BkashPinkAccent else SurfaceCard)
            .border(1.dp, if (selected) BkashPinkAccent else SurfaceCardBorder, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (selected) Color.White else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
