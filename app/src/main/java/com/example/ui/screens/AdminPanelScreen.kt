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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.*
import com.example.security.MatchAuthorityService
import com.example.ui.components.AdminAuthDialog
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.VectorCoinIcon
import com.example.ui.components.VectorCrownIcon
import com.example.ui.components.VectorGemIcon
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

private val BkashPink = Color(0xFFE2136E)
private val BkashPinkDark = Color(0xFF9E0B4B)
private val CardBg = Color(0xFF1E293B)
private val CardBorder = Color(0xFF334155)

enum class AdminSection(val title: String, val icon: String) {
    OVERVIEW("Overview", "STATS"),
    LUDO_ROOMS("Match Control", "BOARD"),
    ROOM_SEARCH("Room Search", "TARGET"),
    ROOM_DETAILS("Room Details", "GAME"),
    LIVE_MONITOR("Live Monitor", "FIRE"),
    DICE_CONTROL("Dice Control", "DICE"),
    COLOR_CONTROL("Color & UID", "FX"),
    WINNER_MGMT("Winner Mgmt", "TROPHY"),
    MATCH_HISTORY("Match Audit", "HISTORY"),
    DICE_ANALYTICS("Dice Engine", "DICE"),
    ANTI_CHEAT("Anti-Cheat", "SHIELD"),
    TEST_LAB("Test Lab", "BOLT"),
    USERS("Users", "CROWN"),
    STORE_MGMT("Store Products", "GIFT"),
    PRICE_MGMT("Price Editor", "COIN"),
    ORDERS("Orders", "HISTORY"),
    MONETAG_ADS("Monetag Ads", "GEM"),
    AI_CONTROL("AI Control", "FIRE"),
    GOOGLE_AUTH("Google Auth", "SHIELD"),
    DATABASE("Database", "GAME"),
    ANALYTICS("Analytics", "STAR"),
    MATCH_RULES("Match Rules", "TROPHY"),
    APP_SETTINGS("App Settings", "FX"),
    ECONOMY("Economy", "COIN"),
    NOTIFICATIONS("Alerts", "CHAT"),
    SECURITY("Security", "SHIELD"),
    ADMIN_ROLES("Admin Roles", "CROWN"),
    ACTIVITY_LOGS("Activity Logs", "LIST"),
    SUPPORT_TICKETS("Tickets", "BOOK"),
    MAINTENANCE("Maintenance", "LOCK")
}

@Composable
fun AdminPanelScreen(
    currentUserRole: UserRole,
    currentUserEmail: String = "",
    currentUserUid: String = "",
    isEmailVerified: Boolean,
    mfaVerifiedThisSession: Boolean,
    onMfaVerified: (Boolean) -> Unit,
    adminConfig: AdminConfig,
    appSettings: AppSettingsCloud,
    analyticsSummary: RealAnalyticsSummary,
    cloudUsers: List<UserCloudProfile>,
    adminRoles: List<AdminRoleRecord>,
    cloudRooms: List<CloudRoomRecord>,
    cloudMatches: List<CloudMatchRecord>,
    cloudTickets: List<SupportTicket>,
    cloudReports: List<UserReport>,
    cloudAiUsage: List<AiUsageRecord>,
    cloudAuditLogs: List<AdminActivityCloudLog>,
    loginActivities: List<LoginActivityRecord>,
    cloudPaymentOrders: List<PaymentOrder>,
    cloudSyncError: String?,
    adminAiState: AiUiState,
    adminAiDraft: AiAdminDraftProposal?,
    feedbackMessage: String?,
    onConsumeFeedback: () -> Unit,
    paymentOrders: List<PaymentOrder>,
    userProfile: UserProfile,
    adminAuthStatus: AdminAuthStatus,
    sessionToken: String?,
    liveRooms: List<AdminRoomSnapshot>,
    auditLogs: List<AdminAuditRecord>,
    matchAuthorityService: MatchAuthorityService,
    suspiciousEvents: List<SuspiciousActivityEvent> = emptyList(),
    playerRiskProfiles: List<PlayerRiskProfile> = emptyList(),
    storeProducts: List<StoreProduct> = emptyList(),
    priceHistory: List<ProductPriceHistoryRecord> = emptyList(),
    adSettings: List<AdSettingRecord> = emptyList(),
    ownerActions: List<OwnerActionAuditRecord> = emptyList(),
    onToggleRoomOwnerControl: (String, Boolean) -> Unit = { _, _ -> },
    onOwnerAssignColorAndUid: (String, Int, PlayerColor, String?, String?) -> Unit = { _, _, _, _, _ -> },
    onOwnerApplyDiceControl: (String, Int?, List<Int>, Int?, Int, DiceProbabilityConfig?) -> Unit = { _, _, _, _, _, _ -> },
    onOwnerSetNextTurn: (String, Int) -> Unit = { _, _ -> },
    onOwnerControlToken: (String, Int, Int, OwnerTokenControlAction, Int) -> Unit = { _, _, _, _, _ -> },
    onOwnerDeclareModifiedWinner: (String, Int, String) -> Unit = { _, _, _ -> },
    onOwnerUpsertStoreProduct: (StoreProduct) -> Unit = {},
    onOwnerUpdateProductPrice: (String, Int, Int?, Long, Long, Boolean, ProductAvailability, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onOwnerRestoreProductPrice: (ProductPriceHistoryRecord) -> Unit = {},
    onOwnerDeleteStoreProduct: (String) -> Unit = {},
    onOwnerSaveMonetagSetting: (AdSettingRecord) -> Unit = {},
    onReviewSuspiciousActivity: (String, SuspiciousReviewStatus, String) -> AdminActionResult<SuspiciousActivityEvent> = { _, _, _ ->
        AdminActionResult.Rejected("Anti-cheat review unavailable")
    },
    onClaimPasscode: (String) -> AdminActionResult<String>,
    onAuthenticate: (String) -> AdminActionResult<String>,
    onRotatePasscode: (String, String) -> AdminActionResult<String>,
    onLogoutAdmin: () -> Unit,
    onLaunchPrivateTestGame: (Int, GameVariant, Boolean) -> Unit,
    onUpdateAdminConfig: (AdminConfig) -> AdminActionResult<Unit>,
    onSaveCloudAppSettings: (AppSettingsCloud) -> Unit,
    onUpdateUserStatus: (String, AccountStatus, String, Int, Long) -> Unit,
    onAssignRbacRole: (String, String, String, UserRole) -> Unit,
    onUpdateTicket: (String, TicketStatus, String, String?) -> Unit,
    onReviewReport: (String, String, String) -> Unit,
    onPublishMaintenance: (Boolean, String) -> Unit,
    onGenerateAiDraft: (String, String) -> Unit,
    onTriageTicketWithAi: (SupportTicket, (String, String, String) -> Unit) -> Unit,
    onConfirmPublishAiAnnouncement: (String, String) -> Unit,
    onClearAiDraft: () -> Unit,
    onClearCloudError: () -> Unit,
    onApproveOrder: (String, String?) -> AdminActionResult<Unit>,
    onRejectOrder: (String, String) -> AdminActionResult<Unit>,
    onDeleteOrder: (String) -> AdminActionResult<Unit>,
    onAddCoins: (Int) -> AdminActionResult<Unit>,
    onAddGems: (Int) -> AdminActionResult<Unit>,
    onSetLevel: (Int) -> AdminActionResult<Unit>,
    onSetVip: (Boolean, Int) -> AdminActionResult<Unit>,
    onUnlockAllShopItems: () -> AdminActionResult<Unit>,
    onResetProfile: () -> AdminActionResult<Unit>,
    onBroadcastNotification: (String, String, String) -> AdminActionResult<Unit>,
    onSimulateTestOrder: () -> AdminActionResult<Unit>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(feedbackMessage) {
        if (!feedbackMessage.isNullOrBlank()) {
            Toast.makeText(context, feedbackMessage, Toast.LENGTH_SHORT).show()
            onConsumeFeedback()
        }
    }

    val isStaffAuthorized = isEmailVerified && currentUserRole.isStaff()
    if (!isStaffAuthorized) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .background(BackgroundDark)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
                .testTag("admin_unauthorized_gate")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(1.dp, LudoRed, RoundedCornerShape(20.dp))
                    .padding(22.dp)
            ) {
                Icon(Icons.Rounded.GppMaybe, contentDescription = "Unauthorized", tint = LudoRed, modifier = Modifier.size(44.dp))
                Text("ADMIN ACCESS DENIED", color = LudoRed, fontFamily = DisplayFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text(
                    text = "Only verified Super Admin ($INITIAL_SUPER_ADMIN_EMAIL) or RBAC-authorized Admins and Moderators can access the Control Center.",
                    color = TextMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Return to App", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val requiresMfaGate = appSettings.requireAdminMfa && !mfaVerifiedThisSession
    if (requiresMfaGate || !adminAuthStatus.isAuthenticated || sessionToken.isNullOrBlank()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .background(BackgroundDark)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
                .testTag("admin_locked_gate")
        ) {
            AdminAuthDialog(
                authStatus = adminAuthStatus,
                onClaimPasscode = onClaimPasscode,
                onAuthenticate = onAuthenticate,
                onAuthenticated = { onMfaVerified(true) },
                onDismiss = onBack
            )
        }
        return
    }

    val mergedOrders = remember(cloudPaymentOrders, paymentOrders) {
        if (cloudPaymentOrders.isNotEmpty()) cloudPaymentOrders else paymentOrders
    }

    var selectedSection by remember { mutableStateOf(AdminSection.OVERVIEW) }
    var selectedRoomIdForDetails by remember { mutableStateOf<String?>(null) }
    var orderFilter by remember { mutableStateOf<PaymentOrderStatus?>(null) }
    var selectedOrderForAction by remember { mutableStateOf<PaymentOrder?>(null) }
    var actionType by remember { mutableStateOf<String?>(null) }
    var rejectionReasonInput by remember { mutableStateOf("TrxID not found in bKash statement") }

    fun toastAdminResult(res: AdminActionResult<Unit>, successMsg: String) {
        when (res) {
            is AdminActionResult.Success -> Toast.makeText(context, successMsg, Toast.LENGTH_SHORT).show()
            is AdminActionResult.Unauthorized -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
            is AdminActionResult.RateLimited -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
            is AdminActionResult.Rejected -> Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("admin_panel_screen")
    ) {
        val isWideScreen = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            // High Density Admin Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceCard)
                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                            .clickable {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                onBack()
                            }
                            .testTag("admin_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TextWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Owner Admin Center",
                                color = TextWhite,
                                fontSize = 17.sp,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(NeonGreenPrimary.copy(alpha = 0.2f))
                                    .border(1.dp, NeonGreenPrimary, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = currentUserRole.title.uppercase(),
                                    color = NeonGreenGlow,
                                    fontSize = 9.sp,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "Match Control • Store & Pricing • Monetag • Firestore • AI",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                val pendingCount = mergedOrders.count { it.status == PaymentOrderStatus.PENDING }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (pendingCount > 0) Color(0xFFF59E0B).copy(alpha = 0.2f) else SurfaceCard)
                        .border(
                            1.dp,
                            if (pendingCount > 0) Color(0xFFF59E0B) else Color.White.copy(alpha = 0.1f),
                            RoundedCornerShape(20.dp)
                        )
                        .clickable { selectedSection = AdminSection.ORDERS }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (pendingCount > 0) Icons.Rounded.Schedule else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (pendingCount > 0) Color(0xFFF59E0B) else AccentEmerald,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (pendingCount > 0) "$pendingCount Pending" else "Healthy",
                        color = if (pendingCount > 0) Color(0xFFF59E0B) else TextWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isWideScreen) {
                // Tablet / Foldable / Desktop Responsive Split Layout
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .width(210.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(GlassSurfaceCard)
                            .border(1.dp, GlassBorderGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(6.dp)
                    ) {
                        items(AdminSection.entries) { section ->
                            val isSelected = selectedSection == section
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) NeonGreenPrimary else Color.Transparent)
                                    .clickable {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        selectedSection = section
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("admin_tab_${section.name.lowercase()}")
                            ) {
                                AnimatedSemanticIcon(
                                    iconKey = section.icon,
                                    tint = if (isSelected) Color.Black else TextMuted,
                                    size = 15.dp,
                                    animated = isSelected
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = section.title,
                                    color = if (isSelected) Color.Black else TextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        AdminSectionContent(
                            selectedSection = selectedSection,
                            selectedRoomIdForDetails = selectedRoomIdForDetails,
                            currentUserRole = currentUserRole,
                            currentUserEmail = currentUserEmail,
                            currentUserUid = currentUserUid,
                            isEmailVerified = isEmailVerified,
                            mfaVerifiedThisSession = mfaVerifiedThisSession,
                            adminConfig = adminConfig,
                            appSettings = appSettings,
                            analyticsSummary = analyticsSummary,
                            cloudUsers = cloudUsers,
                            adminRoles = adminRoles,
                            cloudRooms = cloudRooms,
                            cloudMatches = cloudMatches,
                            cloudTickets = cloudTickets,
                            cloudReports = cloudReports,
                            cloudAiUsage = cloudAiUsage,
                            cloudAuditLogs = cloudAuditLogs,
                            loginActivities = loginActivities,
                            cloudSyncError = cloudSyncError,
                            adminAiState = adminAiState,
                            adminAiDraft = adminAiDraft,
                            mergedOrders = mergedOrders,
                            orderFilter = orderFilter,
                            userProfile = userProfile,
                            adminAuthStatus = adminAuthStatus,
                            sessionToken = sessionToken,
                            liveRooms = liveRooms,
                            auditLogs = auditLogs,
                            matchAuthorityService = matchAuthorityService,
                            suspiciousEvents = suspiciousEvents,
                            playerRiskProfiles = playerRiskProfiles,
                            storeProducts = storeProducts,
                            priceHistory = priceHistory,
                            adSettings = adSettings,
                            ownerActions = ownerActions,
                            onToggleRoomOwnerControl = onToggleRoomOwnerControl,
                            onOwnerAssignColorAndUid = onOwnerAssignColorAndUid,
                            onOwnerApplyDiceControl = onOwnerApplyDiceControl,
                            onOwnerSetNextTurn = onOwnerSetNextTurn,
                            onOwnerControlToken = onOwnerControlToken,
                            onOwnerDeclareModifiedWinner = onOwnerDeclareModifiedWinner,
                            onOwnerUpsertStoreProduct = onOwnerUpsertStoreProduct,
                            onOwnerUpdateProductPrice = onOwnerUpdateProductPrice,
                            onOwnerRestoreProductPrice = onOwnerRestoreProductPrice,
                            onOwnerDeleteStoreProduct = onOwnerDeleteStoreProduct,
                            onOwnerSaveMonetagSetting = onOwnerSaveMonetagSetting,
                            onInspectRoom = { rid ->
                                selectedRoomIdForDetails = rid
                                selectedSection = AdminSection.ROOM_DETAILS
                            },
                            onSelectRoomForDetails = { selectedRoomIdForDetails = it },
                            onReviewSuspiciousActivity = onReviewSuspiciousActivity,
                            onSelectSection = { selectedSection = it },
                            onFilterOrder = { orderFilter = it },
                            onActionOrderClick = { o, a -> selectedOrderForAction = o; actionType = a },
                            onDeleteOrder = { toastAdminResult(onDeleteOrder(it), "Order deleted") },
                            onSimulateTestOrder = { toastAdminResult(onSimulateTestOrder(), "Generated Test bKash Order!") },
                            onCopyText = { text, label ->
                                clipboardManager.setText(AnnotatedString(text))
                                Toast.makeText(context, "Copied $label: $text", Toast.LENGTH_SHORT).show()
                            },
                            onRotatePasscode = onRotatePasscode,
                            onLogoutAdmin = {
                                onMfaVerified(false)
                                onLogoutAdmin()
                            },
                            onLaunchPrivateTestGame = onLaunchPrivateTestGame,
                            onUpdateAdminConfig = { toastAdminResult(onUpdateAdminConfig(it), "Gateway Settings Saved!") },
                            onSaveCloudAppSettings = onSaveCloudAppSettings,
                            onUpdateUserStatus = onUpdateUserStatus,
                            onAssignRbacRole = onAssignRbacRole,
                            onUpdateTicket = onUpdateTicket,
                            onReviewReport = onReviewReport,
                            onPublishMaintenance = onPublishMaintenance,
                            onGenerateAiDraft = onGenerateAiDraft,
                            onTriageTicketWithAi = onTriageTicketWithAi,
                            onConfirmPublishAiAnnouncement = onConfirmPublishAiAnnouncement,
                            onClearAiDraft = onClearAiDraft,
                            onClearCloudError = onClearCloudError,
                            onAddCoins = { toastAdminResult(onAddCoins(it), "Coins Updated: +$it") },
                            onAddGems = { toastAdminResult(onAddGems(it), "Gems Updated: +$it") },
                            onSetLevel = { toastAdminResult(onSetLevel(it), "Player Level set to $it") },
                            onSetVip = { vip, d -> toastAdminResult(onSetVip(vip, d), if (vip) "VIP Granted ($d d)" else "VIP Removed") },
                            onUnlockAllShopItems = { toastAdminResult(onUnlockAllShopItems(), "All Shop Items Unlocked!") },
                            onResetProfile = { toastAdminResult(onResetProfile(), "Profile Reset") },
                            onBroadcastNotification = { t, m, type ->
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                toastAdminResult(onBroadcastNotification(t, m, type), "System Announcement Broadcasted!")
                            }
                        )
                    }
                }
            } else {
                // Compact Phone Layout: Scrollable Pill Rail + Content
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GlassSurfaceCard)
                        .border(1.dp, GlassBorderGreen.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AdminSection.entries.forEach { section ->
                        val isSelected = selectedSection == section
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) NeonGreenPrimary else Color.Transparent)
                                .clickable {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    selectedSection = section
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("admin_tab_${section.name.lowercase()}")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AnimatedSemanticIcon(
                                    iconKey = section.icon,
                                    tint = if (isSelected) Color.Black else TextMuted,
                                    size = 13.dp,
                                    animated = isSelected
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = section.title,
                                    color = if (isSelected) Color.Black else TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AdminSectionContent(
                        selectedSection = selectedSection,
                        selectedRoomIdForDetails = selectedRoomIdForDetails,
                        currentUserRole = currentUserRole,
                        currentUserEmail = currentUserEmail,
                        currentUserUid = currentUserUid,
                        isEmailVerified = isEmailVerified,
                        mfaVerifiedThisSession = mfaVerifiedThisSession,
                        adminConfig = adminConfig,
                        appSettings = appSettings,
                        analyticsSummary = analyticsSummary,
                        cloudUsers = cloudUsers,
                        adminRoles = adminRoles,
                        cloudRooms = cloudRooms,
                        cloudMatches = cloudMatches,
                        cloudTickets = cloudTickets,
                        cloudReports = cloudReports,
                        cloudAiUsage = cloudAiUsage,
                        cloudAuditLogs = cloudAuditLogs,
                        loginActivities = loginActivities,
                        cloudSyncError = cloudSyncError,
                        adminAiState = adminAiState,
                        adminAiDraft = adminAiDraft,
                        mergedOrders = mergedOrders,
                        orderFilter = orderFilter,
                        userProfile = userProfile,
                        adminAuthStatus = adminAuthStatus,
                        sessionToken = sessionToken,
                        liveRooms = liveRooms,
                        auditLogs = auditLogs,
                        matchAuthorityService = matchAuthorityService,
                        suspiciousEvents = suspiciousEvents,
                        playerRiskProfiles = playerRiskProfiles,
                        storeProducts = storeProducts,
                        priceHistory = priceHistory,
                        adSettings = adSettings,
                        ownerActions = ownerActions,
                        onToggleRoomOwnerControl = onToggleRoomOwnerControl,
                        onOwnerAssignColorAndUid = onOwnerAssignColorAndUid,
                        onOwnerApplyDiceControl = onOwnerApplyDiceControl,
                        onOwnerSetNextTurn = onOwnerSetNextTurn,
                        onOwnerControlToken = onOwnerControlToken,
                        onOwnerDeclareModifiedWinner = onOwnerDeclareModifiedWinner,
                        onOwnerUpsertStoreProduct = onOwnerUpsertStoreProduct,
                        onOwnerUpdateProductPrice = onOwnerUpdateProductPrice,
                        onOwnerRestoreProductPrice = onOwnerRestoreProductPrice,
                        onOwnerDeleteStoreProduct = onOwnerDeleteStoreProduct,
                        onOwnerSaveMonetagSetting = onOwnerSaveMonetagSetting,
                        onInspectRoom = { rid ->
                            selectedRoomIdForDetails = rid
                            selectedSection = AdminSection.ROOM_DETAILS
                        },
                        onSelectRoomForDetails = { selectedRoomIdForDetails = it },
                        onReviewSuspiciousActivity = onReviewSuspiciousActivity,
                        onSelectSection = { selectedSection = it },
                        onFilterOrder = { orderFilter = it },
                        onActionOrderClick = { o, a -> selectedOrderForAction = o; actionType = a },
                        onDeleteOrder = { toastAdminResult(onDeleteOrder(it), "Order deleted") },
                        onSimulateTestOrder = { toastAdminResult(onSimulateTestOrder(), "Generated Test bKash Order!") },
                        onCopyText = { text, label ->
                            clipboardManager.setText(AnnotatedString(text))
                            Toast.makeText(context, "Copied $label: $text", Toast.LENGTH_SHORT).show()
                        },
                        onRotatePasscode = onRotatePasscode,
                        onLogoutAdmin = {
                            onMfaVerified(false)
                            onLogoutAdmin()
                        },
                        onLaunchPrivateTestGame = onLaunchPrivateTestGame,
                        onUpdateAdminConfig = { toastAdminResult(onUpdateAdminConfig(it), "Gateway Settings Saved!") },
                        onSaveCloudAppSettings = onSaveCloudAppSettings,
                        onUpdateUserStatus = onUpdateUserStatus,
                        onAssignRbacRole = onAssignRbacRole,
                        onUpdateTicket = onUpdateTicket,
                        onReviewReport = onReviewReport,
                        onPublishMaintenance = onPublishMaintenance,
                        onGenerateAiDraft = onGenerateAiDraft,
                        onTriageTicketWithAi = onTriageTicketWithAi,
                        onConfirmPublishAiAnnouncement = onConfirmPublishAiAnnouncement,
                        onClearAiDraft = onClearAiDraft,
                        onClearCloudError = onClearCloudError,
                        onAddCoins = { toastAdminResult(onAddCoins(it), "Coins Updated: +$it") },
                        onAddGems = { toastAdminResult(onAddGems(it), "Gems Updated: +$it") },
                        onSetLevel = { toastAdminResult(onSetLevel(it), "Player Level set to $it") },
                        onSetVip = { vip, d -> toastAdminResult(onSetVip(vip, d), if (vip) "VIP Granted ($d d)" else "VIP Removed") },
                        onUnlockAllShopItems = { toastAdminResult(onUnlockAllShopItems(), "All Shop Items Unlocked!") },
                        onResetProfile = { toastAdminResult(onResetProfile(), "Profile Reset") },
                        onBroadcastNotification = { t, m, type ->
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            toastAdminResult(onBroadcastNotification(t, m, type), "System Announcement Broadcasted!")
                        }
                    )
                }
            }
        }
    }

    // Action Confirmation Dialog for Payment Orders
    if (selectedOrderForAction != null && actionType != null) {
        val order = selectedOrderForAction!!
        Dialog(
            onDismissRequest = {
                focusManager.clearFocus()
                keyboardController?.hide()
                selectedOrderForAction = null
                actionType = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = if (actionType == "APPROVE") "Approve Payment & Credit Items?" else "Reject bKash Payment Request",
                    color = if (actionType == "APPROVE") Color(0xFF10B981) else Color(0xFFEF4444),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0F172A))
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = "Order: #${order.id}", color = TextMuted, fontSize = 11.sp)
                        Text(text = "User: ${order.username}", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(text = "Package: ${order.packageName} (৳${order.amountBdt})", color = CoinGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(text = "bKash Sender: ${order.senderBkashNumber}", color = TextWhite, fontSize = 11.sp)
                        Text(text = "TrxID: ${order.transactionId}", color = BkashPink, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = MonoFontFamily)
                    }
                }

                if (actionType == "APPROVE") {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "This will immediately credit ${order.rewardCoins} Coins, ${order.rewardGems} Gems and unlocked items to ${order.username}.",
                        color = TextWhite,
                        fontSize = 12.sp
                    )
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = "Rejection Reason:", color = TextMuted, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = rejectionReasonInput,
                        onValueChange = { rejectionReasonInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 12.sp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFEF4444),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            selectedOrderForAction = null
                            actionType = null
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(text = "Cancel", color = TextWhite, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            if (actionType == "APPROVE") {
                                toastAdminResult(onApproveOrder(order.id, "Approved manually via Admin Panel"), "Order #${order.id} Approved & Rewards Sent!")
                            } else {
                                toastAdminResult(onRejectOrder(order.id, rejectionReasonInput), "Order #${order.id} Rejected.")
                            }
                            selectedOrderForAction = null
                            actionType = null
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (actionType == "APPROVE") Color(0xFF10B981) else Color(0xFFEF4444)
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (actionType == "APPROVE") "Confirm Approve" else "Confirm Reject",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSectionContent(
    selectedSection: AdminSection,
    selectedRoomIdForDetails: String?,
    currentUserRole: UserRole,
    currentUserEmail: String,
    currentUserUid: String,
    isEmailVerified: Boolean,
    mfaVerifiedThisSession: Boolean,
    adminConfig: AdminConfig,
    appSettings: AppSettingsCloud,
    analyticsSummary: RealAnalyticsSummary,
    cloudUsers: List<UserCloudProfile>,
    adminRoles: List<AdminRoleRecord>,
    cloudRooms: List<CloudRoomRecord>,
    cloudMatches: List<CloudMatchRecord>,
    cloudTickets: List<SupportTicket>,
    cloudReports: List<UserReport>,
    cloudAiUsage: List<AiUsageRecord>,
    cloudAuditLogs: List<AdminActivityCloudLog>,
    loginActivities: List<LoginActivityRecord>,
    cloudSyncError: String?,
    adminAiState: AiUiState,
    adminAiDraft: AiAdminDraftProposal?,
    mergedOrders: List<PaymentOrder>,
    orderFilter: PaymentOrderStatus?,
    userProfile: UserProfile,
    adminAuthStatus: AdminAuthStatus,
    sessionToken: String?,
    liveRooms: List<AdminRoomSnapshot>,
    auditLogs: List<AdminAuditRecord>,
    matchAuthorityService: MatchAuthorityService,
    suspiciousEvents: List<SuspiciousActivityEvent>,
    playerRiskProfiles: List<PlayerRiskProfile>,
    storeProducts: List<StoreProduct>,
    priceHistory: List<ProductPriceHistoryRecord>,
    adSettings: List<AdSettingRecord>,
    ownerActions: List<OwnerActionAuditRecord>,
    onToggleRoomOwnerControl: (String, Boolean) -> Unit,
    onOwnerAssignColorAndUid: (String, Int, PlayerColor, String?, String?) -> Unit,
    onOwnerApplyDiceControl: (String, Int?, List<Int>, Int?, Int, DiceProbabilityConfig?) -> Unit,
    onOwnerSetNextTurn: (String, Int) -> Unit,
    onOwnerControlToken: (String, Int, Int, OwnerTokenControlAction, Int) -> Unit,
    onOwnerDeclareModifiedWinner: (String, Int, String) -> Unit,
    onOwnerUpsertStoreProduct: (StoreProduct) -> Unit,
    onOwnerUpdateProductPrice: (String, Int, Int?, Long, Long, Boolean, ProductAvailability, String) -> Unit,
    onOwnerRestoreProductPrice: (ProductPriceHistoryRecord) -> Unit,
    onOwnerDeleteStoreProduct: (String) -> Unit,
    onOwnerSaveMonetagSetting: (AdSettingRecord) -> Unit,
    onInspectRoom: (String) -> Unit,
    onSelectRoomForDetails: (String) -> Unit,
    onReviewSuspiciousActivity: (String, SuspiciousReviewStatus, String) -> AdminActionResult<SuspiciousActivityEvent>,
    onSelectSection: (AdminSection) -> Unit,
    onFilterOrder: (PaymentOrderStatus?) -> Unit,
    onActionOrderClick: (PaymentOrder, String) -> Unit,
    onDeleteOrder: (String) -> Unit,
    onSimulateTestOrder: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onRotatePasscode: (String, String) -> AdminActionResult<String>,
    onLogoutAdmin: () -> Unit,
    onLaunchPrivateTestGame: (Int, GameVariant, Boolean) -> Unit,
    onUpdateAdminConfig: (AdminConfig) -> Unit,
    onSaveCloudAppSettings: (AppSettingsCloud) -> Unit,
    onUpdateUserStatus: (String, AccountStatus, String, Int, Long) -> Unit,
    onAssignRbacRole: (String, String, String, UserRole) -> Unit,
    onUpdateTicket: (String, TicketStatus, String, String?) -> Unit,
    onReviewReport: (String, String, String) -> Unit,
    onPublishMaintenance: (Boolean, String) -> Unit,
    onGenerateAiDraft: (String, String) -> Unit,
    onTriageTicketWithAi: (SupportTicket, (String, String, String) -> Unit) -> Unit,
    onConfirmPublishAiAnnouncement: (String, String) -> Unit,
    onClearAiDraft: () -> Unit,
    onClearCloudError: () -> Unit,
    onAddCoins: (Int) -> Unit,
    onAddGems: (Int) -> Unit,
    onSetLevel: (Int) -> Unit,
    onSetVip: (Boolean, Int) -> Unit,
    onUnlockAllShopItems: () -> Unit,
    onResetProfile: () -> Unit,
    onBroadcastNotification: (String, String, String) -> Unit
) {
    when (selectedSection) {
        AdminSection.OVERVIEW -> AdminOverviewSectionTab(
            summary = analyticsSummary,
            appSettings = appSettings,
            cloudSyncError = cloudSyncError,
            recentCloudLogs = cloudAuditLogs,
            recentLocalLogs = auditLogs,
            ownerActions = ownerActions,
            onQuickNavigate = { key ->
                AdminSection.entries.firstOrNull { it.name == key }?.let(onSelectSection)
            }
        )
        AdminSection.USERS -> AdminUsersManagementTab(
            users = cloudUsers,
            loginActivities = loginActivities,
            reports = cloudReports,
            playerRiskProfiles = playerRiskProfiles,
            onUpdateUserStatus = onUpdateUserStatus,
            onReviewReport = onReviewReport
        )
        AdminSection.LUDO_ROOMS -> AdminRoomSearchAndDirectoryTab(
            liveRooms = liveRooms,
            sessionToken = sessionToken,
            matchAuthorityService = matchAuthorityService,
            initialSearchMode = false,
            onInspectRoom = onInspectRoom
        )
        AdminSection.ROOM_SEARCH -> AdminRoomSearchAndDirectoryTab(
            liveRooms = liveRooms,
            sessionToken = sessionToken,
            matchAuthorityService = matchAuthorityService,
            initialSearchMode = true,
            onInspectRoom = onInspectRoom
        )
        AdminSection.ROOM_DETAILS -> AdminRoomDetailsTab(
            liveRooms = liveRooms,
            selectedRoomId = selectedRoomIdForDetails,
            sessionToken = sessionToken,
            matchAuthorityService = matchAuthorityService,
            onSelectRoom = onSelectRoomForDetails
        )
        AdminSection.LIVE_MONITOR -> AdminLiveMatchMonitorTab(
            liveRooms = liveRooms,
            sessionToken = sessionToken,
            matchAuthorityService = matchAuthorityService,
            onInspectRoom = onInspectRoom
        )
        AdminSection.MATCH_HISTORY -> AdminMatchHistoryTab(
            liveRooms = liveRooms,
            matchAuthorityService = matchAuthorityService,
            onInspectRoom = onInspectRoom
        )
        AdminSection.DICE_ANALYTICS -> AdminDiceAnalyticsTab(
            liveRooms = liveRooms,
            matchAuthorityService = matchAuthorityService
        )
        AdminSection.ANTI_CHEAT -> AdminAntiCheatCenterTab(
            suspiciousEvents = suspiciousEvents,
            playerRiskProfiles = playerRiskProfiles,
            onReviewSuspiciousActivity = onReviewSuspiciousActivity
        )
        AdminSection.MATCH_RULES -> AdminMatchManagementTab(
            cloudMatches = cloudMatches,
            reports = cloudReports,
            appSettings = appSettings,
            onSaveMatchRules = onSaveCloudAppSettings,
            onReviewReport = onReviewReport,
            onOpenTestingSandbox = { onSelectSection(AdminSection.TEST_LAB) }
        )
        AdminSection.TEST_LAB -> AdminTestingLabTab(
            liveRooms = liveRooms,
            sessionToken = sessionToken,
            matchAuthorityService = matchAuthorityService,
            onLaunchPrivateTestGame = onLaunchPrivateTestGame
        )
        AdminSection.ORDERS -> OrdersManagementTab(
            paymentOrders = mergedOrders,
            orderFilter = orderFilter,
            onFilterChange = onFilterOrder,
            onActionClick = onActionOrderClick,
            onDeleteOrder = onDeleteOrder,
            onSimulateTestOrder = onSimulateTestOrder,
            onCopyText = onCopyText
        )
        AdminSection.AI_CONTROL -> AdminAiControlSectionTab(
            appSettings = appSettings,
            aiUsage = cloudAiUsage,
            adminAiState = adminAiState,
            adminAiDraft = adminAiDraft,
            onSaveAiSettings = onSaveCloudAppSettings,
            onGenerateDraft = onGenerateAiDraft,
            onConfirmPublishAnnouncement = onConfirmPublishAiAnnouncement,
            onClearDraft = onClearAiDraft
        )
        AdminSection.DICE_CONTROL -> AdminDiceControlTab(
            liveRooms = liveRooms,
            ownerActions = ownerActions,
            onToggleOwnerControl = onToggleRoomOwnerControl,
            onApplyDiceControl = onOwnerApplyDiceControl
        )
        AdminSection.COLOR_CONTROL -> AdminColorControlTab(
            liveRooms = liveRooms,
            onAssignColorAndUid = onOwnerAssignColorAndUid,
            onSetNextTurn = onOwnerSetNextTurn,
            onControlToken = onOwnerControlToken
        )
        AdminSection.WINNER_MGMT -> AdminWinnerManagementTab(
            liveRooms = liveRooms,
            ownerActions = ownerActions,
            onDeclareModifiedWinner = onOwnerDeclareModifiedWinner
        )
        AdminSection.STORE_MGMT -> AdminStoreManagementTab(
            products = storeProducts,
            orders = mergedOrders,
            onUpsertProduct = onOwnerUpsertStoreProduct,
            onDeleteProduct = onOwnerDeleteStoreProduct
        )
        AdminSection.PRICE_MGMT -> AdminProductPriceTab(
            products = storeProducts,
            priceHistory = priceHistory,
            onUpdatePrice = onOwnerUpdateProductPrice,
            onRestorePrice = onOwnerRestoreProductPrice
        )
        AdminSection.GOOGLE_AUTH -> AdminGoogleAuthTab(
            userEmail = currentUserEmail,
            userUid = currentUserUid,
            isEmailVerified = isEmailVerified,
            currentUserRole = currentUserRole,
            mfaVerifiedThisSession = mfaVerifiedThisSession,
            loginActivities = loginActivities,
            onLogoutAdmin = onLogoutAdmin
        )
        AdminSection.DATABASE -> AdminDatabaseSectionTab(
            usersCount = cloudUsers.size,
            adminsCount = adminRoles.size,
            roomsCount = maxOf(cloudRooms.size, liveRooms.size),
            matchesCount = cloudMatches.size,
            ordersCount = mergedOrders.size,
            ticketsCount = cloudTickets.size,
            reportsCount = cloudReports.size,
            aiUsageCount = cloudAiUsage.size,
            auditLogsCount = cloudAuditLogs.size,
            loginActivityCount = loginActivities.size,
            storeProductsCount = storeProducts.size,
            priceHistoryCount = priceHistory.size,
            adSettingsCount = adSettings.size,
            ownerActionsCount = ownerActions.size,
            cloudSyncError = cloudSyncError,
            onClearError = onClearCloudError
        )
        AdminSection.ANALYTICS -> AdminAnalyticsSectionTab(summary = analyticsSummary)
        AdminSection.MONETAG_ADS -> AdminMonetagAdsTab(
            appSettings = appSettings,
            adSettings = adSettings,
            onToggleGlobalAds = { enabled -> onSaveCloudAppSettings(appSettings.copy(adsEnabled = enabled)) },
            onSavePlacement = onOwnerSaveMonetagSetting
        )
        AdminSection.APP_SETTINGS -> AdminAppSettingsSectionTab(
            appSettings = appSettings,
            adminConfig = adminConfig,
            onSaveAllSettings = { cloudCfg, localCfg ->
                onSaveCloudAppSettings(cloudCfg)
                onUpdateAdminConfig(localCfg)
            }
        )
        AdminSection.ECONOMY -> EconomyControlTab(
            userProfile = userProfile,
            onAddCoins = onAddCoins,
            onAddGems = onAddGems,
            onSetLevel = onSetLevel,
            onSetVip = onSetVip,
            onUnlockAllShopItems = onUnlockAllShopItems,
            onResetProfile = onResetProfile
        )
        AdminSection.NOTIFICATIONS -> BroadcastAnnouncementTab(
            onBroadcast = onBroadcastNotification
        )
        AdminSection.SECURITY -> AdminSecuritySectionTab(
            appSettings = appSettings,
            adminAuthStatus = adminAuthStatus,
            loginActivities = loginActivities,
            auditLogs = auditLogs,
            onToggleMfa = { enabled -> onSaveCloudAppSettings(appSettings.copy(requireAdminMfa = enabled)) },
            onRotatePasscode = onRotatePasscode,
            onLogoutAdmin = onLogoutAdmin
        )
        AdminSection.ADMIN_ROLES -> AdminRbacRolesTab(
            isSuperAdmin = currentUserRole == UserRole.SUPER_ADMIN,
            adminRoles = adminRoles,
            users = cloudUsers,
            onAssignRole = onAssignRbacRole
        )
        AdminSection.ACTIVITY_LOGS -> AdminActivityLogsSectionTab(
            cloudLogs = cloudAuditLogs,
            localLogs = auditLogs
        )
        AdminSection.SUPPORT_TICKETS -> AdminSupportTicketsTab(
            tickets = cloudTickets,
            onTriageWithAi = onTriageTicketWithAi,
            onUpdateTicket = onUpdateTicket
        )
        AdminSection.MAINTENANCE -> AdminMaintenanceSectionTab(
            appSettings = appSettings,
            onPublishMaintenance = onPublishMaintenance
        )
    }
}

@Composable
private fun OrdersManagementTab(
    paymentOrders: List<PaymentOrder>,
    orderFilter: PaymentOrderStatus?,
    onFilterChange: (PaymentOrderStatus?) -> Unit,
    onActionClick: (PaymentOrder, String) -> Unit,
    onDeleteOrder: (String) -> Unit,
    onSimulateTestOrder: () -> Unit,
    onCopyText: (String, String) -> Unit
) {
    val filteredOrders = if (orderFilter == null) paymentOrders else paymentOrders.filter { it.status == orderFilter }
    val totalRevenue = paymentOrders.filter { it.status == PaymentOrderStatus.APPROVED }.sumOf { it.amountBdt }

    Column(modifier = Modifier.fillMaxSize()) {
        // Summary & Test Order Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCard)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = "TOTAL REVENUE (BDT)", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(text = "৳$totalRevenue BDT", color = CoinGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onSimulateTestOrder,
                colors = ButtonDefaults.buttonColors(containerColor = BkashPink),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(imageVector = Icons.Rounded.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Simulate Order", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Filter Pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(
                null to "All (${paymentOrders.size})",
                PaymentOrderStatus.PENDING to "Pending (${paymentOrders.count { it.status == PaymentOrderStatus.PENDING }})",
                PaymentOrderStatus.APPROVED to "Approved (${paymentOrders.count { it.status == PaymentOrderStatus.APPROVED }})",
                PaymentOrderStatus.REJECTED to "Rejected (${paymentOrders.count { it.status == PaymentOrderStatus.REJECTED }})"
            ).forEach { (status, label) ->
                val isSelected = orderFilter == status
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) AccentBlue else SurfaceCard)
                        .border(
                            1.dp,
                            if (isSelected) AccentBlue else Color.White.copy(alpha = 0.1f),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onFilterChange(status) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) Color.White else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (filteredOrders.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .padding(24.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(imageVector = Icons.Rounded.Inbox, contentDescription = null, tint = TextMuted, modifier = Modifier.size(40.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "No Payment Orders Found", color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(text = "Click 'Simulate Order' above to test approval flow.", color = TextMuted, fontSize = 11.sp)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredOrders, key = { it.id }) { order ->
                    AdminOrderCard(
                        order = order,
                        onActionClick = onActionClick,
                        onDeleteOrder = onDeleteOrder,
                        onCopyText = onCopyText
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminOrderCard(
    order: PaymentOrder,
    onActionClick: (PaymentOrder, String) -> Unit,
    onDeleteOrder: (String) -> Unit,
    onCopyText: (String, String) -> Unit
) {
    val dateStr = remember(order.timestamp) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(order.timestamp))
    }

    val (badgeBg, badgeText, statusColor) = when (order.status) {
        PaymentOrderStatus.PENDING -> Triple(Color(0xFFF59E0B).copy(alpha = 0.2f), "PENDING", Color(0xFFF59E0B))
        PaymentOrderStatus.APPROVED -> Triple(Color(0xFF10B981).copy(alpha = 0.2f), "APPROVED", Color(0xFF10B981))
        PaymentOrderStatus.REJECTED -> Triple(Color(0xFFEF4444).copy(alpha = 0.2f), "REJECTED", Color(0xFFEF4444))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(1.dp, if (order.status == PaymentOrderStatus.PENDING) Color(0xFFF59E0B).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        // Top row: ID & Status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "#${order.id}",
                    color = TextWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = MonoFontFamily
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "• $dateStr", color = TextMuted, fontSize = 10.sp)
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeBg)
                    .border(1.dp, statusColor, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(text = badgeText, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Package & User
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = order.packageName, color = CoinGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(text = "Player: ${order.username} (${order.userId})", color = TextMuted, fontSize = 11.sp)
            }
            Text(text = "৳${order.amountBdt}", color = BkashPink, fontSize = 16.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(8.dp))

        // bKash Number & TrxID with Copy button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0F172A))
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Sender: ", color = TextMuted, fontSize = 10.sp)
                    Text(text = order.senderBkashNumber, color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "TrxID: ", color = TextMuted, fontSize = 10.sp)
                    Text(
                        text = order.transactionId,
                        color = BkashPink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MonoFontFamily
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(SurfaceCard)
                        .clickable { onCopyText(order.transactionId, "TrxID") }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.ContentCopy, contentDescription = null, tint = TextWhite, modifier = Modifier.size(11.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(text = "Copy TrxID", color = TextWhite, fontSize = 10.sp)
                }
            }
        }

        if (!order.rejectionReason.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Rejection Reason: ${order.rejectionReason}",
                color = Color(0xFFEF4444),
                fontSize = 10.sp
            )
        }

        if (!order.adminNote.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Note: ${order.adminNote}",
                color = Color(0xFF10B981),
                fontSize = 10.sp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (order.status == PaymentOrderStatus.PENDING) {
                Button(
                    onClick = { onActionClick(order, "APPROVE") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Approve & Credit", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { onActionClick(order, "REJECT") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Reject", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = { onDeleteOrder(order.id) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMuted),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.DeleteOutline, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Remove Order", fontSize = 10.sp)
                }
            }
        }
    }
}



@Composable
private fun EconomyControlTab(
    userProfile: UserProfile,
    onAddCoins: (Int) -> Unit,
    onAddGems: (Int) -> Unit,
    onSetLevel: (Int) -> Unit,
    onSetVip: (Boolean, Int) -> Unit,
    onUnlockAllShopItems: () -> Unit,
    onResetProfile: () -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Player stats overview
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text(text = "Active Player: ${userProfile.username}", color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VectorCoinIcon(size = 13.dp)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(text = "${userProfile.coins}", color = CoinGold, fontSize = 12.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VectorGemIcon(size = 13.dp)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(text = "${userProfile.gems}", color = GemCyan, fontSize = 12.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                    }
                    Text(text = "Lv.${userProfile.level}", color = TextWhite, fontSize = 12.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (userProfile.isVip) {
                            VectorCrownIcon(size = 13.dp, tint = BkashPink)
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Text(text = if (userProfile.isVip) "VIP ${userProfile.vipDaysRemaining}d" else "Standard", color = BkashPink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Quick Add Coins
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VectorCoinIcon(size = 16.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Add / Deduct Gold Coins", color = CoinGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        10000 to "+10K",
                        50000 to "+50K",
                        200000 to "+200K",
                        -10000 to "-10K"
                    ).forEach { (amount, label) ->
                        Button(
                            onClick = { onAddCoins(amount) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (amount > 0) Color(0xFF0F172A) else Color(0xFFEF4444).copy(alpha = 0.3f)),
                            border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(Color.White.copy(alpha = 0.15f))),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            Text(text = label, color = if (amount > 0) CoinGold else Color(0xFFEF4444), fontSize = 11.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Quick Add Gems
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VectorGemIcon(size = 16.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Add Emerald Gems", color = GemCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        100 to "+100",
                        500 to "+500",
                        2500 to "+2.5K"
                    ).forEach { (amount, label) ->
                        Button(
                            onClick = { onAddGems(amount) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F172A)),
                            border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(GemCyan.copy(alpha = 0.3f))),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            Text(text = label, color = GemCyan, fontSize = 11.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(4.dp))
                            VectorGemIcon(size = 12.dp)
                        }
                    }
                }
            }
        }

        // Level & VIP controls
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VectorCrownIcon(size = 16.dp, tint = PrimaryGold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "VIP Status & Level Adjuster", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { onSetVip(true, 30) },
                        colors = ButtonDefaults.buttonColors(containerColor = BkashPink),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        Text(text = "Grant 30D VIP", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { onSetVip(true, 90) },
                        colors = ButtonDefaults.buttonColors(containerColor = BkashPinkDark),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        Text(text = "Grant 90D VIP", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { onSetLevel(25) },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        Text(text = "Set Lvl 25", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Master Unlock & Reset
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = null, tint = PrimaryGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Master Unlocks & Reset", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onUnlockAllShopItems,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Rounded.LockOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Unlock All Boards, Dice & Skins", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedButton(
                    onClick = onResetProfile,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF4444)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Rounded.WarningAmber, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Reset Player Profile to Factory Default", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun BroadcastAnnouncementTab(
    onBroadcast: (String, String, String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var title by remember { mutableStateOf("Special Weekend Tournament ৳10,000 Prize Pool!") }
    var message by remember { mutableStateOf("bKash payment gateway is offering a 50% bonus on all Diamond & Coin packs today! Don't miss out.") }
    var notifType by remember { mutableStateOf("PAYMENT") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = Icons.Rounded.Campaign, contentDescription = null, tint = CoinGold, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Broadcast Push Announcement", color = CoinGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Text(text = "Send real-time notifications to all active players.", color = TextMuted, fontSize = 11.sp)

        Text(text = "Announcement Title", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 13.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BkashPink,
                unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
            )
        )

        Text(text = "Announcement Message", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        OutlinedTextField(
            value = message,
            onValueChange = { message = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 12.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
                keyboardController?.hide()
            }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BkashPink,
                unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
            )
        )

        Text(text = "Notification Category", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("PAYMENT", "SYSTEM", "TOURNAMENT", "REWARD").forEach { cat ->
                val isSelected = notifType == cat
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) BkashPink else Color(0xFF0F172A))
                        .border(1.dp, if (isSelected) BkashPink else Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                        .clickable { notifType = cat }
                        .padding(vertical = 7.dp)
                ) {
                    Text(
                        text = cat,
                        color = if (isSelected) Color.White else TextMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                focusManager.clearFocus()
                keyboardController?.hide()
                if (title.isNotBlank() && message.isNotBlank()) {
                    onBroadcast(title.trim(), message.trim(), notifType)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = BkashPink),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(imageVector = Icons.Rounded.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Send Broadcast to All Users", fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}


