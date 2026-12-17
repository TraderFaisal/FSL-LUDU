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

@Composable
fun AdminLiveDashboardTab(
    liveRooms: List<AdminRoomSnapshot>,
    sessionToken: String?,
    matchAuthorityService: MatchAuthorityService
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    var envFilter by remember { mutableStateOf<MatchEnvironment?>(null) }
    var inspectedRoomId by remember { mutableStateOf<String?>(null) }
    var inspectedEvents by remember { mutableStateOf<List<MatchEventRecord>>(emptyList()) }

    val activeCount = liveRooms.count { it.status == MatchStatus.ACTIVE || it.status == MatchStatus.WAITING }
    val pausedCount = liveRooms.count { it.status == MatchStatus.PAUSED }
    val completedCount = liveRooms.count { it.status == MatchStatus.COMPLETED }
    val testCount = liveRooms.count { it.environment == MatchEnvironment.PRIVATE_TESTING }

    val filteredRooms = remember(liveRooms, envFilter) {
        if (envFilter == null) liveRooms else liveRooms.filter { it.environment == envFilter }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_live_dashboard_tab")
    ) {
        // Real-Time Summary Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LiveMetricPill("Active", "$activeCount", AccentEmerald, Modifier.weight(1f))
                LiveMetricPill("Paused", "$pausedCount", Color(0xFFF59E0B), Modifier.weight(1f))
                LiveMetricPill("Done", "$completedCount", AccentBlue, Modifier.weight(1f))
                LiveMetricPill("Sandbox", "$testCount", AccentPurple, Modifier.weight(1f))
            }
        }

        // Environment Filter Chips
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChipButton("All Rooms (${liveRooms.size})", envFilter == null) { envFilter = null }
                FilterChipButton("Public Competitive", envFilter == MatchEnvironment.PUBLIC_COMPETITIVE) {
                    envFilter = MatchEnvironment.PUBLIC_COMPETITIVE
                }
                FilterChipButton("Local Pass & Play", envFilter == MatchEnvironment.LOCAL_PASS_PLAY) {
                    envFilter = MatchEnvironment.LOCAL_PASS_PLAY
                }
                FilterChipButton("Test Sandbox", envFilter == MatchEnvironment.PRIVATE_TESTING) {
                    envFilter = MatchEnvironment.PRIVATE_TESTING
                }
            }
        }

        if (filteredRooms.isEmpty()) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .padding(24.dp)
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, tint = TextMuted, modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("No live or recorded rooms match this filter.", color = TextMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(filteredRooms, key = { it.roomId }) { room ->
                LiveRoomCard(
                    room = room,
                    nowMs = nowMs,
                    onCopyRoomId = {
                        clipboard.setText(AnnotatedString(room.roomId))
                        Toast.makeText(context, "Copied Room ID: ${room.roomId}", Toast.LENGTH_SHORT).show()
                    },
                    onPause = {
                        scope.launch {
                            when (val res = matchAuthorityService.pauseRoom(sessionToken, room.roomId)) {
                                is AdminActionResult.Success -> Toast.makeText(context, "Match paused", Toast.LENGTH_SHORT).show()
                                is AdminActionResult.Unauthorized -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                                is AdminActionResult.RateLimited -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                                is AdminActionResult.Rejected -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onResume = {
                        scope.launch {
                            when (val res = matchAuthorityService.resumeRoom(sessionToken, room.roomId)) {
                                is AdminActionResult.Success -> Toast.makeText(context, "Match resumed", Toast.LENGTH_SHORT).show()
                                is AdminActionResult.Unauthorized -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                                is AdminActionResult.RateLimited -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                                is AdminActionResult.Rejected -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onCancel = {
                        scope.launch {
                            when (val res = matchAuthorityService.cancelRoom(sessionToken, room.roomId)) {
                                is AdminActionResult.Success -> Toast.makeText(context, "Match cancelled", Toast.LENGTH_SHORT).show()
                                is AdminActionResult.Unauthorized -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                                is AdminActionResult.RateLimited -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                                is AdminActionResult.Rejected -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onOpenEvents = {
                        when (val res = matchAuthorityService.getAuthorizedRoomEvents(sessionToken, room.roomId)) {
                            is AdminActionResult.Success -> {
                                inspectedEvents = res.data
                                inspectedRoomId = room.roomId
                            }
                            is AdminActionResult.Unauthorized -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                            is AdminActionResult.RateLimited -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                            is AdminActionResult.Rejected -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }

    val dialogRoomId = inspectedRoomId
    if (dialogRoomId != null) {
        RoomEventsDialog(
            roomId = dialogRoomId,
            events = inspectedEvents,
            onDismiss = { inspectedRoomId = null }
        )
    }
}

@Composable
private fun LiveMetricPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceCard)
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Text(text = value, color = color, fontFamily = MonoFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Black)
        Text(text = label, color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FilterChipButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFFE2136E) else SurfaceCard)
            .border(1.dp, if (selected) Color(0xFFE2136E) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else TextMuted,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun LiveRoomCard(
    room: AdminRoomSnapshot,
    nowMs: Long,
    onCopyRoomId: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onOpenEvents: () -> Unit
) {
    val statusColor = when (room.status) {
        MatchStatus.ACTIVE -> AccentEmerald
        MatchStatus.WAITING -> SecondaryNeon
        MatchStatus.PAUSED -> Color(0xFFF59E0B)
        MatchStatus.COMPLETED -> AccentBlue
        MatchStatus.CANCELLED -> LudoRed
    }
    val envColor = when (room.environment) {
        MatchEnvironment.PUBLIC_COMPETITIVE -> SecondaryNeon
        MatchEnvironment.LOCAL_PASS_PLAY -> AccentEmerald
        MatchEnvironment.PRIVATE_TESTING -> AccentPurple
    }

    val durationSec = room.effectiveDurationMs(nowMs) / 1000L
    val mins = durationSec / 60L
    val secs = durationSec % 60L
    val durationText = "%02d:%02d".format(mins, secs)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header: Room ID + Badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(envColor.copy(alpha = 0.2f))
                        .border(1.dp, envColor.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(room.environment.badgeText, color = envColor, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = room.roomId,
                    color = TextWhite,
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                IconButton(onClick = onCopyRoomId) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Room ID", tint = TextMuted, modifier = Modifier.size(14.dp))
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(statusColor.copy(alpha = 0.2f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(room.status.label, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
        }

        // Metadata row: Code, Mode, Duration, Turn, Rolls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${room.displayCode} • ${room.mode.displayName} (${room.variant.title})",
                color = PrimaryGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$durationText • T${room.turnCount} • ${room.totalRolls} rolls",
                color = TextMuted,
                fontFamily = MonoFontFamily,
                fontSize = 10.sp
            )
        }

        // Active Turn Banner
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0F172A))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = SecondaryNeon, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Current Turn: ${room.currentTurnPlayerName} (${room.currentTurnPlayerId})",
                color = TextWhite,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Players & Token Positions
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            room.players.forEachIndexed { idx, p ->
                val isTurn = idx == room.currentTurnIndex && room.status == MatchStatus.ACTIVE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isTurn) p.color.primaryColor.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(p.color.primaryColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "${p.playerName} (${p.playerId})${if (p.isAI) " [AI]" else ""}",
                                color = TextWhite,
                                fontSize = 11.sp,
                                fontWeight = if (isTurn) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = p.tokenSummary,
                                color = TextMuted,
                                fontFamily = MonoFontFamily,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (p.isConnected) AccentEmerald.copy(alpha = 0.2f) else LudoRed.copy(alpha = 0.2f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (p.isConnected) "ONLINE" else "OFFLINE",
                            color = if (p.isConnected) AccentEmerald else LudoRed,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        // Dice History Strip
        if (room.diceHistory.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Recent Server-Verified Rolls:", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    room.diceHistory.take(12).forEach { roll ->
                        val chipBorder = if (roll.isTestOverride) Color(0xFFF59E0B) else roll.playerColor.primaryColor
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF0F172A))
                                .border(1.dp, chipBorder.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${roll.playerColor.title.take(1)}:${roll.diceValue}${if (roll.isTestOverride) "*" else ""}",
                                color = if (roll.isTestOverride) Color(0xFFF59E0B) else TextWhite,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Match Result
        if (!room.winnerSummary.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(PrimaryGold.copy(alpha = 0.14f))
                    .border(1.dp, PrimaryGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = PrimaryGold, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = room.winnerSummary,
                    color = PrimaryGold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Admin Action Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (room.status == MatchStatus.ACTIVE || room.status == MatchStatus.WAITING) {
                Button(
                    onClick = onPause,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Pause, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pause", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            } else if (room.status == MatchStatus.PAUSED) {
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Resume", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (room.status != MatchStatus.COMPLETED && room.status != MatchStatus.CANCELLED) {
                Button(
                    onClick = onCancel,
                    colors = ButtonDefaults.buttonColors(containerColor = LudoRed),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cancel", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onOpenEvents,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = SecondaryNeon, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Events", color = SecondaryNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RoomEventsDialog(
    roomId: String,
    events: List<MatchEventRecord>,
    onDismiss: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceCard)
                .border(1.dp, SecondaryNeon.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("MATCH EVENT TIMELINE", color = SecondaryNeon, fontFamily = DisplayFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(roomId, color = TextMuted, fontFamily = MonoFontFamily, fontSize = 10.sp)
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", color = PrimaryGold, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (events.isEmpty()) {
                Text("No recorded events for this room yet.", color = TextMuted, fontSize = 12.sp)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(events) { ev ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0F172A))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "#${ev.sequenceNumber} • ${ev.eventType.label}",
                                    color = PrimaryGold,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = fmt.format(Date(ev.timestampMs)),
                                    color = TextMuted,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp
                                )
                            }
                            Text(ev.details, color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Actor: ${ev.actorId} | Hash: ${ev.stateHash}${if (ev.diceValue != null) " | Dice: ${ev.diceValue}" else ""}",
                                color = TextMuted,
                                fontFamily = MonoFontFamily,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
