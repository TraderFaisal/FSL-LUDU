package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AdminDiceControlTab(
    liveRooms: List<AdminRoomSnapshot>,
    ownerActions: List<OwnerActionAuditRecord>,
    onToggleOwnerControl: (roomId: String, enabled: Boolean) -> Unit,
    onApplyDiceControl: (
        roomId: String,
        forcedNextDice: Int?,
        sequenceQueue: List<Int>,
        repeatTarget: Int?,
        repeatCount: Int,
        probabilityConfig: DiceProbabilityConfig?
    ) -> Unit
) {
    val activeRooms = remember(liveRooms) {
        liveRooms.filter { !it.status.isTerminal() }
    }
    var selectedRoomId by remember(activeRooms) {
        mutableStateOf(activeRooms.firstOrNull { it.environment != MatchEnvironment.PUBLIC_COMPETITIVE }?.roomId ?: activeRooms.firstOrNull()?.roomId)
    }
    val room = activeRooms.firstOrNull { it.roomId == selectedRoomId } ?: activeRooms.firstOrNull()

    var forcedNext by remember(room?.roomId, room?.forcedTestDice) { mutableStateOf(room?.forcedTestDice) }
    var queueText by remember(room?.roomId) { mutableStateOf("") }
    var repeatTarget by remember(room?.roomId) { mutableStateOf<Int?>(null) }
    var repeatCountText by remember(room?.roomId) { mutableStateOf("0") }
    var weights by remember(room?.roomId, room?.diceProbabilityConfig) {
        mutableStateOf(room?.diceProbabilityConfig ?: DiceProbabilityConfig.FAIR_UNIFORM)
    }

    val totalPct = weights.totalPercent()
    val weightsValid = weights.isValid()
    val isPublicLocked = room?.environment == MatchEnvironment.PUBLIC_COMPETITIVE

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_dice_control_tab")
    ) {
        item {
            RoomSelectorCard(
                title = "OWNER DICE & PROBABILITY ENGINE",
                subtitle = "Controls apply strictly to Private Testing & Local Pass & Play rooms. Public competitive matches stay cryptographically fair.",
                rooms = activeRooms,
                selectedRoomId = room?.roomId,
                onSelectRoom = { selectedRoomId = it }
            )
        }

        if (room == null) {
            item {
                EmptyOwnerCard("No active match room found. Start a Private Test or Pass & Play match to control dice.")
            }
        } else {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, if (isPublicLocked) LudoRed else GlassBorderGreen.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isPublicLocked) {
                        Text(
                            text = "FAIR-PLAY LOCK: Public Competitive rooms cannot be modified by Owner Dice Controls.",
                            color = LudoRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Owner-Controlled Match Mode", color = NeonGreenGlow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (room.isOwnerControlled) "ACTIVE • ${room.diceControlSummary.ifBlank { "Ready for overrides" }}" else "INACTIVE • Standard RNG",
                                    color = TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = room.isOwnerControlled,
                                onCheckedChange = { onToggleOwnerControl(room.roomId, it) },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = NeonGreenPrimary),
                                modifier = Modifier.testTag("dice_owner_mode_switch")
                            )
                        }
                    }

                    Text("Force Next Dice Outcome (1-6)", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        (1..6).forEach { face ->
                            val selected = forcedNext == face
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) NeonGreenPrimary else SurfaceDark)
                                    .border(1.dp, if (selected) NeonGreenGlow else SurfaceCardBorder, RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isPublicLocked) {
                                        forcedNext = if (selected) null else face
                                    }
                                    .testTag("dice_force_$face")
                            ) {
                                Text("$face", color = if (selected) Color.Black else TextWhite, fontFamily = MonoFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = queueText,
                        onValueChange = { queueText = it.filter { c -> c in '1'..'6' || c == ',' || c == ' ' } },
                        label = { Text("Sequence Queue (e.g. 6,6,4,2)") },
                        singleLine = true,
                        enabled = !isPublicLocked,
                        modifier = Modifier.fillMaxWidth().testTag("dice_sequence_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = repeatTarget?.toString() ?: "",
                            onValueChange = { v -> repeatTarget = v.filter { it in '1'..'6' }.takeLast(1).toIntOrNull() },
                            label = { Text("Repeat Face (1-6)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = !isPublicLocked,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = repeatCountText,
                            onValueChange = { repeatCountText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Repeat Count") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = !isPublicLocked,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = SurfaceCardBorder)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("6-Face Probability Weights", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Sum: $totalPct% ${if (weightsValid) "OK" else "(Must be 100%)"}",
                            color = if (weightsValid) NeonGreenGlow else LudoRed,
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf(
                            DiceProbabilityConfig.FAIR_UNIFORM,
                            DiceProbabilityConfig.HIGH_SIX_30,
                            DiceProbabilityConfig.CLUTCH_FIVE_SIX,
                            DiceProbabilityConfig.AGGRESSIVE_START
                        ).forEach { preset ->
                            FilterChipPill(preset.presetName, weights.presetName == preset.presetName && weightsValid) {
                                weights = preset
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        val faceVals = weights.weightsList()
                        faceVals.forEachIndexed { idx, pct ->
                            OutlinedTextField(
                                value = pct.toString(),
                                onValueChange = { raw ->
                                    val v = (raw.filter { it.isDigit() }.toIntOrNull() ?: 0).coerceIn(0, 100)
                                    weights = when (idx) {
                                        0 -> weights.copy(face1Pct = v, presetName = "Custom")
                                        1 -> weights.copy(face2Pct = v, presetName = "Custom")
                                        2 -> weights.copy(face3Pct = v, presetName = "Custom")
                                        3 -> weights.copy(face4Pct = v, presetName = "Custom")
                                        4 -> weights.copy(face5Pct = v, presetName = "Custom")
                                        else -> weights.copy(face6Pct = v, presetName = "Custom")
                                    }
                                },
                                label = { Text("${idx + 1}%") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                enabled = !isPublicLocked,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                forcedNext = null
                                queueText = ""
                                repeatTarget = null
                                repeatCountText = "0"
                                weights = DiceProbabilityConfig.FAIR_UNIFORM
                                onApplyDiceControl(room.roomId, null, emptyList(), null, 0, DiceProbabilityConfig.FAIR_UNIFORM)
                            },
                            enabled = !isPublicLocked,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Reset Fair", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                val parsedQueue = queueText.split(",", " ").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..6 }
                                val rCount = repeatCountText.toIntOrNull() ?: 0
                                onApplyDiceControl(room.roomId, forcedNext, parsedQueue, repeatTarget, rCount, weights)
                            },
                            enabled = !isPublicLocked && weightsValid,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreenPrimary),
                            modifier = Modifier.weight(1.4f).heightIn(min = 48.dp).testTag("apply_dice_control_btn")
                        ) {
                            Text("Apply Dice Controls", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }

            item {
                Text("RECENT ROOM DICE ROLLS (${room.diceHistory.size})", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            items(room.diceHistory.take(12), key = { it.eventId }) { roll ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.dp, if (roll.isTestOverride) PrimaryGold.copy(alpha = 0.5f) else SurfaceCardBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("#${roll.sequenceNumber} • ${roll.playerName} (${roll.playerColor.title})", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(roll.validationStatus.label, color = if (roll.isTestOverride) PrimaryGold else NeonGreenGlow, fontFamily = MonoFontFamily, fontSize = 9.sp)
                        Text("${roll.diceValue}", color = NeonGreenGlow, fontFamily = MonoFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        val diceAudit = ownerActions.filter { it.targetType == "DICE" }.take(6)
        if (diceAudit.isNotEmpty()) {
            item { Text("OWNER DICE AUDIT LOG", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            items(diceAudit, key = { it.id }) { act ->
                OwnerAuditRow(act)
            }
        }
    }
}

@Composable
fun AdminColorControlTab(
    liveRooms: List<AdminRoomSnapshot>,
    onAssignColorAndUid: (roomId: String, seatIndex: Int, newColor: PlayerColor, newUid: String?, newName: String?) -> Unit,
    onSetNextTurn: (roomId: String, seatIndex: Int) -> Unit,
    onControlToken: (roomId: String, seatIndex: Int, tokenId: Int, action: OwnerTokenControlAction, steps: Int) -> Unit
) {
    val activeRooms = remember(liveRooms) { liveRooms.filter { !it.status.isTerminal() } }
    var selectedRoomId by remember(activeRooms) {
        mutableStateOf(activeRooms.firstOrNull { it.environment != MatchEnvironment.PUBLIC_COMPETITIVE }?.roomId ?: activeRooms.firstOrNull()?.roomId)
    }
    val room = activeRooms.firstOrNull { it.roomId == selectedRoomId } ?: activeRooms.firstOrNull()
    val isPublicLocked = room?.environment == MatchEnvironment.PUBLIC_COMPETITIVE

    var editingSeatIndex by remember { mutableStateOf<Int?>(null) }
    var editUid by remember { mutableStateOf("") }
    var editName by remember { mutableStateOf("") }
    var editColor by remember { mutableStateOf(PlayerColor.RED) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_color_control_tab")
    ) {
        item {
            RoomSelectorCard(
                title = "PLAYER COLOR, UID, TURN & TOKEN CONTROL",
                subtitle = "Reassign seat colors (with duplicate swap), update UID/names, shift turn order, and adjust tokens in non-public rooms.",
                rooms = activeRooms,
                selectedRoomId = room?.roomId,
                onSelectRoom = { selectedRoomId = it }
            )
        }

        if (room == null) {
            item { EmptyOwnerCard("No active match room available.") }
        } else {
            if (isPublicLocked) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LudoRed.copy(alpha = 0.14f))
                            .border(1.dp, LudoRed, RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text("PUBLIC ROOM LOCKED: Player colors, UIDs, turns, and tokens are protected by Fair-Play rules.", color = LudoRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            items(room.players.size) { seatIdx ->
                val player = room.players[seatIdx]
                val isTurn = room.currentTurnIndex == seatIdx
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, if (isTurn) NeonGreenGlow else player.color.primaryColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(player.color.primaryColor))
                            Column {
                                Text("Seat #${seatIdx + 1}: ${player.playerName} (${player.color.title})", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text("UID: ${player.playerId} • Finished: ${player.finishedCount}/4 • ${player.tokenSummary}", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 10.sp)
                            }
                        }
                        if (isTurn) {
                            Text("CURRENT TURN", color = NeonGreenGlow, fontFamily = MonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        OutlinedButton(
                            onClick = {
                                editingSeatIndex = seatIdx
                                editUid = player.playerId
                                editName = player.playerName
                                editColor = player.color
                            },
                            enabled = !isPublicLocked,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Edit Color / UID", color = PrimaryGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onSetNextTurn(room.roomId, seatIdx) },
                            enabled = !isPublicLocked && !isTurn,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Set Next Turn", color = NeonGreenGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OwnerTokenControlAction.entries.forEach { act ->
                            OutlinedButton(
                                onClick = { onControlToken(room.roomId, seatIdx, 0, act, 2) },
                                enabled = !isPublicLocked,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("T1 ${act.label.substringBefore(" ")}", color = SecondaryNeon, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingSeatIndex != null && room != null) {
        val seatIdx = editingSeatIndex!!
        AlertDialog(
            onDismissRequest = { editingSeatIndex = null },
            containerColor = GlassSurfaceCard,
            title = { Text("Assign Seat #${seatIdx + 1} Color & UID", color = NeonGreenGlow, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Player Display Name") }, singleLine = true)
                    OutlinedTextField(value = editUid, onValueChange = { editUid = it }, label = { Text("Assigned Player UID") }, singleLine = true)
                    Text("Target Color (swaps automatically if occupied):", color = TextMuted, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        PlayerColor.entries.forEach { color ->
                            val selected = editColor == color
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) color.primaryColor else SurfaceDark)
                                    .border(1.dp, color.primaryColor, RoundedCornerShape(10.dp))
                                    .clickable { editColor = color }
                                    .padding(horizontal = 10.dp)
                            ) {
                                Text(color.title, color = if (selected) Color.Black else color.primaryColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAssignColorAndUid(room.roomId, seatIdx, editColor, editUid.trim().ifBlank { null }, editName.trim().ifBlank { null })
                        editingSeatIndex = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreenPrimary),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Apply Assignment", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSeatIndex = null }) { Text("Cancel", color = TextMuted) }
            }
        )
    }
}

@Composable
fun AdminWinnerManagementTab(
    liveRooms: List<AdminRoomSnapshot>,
    ownerActions: List<OwnerActionAuditRecord>,
    onDeclareModifiedWinner: (roomId: String, seatIndex: Int, reason: String) -> Unit
) {
    val openRooms = remember(liveRooms) { liveRooms.filter { !it.status.isTerminal() } }
    var selectedRoomId by remember(openRooms) {
        mutableStateOf(openRooms.firstOrNull { it.environment != MatchEnvironment.PUBLIC_COMPETITIVE }?.roomId ?: openRooms.firstOrNull()?.roomId)
    }
    val room = openRooms.firstOrNull { it.roomId == selectedRoomId } ?: openRooms.firstOrNull()
    var winnerSeat by remember(room?.roomId) { mutableIntStateOf(0) }
    var reason by remember(room?.roomId) { mutableStateOf("Owner-verified private match conclusion") }
    var confirmDialogOpen by remember { mutableStateOf(false) }

    val isPublicLocked = room?.environment == MatchEnvironment.PUBLIC_COMPETITIVE

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_winner_mgmt_tab")
    ) {
        item {
            RoomSelectorCard(
                title = "WINNER MANAGEMENT & OWNER OVERRIDE",
                subtitle = "Natural Ludo wins remain VERIFIED. Explicit Owner winner assignments are permanently tagged OWNER_MODIFIED.",
                rooms = openRooms,
                selectedRoomId = room?.roomId,
                onSelectRoom = { selectedRoomId = it }
            )
        }

        if (room != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, if (isPublicLocked) LudoRed else PrimaryGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isPublicLocked) {
                        Text("PUBLIC ROOM PROTECTED: Winner overrides are blocked on public competitive matches.", color = LudoRed, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    } else {
                        Text("Select Winner Seat / Team", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            room.players.forEachIndexed { idx, p ->
                                FilterChipPill("${p.playerName} (${p.color.title})", winnerSeat == idx) { winnerSeat = idx }
                            }
                        }
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("Audit Reason (stored permanently)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { confirmDialogOpen = true },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("owner_declare_winner_btn")
                        ) {
                            Text("Declare OWNER_MODIFIED Winner", color = Color.Black, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        } else {
            item { EmptyOwnerCard("No active match awaiting winner confirmation.") }
        }

        val completedRooms = liveRooms.filter { it.winnerVerification != null }.take(8)
        if (completedRooms.isNotEmpty()) {
            item { Text("VERIFIED & OWNER-MODIFIED RESULTS", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            items(completedRooms, key = { it.roomId }) { snap ->
                val v = snap.winnerVerification!!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(
                            1.dp,
                            if (v.verificationStatus == MatchVerificationStatus.OWNER_MODIFIED) PrimaryGold else NeonGreenPrimary.copy(alpha = 0.4f),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${snap.displayCode} • ${v.verifiedWinnerName ?: snap.winnerSummary.orEmpty()}", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(v.verificationStatus.label, color = if (v.verificationStatus == MatchVerificationStatus.OWNER_MODIFIED) PrimaryGold else NeonGreenGlow, fontFamily = MonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    Text(v.verificationNotes, color = TextMuted, fontSize = 10.sp)
                }
            }
        }
    }

    if (confirmDialogOpen && room != null) {
        val candidate = room.players.getOrNull(winnerSeat)
        AlertDialog(
            onDismissRequest = { confirmDialogOpen = false },
            containerColor = GlassSurfaceCard,
            title = { Text("Confirm Owner-Modified Winner?", color = PrimaryGold, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Room ${room.displayCode} will be closed with ${candidate?.playerName ?: "selected player"} as winner and marked OWNER_MODIFIED in audit logs.",
                    color = TextWhite,
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeclareModifiedWinner(room.roomId, winnerSeat, reason)
                        confirmDialogOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGold),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Confirm Override", color = Color.Black, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDialogOpen = false }) { Text("Cancel", color = TextMuted) }
            }
        )
    }
}

@Composable
fun AdminGoogleAuthTab(
    userEmail: String,
    userUid: String,
    isEmailVerified: Boolean,
    currentUserRole: UserRole,
    mfaVerifiedThisSession: Boolean,
    loginActivities: List<LoginActivityRecord>,
    onLogoutAdmin: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm", Locale.getDefault()) }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_google_auth_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassSurfaceCard)
                    .border(1.dp, GlassBorderGreen.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("GOOGLE AUTHENTICATION & ADMIN RBAC SESSION", color = NeonGreenGlow, fontSize = 13.sp, fontWeight = FontWeight.Black)
                Text("Email: $userEmail", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("UID: $userUid", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadgePill(if (isEmailVerified) "EMAIL VERIFIED" else "UNVERIFIED", isEmailVerified)
                    StatusBadgePill("ROLE: ${currentUserRole.name}", currentUserRole.isStaff())
                    StatusBadgePill(if (mfaVerifiedThisSession) "PASSCODE OK" else "PASSCODE LOCKED", mfaVerifiedThisSession)
                }
                OutlinedButton(
                    onClick = onLogoutAdmin,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Lock Owner Admin Session", color = LudoRed, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Text("RECENT GOOGLE SIGN-IN EVENTS (${loginActivities.size})", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        items(loginActivities.take(20), key = { it.docId.ifBlank { "${it.timestampMs}_${it.uid}" } }) { act ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceCard)
                    .border(1.dp, if (act.suspicious) LudoRed.copy(alpha = 0.5f) else SurfaceCardBorder, RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(act.email.ifBlank { act.uid }, color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(fmt.format(Date(act.timestampMs.coerceAtLeast(1L))), color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                }
                Text("${act.eventType} • ${act.deviceInfo}", color = TextMuted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun RoomSelectorCard(
    title: String,
    subtitle: String,
    rooms: List<AdminRoomSnapshot>,
    selectedRoomId: String?,
    onSelectRoom: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GlassSurfaceCard)
            .border(1.dp, GlassBorderGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = NeonGreenGlow, fontSize = 13.sp, fontWeight = FontWeight.Black)
        Text(subtitle, color = TextMuted, fontSize = 10.sp)
        if (rooms.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                rooms.forEach { snap ->
                    FilterChipPill("${snap.displayCode} (${snap.environment.badgeText})", snap.roomId == selectedRoomId) {
                        onSelectRoom(snap.roomId)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyOwnerCard(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceCard)
            .padding(18.dp)
    ) {
        Text(message, color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) NeonGreenPrimary else SurfaceDark)
            .border(1.dp, if (selected) NeonGreenGlow else SurfaceCardBorder, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, color = if (selected) Color.Black else TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatusBadgePill(label: String, ok: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (ok) NeonGreenPrimary.copy(alpha = 0.16f) else LudoRed.copy(alpha = 0.16f))
            .border(1.dp, if (ok) NeonGreenPrimary else LudoRed, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(label, color = if (ok) NeonGreenGlow else LudoRed, fontFamily = MonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun OwnerAuditRow(act: OwnerActionAuditRecord) {
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm", Locale.getDefault()) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceCard)
            .border(1.dp, SurfaceCardBorder, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(act.action, color = NeonGreenGlow, fontFamily = MonoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(fmt.format(Date(act.timestampMs)), color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
        }
        Text(act.details, color = TextWhite, fontSize = 11.sp)
    }
}
