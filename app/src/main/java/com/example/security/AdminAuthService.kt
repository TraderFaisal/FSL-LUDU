package com.example.security

import com.example.model.AdminActionResult
import com.example.model.AdminAuditRecord
import com.example.model.AdminAuthStatus
import com.example.model.asFailureOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Handles server-side admin credential verification, first-run passcode claiming,
 * cryptographic session tokens, and sliding-window rate limiting.
 *
 * Security invariants:
 * - Zero hardcoded admin PINs or passwords in code.
 * - Passcodes are stored only as salted PBKDF2-HMAC-SHA256 hashes.
 * - Session tokens are 256-bit SecureRandom tokens held only in memory.
 */
class AdminAuthService(
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val auditSink: (AdminAuditRecord) -> Unit = {}
) {
    private val secureRandom = SecureRandom()
    private val lock = Any()

    private var storedHash: String = ""
    private var storedSalt: String = ""

    private var activeSessionToken: String? = null
    private var sessionExpiresAtMs: Long = 0L

    private val loginAttemptTimestamps = ArrayDeque<Long>()
    private val adminActionTimestamps = ArrayDeque<Long>()
    private var lockoutUntilMs: Long = 0L
    private var consecutiveFailures: Int = 0

    private val _authStatus = MutableStateFlow(AdminAuthStatus())
    val authStatus: StateFlow<AdminAuthStatus> = _authStatus.asStateFlow()

    companion object {
        private const val PBKDF2_ITERATIONS = 12_000
        private const val KEY_LENGTH_BITS = 256
        private const val SESSION_TTL_MS = 30 * 60 * 1000L // 30 minutes
        private const val MAX_LOGIN_ATTEMPTS = 5
        private const val LOGIN_WINDOW_MS = 60_000L
        private const val LOCKOUT_DURATION_MS = 60_000L
        private const val MAX_ADMIN_ACTIONS = 30
        private const val ACTION_WINDOW_MS = 10_000L
    }

    fun loadPersistedCredential(hash: String, salt: String) {
        synchronized(lock) {
            storedHash = hash.trim()
            storedSalt = salt.trim()
            publishStatusLocked()
        }
    }

    fun isConfigured(): Boolean = synchronized(lock) {
        storedHash.isNotBlank() && storedSalt.isNotBlank()
    }

    /**
     * One-time bootstrap claim when no admin passcode hash has been stored yet.
     * Requires at least 6 characters so weak 4-digit defaults are rejected.
     */
    fun claimInitialPasscode(
        newPasscode: String,
        onPersist: (hash: String, salt: String) -> Unit
    ): AdminActionResult<String> {
        val trimmed = newPasscode.trim()
        if (trimmed.length < 6) {
            recordAudit("ADMIN_CLAIM", null, "ANONYMOUS", authorized = false, rateLimited = false, "Passcode too short (<6 chars)")
            return AdminActionResult.Rejected("Admin passcode must be at least 6 characters.")
        }

        val token: String
        val hash: String
        val salt: String
        synchronized(lock) {
            if (storedHash.isNotBlank() && storedSalt.isNotBlank()) {
                recordAudit("ADMIN_CLAIM", null, "ANONYMOUS", authorized = false, rateLimited = false, "Claim rejected: already configured")
                return AdminActionResult.Rejected("Admin passcode is already configured. Please sign in.")
            }
            salt = generateRandomToken(16)
            hash = derivePbkdf2Hash(trimmed, salt)
            storedHash = hash
            storedSalt = salt
            token = issueSessionLocked()
            publishStatusLocked()
        }
        onPersist(hash, salt)
        recordAudit("ADMIN_CLAIM", null, "ADMIN", authorized = true, rateLimited = false, "Initial admin passcode claimed and hashed")
        return AdminActionResult.Success(token, "Admin passcode configured securely.")
    }

    /**
     * Verifies admin passcode against the salted PBKDF2 hash using constant-time comparison.
     */
    fun authenticate(passcode: String): AdminActionResult<String> {
        val now = timeProvider()
        synchronized(lock) {
            if (storedHash.isBlank() || storedSalt.isBlank()) {
                return AdminActionResult.Unauthorized("Admin passcode has not been claimed yet.")
            }

            if (now < lockoutUntilMs) {
                val remain = ((lockoutUntilMs - now) / 1000L).toInt().coerceAtLeast(1)
                recordAudit("ADMIN_LOGIN", null, "ANONYMOUS", authorized = false, rateLimited = true, "Blocked by temporary lockout (${remain}s)")
                publishStatusLocked()
                return AdminActionResult.RateLimited(remain, "Too many failed attempts. Try again in ${remain}s.")
            }

            pruneWindow(loginAttemptTimestamps, now - LOGIN_WINDOW_MS)
            if (loginAttemptTimestamps.size >= MAX_LOGIN_ATTEMPTS) {
                lockoutUntilMs = now + LOCKOUT_DURATION_MS
                val remain = (LOCKOUT_DURATION_MS / 1000L).toInt()
                recordAudit("ADMIN_LOGIN", null, "ANONYMOUS", authorized = false, rateLimited = true, "Rate limit exceeded on admin login")
                publishStatusLocked()
                return AdminActionResult.RateLimited(remain, "Login rate limit exceeded. Locked for ${remain}s.")
            }
            loginAttemptTimestamps.addLast(now)

            val candidateHash = derivePbkdf2Hash(passcode.trim(), storedSalt)
            val valid = constantTimeEquals(candidateHash, storedHash)
            if (!valid) {
                consecutiveFailures++
                if (consecutiveFailures >= MAX_LOGIN_ATTEMPTS) {
                    lockoutUntilMs = now + LOCKOUT_DURATION_MS
                }
                recordAudit("ADMIN_LOGIN", null, "ANONYMOUS", authorized = false, rateLimited = false, "Invalid admin passcode attempt #$consecutiveFailures")
                publishStatusLocked()
                return AdminActionResult.Unauthorized("Invalid admin passcode.")
            }

            consecutiveFailures = 0
            lockoutUntilMs = 0L
            val token = issueSessionLocked()
            publishStatusLocked()
            recordAudit("ADMIN_LOGIN", null, "ADMIN", authorized = true, rateLimited = false, "Admin session started")
            return AdminActionResult.Success(token, "Admin session verified.")
        }
    }

    /**
     * Rotates the admin passcode while requiring a valid active session token and current passcode.
     */
    fun rotatePasscode(
        sessionToken: String?,
        currentPasscode: String,
        newPasscode: String,
        onPersist: (hash: String, salt: String) -> Unit
    ): AdminActionResult<String> {
        val gate = authorizeAction(sessionToken, "ROTATE_PASSCODE", null)
        gate.asFailureOrNull()?.let { return it }

        val trimmedNew = newPasscode.trim()
        if (trimmedNew.length < 6) {
            return AdminActionResult.Rejected("New passcode must be at least 6 characters.")
        }

        val newToken: String
        val newHash: String
        val newSalt: String
        synchronized(lock) {
            val currentHash = derivePbkdf2Hash(currentPasscode.trim(), storedSalt)
            if (!constantTimeEquals(currentHash, storedHash)) {
                recordAudit("ROTATE_PASSCODE", null, "ADMIN", authorized = false, rateLimited = false, "Current passcode mismatch")
                return AdminActionResult.Unauthorized("Current passcode is incorrect.")
            }
            newSalt = generateRandomToken(16)
            newHash = derivePbkdf2Hash(trimmedNew, newSalt)
            storedHash = newHash
            storedSalt = newSalt
            newToken = issueSessionLocked()
            publishStatusLocked()
        }
        onPersist(newHash, newSalt)
        recordAudit("ROTATE_PASSCODE", null, "ADMIN", authorized = true, rateLimited = false, "Admin passcode rotated")
        return AdminActionResult.Success(newToken, "Admin passcode updated.")
    }

    fun getActiveSessionTokenOrNull(): String? {
        val now = timeProvider()
        synchronized(lock) {
            val token = activeSessionToken
            return if (token != null && now < sessionExpiresAtMs) token else {
                if (token != null && now >= sessionExpiresAtMs) {
                    activeSessionToken = null
                    sessionExpiresAtMs = 0L
                    publishStatusLocked()
                }
                null
            }
        }
    }

    fun revokeSession() {
        synchronized(lock) {
            activeSessionToken = null
            sessionExpiresAtMs = 0L
            publishStatusLocked()
        }
        recordAudit("ADMIN_LOGOUT", null, "ADMIN", authorized = true, rateLimited = false, "Admin session revoked")
    }

    fun issueSessionForVerifiedRbacStaff(email: String, roleName: String): String {
        val token: String
        synchronized(lock) {
            val now = timeProvider()
            val existing = activeSessionToken
            token = if (existing != null && now < sessionExpiresAtMs) {
                existing
            } else {
                issueSessionLocked()
            }
            publishStatusLocked()
        }
        recordAudit("GOOGLE_RBAC_SESSION", null, roleName, authorized = true, rateLimited = false, "Verified Google RBAC session for $email")
        return token
    }

    /**
     * Authorizes every privileged admin command with token check + sliding-window rate limiting.
     */
    fun authorizeAction(
        sessionToken: String?,
        actionName: String,
        targetRoomId: String?
    ): AdminActionResult<Unit> {
        val now = timeProvider()
        synchronized(lock) {
            val currentToken = activeSessionToken
            if (sessionToken.isNullOrBlank() || currentToken.isNullOrBlank() || now >= sessionExpiresAtMs) {
                if (currentToken != null && now >= sessionExpiresAtMs) {
                    activeSessionToken = null
                    sessionExpiresAtMs = 0L
                    publishStatusLocked()
                }
                recordAudit(actionName, targetRoomId, "UNAUTHENTICATED", authorized = false, rateLimited = false, "Missing or expired admin session token")
                return AdminActionResult.Unauthorized("Admin authorization required or session expired.")
            }

            if (!constantTimeEquals(sessionToken, currentToken)) {
                recordAudit(actionName, targetRoomId, "UNTRUSTED", authorized = false, rateLimited = false, "Invalid admin session token rejected")
                return AdminActionResult.Unauthorized("Unauthorized admin token.")
            }

            pruneWindow(adminActionTimestamps, now - ACTION_WINDOW_MS)
            if (adminActionTimestamps.size >= MAX_ADMIN_ACTIONS) {
                recordAudit(actionName, targetRoomId, "ADMIN", authorized = false, rateLimited = true, "Admin command rate limit exceeded")
                return AdminActionResult.RateLimited(10, "Rate limit exceeded. Slow down admin actions.")
            }
            adminActionTimestamps.addLast(now)
            return AdminActionResult.Success(Unit)
        }
    }

    fun logAuthorizedAction(actionName: String, targetRoomId: String?, details: String) {
        recordAudit(actionName, targetRoomId, "ADMIN", authorized = true, rateLimited = false, details)
    }

    fun logDeniedAction(actionName: String, targetRoomId: String?, actorRole: String, details: String) {
        recordAudit(actionName, targetRoomId, actorRole, authorized = false, rateLimited = false, details)
    }

    private fun issueSessionLocked(): String {
        val token = generateRandomToken(32)
        activeSessionToken = token
        sessionExpiresAtMs = timeProvider() + SESSION_TTL_MS
        return token
    }

    private fun publishStatusLocked() {
        val now = timeProvider()
        val remain = if (now < lockoutUntilMs) ((lockoutUntilMs - now) / 1000L).toInt().coerceAtLeast(1) else 0
        val validSession = activeSessionToken != null && now < sessionExpiresAtMs
        _authStatus.value = AdminAuthStatus(
            isPasscodeConfigured = storedHash.isNotBlank() && storedSalt.isNotBlank(),
            isAuthenticated = validSession,
            sessionExpiresAtMs = if (validSession) sessionExpiresAtMs else 0L,
            lockoutRemainingSeconds = remain,
            failedAttempts = consecutiveFailures
        )
    }

    private fun generateRandomToken(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        return encodeBase64(bytes, urlSafe = true, padded = false)
    }

    private fun derivePbkdf2Hash(passcode: String, salt: String): String {
        val spec = PBEKeySpec(passcode.toCharArray(), salt.toByteArray(Charsets.UTF_8), PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val encoded = factory.generateSecret(spec).encoded
        return encodeBase64(encoded, urlSafe = false, padded = true)
    }

    private fun encodeBase64(bytes: ByteArray, urlSafe: Boolean, padded: Boolean): String {
        val alphabet = if (urlSafe) {
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        } else {
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        }
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2

            out.append(alphabet[(triple ushr 18) and 0x3F])
            out.append(alphabet[(triple ushr 12) and 0x3F])
            if (i + 1 < bytes.size) {
                out.append(alphabet[(triple ushr 6) and 0x3F])
            } else if (padded) {
                out.append('=')
            }
            if (i + 2 < bytes.size) {
                out.append(alphabet[triple and 0x3F])
            } else if (padded) {
                out.append('=')
            }
            i += 3
        }
        return out.toString()
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }

    private fun pruneWindow(deque: ArrayDeque<Long>, cutoffMs: Long) {
        while (deque.isNotEmpty() && deque.first() < cutoffMs) {
            deque.removeFirst()
        }
    }

    private fun recordAudit(
        action: String,
        targetRoomId: String?,
        actorRole: String,
        authorized: Boolean,
        rateLimited: Boolean,
        details: String
    ) {
        auditSink(
            AdminAuditRecord(
                action = action,
                targetRoomId = targetRoomId,
                actorRole = actorRole,
                authorized = authorized,
                rateLimited = rateLimited,
                details = details,
                timestampMs = timeProvider()
            )
        )
    }
}
