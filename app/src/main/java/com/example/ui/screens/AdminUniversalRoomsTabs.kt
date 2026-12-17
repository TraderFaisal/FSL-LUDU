package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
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

private enum class RoomSortMode(val label: String) {
    NEWEST("Newest"),
    MOST_ROLLS("Most Rolls"),
    HIGHEST_RISK("Highest Risk")
}

@Composable
fun AdminRoomSearchAndDirectoryTab(
    liveRooms: List<AdminRoomSnapshot>,
    sessionToken: String?,
    matchAuthorityService: MatchAuthorityService,
    initialSearchMode: Boolean,
    onInspectRoom: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<MatchStatus?>(null) }
    var typeFilter by remember { mutableStateOf<RoomType?>(null) }
    var sortMode by remember { mutableStateOf(RoomSortMode.NEWEST) }
    var autoRefresh by remember { mutableStateOf(true) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmExpireDialog by remember { mutableStateOf(false) }

    LaunchedEffect(autoRefresh) {
        while (autoRefresh) {
            delay(5000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val searchResults = remember(liveRooms, query, statusFilter, typeFilter, sortMode, nowMs) {
        val base = when (val res = matchAuthorityService.searchRooms(
            sessionToken = sessionToken,
            query = query,
            statusFilter = statusFilter,
            typeFilter = typeFilter
        )) {
            is AdminActionResult.Success -> res.data
            else -> liveRooms
        }
        when (sortMode) {
            RoomSortMode.NEWEST -> base.sortedByDescending { it.startedAtMs }
            RoomSortMode.MOST_ROLLS -> base.sortedByDescending { it.totalRolls }
            RoomSortMode.HIGHEST_RISK -> base.sortedByDescending { it.riskScore }
        }
    }

    val pageSize = 10
    val totalPages = ((searchResults.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = pageIndex.coerceIn(0, totalPages - 1)
    val pagedRooms = remember(searchResults, safePage) {
        searchResults.drop(safePage * pageSize).take(pageSize)
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag(if (initialSearchMode) "admin_room_search_tab" else "admin_universal_rooms_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassSurfaceCard)
                    .border(1.dp, GlassBorderGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (initialSearchMode) "UNIVERSAL ROOM SEARCH" else "UNIVERSAL ROOMS DIRECTORY",
                            color = NeonGreenGlow,
                            fontFamily = DisplayFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Lookup by Room Code, Room ID, Match Session ID, or Player ID. Room Codes never grant admin access.",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto", color = TextMuted, fontSize = 10.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Switch(
                            checked = autoRefresh,
                            onCheckedChange = { autoRefresh = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = NeonGreenPrimary)
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        pageIndex = 0
                    },
                    placeholder = { Text("Enter Room Code, FLR-..., SES-..., or player name...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search Rooms", tint = NeonGreenPrimary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("universal_room_search_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { nowMs = System.currentTimeMillis() },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = NeonGreenPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Refresh (${searchResults.size})", color = NeonGreenPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { confirmExpireDialog = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = PrimaryGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Expire Idle", color = PrimaryGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // RoomType Filter Row
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                NeonFilterPill("All Types", typeFilter == null) { typeFilter = null; pageIndex = 0 }
                RoomType.entries.forEach { rt ->
                    NeonFilterPill(rt.badgeText, typeFilter == rt) { typeFilter = rt; pageIndex = 0 }
                }
            }
        }

        // MatchStatus & Sort Row
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                NeonFilterPill("All Status", statusFilter == null) { statusFilter = null; pageIndex = 0 }
                MatchStatus.entries.forEach { st ->
                    NeonFilterPill(st.label, statusFilter == st) { statusFilter = st; pageIndex = 0 }
                }
                RoomSortMode.entries.forEach { sm ->
                    NeonFilterPill("Sort: ${sm.label}", sortMode == sm) { sortMode = sm }
                }
            }
        }

        if (pagedRooms.isEmpty()) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .padding(24.dp)
                ) {
                    Text("No rooms match the current search or filter criteria.", color = TextMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(pagedRooms, key = { it.roomId }) { room ->
                UniversalRoomSummaryCard(
                    room = room,
                    nowMs = nowMs,
                    onInspect = { onInspectRoom(room.roomId) }
                )
            }
        }

        if (totalPages > 1) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        enabled = safePage > 0,
                        onClick = { pageIndex = (safePage - 1).coerceAtLeast(0) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Prev", color = TextWhite, fontSize = 11.sp)
                    }
                    Text(
                        text = "Page ${safePage + 1} / $totalPages (${searchResults.size} rooms)",
                        color = TextMuted,
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp
                    )
                    OutlinedButton(
                        enabled = safePage < totalPages - 1,
                        onClick = { pageIndex = (safePage + 1).coerceAtMost(totalPages - 1) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Next", color = TextWhite, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    if (confirmExpireDialog) {
        ConfirmReasonActionDialog(
            title = "Expire Abandoned Rooms?",
            message = "Rooms idle for 15+ minutes will be safely marked Cancelled and closed to prevent orphaned matches.",
            confirmLabel = "Expire Idle Rooms",
            confirmColor = PrimaryGold,
            requireReason = false,
            onDismiss = { confirmExpireDialog = false },
            onConfirm = {
                confirmExpireDialog = false
                scope.launch {
                    when (val res = matchAuthorityService.expireAbandonedRooms(sessionToken = sessionToken)) {
                        is AdminActionResult.Success -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                        is AdminActionResult.Unauthorized -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                        is AdminActionResult.RateLimited -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                        is AdminActionResult.Rejected -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun UniversalRoomSummaryCard(
    room: AdminRoomSnapshot,
    nowMs: Long,
    onInspect: () -> Unit
) {
    val statusColor = statusColorFor(room.status)
    val durationSec = room.effectiveDurationMs(nowMs) / 1000L
    val riskColor = when {
        room.riskScore >= 50 -> LudoRed
        room.riskScore >= 20 -> PrimaryGold
        else -> NeonGreenPrimary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GlassSurfaceCard)
            .border(1.dp, if (room.riskScore >= 20) riskColor.copy(alpha = 0.55f) else GlassBorderGreen.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .clickable { onInspect() }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                NeonTag(room.roomType.badgeText, NeonGreenPrimary)
                if (room.environment == MatchEnvironment.PRIVATE_TESTING) {
                    NeonTag("TEST MODE", AccentPurple)
                }
                Text(room.displayCode, color = PrimaryGold, fontFamily = MonoFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
            NeonTag(room.status.label, statusColor)
        }

        Text(
            text = "Room: ${room.roomId} • Session: ${room.matchSessionId}",
            color = TextMuted,
            fontFamily = MonoFontFamily,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${room.players.size}P • ${room.variant.title} • Turn: ${room.currentTurnPlayerName} • ${room.totalRolls} rolls • %02d:%02d".format(durationSec / 60, durationSec % 60),
                color = TextWhite,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Risk ${room.riskScore}",
                color = riskColor,
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Button(
            onClick = onInspect,
            colors = ButtonDefaults.buttonColors(containerColor = NeonGreenPrimary),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.Visibility, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Inspect Live Room & Controls", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun AdminRoomDetailsTab(
    liveRooms: List<AdminRoomSnapshot>,
    selectedRoomId: String?,
    sessionToken: String?,
    matchAuthorityService: MatchAuthorityService,
    onSelectRoom: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val room = liveRooms.firstOrNull { it.roomId == selectedRoomId } ?: liveRooms.firstOrNull()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    var roomEvents by remember(room?.roomId) { mutableStateOf<List<MatchEventRecord>>(emptyList()) }
    LaunchedEffect(room?.roomId, room?.totalRolls, room?.turnCount, room?.status) {
        val targetId = room?.roomId ?: return@LaunchedEffect
        when (val res = matchAuthorityService.getAuthorizedRoomEvents(sessionToken, targetId)) {
            is AdminActionResult.Success -> roomEvents = res.data
            else -> Unit
        }
    }

    var pendingAction by remember { mutableStateOf<String?>(null) }
    var targetRemovePlayer by remember { mutableStateOf<PlayerPositionSnapshot?>(null) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_room_details_tab")
    ) {
        // Room Quick Switcher
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                liveRooms.take(15).forEach { r ->
                    NeonFilterPill("${r.displayCode} (${r.status.label})", r.roomId == room?.roomId) {
                        onSelectRoom(r.roomId)
                    }
                }
            }
        }

        if (room == null) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GlassSurfaceCard).padding(24.dp)
                ) {
                    Text("No active or recorded room available to inspect yet.", color = TextMuted, fontSize = 12.sp)
                }
            }
            return@LazyColumn
        }

        // Room Overview Card
        item {
            val sec = room.effectiveDurationMs(nowMs) / 1000L
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassSurfaceCard)
                    .border(1.2.dp, GlassBorderGreen.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NeonTag(room.roomType.badgeText, NeonGreenPrimary)
                        NeonTag(room.status.label, statusColorFor(room.status))
                        if (room.environment == MatchEnvironment.PRIVATE_TESTING) NeonTag("TEST MODE", AccentPurple)
                    }
                    Text("%02d:%02d".format(sec / 60, sec % 60), color = NeonGreenGlow, fontFamily = MonoFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Black)
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Code: ${room.displayCode} • ${room.mode.displayName} (${room.variant.title})", color = PrimaryGold, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        Text("Room ID: ${room.roomId}", color = TextWhite, fontFamily = MonoFontFamily, fontSize = 10.sp)
                        Text("Session ID: ${room.matchSessionId} • Turn ${room.turnCount} (${room.currentTurnPlayerName}) • ${room.totalRolls} rolls", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 10.sp)
                    }
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString("${room.displayCode} | ${room.roomId}"))
                        Toast.makeText(context, "Copied Room details", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Room ID", tint = NeonGreenPrimary)
                    }
                }

                // Action Control Bar
                if (!room.status.isTerminal()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        if (room.status == MatchStatus.PAUSED) {
                            Button(
                                onClick = { pendingAction = "RESUME" },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreenPrimary),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Resume", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                        } else {
                            Button(
                                onClick = { pendingAction = "PAUSE" },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Pause", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                        }
                        Button(
                            onClick = { pendingAction = "CANCEL" },
                            colors = ButtonDefaults.buttonColors(containerColor = LudoRed),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Cancel Match", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = { pendingAction = "CLOSE" },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Close Room", color = LudoRed, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // Winner Verification Banner
        if (room.winnerVerification != null || !room.winnerSummary.isNullOrBlank()) {
            item {
                val ver = room.winnerVerification
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PrimaryGold.copy(alpha = 0.14f))
                        .border(1.dp, PrimaryGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "WINNER VERIFICATION: ${ver?.verificationStatus?.label ?: "RECORDED"}",
                        color = PrimaryGold,
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(room.winnerSummary ?: ver?.verifiedWinnerName.orEmpty(), color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    if (ver != null) {
                        Text("State Hash: ${ver.stateHash} • ${ver.verificationNotes}", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 10.sp)
                    }
                }
            }
        }

        // Players & Leaderboard Inspection
        item {
            Text("PLAYERS, TOKENS & LIVE LEADERBOARD (${room.players.size})", color = NeonGreenPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        val ranked = room.players.sortedWith(compareByDescending<PlayerPositionSnapshot> { it.finishedCount }.thenByDescending { it.totalSteps })
        items(ranked, key = { it.playerId }) { p ->
            val rankNum = ranked.indexOf(p) + 1
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GlassSurfaceCard)
                    .border(1.dp, p.color.primaryColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(p.color.primaryColor))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("#$rankNum ${p.playerName} (${p.playerId})${if (p.isAI) " [AI]" else ""}", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    NeonTag(if (p.isConnected) "ONLINE" else "OFFLINE", if (p.isConnected) NeonGreenPrimary else LudoRed)
                }
                Text("Tokens: ${p.tokenSummary}", color = SecondaryNeon, fontFamily = MonoFontFamily, fontSize = 10.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Finished: ${p.finishedCount} • Steps: ${p.totalSteps} • Captures: ${p.capturedCount} • Safe Zones: ${p.safeZoneTokens}",
                        color = TextMuted,
                        fontSize = 10.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (!room.status.isTerminal() && !p.isAI) {
                        OutlinedButton(
                            onClick = { targetRemovePlayer = p },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Remove", color = LudoRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Room Event Stream
        item {
            Text("LIVE ROOM EVENT STREAM (${roomEvents.size})", color = SecondaryNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        items(roomEvents.take(25)) { ev ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0A1220))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("#${ev.sequenceNumber} ${ev.eventType.label} [${ev.validationStatus}]", color = NeonGreenPrimary, fontFamily = MonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(fmt.format(Date(ev.timestampMs)), color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                }
                Text(ev.details, color = TextWhite, fontSize = 11.sp)
                Text("Actor: ${ev.actorId} • Hash: ${ev.stateHash}", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
            }
        }
    }

    if (pendingAction != null && room != null) {
        val act = pendingAction!!
        val needsReason = act == "CANCEL" || act == "CLOSE" || act == "PAUSE"
        ConfirmReasonActionDialog(
            title = when (act) {
                "PAUSE" -> "Pause Match ${room.displayCode}?"
                "RESUME" -> "Resume Match ${room.displayCode}?"
                "CANCEL" -> "Cancel Match ${room.displayCode}?"
                else -> "Close Room ${room.displayCode}?"
            },
            message = "This action is logged to the immutable administrative audit trail and broadcast to connected seats.",
            confirmLabel = "Confirm $act",
            confirmColor = if (act == "RESUME") NeonGreenPrimary else LudoRed,
            requireReason = needsReason,
            onDismiss = { pendingAction = null },
            onConfirm = { reason ->
                pendingAction = null
                scope.launch {
                    val res = when (act) {
                        "PAUSE" -> matchAuthorityService.pauseRoom(sessionToken, room.roomId, reason.ifBlank { "Paused by Admin" })
                        "RESUME" -> matchAuthorityService.resumeRoom(sessionToken, room.roomId)
                        "CANCEL" -> matchAuthorityService.cancelRoom(sessionToken, room.roomId, reason.ifBlank { "Cancelled by Admin" })
                        else -> matchAuthorityService.closeRoom(sessionToken, room.roomId, reason.ifBlank { "Closed by Admin" })
                    }
                    when (res) {
                        is AdminActionResult.Success -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                        is AdminActionResult.Unauthorized -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                        is AdminActionResult.RateLimited -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                        is AdminActionResult.Rejected -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    if (targetRemovePlayer != null && room != null) {
        val target = targetRemovePlayer!!
        ConfirmReasonActionDialog(
            title = "Remove ${target.playerName}?",
            message = "Player ${target.playerId} will be removed from room ${room.displayCode}. If fewer than 2 players remain, the match cancels safely.",
            confirmLabel = "Remove Player",
            confirmColor = LudoRed,
            requireReason = true,
            onDismiss = { targetRemovePlayer = null },
            onConfirm = { reason ->
                targetRemovePlayer = null
                scope.launch {
                    when (val res = matchAuthorityService.removeAbusivePlayer(sessionToken, room.roomId, target.playerId, reason)) {
                        is AdminActionResult.Success -> Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                        is AdminActionResult.Unauthorized -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                        is AdminActionResult.RateLimited -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                        is AdminActionResult.Rejected -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

@Composable
internal fun ConfirmReasonActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    confirmColor: Color,
    requireReason: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = GlassSurfaceCard,
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .border(1.dp, confirmColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, color = confirmColor, fontSize = 15.sp, fontWeight = FontWeight.Black)
                Text(message, color = TextMuted, fontSize = 11.sp)
                if (requireReason) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Audit Reason (min 3 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Back", color = TextWhite)
                    }
                    Button(
                        enabled = !requireReason || reason.trim().length >= 3,
                        onClick = { onConfirm(reason.trim()) },
                        colors = ButtonDefaults.buttonColors(containerColor = confirmColor),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(confirmLabel, color = if (confirmColor == NeonGreenPrimary || confirmColor == PrimaryGold) Color.Black else Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun NeonFilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) NeonGreenPrimary else GlassSurfaceCard)
            .border(1.dp, if (selected) NeonGreenGlow else Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun NeonTag(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, color = color, fontFamily = MonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Black)
    }
}

private fun statusColorFor(status: MatchStatus): Color = when (status) {
    MatchStatus.ACTIVE -> NeonGreenPrimary
    MatchStatus.WAITING -> SecondaryNeon
    MatchStatus.PAUSED -> PrimaryGold
    MatchStatus.COMPLETED -> AccentBlue
    MatchStatus.CANCELLED -> LudoRed
}
