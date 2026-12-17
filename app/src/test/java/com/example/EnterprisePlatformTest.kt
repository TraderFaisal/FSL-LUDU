package com.example

import com.example.ai.AiRateLimiter
import com.example.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnterprisePlatformTest {

    @Test
    fun designatedSuperAdminEmail_matchesRequirement() {
        assertEquals("faisalahmed.help@gmail.com", INITIAL_SUPER_ADMIN_EMAIL)
        assertTrue(UserRole.SUPER_ADMIN.isStaff())
        assertTrue(UserRole.ADMIN.isStaff())
        assertTrue(UserRole.MODERATOR.isStaff())
        assertFalse(UserRole.USER.isStaff())
    }

    @Test
    fun aiRateLimiter_enforcesToggleMinuteLimitAndDailyQuota() {
        var now = 1_000_000_000_000L
        val limiter = AiRateLimiter(timeProvider = { now })

        // 1. Disabled toggle blocks immediately
        val disabledRes = limiter.checkAndConsume("u1", AppSettingsCloud(aiEnabled = false))
        assertFalse(disabledRes.allowed)

        // 2. Per-minute rate limit enforced
        val settings = AppSettingsCloud(
            aiEnabled = true,
            aiRateLimitPerMinute = 2,
            aiDailyUserQuota = 3
        )
        assertTrue(limiter.checkAndConsume("u1", settings).allowed)
        assertTrue(limiter.checkAndConsume("u1", settings).allowed)
        val rateBlocked = limiter.checkAndConsume("u1", settings)
        assertFalse(rateBlocked.allowed)

        // 3. Advance 61 seconds -> minute window resets, 3rd daily call succeeds, 4th hits daily quota
        now += 61_000L
        assertEquals(2, limiter.countTodayFor("u1"))
        assertTrue(limiter.checkAndConsume("u1", settings).allowed)
        assertEquals(3, limiter.countTodayFor("u1"))
        val dailyBlocked = limiter.checkAndConsume("u1", settings)
        assertFalse(dailyBlocked.allowed)
    }

    @Test
    fun analyticsCalculator_returnsStrictZeroWhenEmptyAndAccurateRealMetrics() {
        val empty = AnalyticsCalculator.computeSummary(
            users = emptyList(),
            rooms = emptyList(),
            matches = emptyList(),
            orders = emptyList(),
            aiUsage = emptyList(),
            tickets = emptyList(),
            reports = emptyList(),
            loginActivities = emptyList(),
            nowMs = 1_000_000_000L
        )
        assertEquals(0, empty.totalUsers)
        assertEquals(0, empty.approvedRevenueBdt)
        assertEquals(0, empty.completedMatches)
        assertEquals(0, empty.totalAiCalls)

        val now = 2_000_000_000L
        val users = listOf(
            UserCloudProfile(uid = "u1", accountStatus = AccountStatus.ACTIVE.name, lastLoginAtMs = now - 60_000L),
            UserCloudProfile(uid = "u2", accountStatus = AccountStatus.BANNED.name, suspiciousFlags = 2, lastLoginAtMs = now - 40L * 86_400_000L)
        )
        val rooms = listOf(
            CloudRoomRecord(roomId = "r1", status = MatchStatus.ACTIVE.name),
            CloudRoomRecord(roomId = "r2", status = MatchStatus.COMPLETED.name)
        )
        val matches = listOf(
            CloudMatchRecord(docId = "m1", mode = "Classic", rank = 1),
            CloudMatchRecord(docId = "m2", mode = "Snake", rank = 2)
        )
        val orders = listOf(
            PaymentOrder(
                id = "o1",
                userId = "u1",
                username = "User 1",
                packageId = "pkg1",
                packageName = "Starter Pack",
                packageType = "VIP",
                amountBdt = 500,
                senderBkashNumber = "01700000000",
                transactionId = "TRX1",
                status = PaymentOrderStatus.APPROVED
            ),
            PaymentOrder(
                id = "o2",
                userId = "u2",
                username = "User 2",
                packageId = "pkg2",
                packageName = "Gem Pack",
                packageType = "GEMS",
                amountBdt = 1000,
                senderBkashNumber = "01800000000",
                transactionId = "TRX2",
                status = PaymentOrderStatus.PENDING
            )
        )
        val aiUsage = listOf(
            AiUsageRecord(docId = "a1", status = "SUCCESS", latencyMs = 200L, tokenEstimate = 100),
            AiUsageRecord(docId = "a2", status = "ERROR", latencyMs = 400L, tokenEstimate = 0)
        )
        val tickets = listOf(
            SupportTicket(docId = "t1", status = TicketStatus.OPEN.name),
            SupportTicket(docId = "t2", status = TicketStatus.RESOLVED.name)
        )
        val reports = listOf(
            UserReport(docId = "rep1", status = "OPEN")
        )
        val logins = listOf(
            LoginActivityRecord(docId = "l1", suspicious = true)
        )

        val computed = AnalyticsCalculator.computeSummary(
            users = users,
            rooms = rooms,
            matches = matches,
            orders = orders,
            aiUsage = aiUsage,
            tickets = tickets,
            reports = reports,
            loginActivities = logins,
            nowMs = now
        )
        assertEquals(2, computed.totalUsers)
        assertEquals(1, computed.activeUsers)
        assertEquals(1, computed.suspendedOrBannedUsers)
        assertEquals(1, computed.onlineUsersEstimate)
        assertEquals(2, computed.totalRooms)
        assertEquals(1, computed.activeRooms)
        assertEquals(2, computed.completedMatches)
        assertEquals(50, computed.matchCompletionRatePct)
        assertEquals(500, computed.approvedRevenueBdt)
        assertEquals(1, computed.pendingOrdersCount)
        assertEquals(2, computed.totalAiCalls)
        assertEquals(1, computed.aiErrorCount)
        assertEquals(300L, computed.aiAvgLatencyMs)
        assertEquals(100L, computed.aiEstimatedTokens)
        assertEquals(1, computed.openTicketsCount)
        assertEquals(1, computed.openReportsCount)
        assertEquals(3, computed.suspiciousEventsCount)
    }

    @Test
    fun statusEnums_parseSafelyWithFallbacks() {
        assertEquals(UserRole.SUPER_ADMIN, UserRole.fromString("super_admin"))
        assertEquals(UserRole.USER, UserRole.fromString("UNKNOWN"))
        assertEquals(AccountStatus.SUSPENDED, AccountStatus.fromString("SUSPENDED"))
        assertEquals(AccountStatus.ACTIVE, AccountStatus.fromString("invalid"))
        assertEquals(TicketStatus.IN_REVIEW, TicketStatus.fromString("in_review"))
        assertEquals(TicketStatus.OPEN, TicketStatus.fromString("none"))
    }
}
