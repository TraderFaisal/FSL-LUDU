package com.example.data.remote

import android.content.Context
import android.os.Build
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun currentUidOrNull(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    private fun requireUid(): String =
        currentUidOrNull() ?: throw IllegalStateException("Google authentication required for Firestore access.")

    private fun isVerifiedSuperAdminEmail(user: FirebaseUser? = auth.currentUser): Boolean {
        return user != null &&
            user.isEmailVerified &&
            user.email.equals(INITIAL_SUPER_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    suspend fun ensureUserOnboarded(
        user: FirebaseUser,
        localFallback: UserProfile
    ): Result<UserCloudProfile> {
        val path = "users/${user.uid}"
        return try {
            val userRef = db.collection("users").document(user.uid)
            val existingSnap = userRef.get().await()
            val superEmail = isVerifiedSuperAdminEmail(user)
            val nowMs = System.currentTimeMillis()
            val resolvedName = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
                ?: localFallback.username.takeIf { it.isNotBlank() && it != "Guest_Player" }
                ?: user.email?.substringBefore("@")
                ?: "Ludo Champion"
            val email = user.email.orEmpty().ifBlank { localFallback.email.ifBlank { "player@fslludo.com" } }
            val photoUrl = user.photoUrl?.toString().orEmpty()

            val profile = if (existingSnap.exists()) {
                val existing = existingSnap.toObject(
                    UserCloudProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserCloudProfile(uid = user.uid, displayName = resolvedName, email = email)

                val safeDisplayName = existing.displayName.ifBlank { resolvedName }.ifBlank { "Ludo Champion" }.take(64)
                val safePhotoUrl = photoUrl.take(512)
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeDisplayName,
                    "photoUrl" to safePhotoUrl,
                    "lastLoginAtMs" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.update(updates).await()

                val effectiveRole = if (superEmail) UserRole.SUPER_ADMIN.name else existing.role
                if (superEmail) {
                    try {
                        ensureAdminRecordForSuperAdmin(user.uid, email, safeDisplayName)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.WRITE, "admins/${user.uid}")
                    }
                }
                existing.copy(
                    uid = user.uid,
                    displayName = existing.displayName.ifBlank { resolvedName },
                    email = existing.email.ifBlank { email },
                    photoUrl = photoUrl,
                    role = effectiveRole,
                    lastLoginAtMs = nowMs
                )
            } else {
                val initialRole = if (superEmail) UserRole.SUPER_ADMIN.name else UserRole.USER.name
                val payload = mapOf(
                    "uid" to user.uid,
                    "displayName" to resolvedName.take(64),
                    "email" to email.take(160),
                    "photoUrl" to photoUrl.take(512),
                    "role" to initialRole,
                    "accountStatus" to AccountStatus.ACTIVE.name,
                    "suspensionReason" to "",
                    "level" to localFallback.level.coerceIn(1, 999),
                    "xp" to localFallback.xp.coerceAtLeast(0),
                    "coins" to localFallback.coins.coerceAtLeast(0),
                    "gems" to localFallback.gems.coerceAtLeast(0),
                    "totalMatches" to localFallback.totalMatches.coerceAtLeast(0),
                    "wins" to localFallback.wins.coerceAtLeast(0),
                    "losses" to localFallback.losses.coerceAtLeast(0),
                    "winRate" to localFallback.winRate.coerceIn(0, 100),
                    "longestStreak" to localFallback.longestStreak.coerceAtLeast(0),
                    "currentStreak" to localFallback.currentStreak.coerceAtLeast(0),
                    "tokensCaptured" to localFallback.tokensCaptured.coerceAtLeast(0),
                    "sixesRolled" to localFallback.sixesRolled.coerceAtLeast(0),
                    "equippedBoardTheme" to localFallback.equippedBoardTheme,
                    "equippedDiceColor" to localFallback.equippedDiceColor,
                    "equippedDiceAnim" to localFallback.equippedDiceAnim,
                    "equippedVictoryEffect" to localFallback.equippedVictoryEffect,
                    "equippedTokenSkin" to localFallback.equippedTokenSkin,
                    "equippedFrame" to localFallback.equippedFrame,
                    "country" to localFallback.country,
                    "vip" to localFallback.isVip,
                    "vipDaysRemaining" to localFallback.vipDaysRemaining,
                    "suspiciousFlags" to 0,
                    "rateLimitedUntilMs" to 0L,
                    "preferredLanguage" to "ENGLISH",
                    "soundEnabled" to true,
                    "vibrationEnabled" to true,
                    "lastLoginAtMs" to nowMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
                if (superEmail) {
                    try {
                        ensureAdminRecordForSuperAdmin(user.uid, email, resolvedName.take(64))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.WRITE, "admins/${user.uid}")
                    }
                }
                UserCloudProfile(
                    docId = user.uid,
                    uid = user.uid,
                    displayName = resolvedName,
                    email = email,
                    photoUrl = photoUrl,
                    role = initialRole,
                    accountStatus = AccountStatus.ACTIVE.name,
                    level = localFallback.level.coerceIn(1, 999),
                    xp = localFallback.xp.coerceAtLeast(0),
                    coins = localFallback.coins.coerceAtLeast(0),
                    gems = localFallback.gems.coerceAtLeast(0),
                    totalMatches = localFallback.totalMatches,
                    wins = localFallback.wins,
                    losses = localFallback.losses,
                    winRate = localFallback.winRate,
                    longestStreak = localFallback.longestStreak,
                    currentStreak = localFallback.currentStreak,
                    tokensCaptured = localFallback.tokensCaptured,
                    sixesRolled = localFallback.sixesRolled,
                    equippedBoardTheme = localFallback.equippedBoardTheme,
                    equippedDiceColor = localFallback.equippedDiceColor,
                    equippedDiceAnim = localFallback.equippedDiceAnim,
                    equippedVictoryEffect = localFallback.equippedVictoryEffect,
                    equippedTokenSkin = localFallback.equippedTokenSkin,
                    equippedFrame = localFallback.equippedFrame,
                    country = localFallback.country,
                    vip = localFallback.isVip,
                    vipDaysRemaining = localFallback.vipDaysRemaining,
                    lastLoginAtMs = nowMs
                )
            }

            // Record login telemetry
            val suspiciousLogin = profile.statusEnum() != AccountStatus.ACTIVE
            recordLoginActivity(
                uid = user.uid,
                email = email,
                eventType = "GOOGLE_SIGN_IN",
                suspicious = suspiciousLogin,
                reason = if (suspiciousLogin) "Sign-in while account status=${profile.accountStatus}" else "Verified Google Sign-In"
            )

            // Seed global app settings doc if Super Admin signs in and it doesn't exist yet
            if (superEmail) {
                try {
                    val settingsSnap = db.collection("app_settings").document("global").get().await()
                    if (!settingsSnap.exists()) {
                        saveAppSettings(AppSettingsCloud(updatedByUid = user.uid))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.WRITE, "app_settings/global")
                }
            }

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun ensureAdminRecordForSuperAdmin(uid: String, email: String, displayName: String) {
        val adminRef = db.collection("admins").document(uid)
        val snap = adminRef.get().await()
        if (!snap.exists()) {
            adminRef.set(
                mapOf(
                    "uid" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "role" to UserRole.SUPER_ADMIN.name,
                    "mfaEnabled" to false,
                    "grantedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private suspend fun recordLoginActivity(
        uid: String,
        email: String,
        eventType: String,
        suspicious: Boolean,
        reason: String
    ) {
        try {
            val device = "${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})"
            db.collection("login_activity").document().set(
                mapOf(
                    "uid" to uid,
                    "email" to email.take(160),
                    "eventType" to eventType.take(64),
                    "deviceInfo" to device.take(120),
                    "suspicious" to suspicious,
                    "reason" to reason.take(240),
                    "timestampMs" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "login_activity")
        }
    }

    fun observeCurrentUser(
        uid: String,
        onError: ((Exception) -> Unit)? = null
    ): Flow<UserCloudProfile?> = flow {
        if (uid.isBlank() || currentUidOrNull() != uid) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserCloudProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (currentUidOrNull() == uid) {
                        val handled = fsErr ?: (error as? Exception)
                        handled?.let {
                            handleFirestoreError(it, OperationType.GET, path)
                            onError?.invoke(it)
                        }
                    }
                    emit(null)
                }
        )
    }

    fun observeMyAdminRecord(uid: String): Flow<AdminRoleRecord?> = flow {
        if (uid.isBlank() || currentUidOrNull() != uid) {
            emit(null)
            return@flow
        }
        val path = "admins/$uid"
        emitAll(
            db.collection("admins").document(uid).snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(AdminRoleRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (currentUidOrNull() == uid) {
                        (fsErr ?: (error as? Exception))?.let { handleFirestoreError(it, OperationType.GET, path) }
                    }
                    emit(null)
                }
        )
    }

    fun observeAppSettings(): Flow<AppSettingsCloud> = flow {
        val uid = currentUidOrNull()
        if (uid.isNullOrBlank()) {
            emit(AppSettingsCloud())
            return@flow
        }
        val path = "app_settings/global"
        emitAll(
            db.collection("app_settings").document("global").snapshots()
                .map { snap ->
                    snap.toObject(AppSettingsCloud::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppSettingsCloud()
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (currentUidOrNull() == uid) {
                        (fsErr ?: (error as? Exception))?.let { handleFirestoreError(it, OperationType.GET, path) }
                    }
                    emit(AppSettingsCloud())
                }
        )
    }

    fun observeMySupportTickets(
        uid: String,
        onError: ((Exception) -> Unit)? = null
    ): Flow<List<SupportTicket>> = flow {
        if (uid.isBlank() || currentUidOrNull() != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "support_tickets"
        emitAll(
            db.collection("support_tickets")
                .whereEqualTo("userUid", uid)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.timestampMs }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (currentUidOrNull() == uid) {
                        val handled = fsErr ?: (error as? Exception)
                        handled?.let {
                            handleFirestoreError(it, OperationType.LIST, path)
                            onError?.invoke(it)
                        }
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeMyAiUsage(
        uid: String,
        onError: ((Exception) -> Unit)? = null
    ): Flow<List<AiUsageRecord>> = flow {
        if (uid.isBlank() || currentUidOrNull() != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "ai_usage"
        emitAll(
            db.collection("ai_usage")
                .whereEqualTo("userUid", uid)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AiUsageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.timestampMs }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (currentUidOrNull() == uid) {
                        val handled = fsErr ?: (error as? Exception)
                        handled?.let {
                            handleFirestoreError(it, OperationType.LIST, path)
                            onError?.invoke(it)
                        }
                    }
                    emit(emptyList())
                }
        )
    }

    // ================= Staff / Admin Real-Time Observers =================

    fun observeAllUsers(limitCount: Long = 100L): Flow<List<UserCloudProfile>> = observeStaffCollection(
        collectionName = "users",
        orderField = "lastLoginAtMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(UserCloudProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAdmins(): Flow<List<AdminRoleRecord>> = observeStaffCollection(
        collectionName = "admins",
        orderField = "role",
        limitCount = 50L
    ) { snap -> snap.toObjects(AdminRoleRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllRooms(limitCount: Long = 60L): Flow<List<CloudRoomRecord>> = observeStaffCollection(
        collectionName = "rooms",
        orderField = "startedAtMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(CloudRoomRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllMatches(limitCount: Long = 100L): Flow<List<CloudMatchRecord>> = observeStaffCollection(
        collectionName = "matches",
        orderField = "timestampMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(CloudMatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllTickets(limitCount: Long = 80L): Flow<List<SupportTicket>> = observeStaffCollection(
        collectionName = "support_tickets",
        orderField = "timestampMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllReports(limitCount: Long = 80L): Flow<List<UserReport>> = observeStaffCollection(
        collectionName = "user_reports",
        orderField = "timestampMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(UserReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllAiUsage(limitCount: Long = 150L): Flow<List<AiUsageRecord>> = observeStaffCollection(
        collectionName = "ai_usage",
        orderField = "timestampMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(AiUsageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAdminActivityLogs(limitCount: Long = 120L): Flow<List<AdminActivityCloudLog>> = observeStaffCollection(
        collectionName = "admin_activity_logs",
        orderField = "timestampMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(AdminActivityCloudLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeLoginActivities(limitCount: Long = 100L): Flow<List<LoginActivityRecord>> = observeStaffCollection(
        collectionName = "login_activity",
        orderField = "timestampMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(LoginActivityRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeSuspiciousEvents(limitCount: Long = 120L): Flow<List<CloudSuspiciousEvent>> = observeStaffCollection(
        collectionName = "suspicious_events",
        orderField = "timestampMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(CloudSuspiciousEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeProducts(): Flow<List<CloudStoreProduct>> = flow {
        val uid = currentUidOrNull()
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("products")
                .orderBy("displayOrder", Query.Direction.ASCENDING)
                .limit(100)
                .snapshots()
                .map { snap -> snap.toObjects(CloudStoreProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (currentUidOrNull() == uid) {
                        (fsErr ?: (error as? Exception))?.let { handleFirestoreError(it, OperationType.LIST, "products") }
                    }
                    emit(emptyList())
                }
        )
    }

    fun observePriceHistory(limitCount: Long = 120L): Flow<List<CloudProductPriceHistory>> = observeStaffCollection(
        collectionName = "product_price_history",
        orderField = "timestampMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(CloudProductPriceHistory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAdSettings(): Flow<List<CloudAdSetting>> = flow {
        val uid = currentUidOrNull()
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("ad_settings")
                .limit(20)
                .snapshots()
                .map { snap -> snap.toObjects(CloudAdSetting::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (currentUidOrNull() == uid) {
                        (fsErr ?: (error as? Exception))?.let { handleFirestoreError(it, OperationType.LIST, "ad_settings") }
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeOwnerActions(limitCount: Long = 150L): Flow<List<CloudOwnerAction>> = observeStaffCollection(
        collectionName = "owner_actions",
        orderField = "timestampMs",
        limitCount = limitCount
    ) { snap -> snap.toObjects(CloudOwnerAction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAllPaymentOrders(limitCount: Long = 100L): Flow<List<PaymentOrder>> = observeStaffCollection(
        collectionName = "payment_orders",
        orderField = "timestampMs",
        limitCount = limitCount
    ) { snap ->
        snap.documents.mapNotNull { doc ->
            val d = doc.data ?: return@mapNotNull null
            PaymentOrder(
                id = d["id"] as? String ?: doc.id,
                userId = d["userId"] as? String ?: "",
                username = d["username"] as? String ?: "",
                packageId = d["packageId"] as? String ?: "",
                packageName = d["packageName"] as? String ?: "",
                packageType = d["packageType"] as? String ?: "",
                amountBdt = (d["amountBdt"] as? Number)?.toInt() ?: 0,
                rewardCoins = (d["rewardCoins"] as? Number)?.toInt() ?: 0,
                rewardGems = (d["rewardGems"] as? Number)?.toInt() ?: 0,
                rewardItemId = d["rewardItemId"] as? String,
                senderBkashNumber = d["senderBkashNumber"] as? String ?: "",
                transactionId = d["transactionId"] as? String ?: "",
                timestamp = (d["timestampMs"] as? Number)?.toLong() ?: 0L,
                status = runCatching {
                    PaymentOrderStatus.valueOf((d["status"] as? String ?: "PENDING").uppercase())
                }.getOrDefault(PaymentOrderStatus.PENDING),
                rejectionReason = d["rejectionReason"] as? String,
                adminNote = d["adminNote"] as? String
            )
        }
    }

    private fun <T> observeStaffCollection(
        collectionName: String,
        orderField: String,
        limitCount: Long,
        mapper: (com.google.firebase.firestore.QuerySnapshot) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = currentUidOrNull()
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection(collectionName)
                .orderBy(orderField, Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snap -> mapper(snap) }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (currentUidOrNull() == uid) {
                        (fsErr ?: (error as? Exception))?.let {
                            handleFirestoreError(it, OperationType.LIST, collectionName)
                        }
                    }
                    emit(emptyList())
                }
        )
    }

    // ================= Player & Match Cloud Sync Writes =================

    suspend fun syncUserProfileToCloud(
        profile: UserProfile,
        language: String,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean
    ): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to profile.username.ifBlank { "Ludo Champion" }.take(64),
                    "level" to profile.level.coerceIn(1, 999),
                    "xp" to profile.xp.coerceAtLeast(0),
                    "coins" to profile.coins.coerceAtLeast(0),
                    "gems" to profile.gems.coerceAtLeast(0),
                    "totalMatches" to profile.totalMatches.coerceAtLeast(0),
                    "wins" to profile.wins.coerceAtLeast(0),
                    "losses" to profile.losses.coerceAtLeast(0),
                    "winRate" to profile.winRate.coerceIn(0, 100),
                    "longestStreak" to profile.longestStreak.coerceAtLeast(0),
                    "currentStreak" to profile.currentStreak.coerceAtLeast(0),
                    "tokensCaptured" to profile.tokensCaptured.coerceAtLeast(0),
                    "sixesRolled" to profile.sixesRolled.coerceAtLeast(0),
                    "equippedBoardTheme" to profile.equippedBoardTheme,
                    "equippedDiceColor" to profile.equippedDiceColor,
                    "equippedDiceAnim" to profile.equippedDiceAnim,
                    "equippedVictoryEffect" to profile.equippedVictoryEffect,
                    "equippedTokenSkin" to profile.equippedTokenSkin,
                    "equippedFrame" to profile.equippedFrame,
                    "country" to profile.country,
                    "vip" to profile.isVip,
                    "vipDaysRemaining" to profile.vipDaysRemaining,
                    "preferredLanguage" to language,
                    "soundEnabled" to soundEnabled,
                    "vibrationEnabled" to vibrationEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncRoomSnapshot(snap: AdminRoomSnapshot): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("Unauthenticated"))
        if (snap.roomId.isBlank()) return Result.failure(IllegalArgumentException("Blank roomId"))
        val path = "rooms/${snap.roomId}"
        return try {
            val docRef = db.collection("rooms").document(snap.roomId)
            val existing = docRef.get().await()
            val summary = snap.players.joinToString(" | ") { "${it.playerName}(${it.color.title.take(1)}:${it.finishedCount}/4)" }
            val verificationNote = snap.winnerVerification?.verificationNotes ?: ""
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "roomId" to snap.roomId.take(128),
                        "displayCode" to snap.displayCode.take(32),
                        "matchSessionId" to snap.matchSessionId.take(64),
                        "roomType" to snap.roomType.name,
                        "hostUid" to uid,
                        "mode" to snap.mode.name,
                        "variant" to snap.variant.name,
                        "environment" to snap.environment.name,
                        "status" to snap.status.name,
                        "maxPlayers" to snap.players.size.coerceIn(2, 6),
                        "teamMode" to snap.isTeamMode,
                        "turnCount" to snap.turnCount,
                        "totalRolls" to snap.totalRolls,
                        "currentTurnPlayerName" to snap.currentTurnPlayerName.take(64),
                        "playersSummary" to summary.take(300),
                        "winnerSummary" to (snap.winnerSummary ?: "").take(200),
                        "winnerVerificationSummary" to verificationNote.take(240),
                        "riskScore" to snap.riskScore.coerceIn(0, 100),
                        "suspiciousCount" to snap.suspiciousCount.coerceAtLeast(0),
                        "reported" to false,
                        "isOwnerControlled" to snap.isOwnerControlled,
                        "startedAtMs" to snap.startedAtMs,
                        "lastActivityAtMs" to snap.lastActivityAtMs,
                        "endedAtMs" to (snap.endedAtMs ?: 0L),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "status" to snap.status.name,
                        "turnCount" to snap.turnCount,
                        "totalRolls" to snap.totalRolls,
                        "currentTurnPlayerName" to snap.currentTurnPlayerName.take(64),
                        "playersSummary" to summary.take(300),
                        "winnerSummary" to (snap.winnerSummary ?: "").take(200),
                        "winnerVerificationSummary" to verificationNote.take(240),
                        "riskScore" to snap.riskScore.coerceIn(0, 100),
                        "suspiciousCount" to snap.suspiciousCount.coerceAtLeast(0),
                        "isOwnerControlled" to snap.isOwnerControlled,
                        "lastActivityAtMs" to snap.lastActivityAtMs,
                        "endedAtMs" to (snap.endedAtMs ?: 0L)
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncMatchResult(
        roomId: String,
        mode: String,
        won: Boolean,
        coinsEarned: Int,
        xpEarned: Int,
        capturesCount: Int,
        matchSessionId: String = roomId,
        roomType: RoomType = RoomType.PUBLIC,
        totalRolls: Int = 0,
        durationMs: Long = 0L,
        verificationStatus: MatchVerificationStatus = MatchVerificationStatus.VERIFIED,
        stateHash: String = "",
        winnerSummary: String = ""
    ): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "matches"
        return try {
            db.collection("matches").document().set(
                mapOf(
                    "ownerUid" to uid,
                    "roomId" to roomId.take(128),
                    "matchSessionId" to matchSessionId.take(64),
                    "roomType" to roomType.name,
                    "mode" to mode.take(80),
                    "rank" to if (won) 1 else 2,
                    "coinsEarned" to coinsEarned.coerceAtLeast(0),
                    "xpEarned" to xpEarned.coerceAtLeast(0),
                    "tokensCaptured" to capturesCount.coerceAtLeast(0),
                    "totalRolls" to totalRolls.coerceAtLeast(0),
                    "durationMs" to durationMs.coerceAtLeast(0L),
                    "verificationStatus" to verificationStatus.name,
                    "stateHash" to stateHash.take(64),
                    "winnerSummary" to winnerSummary.take(200),
                    "reported" to false,
                    "reportReason" to "",
                    "timestampMs" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncSuspiciousEvent(event: SuspiciousActivityEvent): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "suspicious_events/${event.eventId}"
        return try {
            val docRef = db.collection("suspicious_events").document(event.eventId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "eventId" to event.eventId.take(64),
                        "roomId" to event.roomId.take(128),
                        "matchSessionId" to event.matchSessionId.take(64),
                        "playerId" to event.playerId.take(128),
                        "playerName" to event.playerName.take(64),
                        "reportedByUid" to uid,
                        "eventType" to event.eventType.name,
                        "severityWeight" to event.severityWeight.coerceIn(1, 100),
                        "details" to event.details.take(320),
                        "reviewStatus" to SuspiciousReviewStatus.PENDING_REVIEW.name,
                        "reviewedByUid" to "",
                        "reviewNote" to "",
                        "timestampMs" to event.timestampMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSuspiciousReview(
        eventId: String,
        status: SuspiciousReviewStatus,
        note: String
    ): Result<Unit> {
        val adminUid = requireUid()
        val path = "suspicious_events/$eventId"
        return try {
            db.collection("suspicious_events").document(eventId).update(
                mapOf(
                    "reviewStatus" to status.name,
                    "reviewedByUid" to adminUid,
                    "reviewNote" to note.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAdminActivity("REVIEW_SUSPICIOUS_EVENT", eventId, "Status=${status.name}: $note")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncPaymentOrderCreate(order: PaymentOrder): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "payment_orders/${order.id}"
        return try {
            db.collection("payment_orders").document(order.id).set(
                mapOf(
                    "id" to order.id.take(64),
                    "userId" to uid,
                    "username" to order.username.take(64),
                    "packageId" to order.packageId.take(64),
                    "packageName" to order.packageName.take(120),
                    "packageType" to order.packageType.take(64),
                    "amountBdt" to order.amountBdt.coerceAtLeast(0),
                    "rewardCoins" to order.rewardCoins.coerceAtLeast(0),
                    "rewardGems" to order.rewardGems.coerceAtLeast(0),
                    "senderBkashNumber" to order.senderBkashNumber.take(64),
                    "transactionId" to order.transactionId.take(64),
                    "status" to PaymentOrderStatus.PENDING.name,
                    "timestampMs" to order.timestamp,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncPaymentOrderStatus(
        orderId: String,
        status: PaymentOrderStatus,
        adminNote: String?,
        rejectionReason: String?
    ): Result<Unit> {
        requireUid()
        val path = "payment_orders/$orderId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to status.name
            )
            if (!adminNote.isNullOrBlank()) updates["adminNote"] = adminNote
            if (!rejectionReason.isNullOrBlank()) updates["rejectionReason"] = rejectionReason
            db.collection("payment_orders").document(orderId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ================= Support Tickets, Reports & AI Usage =================

    suspend fun submitSupportTicket(
        subject: String,
        message: String,
        category: String = "General",
        aiCategoryHint: String = ""
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val cleanSubject = subject.trim().take(120)
        val cleanMessage = message.trim().take(1500)
        require(cleanSubject.length >= 2 && cleanMessage.length >= 2) {
            "Subject and message must be at least 2 characters."
        }
        return try {
            db.collection("support_tickets").document().set(
                mapOf(
                    "userUid" to user.uid,
                    "userEmail" to (user.email ?: "").take(160),
                    "userName" to (user.displayName ?: "Player").take(64),
                    "subject" to cleanSubject,
                    "message" to cleanMessage,
                    "category" to category.take(40),
                    "priority" to "NORMAL",
                    "status" to TicketStatus.OPEN.name,
                    "aiCategoryHint" to aiCategoryHint.take(120),
                    "adminReply" to "",
                    "resolvedByUid" to "",
                    "timestampMs" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "support_tickets")
            Result.failure(e)
        }
    }

    suspend fun updateSupportTicket(
        ticketId: String,
        status: TicketStatus,
        adminReply: String,
        aiCategoryHint: String? = null
    ): Result<Unit> {
        val adminUid = requireUid()
        val path = "support_tickets/$ticketId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to status.name,
                "adminReply" to adminReply.trim().take(1500),
                "resolvedByUid" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!aiCategoryHint.isNullOrBlank()) {
                updates["aiCategoryHint"] = aiCategoryHint.take(120)
            }
            db.collection("support_tickets").document(ticketId).update(updates).await()
            logAdminActivity("UPDATE_SUPPORT_TICKET", ticketId, "Ticket -> ${status.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitUserReport(
        targetUid: String,
        targetRoomId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val uid = requireUid()
        val cleanReason = reason.trim().take(120)
        require(cleanReason.length >= 2) { "Report reason required." }
        return try {
            db.collection("user_reports").document().set(
                mapOf(
                    "reporterUid" to uid,
                    "targetUid" to targetUid.trim().take(128),
                    "targetRoomId" to targetRoomId.trim().take(128),
                    "reason" to cleanReason,
                    "details" to details.trim().take(1000),
                    "status" to "OPEN",
                    "reviewedByUid" to "",
                    "resolutionNote" to "",
                    "timestampMs" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "user_reports")
            Result.failure(e)
        }
    }

    suspend fun updateUserReport(reportId: String, status: String, note: String): Result<Unit> {
        val adminUid = requireUid()
        val path = "user_reports/$reportId"
        return try {
            db.collection("user_reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "reviewedByUid" to adminUid,
                    "resolutionNote" to note.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAdminActivity("REVIEW_REPORT", reportId, "Report marked $status: $note")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logAiUsage(record: AiUsageRecord): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("Unauthenticated"))
        return try {
            db.collection("ai_usage").document().set(
                mapOf(
                    "userUid" to uid,
                    "feature" to record.feature.take(64),
                    "model" to record.model.take(80),
                    "status" to record.status,
                    "latencyMs" to record.latencyMs.coerceIn(0L, 120_000L),
                    "promptChars" to record.promptChars.coerceAtLeast(0),
                    "outputChars" to record.outputChars.coerceAtLeast(0),
                    "tokenEstimate" to record.tokenEstimate.coerceAtLeast(0),
                    "errorMessage" to record.errorMessage.take(300),
                    "timestampMs" to (if (record.timestampMs > 0) record.timestampMs else System.currentTimeMillis()),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "ai_usage")
            Result.failure(e)
        }
    }

    // ================= Admin Controls & RBAC =================

    suspend fun saveAppSettings(settings: AppSettingsCloud): Result<Unit> {
        val adminUid = requireUid()
        val path = "app_settings/global"
        return try {
            val docRef = db.collection("app_settings").document("global")
            val exists = docRef.get().await().exists()
            val payload = mutableMapOf<String, Any>(
                "maintenanceMode" to settings.maintenanceMode,
                "maintenanceMessage" to settings.maintenanceMessage.take(500),
                "aiEnabled" to settings.aiEnabled,
                "aiModel" to settings.aiModel.take(80),
                "aiFallbackModel" to settings.aiFallbackModel.take(80),
                "aiSystemInstruction" to settings.aiSystemInstruction.take(1000),
                "aiDailyUserQuota" to settings.aiDailyUserQuota.coerceIn(0, 1000),
                "aiRateLimitPerMinute" to settings.aiRateLimitPerMinute.coerceIn(1, 60),
                "adsEnabled" to settings.adsEnabled,
                "adBannerEnabled" to settings.adBannerEnabled,
                "adRewardedEnabled" to settings.adRewardedEnabled,
                "adInterstitialCooldownSec" to settings.adInterstitialCooldownSec.coerceIn(15, 3600),
                "maxPlayersAllowed" to settings.maxPlayersAllowed.coerceIn(2, 6),
                "entryFeeCoins" to settings.entryFeeCoins.coerceAtLeast(0),
                "winnerRewardCoins" to settings.winnerRewardCoins.coerceAtLeast(0),
                "supportedLanguages" to settings.supportedLanguages.take(64),
                "appVersion" to settings.appVersion.take(32),
                "minSupportedVersion" to settings.minSupportedVersion.take(32),
                "snakeLudoEnabled" to settings.snakeLudoEnabled,
                "teamModeEnabled" to settings.teamModeEnabled,
                "tournamentEnabled" to settings.tournamentEnabled,
                "onlineMultiplayerEnabled" to settings.onlineMultiplayerEnabled,
                "activeAnnouncement" to settings.activeAnnouncement.take(500),
                "bkashNumber" to settings.bkashNumber.take(32),
                "nagadNumber" to settings.nagadNumber.take(32),
                "rocketNumber" to settings.rocketNumber.take(32),
                "paidPlansEnabled" to settings.paidPlansEnabled,
                "manualPaymentBdtEnabled" to settings.manualPaymentBdtEnabled,
                "requireAdminMfa" to settings.requireAdminMfa,
                "updatedByUid" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            logAdminActivity("UPDATE_APP_SETTINGS", "global", "Updated application settings (maintenance=${settings.maintenanceMode}, ai=${settings.aiEnabled}, ads=${settings.adsEnabled})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserAccountByAdmin(
        targetUid: String,
        status: AccountStatus,
        reason: String,
        suspiciousFlags: Int,
        rateLimitedUntilMs: Long
    ): Result<Unit> {
        requireUid()
        val path = "users/$targetUid"
        return try {
            db.collection("users").document(targetUid).update(
                mapOf(
                    "accountStatus" to status.name,
                    "suspensionReason" to reason.trim().take(300),
                    "suspiciousFlags" to suspiciousFlags.coerceAtLeast(0),
                    "rateLimitedUntilMs" to rateLimitedUntilMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAdminActivity("UPDATE_USER_STATUS", targetUid, "Status=${status.name}, reason=${reason.take(120)}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignAdminRole(
        targetUid: String,
        targetEmail: String,
        targetDisplayName: String,
        newRole: UserRole,
        mfaEnabled: Boolean = false
    ): Result<Unit> {
        val superUid = requireUid()
        val userPath = "users/$targetUid"
        return try {
            if (newRole == UserRole.USER) {
                if (targetUid != superUid) {
                    db.collection("admins").document(targetUid).delete().await()
                }
            } else {
                val adminRef = db.collection("admins").document(targetUid)
                val exists = adminRef.get().await().exists()
                val adminPayload = mutableMapOf<String, Any>(
                    "uid" to targetUid,
                    "email" to targetEmail.take(160),
                    "displayName" to targetDisplayName.take(64),
                    "role" to newRole.name,
                    "mfaEnabled" to mfaEnabled,
                    "grantedByUid" to superUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!exists) {
                    adminPayload["createdAt"] = FieldValue.serverTimestamp()
                    adminRef.set(adminPayload).await()
                } else {
                    adminRef.update(adminPayload).await()
                }
            }

            db.collection("users").document(targetUid).update(
                mapOf(
                    "role" to newRole.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAdminActivity("ASSIGN_RBAC_ROLE", targetUid, "Assigned role ${newRole.name} to $targetEmail")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    suspend fun logAdminActivity(
        action: String,
        targetId: String,
        details: String,
        authorized: Boolean = true,
        rateLimited: Boolean = false,
        actorRole: String = UserRole.ADMIN.name
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Unauthenticated"))
        return try {
            db.collection("admin_activity_logs").document().set(
                mapOf(
                    "actorUid" to user.uid,
                    "actorEmail" to (user.email ?: "").take(160),
                    "actorRole" to actorRole,
                    "action" to action.take(80),
                    "targetId" to targetId.take(128),
                    "details" to details.take(500),
                    "authorized" to authorized,
                    "rateLimited" to rateLimited,
                    "timestampMs" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "admin_activity_logs")
            Result.failure(e)
        }
    }

    suspend fun upsertStoreProduct(product: StoreProduct): Result<Unit> {
        requireUid()
        val path = "products/${product.id}"
        return try {
            val docRef = db.collection("products").document(product.id)
            val exists = docRef.get().await().exists()
            val payload = mutableMapOf<String, Any>(
                "id" to product.id.take(128),
                "name" to product.name.trim().take(120),
                "description" to product.description.trim().take(400),
                "category" to product.category.trim().take(64),
                "priceCoins" to product.priceCoins.coerceAtLeast(0),
                "priceGems" to product.priceGems.coerceAtLeast(0),
                "basePriceBdt" to product.basePriceBdt.coerceAtLeast(0),
                "currentPrice" to product.currentPrice.coerceIn(product.minAllowedPrice, product.maxAllowedPrice),
                "salePrice" to (product.salePrice ?: 0).coerceIn(0, product.currentPrice),
                "discountPercent" to product.discountPercent.coerceIn(0, 95),
                "discountStartMs" to product.discountStartMs.coerceAtLeast(0L),
                "discountEndMs" to product.discountEndMs.coerceAtLeast(0L),
                "minAllowedPrice" to product.minAllowedPrice.coerceAtLeast(0),
                "maxAllowedPrice" to product.maxAllowedPrice.coerceAtLeast(product.minAllowedPrice),
                "currency" to product.currency.ifBlank { "BDT" }.take(12),
                "isActive" to product.isActive,
                "availability" to product.availability.name,
                "displayOrder" to product.displayOrder.coerceAtLeast(0),
                "stockCount" to product.stockCount,
                "imageUrl" to product.imageUrl.take(512),
                "iconKey" to product.iconKey.take(32),
                "updatedAtMs" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStoreProduct(productId: String): Result<Unit> {
        requireUid()
        val path = "products/$productId"
        return try {
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun logProductPriceHistory(record: ProductPriceHistoryRecord): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "product_price_history/${record.id}"
        return try {
            db.collection("product_price_history").document(record.id).set(
                mapOf(
                    "id" to record.id.take(128),
                    "productId" to record.productId.take(128),
                    "productName" to record.productName.take(120),
                    "previousPrice" to record.previousPrice.coerceAtLeast(0),
                    "newPrice" to record.newPrice.coerceAtLeast(0),
                    "previousSalePrice" to (record.previousSalePrice ?: 0).coerceAtLeast(0),
                    "newSalePrice" to (record.newSalePrice ?: 0).coerceAtLeast(0),
                    "changedByUid" to uid,
                    "reason" to record.reason.ifBlank { "Owner price update" }.take(240),
                    "timestampMs" to record.timestampMs,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAdSetting(setting: AdSettingRecord): Result<Unit> {
        val uid = requireUid()
        val path = "ad_settings/${setting.id}"
        return try {
            val docRef = db.collection("ad_settings").document(setting.id)
            val exists = docRef.get().await().exists()
            val payload = mutableMapOf<String, Any>(
                "id" to setting.id.take(128),
                "provider" to "MONETAG",
                "placement" to setting.placement.name,
                "enabled" to setting.enabled,
                "zoneId" to setting.zoneId.trim().take(64),
                "directLinkUrl" to setting.directLinkUrl.trim().take(512),
                "cooldownSeconds" to setting.cooldownSeconds.coerceIn(10, 3600),
                "maxPerSession" to setting.maxPerSession.coerceIn(0, 20),
                "testMode" to setting.testMode,
                "status" to setting.status.take(32),
                "updatedByUid" to uid,
                "updatedAtMs" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun logOwnerAction(record: OwnerActionAuditRecord): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "owner_actions/${record.id}"
        return try {
            db.collection("owner_actions").document(record.id).set(
                mapOf(
                    "id" to record.id.take(128),
                    "ownerUid" to user.uid,
                    "ownerEmail" to (user.email ?: record.ownerEmail).take(160),
                    "action" to record.action.take(80),
                    "targetType" to record.targetType.take(32),
                    "targetId" to record.targetId.take(128),
                    "roomId" to (record.roomId ?: "").take(128),
                    "details" to record.details.take(500),
                    "timestampMs" to record.timestampMs,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccountData(uid: String): Result<Unit> {
        return try {
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
