package com.example.ai

import android.util.Log
import com.example.model.AiAdminDraftProposal
import com.example.model.AiUsageRecord
import com.example.model.AppSettingsCloud
import com.example.model.RealAnalyticsSummary
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "LudoAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiRateQuotaResult(
    val allowed: Boolean,
    val reason: String? = null
)

data class TicketTriageResult(
    val category: String,
    val priority: String,
    val suggestedReply: String
)

sealed interface AiStreamChunk {
    data class Delta(val accumulated: String, val modelUsed: String) : AiStreamChunk
    data class Completed(
        val fullText: String,
        val modelUsed: String,
        val usedFallback: Boolean,
        val latencyMs: Long
    ) : AiStreamChunk
}

class AiRateLimiter(
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val lock = Any()
    private val minuteBuckets = mutableMapOf<String, ArrayDeque<Long>>()
    private val dailyCounts = mutableMapOf<String, Pair<Long, Int>>()

    fun checkAndConsume(
        uid: String,
        settings: AppSettingsCloud
    ): AiRateQuotaResult {
        if (!settings.aiEnabled) {
            return AiRateQuotaResult(false, "AI features are currently disabled by an Administrator.")
        }
        val now = timeProvider()
        val dayKey = now / 86_400_000L
        synchronized(lock) {
            val deque = minuteBuckets.getOrPut(uid) { ArrayDeque() }
            while (deque.isNotEmpty() && deque.first() < now - 60_000L) {
                deque.removeFirst()
            }
            if (deque.size >= settings.aiRateLimitPerMinute.coerceAtLeast(1)) {
                return AiRateQuotaResult(
                    false,
                    "AI rate limit reached (${settings.aiRateLimitPerMinute}/min). Please wait a moment."
                )
            }

            val (savedDay, count) = dailyCounts[uid] ?: (dayKey to 0)
            val currentDayCount = if (savedDay == dayKey) count else 0
            if (settings.aiDailyUserQuota > 0 && currentDayCount >= settings.aiDailyUserQuota) {
                return AiRateQuotaResult(
                    false,
                    "Daily AI quota reached (${settings.aiDailyUserQuota}/day)."
                )
            }

            deque.addLast(now)
            dailyCounts[uid] = dayKey to (currentDayCount + 1)
            return AiRateQuotaResult(true)
        }
    }

    fun countTodayFor(uid: String): Int {
        val dayKey = timeProvider() / 86_400_000L
        synchronized(lock) {
            val (savedDay, count) = dailyCounts[uid] ?: return 0
            return if (savedDay == dayKey) count else 0
        }
    }
}

class LudoAiService(
    private val rateLimiter: AiRateLimiter = AiRateLimiter()
) {
    private val primaryChatModel: GenerativeModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val adminDraftSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Short headline or summary title"),
                "body" to Schema.string(description = "Concise actionable text grounded in provided metrics"),
                "categoryHint" to Schema.string(description = "Classification tag or severity level")
            )
        )
    }

    private val primaryAdminJsonModel: GenerativeModel by lazy {
        createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, adminDraftSchema)
    }

    private val fallbackAdminJsonModel: GenerativeModel by lazy {
        createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, adminDraftSchema)
    }

    private val ticketTriageSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "category" to Schema.enumeration(
                    values = listOf("GAMEPLAY", "PAYMENTS", "ACCOUNT_AUTH", "BUG_REPORT", "ABUSE_REPORT", "GENERAL"),
                    description = "Ticket category"
                ),
                "priority" to Schema.enumeration(
                    values = listOf("LOW", "NORMAL", "HIGH", "URGENT"),
                    description = "Triage priority"
                ),
                "suggestedReply" to Schema.string(description = "Polite concise first-response draft for the support team")
            )
        )
    }

    private val primaryTriageModel: GenerativeModel by lazy {
        createJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, ticketTriageSchema)
    }

    private val fallbackTriageModel: GenerativeModel by lazy {
        createJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, ticketTriageSchema)
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createJsonModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun sanitizePrompt(raw: String, maxChars: Int = 1200): String {
        return raw.trim()
            .replace(Regex("[\\u0000-\\u001F]"), " ")
            .take(maxChars)
    }

    fun checkQuota(uid: String, settings: AppSettingsCloud): AiRateQuotaResult =
        rateLimiter.checkAndConsume(uid, settings)

    fun remainingDailyQuota(uid: String, settings: AppSettingsCloud): Int =
        (settings.aiDailyUserQuota - rateLimiter.countTodayFor(uid)).coerceAtLeast(0)

    /**
     * Streams player Ludo Coach / FAQ / gameplay suggestion response using Firebase AI Logic
     * with automatic split-timeout failover from gemini-4-hydrogen (LOW) to gemini-3.5-flash-lite (MINIMAL).
     */
    fun streamPlayerAssistant(
        userUid: String,
        userMessage: String,
        chatHistory: List<Content>,
        gameContext: String,
        settings: AppSettingsCloud,
        onLogUsage: suspend (AiUsageRecord) -> Unit
    ): Flow<AiStreamChunk> = flow {
        val cleanInput = sanitizePrompt(userMessage, 1000)
        require(cleanInput.isNotBlank()) { "Please enter a question for the Ludo AI Assistant." }

        val gate = rateLimiter.checkAndConsume(userUid, settings)
        if (!gate.allowed) {
            onLogUsage(
                AiUsageRecord(
                    userUid = userUid,
                    feature = "PLAYER_CHAT",
                    model = settings.aiModel,
                    status = "BLOCKED_QUOTA",
                    latencyMs = 0L,
                    promptChars = cleanInput.length,
                    errorMessage = gate.reason ?: "Quota exceeded",
                    timestampMs = System.currentTimeMillis()
                )
            )
            throw IllegalStateException(gate.reason ?: "AI quota exceeded")
        }

        val fullPrompt = buildString {
            appendLine(settings.aiSystemInstruction)
            if (gameContext.isNotBlank()) {
                appendLine("Current game context: ${gameContext.take(400)}")
            }
            appendLine("Keep answers accurate, friendly, concise (under 140 words unless rules breakdown is requested).")
            append("User question: ")
            append(cleanInput)
        }

        val startedMs = System.currentTimeMillis()
        var modelUsed = settings.aiModel.ifBlank { "gemini-4-hydrogen" }
        var usedFallback = false

        val finalText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val primary = if (modelUsed == "gemini-3.5-flash-lite") fallbackChatModel else primaryChatModel
                val chat = primary.startChat(history = chatHistory)
                val sb = StringBuilder()
                chat.sendMessageStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        emit(AiStreamChunk.Delta(sb.toString(), modelUsed))
                    }
                }
                sb.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
            usedFallback = true
            modelUsed = settings.aiFallbackModel.ifBlank { "gemini-3.5-flash-lite" }
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackChatModel.startChat(history = chatHistory)
                val sb = StringBuilder()
                chat.sendMessageStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        emit(AiStreamChunk.Delta(sb.toString(), modelUsed))
                    }
                }
                sb.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                onLogUsage(
                    AiUsageRecord(
                        userUid = userUid,
                        feature = "PLAYER_CHAT",
                        model = modelUsed,
                        status = "ERROR",
                        latencyMs = System.currentTimeMillis() - startedMs,
                        promptChars = cleanInput.length,
                        errorMessage = e.localizedMessage ?: "AI error",
                        timestampMs = System.currentTimeMillis()
                    )
                )
                throw e
            }
            Log.w(TAG, "Primary AI hit transient error; failing over to $fallbackChatModel", e)
            usedFallback = true
            modelUsed = settings.aiFallbackModel.ifBlank { "gemini-3.5-flash-lite" }
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackChatModel.startChat(history = chatHistory)
                val sb = StringBuilder()
                chat.sendMessageStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        emit(AiStreamChunk.Delta(sb.toString(), modelUsed))
                    }
                }
                sb.toString()
            }
        }

        val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
        if (finalText.isBlank()) {
            throw IllegalStateException("AI model returned an empty response.")
        }

        val tokenEst = ((fullPrompt.length + finalText.length) / 4).coerceAtLeast(1)
        onLogUsage(
            AiUsageRecord(
                userUid = userUid,
                feature = "PLAYER_CHAT",
                model = modelUsed,
                status = if (usedFallback) "FALLBACK_SUCCESS" else "SUCCESS",
                latencyMs = latency,
                promptChars = cleanInput.length,
                outputChars = finalText.length,
                tokenEstimate = tokenEst,
                timestampMs = System.currentTimeMillis()
            )
        )

        emit(AiStreamChunk.Completed(finalText, modelUsed, usedFallback, latency))
    }

    /**
     * Generates structured Admin AI drafts (announcement, analytics summary, error analysis, suspicious review).
     * Never executes privileged actions automatically — returns a draft proposal requiring explicit admin confirmation.
     */
    suspend fun generateAdminDraft(
        adminUid: String,
        kind: String,
        promptBody: String,
        settings: AppSettingsCloud,
        onLogUsage: suspend (AiUsageRecord) -> Unit
    ): Result<AiAdminDraftProposal> {
        val gate = rateLimiter.checkAndConsume(adminUid, settings)
        if (!gate.allowed) {
            return Result.failure(IllegalStateException(gate.reason ?: "AI rate limit reached"))
        }
        val cleanPrompt = sanitizePrompt(promptBody, 2000)
        val startedMs = System.currentTimeMillis()
        var modelUsed = "gemini-4-hydrogen"
        var usedFallback = false

        return try {
            val jsonString = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    val sb = StringBuilder()
                    primaryAdminJsonModel.generateContentStream(cleanPrompt).collect { chunk ->
                        sb.append(chunk.text.orEmpty())
                    }
                    sb.toString()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                usedFallback = true
                modelUsed = "gemini-3.5-flash-lite"
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val sb = StringBuilder()
                    fallbackAdminJsonModel.generateContentStream(cleanPrompt).collect { chunk ->
                        sb.append(chunk.text.orEmpty())
                    }
                    sb.toString()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                usedFallback = true
                modelUsed = "gemini-3.5-flash-lite"
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val sb = StringBuilder()
                    fallbackAdminJsonModel.generateContentStream(cleanPrompt).collect { chunk ->
                        sb.append(chunk.text.orEmpty())
                    }
                    sb.toString()
                }
            }

            if (jsonString.isBlank()) throw IllegalStateException("AI returned empty structured output.")
            val json = JSONObject(jsonString)
            val title = json.optString("title", "AI Draft")
            val body = json.optString("body", "")
            val cat = json.optString("categoryHint", kind)
            val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)

            onLogUsage(
                AiUsageRecord(
                    userUid = adminUid,
                    feature = "ADMIN_$kind",
                    model = modelUsed,
                    status = if (usedFallback) "FALLBACK_SUCCESS" else "SUCCESS",
                    latencyMs = latency,
                    promptChars = cleanPrompt.length,
                    outputChars = jsonString.length,
                    tokenEstimate = ((cleanPrompt.length + jsonString.length) / 4).coerceAtLeast(1),
                    timestampMs = System.currentTimeMillis()
                )
            )
            Result.success(AiAdminDraftProposal(kind = kind, title = title, body = body, categoryHint = cat, modelUsed = modelUsed))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Admin AI draft failed", e)
            onLogUsage(
                AiUsageRecord(
                    userUid = adminUid,
                    feature = "ADMIN_$kind",
                    model = modelUsed,
                    status = "ERROR",
                    latencyMs = System.currentTimeMillis() - startedMs,
                    promptChars = cleanPrompt.length,
                    errorMessage = e.localizedMessage ?: "Admin AI failure",
                    timestampMs = System.currentTimeMillis()
                )
            )
            Result.failure(e)
        }
    }

    suspend fun triageSupportTicket(
        actorUid: String,
        subject: String,
        message: String,
        settings: AppSettingsCloud,
        onLogUsage: suspend (AiUsageRecord) -> Unit
    ): Result<TicketTriageResult> {
        val gate = rateLimiter.checkAndConsume(actorUid, settings)
        if (!gate.allowed) {
            return Result.failure(IllegalStateException(gate.reason ?: "AI rate limit reached"))
        }
        val prompt = buildString {
            appendLine("Classify this Ludo game support ticket strictly from its text and draft a polite support reply.")
            appendLine("Subject: ${sanitizePrompt(subject, 120)}")
            append("Message: ${sanitizePrompt(message, 1000)}")
        }
        val startedMs = System.currentTimeMillis()
        var modelUsed = "gemini-4-hydrogen"
        var usedFallback = false

        return try {
            val jsonString = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    val sb = StringBuilder()
                    primaryTriageModel.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                usedFallback = true
                modelUsed = "gemini-3.5-flash-lite"
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val sb = StringBuilder()
                    fallbackTriageModel.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                usedFallback = true
                modelUsed = "gemini-3.5-flash-lite"
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val sb = StringBuilder()
                    fallbackTriageModel.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            }

            val json = JSONObject(jsonString)
            val result = TicketTriageResult(
                category = json.optString("category", "GENERAL"),
                priority = json.optString("priority", "NORMAL"),
                suggestedReply = json.optString("suggestedReply", "")
            )
            onLogUsage(
                AiUsageRecord(
                    userUid = actorUid,
                    feature = "TICKET_TRIAGE",
                    model = modelUsed,
                    status = if (usedFallback) "FALLBACK_SUCCESS" else "SUCCESS",
                    latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L),
                    promptChars = prompt.length,
                    outputChars = jsonString.length,
                    tokenEstimate = ((prompt.length + jsonString.length) / 4).coerceAtLeast(1),
                    timestampMs = System.currentTimeMillis()
                )
            )
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Ticket triage failed", e)
            Result.failure(e)
        }
    }

    fun buildAnalyticsSummaryPrompt(summary: RealAnalyticsSummary): String {
        return """
            Summarize these real FSL Ludo operational metrics concisely for the administrator. Do NOT invent any extra metrics.
            Total Users: ${summary.totalUsers} (Active: ${summary.activeUsers}, Suspended/Banned: ${summary.suspendedOrBannedUsers})
            DAU / WAU / MAU: ${summary.dauCount} / ${summary.wauCount} / ${summary.mauCount}
            New Registrations (7d): ${summary.newRegistrations7d}
            Rooms Total: ${summary.totalRooms}, Active Rooms: ${summary.activeRooms}, Completed Matches: ${summary.completedMatches} (${summary.matchCompletionRatePct}% completion)
            Approved Revenue (BDT): ৳${summary.approvedRevenueBdt}, Pending Orders: ${summary.pendingOrdersCount}
            AI Calls: ${summary.totalAiCalls}, AI Errors: ${summary.aiErrorCount}, Avg Latency: ${summary.aiAvgLatencyMs}ms, Est Tokens: ${summary.aiEstimatedTokens}
            Open Support Tickets: ${summary.openTicketsCount}, Open Reports: ${summary.openReportsCount}, Suspicious Security Alerts: ${summary.suspiciousEventsCount}
        """.trimIndent()
    }
}
