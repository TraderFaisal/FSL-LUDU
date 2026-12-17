package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun PlayerAiAssistantDialog(
    messages: List<PlayerAiChatMessage>,
    aiState: AiUiState,
    remainingQuota: Int,
    aiEnabled: Boolean,
    onSendPrompt: (String) -> Unit,
    onClearChat: () -> Unit,
    onDismiss: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var inputText by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = SurfaceCard,
            border = BorderStroke(1.2.dp, SecondaryNeon.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .testTag("player_ai_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(SecondaryNeon.copy(alpha = 0.16f))
                                .border(1.dp, SecondaryNeon, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "AI Coach",
                                tint = SecondaryNeon,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "FSL LUDO AI COACH",
                                color = TextWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = if (aiEnabled) "Daily quota left: $remainingQuota" else "AI disabled by admin",
                                color = if (aiEnabled) AccentEmerald else LudoRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onClearChat) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear AI chat", tint = TextMuted)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close AI Coach", tint = TextWhite)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Quick prompts
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        "How do safe zones & captures work?",
                        "Best 2v2 Team Mode strategy?",
                        "Explain Snake Ludo rules",
                        "How do bKash store orders verify?"
                    ).forEach { quick ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceDark)
                                .border(1.dp, SecondaryNeon.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .clickable(enabled = aiEnabled && aiState !is AiUiState.Loading && aiState !is AiUiState.Streaming) {
                                    onSendPrompt(quick)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(quick, color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Chat stream
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceDark)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (messages.isEmpty() && aiState !is AiUiState.Streaming && aiState !is AiUiState.Loading) {
                        item {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp)
                            ) {
                                Icon(Icons.Rounded.Psychology, contentDescription = null, tint = SecondaryNeon, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Ask about Ludo rules, Snake Ludo strategy, Team 2v2 tactics, or support FAQ.",
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    items(messages, key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 280.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (msg.isUser) AccentBlue.copy(alpha = 0.28f) else SurfaceCard)
                                    .border(
                                        1.dp,
                                        if (msg.isUser) AccentBlue.copy(alpha = 0.5f) else SecondaryNeon.copy(alpha = 0.3f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(10.dp)
                            ) {
                                Text(msg.text, color = TextWhite, fontSize = 12.sp, lineHeight = 17.sp)
                                if (!msg.isUser && msg.modelUsed.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Model: ${msg.modelUsed}",
                                        color = TextMuted,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    }

                    if (aiState is AiUiState.Loading) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(6.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SecondaryNeon)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Thinking...", color = SecondaryNeon, fontSize = 12.sp)
                            }
                        }
                    } else if (aiState is AiUiState.Streaming) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceCard)
                                    .border(1.dp, SecondaryNeon.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .padding(10.dp)
                            ) {
                                Text(aiState.text, color = TextWhite, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                        }
                    } else if (aiState is AiUiState.Error) {
                        item {
                            Text(
                                text = aiState.message,
                                color = LudoRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Input row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Ask Ludo Coach...", fontSize = 12.sp) },
                        singleLine = true,
                        enabled = aiEnabled,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (inputText.isNotBlank()) {
                                onSendPrompt(inputText)
                                inputText = ""
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite,
                            focusedBorderColor = SecondaryNeon,
                            unfocusedBorderColor = SurfaceCardBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_ai_input")
                    )

                    Button(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSendPrompt(inputText)
                                inputText = ""
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        },
                        enabled = aiEnabled && inputText.isNotBlank() && aiState !is AiUiState.Loading && aiState !is AiUiState.Streaming,
                        colors = ButtonDefaults.buttonColors(containerColor = SecondaryNeon),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("player_ai_send_btn")
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = "Send prompt", tint = TextDark, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun SupportCenterDialog(
    myTickets: List<SupportTicket>,
    feedbackMessage: String?,
    onConsumeFeedback: () -> Unit,
    onSubmitTicket: (subject: String, message: String, category: String) -> Unit,
    onSubmitReport: (targetUid: String, targetRoomId: String, reason: String, details: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val fmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Tickets, 1 = Report Abuse
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Gameplay") }

    var reportTarget by remember { mutableStateOf("") }
    var reportRoom by remember { mutableStateOf("") }
    var reportReason by remember { mutableStateOf("Suspicious Gameplay") }
    var reportDetails by remember { mutableStateOf("") }

    LaunchedEffect(feedbackMessage) {
        if (!feedbackMessage.isNullOrBlank()) {
            Toast.makeText(context, feedbackMessage, Toast.LENGTH_SHORT).show()
            onConsumeFeedback()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = SurfaceCard,
            border = BorderStroke(1.2.dp, PrimaryGold.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .testTag("support_center_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = PrimaryGold, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Player Support & Reports", color = TextWhite, fontFamily = DisplayFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close support", tint = TextWhite)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Support Tickets" to 0, "Report Player/Room" to 1).forEach { (label, idx) ->
                        val active = activeTab == idx
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) AccentBlue else SurfaceDark)
                                .border(1.dp, if (active) AccentBlue else SurfaceCardBorder, RoundedCornerShape(10.dp))
                                .clickable { activeTab = idx }
                        ) {
                            Text(label, color = if (active) Color.White else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    if (activeTab == 0) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceDark)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Open New Ticket", color = PrimaryGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    listOf("Gameplay", "Payments", "Account", "Bug").forEach { cat ->
                                        val selected = category == cat
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (selected) Color(0xFFE2136E) else SurfaceCard)
                                                .clickable { category = cat }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(cat, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = subject,
                                    onValueChange = { subject = it },
                                    label = { Text("Subject") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = message,
                                    onValueChange = { message = it },
                                    label = { Text("Describe your issue") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        onSubmitTicket(subject, message, category)
                                        subject = ""
                                        message = ""
                                    },
                                    enabled = subject.trim().length >= 2 && message.trim().length >= 2,
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text("Submit Support Ticket", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        item {
                            Text("MY TICKETS (${myTickets.size})", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        items(myTickets, key = { it.docId.ifBlank { "${it.timestampMs}_${it.subject}" } }) { ticket ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SurfaceDark)
                                    .border(1.dp, SurfaceCardBorder, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(ticket.subject, color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(ticket.statusEnum().label, color = PrimaryGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(ticket.message, color = TextMuted, fontSize = 11.sp)
                                if (ticket.adminReply.isNotBlank()) {
                                    Text("Admin Reply: ${ticket.adminReply}", color = AccentEmerald, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text("${ticket.category} • ${fmt.format(Date(ticket.timestampMs.coerceAtLeast(1L)))}", color = TextMuted, fontSize = 9.sp)
                            }
                        }
                    } else {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SurfaceDark)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Report Cheating or Abuse", color = LudoRed, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = reportTarget,
                                    onValueChange = { reportTarget = it },
                                    label = { Text("Reported Player Name or UID") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = reportRoom,
                                    onValueChange = { reportRoom = it },
                                    label = { Text("Room Code / Match ID (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = reportReason,
                                    onValueChange = { reportReason = it },
                                    label = { Text("Reason") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = reportDetails,
                                    onValueChange = { reportDetails = it },
                                    label = { Text("Additional Details") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        onSubmitReport(reportTarget, reportRoom, reportReason, reportDetails)
                                        reportTarget = ""
                                        reportRoom = ""
                                        reportDetails = ""
                                    },
                                    enabled = reportReason.trim().length >= 2,
                                    colors = ButtonDefaults.buttonColors(containerColor = LudoRed),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text("Submit Moderator Report", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MaintenanceModeOverlay(
    message: String,
    onOpenSupport: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("maintenance_overlay")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(SurfaceCard)
                .border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(22.dp))
                .padding(24.dp)
        ) {
            Icon(Icons.Rounded.Engineering, contentDescription = "Maintenance", tint = Color(0xFFF59E0B), modifier = Modifier.size(48.dp))
            Text("MAINTENANCE IN PROGRESS", color = PrimaryGold, fontFamily = DisplayFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Text(message.ifBlank { "Scheduled maintenance in progress. Please check back shortly." }, color = TextWhite, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp)
            Button(
                onClick = onOpenSupport,
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Contact Support", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Sign Out", color = LudoRed, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun AccountStatusGateScreen(
    status: AccountStatus,
    reason: String,
    onOpenSupport: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("account_status_gate")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(SurfaceCard)
                .border(1.5.dp, LudoRed, RoundedCornerShape(22.dp))
                .padding(24.dp)
        ) {
            Icon(Icons.Rounded.GppBad, contentDescription = "Account Restricted", tint = LudoRed, modifier = Modifier.size(48.dp))
            Text("ACCOUNT ${status.title.uppercase()}", color = LudoRed, fontFamily = DisplayFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Black)
            Text(
                text = reason.ifBlank { "Your account access has been restricted by an administrator." },
                color = TextWhite,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onOpenSupport,
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Submit Appeal Ticket", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Sign Out", color = TextWhite, fontWeight = FontWeight.Bold)
            }
        }
    }
}
