package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.*
import com.example.security.MatchAuthorityService
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AdminLiveMatchMonitorTab(
    liveRooms: List<AdminRoomSnapshot>,
    sessionToken: String?,
    matchAuthorityService: MatchAuthorityService,
    onInspectRoom: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val monitoredRooms = remember(liveRooms) {
        liveRooms.filter { !it.status.isTerminal() }
    }
    val latestVerifiedDice = remember(liveRooms) {
        liveRooms.flatMap { it.diceHistory }.sortedByDescending { it.timestampMs }.take(25)
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_live_monitor_tab")
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IntelligenceKpiCard("Active Matches", "${monitoredRooms.count { it.status == MatchStatus.ACTIVE }}", "Live turn feed", NeonGreenPrimary, Modifier.weight(1f))
                IntelligenceKpiCard("Paused", "${monitoredRooms.count { it.status == MatchStatus.PAUSED }}", "Held by admin", PrimaryGold, Modifier.weight(1f))
                IntelligenceKpiCard("Verified Rolls", "${latestVerifiedDice.size}", "Recent stream", SecondaryNeon, Modifier.weight(1f))
            }
        }

        if (monitoredRooms.isEmpty()) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GlassSurfaceCard).padding(22.dp)
                ) {
                    Text("No active or paused matches currently running.", color = TextMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(monitoredRooms, key = { it.roomId }) { room ->
                val sec = room.effectiveDurationMs(nowMs) / 1000L
                val lastRoll = room.diceHistory.firstOrNull()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, GlassBorderGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            NeonTag(room.roomType.badgeText, NeonGreenPrimary)
                            Text(room.displayCode, color = PrimaryGold, fontFamily = MonoFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        }
                        Text("%02d:%02d • %s".format(sec / 60, sec % 60, room.status.label), color = NeonGreenGlow, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Text("Active Turn: ${room.currentTurnPlayerName} (${room.currentTurnPlayerId}) • Turn #${room.turnCount}", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    if (lastRoll != null) {
                        Text(
                            text = "Last Dice: ${lastRoll.diceValue} by ${lastRoll.playerName} [${lastRoll.validationStatus.label}] (${lastRoll.eventId})",
                            color = SecondaryNeon,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val res = if (room.status == MatchStatus.PAUSED) {
                                        matchAuthorityService.resumeRoom(sessionToken, room.roomId)
                                    } else {
                                        matchAuthorityService.pauseRoom(sessionToken, room.roomId, "Paused from Live Monitor")
                                    }
                                    val msg = when (res) {
                                        is AdminActionResult.Success -> res.message
                                        is AdminActionResult.Unauthorized -> res.reason
                                        is AdminActionResult.RateLimited -> res.reason
                                        is AdminActionResult.Rejected -> res.reason
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(if (room.status == MatchStatus.PAUSED) "Resume" else "Pause", color = PrimaryGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onInspectRoom(room.roomId) },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreenPrimary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Room Details", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        item {
            Text("LIVE SERVER DICE VERIFICATION LOG (${latestVerifiedDice.size})", color = NeonGreenPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        items(latestVerifiedDice) { roll ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0A1220))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${roll.playerName} rolled ${roll.diceValue} • Turn #${roll.turnNumber}", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("${roll.eventId} • Room ${roll.roomId.takeLast(8)} • ${roll.validationStatus.label}", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                }
                NeonTag(roll.diceValue.toString(), if (roll.isTestOverride) PrimaryGold else NeonGreenPrimary)
            }
        }
    }
}

@Composable
fun AdminMatchHistoryTab(
    liveRooms: List<AdminRoomSnapshot>,
    matchAuthorityService: MatchAuthorityService,
    onInspectRoom: (String) -> Unit
) {
    val agg = remember(liveRooms) { matchAuthorityService.computeMatchHistoryAggregate(roomsOverride = liveRooms) }
    val finishedRooms = remember(liveRooms) { liveRooms.filter { it.status.isTerminal() } }
    val avgSec = agg.averageDurationMs / 1000L

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_match_history_tab")
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IntelligenceKpiCard("Daily / Weekly / Monthly", "${agg.dailyMatches} / ${agg.weeklyMatches} / ${agg.monthlyMatches}", "Total ${agg.totalMatches}", NeonGreenPrimary, Modifier.weight(1f))
                IntelligenceKpiCard("Avg Duration", "%02d:%02d".format(avgSec / 60, avgSec % 60), "Completed: ${agg.completedMatches}", SecondaryNeon, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IntelligenceKpiCard("Cancelled", "${agg.cancelledMatches}", "Admin/Idle closed", PrimaryGold, Modifier.weight(1f))
                IntelligenceKpiCard("Suspicious", "${agg.suspiciousMatches}", "Flagged rooms", LudoRed, Modifier.weight(1f))
            }
        }

        if (agg.topActivePlayers.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, GlassBorderGreen.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("MOST ACTIVE PLAYERS (REAL ROOMS)", color = NeonGreenPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    agg.topActivePlayers.forEach { (name, count) ->
                        Text("$name — $count matches", color = TextWhite, fontSize = 11.sp)
                    }
                }
            }
        }

        item {
            Text("VERIFIED COMPLETED & CANCELLED MATCHES (${finishedRooms.size})", color = PrimaryGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        if (finishedRooms.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GlassSurfaceCard).padding(20.dp)) {
                    Text("No completed or cancelled rooms recorded in this session yet.", color = TextMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(finishedRooms, key = { it.roomId }) { room ->
                val ver = room.winnerVerification
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, if (room.status == MatchStatus.COMPLETED) NeonGreenPrimary.copy(0.4f) else LudoRed.copy(0.4f), RoundedCornerShape(12.dp))
                        .clickable { onInspectRoom(room.roomId) }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${room.displayCode} • ${room.mode.displayName}", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        NeonTag(ver?.verificationStatus?.label ?: room.status.label, if (room.status == MatchStatus.COMPLETED) NeonGreenPrimary else LudoRed)
                    }
                    Text(room.winnerSummary ?: room.cancellationReason ?: "Finished", color = PrimaryGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    if (ver != null) {
                        Text("Hash: ${ver.stateHash} • ${ver.totalDiceRolls} rolls • ${ver.finalRankings.take(3).joinToString { "#${it.rank} ${it.playerName}" }}", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDiceAnalyticsTab(
    liveRooms: List<AdminRoomSnapshot>,
    matchAuthorityService: MatchAuthorityService
) {
    val summary = remember(liveRooms) { matchAuthorityService.computeDiceAnalytics(liveRooms) }
    val total = summary.totalVerifiedRolls.coerceAtLeast(1)

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_dice_analytics_tab")
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IntelligenceKpiCard("Verified Rolls", "${summary.totalVerifiedRolls}", "SecureRandom 1..6", NeonGreenPrimary, Modifier.weight(1f))
                IntelligenceKpiCard("Six Rate", "%.1f%%".format(summary.sixRatePct), "Expected ~16.7%", SecondaryNeon, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IntelligenceKpiCard("Test Overrides", "${summary.testOverrideRolls}", "Sandbox isolated", AccentPurple, Modifier.weight(1f))
                IntelligenceKpiCard("Forgeries Blocked", "${summary.rejectedAttempts}", "Client dice rejected", LudoRed, Modifier.weight(1f))
            }
        }

        // Distribution Chart vs 16.7% Expected Baseline
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassSurfaceCard)
                    .border(1.dp, GlassBorderGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("DICE FACE DISTRIBUTION (1-6)", color = NeonGreenGlow, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    NeonTag(summary.fairnessStatus, if (summary.fairnessStatus.startsWith("FAIR")) NeonGreenPrimary else PrimaryGold)
                }
                Text("Dashed line marks uniform 16.7% expectation across verified public/local rolls.", color = TextMuted, fontSize = 10.sp)

                val maxShare = (1..6).maxOfOrNull { (summary.distributionByFace[it] ?: 0).toFloat() / total }?.coerceAtLeast(0.25f) ?: 0.25f
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0A1220))
                        .padding(12.dp)
                ) {
                    val slotW = size.width / 6f
                    val barW = slotW * 0.56f
                    val expectedRatio = (1f / 6f) / maxShare
                    val baselineY = size.height - (size.height * expectedRatio)
                    drawLine(
                        color = PrimaryGold,
                        start = Offset(0f, baselineY),
                        end = Offset(size.width, baselineY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                    (1..6).forEachIndexed { idx, face ->
                        val count = summary.distributionByFace[face] ?: 0
                        val share = count.toFloat() / total
                        val barH = (size.height * (share / maxShare)).coerceAtLeast(4f)
                        val left = idx * slotW + (slotW - barW) / 2f
                        drawRoundRect(
                            color = if (face == 6) NeonGreenGlow else NeonGreenPrimary,
                            topLeft = Offset(left, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    (1..6).forEach { face ->
                        val count = summary.distributionByFace[face] ?: 0
                        val pct = if (summary.totalVerifiedRolls > 0) (count * 100f) / summary.totalVerifiedRolls else 0f
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Face $face", color = TextWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("$count (%.1f%%)".format(pct), color = NeonGreenPrimary, fontFamily = MonoFontFamily, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminAntiCheatCenterTab(
    suspiciousEvents: List<SuspiciousActivityEvent>,
    playerRiskProfiles: List<PlayerRiskProfile>,
    onReviewSuspiciousActivity: (eventId: String, decision: SuspiciousReviewStatus, note: String) -> AdminActionResult<SuspiciousActivityEvent>
) {
    val context = LocalContext.current
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm:ss", Locale.getDefault()) }
    var filterStatus by remember { mutableStateOf<SuspiciousReviewStatus?>(null) }
    var reviewTarget by remember { mutableStateOf<SuspiciousActivityEvent?>(null) }
    var reviewNote by remember { mutableStateOf("") }

    val filteredEvents = remember(suspiciousEvents, filterStatus) {
        if (filterStatus == null) suspiciousEvents else suspiciousEvents.filter { it.reviewStatus == filterStatus }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_anti_cheat_tab")
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GlassSurfaceCard)
                    .border(1.dp, PrimaryGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = PrimaryGold, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Human-in-the-Loop Fair Play: Zero automatic bans are issued on unreviewed alerts. Admins must inspect and confirm abuse.",
                    color = TextWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (playerRiskProfiles.isNotEmpty()) {
            item {
                Text("PLAYER RISK PROFILES (${playerRiskProfiles.size})", color = LudoRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            items(playerRiskProfiles.take(10), key = { it.playerId }) { prof ->
                val color = if (prof.riskScore >= 50) LudoRed else if (prof.riskScore >= 20) PrimaryGold else NeonGreenPrimary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${prof.playerName} (${prof.playerId})", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Signals: ${prof.recentSignals.joinToString { it.name }} • Pending: ${prof.pendingReviewCount} • Confirmed: ${prof.confirmedAbuseCount}", color = TextMuted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    NeonTag("RISK ${prof.riskScore}", color)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                NeonFilterPill("All (${suspiciousEvents.size})", filterStatus == null) { filterStatus = null }
                SuspiciousReviewStatus.entries.forEach { st ->
                    NeonFilterPill("${st.label} (${suspiciousEvents.count { it.reviewStatus == st }})", filterStatus == st) { filterStatus = st }
                }
            }
        }

        if (filteredEvents.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GlassSurfaceCard).padding(20.dp)) {
                    Text("No suspicious activity events recorded.", color = TextMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(filteredEvents, key = { it.eventId }) { ev ->
                val col = when (ev.reviewStatus) {
                    SuspiciousReviewStatus.PENDING_REVIEW -> PrimaryGold
                    SuspiciousReviewStatus.CONFIRMED_ABUSE -> LudoRed
                    SuspiciousReviewStatus.DISMISSED -> NeonGreenPrimary
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, col.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(ev.eventType.title, color = col, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        NeonTag(ev.reviewStatus.label, col)
                    }
                    Text("${ev.playerName} (${ev.playerId}) • Room ${ev.roomId}", color = TextWhite, fontFamily = MonoFontFamily, fontSize = 10.sp)
                    Text(ev.details, color = TextMuted, fontSize = 11.sp)
                    Text("${fmt.format(Date(ev.timestampMs))} • Weight +${ev.severityWeight}${if (ev.reviewedBy.isNotBlank()) " • Reviewed by ${ev.reviewedBy}" else ""}", color = TextMuted, fontSize = 9.sp)
                    if (ev.reviewStatus == SuspiciousReviewStatus.PENDING_REVIEW) {
                        Button(
                            onClick = {
                                reviewNote = ""
                                reviewTarget = ev
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("Review & Action Alert", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }

    if (reviewTarget != null) {
        val ev = reviewTarget!!
        Dialog(onDismissRequest = { reviewTarget = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassSurfaceCard,
                modifier = Modifier.fillMaxWidth(0.9f).border(1.dp, PrimaryGold.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Manual Anti-Cheat Review", color = PrimaryGold, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    Text("${ev.eventType.title} — ${ev.playerName}", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(ev.details, color = TextMuted, fontSize = 11.sp)
                    OutlinedTextField(
                        value = reviewNote,
                        onValueChange = { reviewNote = it },
                        label = { Text("Admin Review Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val res = onReviewSuspiciousActivity(ev.eventId, SuspiciousReviewStatus.DISMISSED, reviewNote.ifBlank { "Dismissed after admin review" })
                                reviewTarget = null
                                val msg = if (res is AdminActionResult.Success) "Alert dismissed" else "Review failed"
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Dismiss", color = NeonGreenPrimary, fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = {
                                val res = onReviewSuspiciousActivity(ev.eventId, SuspiciousReviewStatus.CONFIRMED_ABUSE, reviewNote.ifBlank { "Confirmed abuse by admin" })
                                reviewTarget = null
                                val msg = if (res is AdminActionResult.Success) "Abuse confirmed" else "Review failed"
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LudoRed),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Confirm Abuse", color = Color.White, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntelligenceKpiCard(title: String, value: String, subtitle: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(GlassSurfaceCard)
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(title.uppercase(), color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(modifier = Modifier.height(3.dp))
        Text(value, color = accent, fontFamily = MonoFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = TextWhite, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
