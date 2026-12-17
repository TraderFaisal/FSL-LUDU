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
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

private val BkashAccent = Color(0xFFE2136E)

@Composable
fun AdminUsersManagementTab(
    users: List<UserCloudProfile>,
    loginActivities: List<LoginActivityRecord>,
    reports: List<UserReport>,
    playerRiskProfiles: List<PlayerRiskProfile> = emptyList(),
    onUpdateUserStatus: (targetUid: String, status: AccountStatus, reason: String, suspiciousFlags: Int, rateLimitedUntilMs: Long) -> Unit,
    onReviewReport: (reportId: String, status: String, note: String) -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<AccountStatus?>(null) }
    var subTab by remember { mutableIntStateOf(0) } // 0=Users, 1=Reports

    var selectedUserForAction by remember { mutableStateOf<UserCloudProfile?>(null) }
    var targetStatus by remember { mutableStateOf(AccountStatus.SUSPENDED) }
    var actionReason by remember { mutableStateOf("") }
    var inspectedUser by remember { mutableStateOf<UserCloudProfile?>(null) }

    val filteredUsers = remember(users, searchQuery, statusFilter) {
        users.filter { u ->
            val matchesQuery = searchQuery.isBlank() ||
                u.displayName.contains(searchQuery, true) ||
                u.email.contains(searchQuery, true) ||
                u.uid.contains(searchQuery, true)
            val matchesStatus = statusFilter == null || u.statusEnum() == statusFilter
            matchesQuery && matchesStatus
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_users_tab")
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                UserFilterPill("Directory (${users.size})", subTab == 0) { subTab = 0 }
                UserFilterPill("User Reports (${reports.count { it.status == "OPEN" }} open)", subTab == 1) { subTab = 1 }
            }
        }

        if (subTab == 0) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by name, email, or UID...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_users_search")
                )
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    UserFilterPill("All (${users.size})", statusFilter == null) { statusFilter = null }
                    AccountStatus.entries.forEach { st ->
                        UserFilterPill("${st.title} (${users.count { it.statusEnum() == st }})", statusFilter == st) {
                            statusFilter = st
                        }
                    }
                }
            }

            if (filteredUsers.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceCard).padding(20.dp)
                    ) {
                        Text("No matching users found.", color = TextMuted, fontSize = 12.sp)
                    }
                }
            } else {
                items(filteredUsers, key = { it.uid.ifBlank { it.docId } }) { user ->
                    val status = user.statusEnum()
                    val statusColor = when (status) {
                        AccountStatus.ACTIVE -> AccentEmerald
                        AccountStatus.SUSPENDED -> Color(0xFFF59E0B)
                        AccountStatus.BANNED -> LudoRed
                    }
                    val rateLimitedNow = user.rateLimitedUntilMs > System.currentTimeMillis()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceCard)
                            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(user.displayName.ifBlank { "Player" }, color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(user.roleEnum().title, color = SecondaryNeon, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(user.email.ifBlank { user.uid }, color = TextMuted, fontSize = 11.sp)
                                Text("UID: ${user.uid}", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                            }
                            val riskProfile = playerRiskProfiles.firstOrNull {
                                it.playerId == user.uid || it.playerName.equals(user.displayName, ignoreCase = true)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(status.title.uppercase(), color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                if (riskProfile != null) {
                                    val riskCol = if (riskProfile.riskScore >= 50) LudoRed else if (riskProfile.riskScore >= 20) PrimaryGold else NeonGreenPrimary
                                    Text("Risk: ${riskProfile.riskScore} (${riskProfile.pendingReviewCount} pend)", color = riskCol, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                if (user.suspiciousFlags > 0) {
                                    Text("${user.suspiciousFlags} flags", color = LudoRed, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                if (rateLimitedNow) {
                                    Text("RATE LIMITED", color = Color(0xFFF59E0B), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Text(
                            text = "Lv.${user.level} • ${user.coins} Coins • ${user.wins}W/${user.losses}L • Last login: ${if (user.lastLoginAtMs > 0) fmt.format(Date(user.lastLoginAtMs)) else "Never"}",
                            color = CoinGold,
                            fontSize = 10.sp
                        )

                        if (user.suspensionReason.isNotBlank() && status != AccountStatus.ACTIVE) {
                            Text("Reason: ${user.suspensionReason}", color = LudoRed, fontSize = 10.sp)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { inspectedUser = user },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Profile & Logins", color = TextWhite, fontSize = 10.sp)
                            }
                            if (status == AccountStatus.ACTIVE) {
                                Button(
                                    onClick = {
                                        selectedUserForAction = user
                                        targetStatus = AccountStatus.SUSPENDED
                                        actionReason = ""
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Suspend", color = TextDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        selectedUserForAction = user
                                        targetStatus = AccountStatus.BANNED
                                        actionReason = ""
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = LudoRed),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Ban", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        onUpdateUserStatus(user.uid, AccountStatus.ACTIVE, "", user.suspiciousFlags, 0L)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Restore / Unban", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (reports.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceCard).padding(20.dp)) {
                        Text("No user or match reports submitted.", color = TextMuted, fontSize = 12.sp)
                    }
                }
            } else {
                items(reports, key = { it.docId.ifBlank { "${it.timestampMs}_${it.reason}" } }) { report ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceCard)
                            .border(1.dp, if (report.status == "OPEN") LudoRed.copy(alpha = 0.5f) else SurfaceCardBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(report.reason, color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(report.status, color = if (report.status == "OPEN") LudoRed else AccentEmerald, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                        if (report.targetUid.isNotBlank() || report.targetRoomId.isNotBlank()) {
                            Text("Target: ${report.targetUid} | Room: ${report.targetRoomId}", color = SecondaryNeon, fontFamily = MonoFontFamily, fontSize = 10.sp)
                        }
                        if (report.details.isNotBlank()) {
                            Text(report.details, color = TextMuted, fontSize = 11.sp)
                        }
                        if (report.status == "OPEN") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onReviewReport(report.docId, "RESOLVED", "Reviewed & actioned by moderator") },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Resolve", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onReviewReport(report.docId, "DISMISSED", "No violation found") },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Text("Dismiss", color = TextMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedUserForAction != null) {
        val u = selectedUserForAction!!
        Dialog(onDismissRequest = { selectedUserForAction = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceCard,
                modifier = Modifier.fillMaxWidth(0.9f)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${targetStatus.title} ${u.displayName}", color = LudoRed, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = actionReason,
                        onValueChange = { actionReason = it },
                        label = { Text("Reason (logged in audit trail)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { selectedUserForAction = null }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text("Cancel", color = TextWhite)
                        }
                        Button(
                            onClick = {
                                onUpdateUserStatus(
                                    u.uid,
                                    targetStatus,
                                    actionReason.ifBlank { "Administrative ${targetStatus.title}" },
                                    u.suspiciousFlags + 1,
                                    u.rateLimitedUntilMs
                                )
                                selectedUserForAction = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LudoRed),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Confirm ${targetStatus.title}", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (inspectedUser != null) {
        val u = inspectedUser!!
        val userLogins = loginActivities.filter { it.uid == u.uid }
        Dialog(onDismissRequest = { inspectedUser = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceCard,
                modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.75f)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(u.displayName, color = PrimaryGold, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        IconButton(onClick = { inspectedUser = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextWhite)
                        }
                    }
                    Text("Email: ${u.email}", color = TextWhite, fontSize = 12.sp)
                    Text("Registered: ${u.createdAt?.toDate()?.let { fmt.format(it) } ?: "Active"}", color = TextMuted, fontSize = 11.sp)
                    Text("Stats: ${u.totalMatches} matches (${u.winRate}% WR), ${u.tokensCaptured} captures, ${u.sixesRolled} sixes", color = SecondaryNeon, fontSize = 11.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val nextLimit = if (u.rateLimitedUntilMs > System.currentTimeMillis()) 0L else System.currentTimeMillis() + 3_600_000L
                                onUpdateUserStatus(u.uid, u.statusEnum(), u.suspensionReason, u.suspiciousFlags, nextLimit)
                                inspectedUser = null
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(if (u.rateLimitedUntilMs > System.currentTimeMillis()) "Lift Rate Limit" else "Rate Limit 1h", color = Color(0xFFF59E0B), fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                onUpdateUserStatus(u.uid, u.statusEnum(), u.suspensionReason, u.suspiciousFlags + 1, u.rateLimitedUntilMs)
                                inspectedUser = null
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Flag Suspicious", color = LudoRed, fontSize = 11.sp)
                        }
                    }

                    Text("RECENT LOGIN ACTIVITY (${userLogins.size})", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(userLogins) { login ->
                            Column(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(SurfaceDark).padding(8.dp)
                            ) {
                                Text("${login.eventType} • ${fmt.format(Date(login.timestampMs.coerceAtLeast(1L)))}", color = if (login.suspicious) LudoRed else AccentEmerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("${login.deviceInfo} — ${login.reason}", color = TextMuted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminRbacRolesTab(
    isSuperAdmin: Boolean,
    adminRoles: List<AdminRoleRecord>,
    users: List<UserCloudProfile>,
    onAssignRole: (targetUid: String, email: String, displayName: String, role: UserRole) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filteredUsers = remember(users, search) {
        if (search.isBlank()) users.take(25)
        else users.filter { it.email.contains(search, true) || it.displayName.contains(search, true) || it.uid.contains(search, true) }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_rbac_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, if (isSuperAdmin) AccentEmerald else Color(0xFFF59E0B), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text("ROLE-BASED ACCESS CONTROL (RBAC)", color = PrimaryGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (isSuperAdmin) {
                        "Verified Super Admin ($INITIAL_SUPER_ADMIN_EMAIL) active. You can promote or revoke Admin & Moderator privileges."
                    } else {
                        "Read-only view: Only Verified Super Admin can modify RBAC role assignments."
                    },
                    color = TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        item {
            Text("ACTIVE ADMIN DIRECTORY (${adminRoles.size})", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        items(adminRoles, key = { it.uid.ifBlank { it.docId } }) { record ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BkashAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(record.displayName.ifBlank { record.email }, color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(record.email, color = TextMuted, fontSize = 11.sp)
                    Text("UID: ${record.uid}", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                }
                Text(record.roleEnum().title.uppercase(), color = BkashAccent, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
        }

        if (isSuperAdmin) {
            item {
                Text("ASSIGN OR REVOKE ROLE", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter users by email or name...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(filteredUsers, key = { "assign_${it.uid}" }) { user ->
                val isPrimarySuper = user.email.equals(INITIAL_SUPER_ADMIN_EMAIL, ignoreCase = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceCardBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(user.email, color = TextMuted, fontSize = 11.sp)
                        }
                        Text(user.roleEnum().title, color = SecondaryNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    if (!isPrimarySuper) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(UserRole.USER, UserRole.MODERATOR, UserRole.ADMIN).forEach { role ->
                                val selected = user.roleEnum() == role
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) AccentBlue else SurfaceDark)
                                        .clickable { onAssignRole(user.uid, user.email, user.displayName, role) }
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                ) {
                                    Text(role.title, color = if (selected) Color.White else TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        Text("Primary Super Admin (Protected)", color = PrimaryGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSecuritySectionTab(
    appSettings: AppSettingsCloud,
    adminAuthStatus: AdminAuthStatus,
    loginActivities: List<LoginActivityRecord>,
    auditLogs: List<AdminAuditRecord>,
    onToggleMfa: (Boolean) -> Unit,
    onRotatePasscode: (String, String) -> AdminActionResult<String>,
    onLogoutAdmin: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm:ss", Locale.getDefault()) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var rotateMsg by remember { mutableStateOf<String?>(null) }

    val suspiciousLogins = remember(loginActivities) { loginActivities.filter { it.suspicious } }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_security_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, AccentEmerald.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ADMIN MFA & SESSION GUARD", color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Require extra PBKDF2-HMAC-SHA256 passcode check on Admin Panel entry", color = TextMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = appSettings.requireAdminMfa,
                        onCheckedChange = onToggleMfa,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = BkashAccent)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (adminAuthStatus.isAuthenticated) "Session Active" else "Session Locked",
                        color = if (adminAuthStatus.isAuthenticated) AccentEmerald else LudoRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(onClick = onLogoutAdmin, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = LudoRed, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Lock Session", color = LudoRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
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
                Text("Rotate MFA Passcode", color = PrimaryGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = currentPass,
                    onValueChange = { currentPass = it; rotateMsg = null },
                    label = { Text("Current Passcode") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it; rotateMsg = null },
                    label = { Text("New Passcode (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus(); keyboardController?.hide() }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (rotateMsg != null) {
                    Text(rotateMsg!!, color = SecondaryNeon, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        when (val res = onRotatePasscode(currentPass, newPass)) {
                            is AdminActionResult.Success -> {
                                currentPass = ""
                                newPass = ""
                                rotateMsg = "Passcode rotated successfully."
                            }
                            is AdminActionResult.Unauthorized -> rotateMsg = res.reason
                            is AdminActionResult.RateLimited -> rotateMsg = res.reason
                            is AdminActionResult.Rejected -> rotateMsg = res.reason
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BkashAccent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Update MFA Passcode", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Text("SUSPICIOUS LOGIN ALERTS (${suspiciousLogins.size}) • ALL LOGINS (${loginActivities.size})", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        items(loginActivities.take(40)) { rec ->
            val col = if (rec.suspicious) LudoRed else AccentEmerald
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceCard)
                    .border(1.dp, col.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${rec.email.ifBlank { rec.uid }} • ${if (rec.suspicious) "ALERT" else "OK"}", color = col, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(fmt.format(Date(rec.timestampMs.coerceAtLeast(1L))), color = TextMuted, fontFamily = MonoFontFamily, fontSize = 9.sp)
                }
                Text("${rec.deviceInfo} — ${rec.reason}", color = TextMuted, fontSize = 10.sp)
            }
        }

        item {
            Text("LOCAL SECURITY GUARD LOGS (${auditLogs.size})", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        items(auditLogs.take(20)) { log ->
            Text("[${log.action}] ${log.details}", color = TextMuted, fontFamily = MonoFontFamily, fontSize = 10.sp)
        }
    }
}

@Composable
fun AdminMatchManagementTab(
    cloudMatches: List<CloudMatchRecord>,
    reports: List<UserReport>,
    appSettings: AppSettingsCloud,
    onSaveMatchRules: (AppSettingsCloud) -> Unit,
    onReviewReport: (reportId: String, status: String, note: String) -> Unit,
    onOpenTestingSandbox: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM dd HH:mm", Locale.getDefault()) }
    var maxPlayers by remember(appSettings.maxPlayersAllowed) { mutableIntStateOf(appSettings.maxPlayersAllowed) }
    var entryFee by remember(appSettings.entryFeeCoins) { mutableStateOf(appSettings.entryFeeCoins.toString()) }
    var winnerReward by remember(appSettings.winnerRewardCoins) { mutableStateOf(appSettings.winnerRewardCoins.toString()) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_match_mgmt_tab")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, AccentPurple.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("FAIR MATCH & GAME RULES CONFIG", color = PrimaryGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Public competitive matches use cryptographically fair SecureRandom dice. Isolated test controls live in Private Test Lab.", color = TextMuted, fontSize = 11.sp)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Max Players:", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    listOf(2, 4, 6).forEach { cnt ->
                        UserFilterPill("${cnt}P", maxPlayers == cnt) { maxPlayers = cnt }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = entryFee,
                        onValueChange = { entryFee = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Entry Fee (Coins)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = winnerReward,
                        onValueChange = { winnerReward = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Winner Reward") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSaveMatchRules(
                                appSettings.copy(
                                    maxPlayersAllowed = maxPlayers,
                                    entryFeeCoins = entryFee.toIntOrNull() ?: appSettings.entryFeeCoins,
                                    winnerRewardCoins = winnerReward.toIntOrNull() ?: appSettings.winnerRewardCoins
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Save Rules", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onOpenTestingSandbox,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Open Test Lab", color = AccentPurple, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val reportedMatches = cloudMatches.filter { it.reported }
        item {
            Text("MATCH HISTORY (${cloudMatches.size} total • ${reportedMatches.size} reported • ${reports.count { it.status == "OPEN" }} abuse reports)", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        items(cloudMatches.take(40)) { m ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceCard)
                    .border(1.dp, if (m.reported) LudoRed else SurfaceCardBorder, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${m.mode} • Rank #${m.rank}", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("UID: ${m.ownerUid.take(10)} • ${fmt.format(Date(m.timestampMs.coerceAtLeast(1L)))}", color = TextMuted, fontSize = 10.sp)
                }
                Text("+${m.coinsEarned} C", color = CoinGold, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun UserFilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) BkashAccent else SurfaceCard)
            .border(1.dp, if (selected) BkashAccent else SurfaceCardBorder, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, color = if (selected) Color.White else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
