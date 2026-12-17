package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.security.MatchAuthorityService
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun AdminTestingLabTab(
    liveRooms: List<AdminRoomSnapshot>,
    sessionToken: String?,
    matchAuthorityService: MatchAuthorityService,
    onLaunchPrivateTestGame: (playerCount: Int, variant: GameVariant, isTeamMode: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var launchCount by remember { mutableIntStateOf(4) }
    var launchVariant by remember { mutableStateOf(GameVariant.CLASSIC) }
    var launchTeamMode by remember { mutableStateOf(false) }

    val testRooms = remember(liveRooms) {
        liveRooms.filter {
            it.environment == MatchEnvironment.PRIVATE_TESTING &&
                it.status != MatchStatus.COMPLETED &&
                it.status != MatchStatus.CANCELLED
        }
    }

    var selectedRoomId by remember(testRooms) {
        mutableStateOf(testRooms.firstOrNull()?.roomId ?: "")
    }
    val selectedRoom = testRooms.firstOrNull { it.roomId == selectedRoomId } ?: testRooms.firstOrNull()

    var movePlayerIndex by remember(selectedRoom?.roomId) { mutableIntStateOf(0) }
    var moveTokenId by remember { mutableIntStateOf(0) }
    var moveSteps by remember { mutableIntStateOf(6) }
    var winnerPlayerIndex by remember(selectedRoom?.roomId) { mutableIntStateOf(0) }

    fun handleFeedback(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_testing_lab_tab")
    ) {
        // Explicit Isolation Banner with permanent bright TEST MODE badge
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AccentPurple.copy(alpha = 0.2f))
                    .border(1.5.dp, Color(0xFFD946EF), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Icon(Icons.Rounded.Science, contentDescription = null, tint = Color(0xFFE879F9), modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xFFD946EF))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text("TEST MODE", color = Color.White, fontFamily = MonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                        Text(
                            text = "PRIVATE ADMIN TESTING SANDBOX",
                            color = Color.White,
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Strictly isolated from Public Competitive matches, leaderboards, coins, and missions. Test controls are blocked on all non-testing rooms.",
                        color = Color(0xFFE9D5FF),
                        fontSize = 10.sp
                    )
                }
            }
        }

        // Launch New Isolated Test Match
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Launch Isolated Test Match", color = PrimaryGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(2, 4, 6).forEach { cnt ->
                        val active = launchCount == cnt
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) AccentPurple else Color(0xFF0F172A))
                                .border(1.dp, if (active) Color.White.copy(0.4f) else Color.White.copy(0.1f), RoundedCornerShape(8.dp))
                                .clickable { launchCount = cnt }
                                .padding(vertical = 8.dp)
                        ) {
                            Text("${cnt}P Test", color = if (active) Color.White else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    GameVariant.entries.forEach { v ->
                        val active = launchVariant == v
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color(v.badgeColorHex).copy(alpha = 0.3f) else Color(0xFF0F172A))
                                .border(1.dp, if (active) Color(v.badgeColorHex) else Color.White.copy(0.1f), RoundedCornerShape(8.dp))
                                .clickable { launchVariant = v }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(v.title, color = if (active) Color.White else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Team Mode (2v2 / 3v3)", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = launchTeamMode,
                        onCheckedChange = { launchTeamMode = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AccentPurple)
                    )
                }

                Button(
                    onClick = { onLaunchPrivateTestGame(launchCount, launchVariant, launchTeamMode) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("launch_private_test_btn")
                ) {
                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Launch Isolated Test Room", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Sandbox Room Selector & Interactive Test Controls
        if (selectedRoom == null) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .padding(20.dp)
                ) {
                    Text("No active Private Test Room yet.", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Launch a test room above to force dice, move tokens, simulate wins, and test disconnects.", color = TextMuted, fontSize = 11.sp)
                }
            }
        } else {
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
                    Text("Target Sandbox Room", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        testRooms.forEach { r ->
                            val active = r.roomId == selectedRoom.roomId
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) AccentPurple else Color(0xFF0F172A))
                                    .border(1.dp, if (active) Color.White.copy(0.4f) else Color.White.copy(0.1f), RoundedCornerShape(8.dp))
                                    .clickable { selectedRoomId = r.roomId }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("${r.displayCode} (${r.players.size}P)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // 1. Force Specific Next Dice
                    Text("1. Test Specific Dice Outcome (Next Roll Only)", color = PrimaryGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        val choices: List<Int?> = listOf(null, 1, 2, 3, 4, 5, 6)
                        choices.forEach { d ->
                            val active = selectedRoom.forcedTestDice == d
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) AccentPurple else Color(0xFF0F172A))
                                    .border(1.dp, if (active) PrimaryGold else Color.White.copy(0.12f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        scope.launch {
                                            when (val res = matchAuthorityService.setPrivateTestForcedDice(sessionToken, selectedRoom.roomId, d)) {
                                                is AdminActionResult.Success -> handleFeedback(if (d == null) "Cleared forced dice" else "Next test roll = $d")
                                                is AdminActionResult.Unauthorized -> handleFeedback(res.reason)
                                                is AdminActionResult.RateLimited -> handleFeedback(res.reason)
                                                is AdminActionResult.Rejected -> handleFeedback(res.reason)
                                            }
                                        }
                                    }
                                    .padding(vertical = 8.dp)
                            ) {
                                Text(d?.toString() ?: "Auto", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    // 2. Test Player Movement
                    Text("2. Test Player Token Movement", color = SecondaryNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        selectedRoom.players.forEachIndexed { idx, p ->
                            val active = movePlayerIndex == idx
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) p.color.primaryColor else Color(0xFF0F172A))
                                    .border(1.dp, p.color.primaryColor.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .clickable { movePlayerIndex = idx }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(p.playerName, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        (0..3).forEach { tid ->
                            val active = moveTokenId == tid
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) SecondaryNeon.copy(alpha = 0.3f) else Color(0xFF0F172A))
                                    .border(1.dp, if (active) SecondaryNeon else Color.White.copy(0.1f), RoundedCornerShape(8.dp))
                                    .clickable { moveTokenId = tid }
                                    .padding(vertical = 6.dp)
                            ) {
                                Text("Token #${tid + 1}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        (1..6).forEach { st ->
                            val active = moveSteps == st
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) AccentEmerald.copy(alpha = 0.35f) else Color(0xFF0F172A))
                                    .border(1.dp, if (active) AccentEmerald else Color.White.copy(0.1f), RoundedCornerShape(8.dp))
                                    .clickable { moveSteps = st }
                                    .padding(vertical = 6.dp)
                            ) {
                                Text("+$st", color = Color.White, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                when (val res = matchAuthorityService.executePrivateTestMove(
                                    sessionToken,
                                    selectedRoom.roomId,
                                    movePlayerIndex,
                                    moveTokenId,
                                    moveSteps
                                )) {
                                    is AdminActionResult.Success -> handleFeedback(res.message)
                                    is AdminActionResult.Unauthorized -> handleFeedback(res.reason)
                                    is AdminActionResult.RateLimited -> handleFeedback(res.reason)
                                    is AdminActionResult.Rejected -> handleFeedback(res.reason)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SecondaryNeon),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Execute Test Token Move", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    // 3. Simulate Winner Scenario
                    Text("3. Simulate Validated Winner Scenario", color = AccentEmerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        selectedRoom.players.forEachIndexed { idx, p ->
                            val active = winnerPlayerIndex == idx
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) p.color.primaryColor else Color(0xFF0F172A))
                                    .border(1.dp, p.color.primaryColor.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .clickable { winnerPlayerIndex = idx }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(p.playerName, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                when (val res = matchAuthorityService.simulatePrivateTestWinner(
                                    sessionToken,
                                    selectedRoom.roomId,
                                    winnerPlayerIndex
                                )) {
                                    is AdminActionResult.Success -> handleFeedback(res.message)
                                    is AdminActionResult.Unauthorized -> handleFeedback(res.reason)
                                    is AdminActionResult.RateLimited -> handleFeedback(res.reason)
                                    is AdminActionResult.Rejected -> handleFeedback(res.reason)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Simulate Validated Win", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    // 4. Test Disconnect & Reconnect
                    Text("4. Test Player Disconnect / Reconnect Sync", color = Color(0xFFF59E0B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    selectedRoom.players.forEach { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0F172A))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${p.playerName} (${if (p.isConnected) "ONLINE" else "DISCONNECTED"})",
                                color = if (p.isConnected) TextWhite else LudoRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        when (val res = matchAuthorityService.setPlayerConnection(
                                            roomId = selectedRoom.roomId,
                                            playerId = p.playerId,
                                            connected = !p.isConnected,
                                            adminSessionToken = sessionToken
                                        )) {
                                            is AdminActionResult.Success -> handleFeedback(res.message)
                                            is AdminActionResult.Unauthorized -> handleFeedback(res.reason)
                                            is AdminActionResult.RateLimited -> handleFeedback(res.reason)
                                            is AdminActionResult.Rejected -> handleFeedback(res.reason)
                                        }
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = if (p.isConnected) "Disconnect" else "Reconnect",
                                    color = if (p.isConnected) LudoRed else AccentEmerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                        // 5. Reset, Replay & Pause/Resume Sandbox Controls
                        Text("5. Reset, Replay & Match Lifecycle Controls", color = NeonGreenPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        when (val res = matchAuthorityService.resetTestMatch(sessionToken, selectedRoom.roomId)) {
                                            is AdminActionResult.Success -> handleFeedback(res.message)
                                            is AdminActionResult.Unauthorized -> handleFeedback(res.reason)
                                            is AdminActionResult.RateLimited -> handleFeedback(res.reason)
                                            is AdminActionResult.Rejected -> handleFeedback(res.reason)
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Reset Test Match", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        when (val res = matchAuthorityService.replayRecordedTestScenario(sessionToken, selectedRoom.roomId)) {
                                            is AdminActionResult.Success -> handleFeedback(res.message)
                                            is AdminActionResult.Unauthorized -> handleFeedback(res.reason)
                                            is AdminActionResult.RateLimited -> handleFeedback(res.reason)
                                            is AdminActionResult.Rejected -> handleFeedback(res.reason)
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Replay Scenario", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val res = if (selectedRoom.status == MatchStatus.PAUSED) {
                                            matchAuthorityService.resumeRoom(sessionToken, selectedRoom.roomId)
                                        } else {
                                            matchAuthorityService.pauseRoom(sessionToken, selectedRoom.roomId, "Paused in Test Lab")
                                        }
                                        val msg = when (res) {
                                            is AdminActionResult.Success -> res.message
                                            is AdminActionResult.Unauthorized -> res.reason
                                            is AdminActionResult.RateLimited -> res.reason
                                            is AdminActionResult.Rejected -> res.reason
                                        }
                                        handleFeedback(msg)
                                    }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = if (selectedRoom.status == MatchStatus.PAUSED) "Resume Test Room" else "Pause Test Room",
                                    color = PrimaryGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        var showTestLogs by remember { mutableStateOf(false) }
                        var testEvents by remember(selectedRoom.roomId, selectedRoom.totalRolls, selectedRoom.turnCount) {
                            mutableStateOf<List<MatchEventRecord>>(emptyList())
                        }
                        LaunchedEffect(showTestLogs, selectedRoom.roomId, selectedRoom.totalRolls, selectedRoom.turnCount) {
                            if (showTestLogs) {
                                val res = matchAuthorityService.getAuthorizedRoomEvents(sessionToken, selectedRoom.roomId)
                                if (res is AdminActionResult.Success) testEvents = res.data
                            }
                        }
                        OutlinedButton(
                            onClick = { showTestLogs = !showTestLogs },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (showTestLogs) "Hide Sandbox Event Logs" else "View Sandbox Event Logs",
                                color = SecondaryNeon,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (showTestLogs) {
                            testEvents.take(10).forEach { ev ->
                                Text(
                                    text = "#${ev.sequenceNumber} [${ev.eventType.label}] ${ev.details}",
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
