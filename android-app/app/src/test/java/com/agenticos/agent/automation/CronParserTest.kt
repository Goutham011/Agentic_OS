package com.agenticos.agent.automation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * Regression tests for [CronParser], focused on the day-of-week mapping
 * between java.time (1=Mon..7=Sun) and the cron convention (0 and 7 = Sun).
 */
class CronParserTest {

    @Test
    fun `cron dow 0 matches Sunday`() {
        val sunday = LocalDateTime.of(2026, 11, 29, 12, 30)
        assertTrue(CronParser.cronMatches("30 12 * * 0", sunday))
    }

    @Test
    fun `cron dow 7 also matches Sunday`() {
        val sunday = LocalDateTime.of(2026, 11, 29, 12, 30)
        assertTrue(CronParser.cronMatches("30 12 * * 7", sunday))
    }

    @Test
    fun `cron dow 0 does not match Monday`() {
        val monday = LocalDateTime.of(2026, 11, 30, 12, 30)
        assertFalse(CronParser.cronMatches("30 12 * * 0", monday))
    }

    @Test
    fun `cron dow 6 matches Saturday`() {
        val saturday = LocalDateTime.of(2026, 12, 5, 12, 30)
        assertTrue(CronParser.cronMatches("30 12 * * 6", saturday))
        assertFalse(CronParser.cronMatches("30 12 * * 6", saturday.minusDays(1)))
    }

    @Test
    fun `cron dow 1 matches Monday`() {
        val monday = LocalDateTime.of(2026, 11, 30, 12, 30)
        assertTrue(CronParser.cronMatches("30 12 * * 1", monday))
    }

    @Test
    fun `weekday list matches listed days only`() {
        val tuesday = LocalDateTime.of(2026, 12, 1, 12, 30)
        val saturday = LocalDateTime.of(2026, 12, 5, 12, 30)
        val sunday = LocalDateTime.of(2026, 11, 29, 12, 30)
        assertTrue(CronParser.cronMatches("30 12 * * 2,6", tuesday))
        assertTrue(CronParser.cronMatches("30 12 * * 2,6", saturday))
        assertFalse(CronParser.cronMatches("30 12 * * 2,6", sunday))
    }

    @Test
    fun `minute step matching`() {
        val t = LocalDateTime.of(2026, 11, 30, 9, 40)
        assertTrue(CronParser.cronMatches("*/10 9 * * *", t))
        val t2 = LocalDateTime.of(2026, 11, 30, 9, 35)
        assertFalse(CronParser.cronMatches("*/10 9 * * *", t2))
    }

    @Test
    fun `malformed cron expression is rejected`() {
        val t = LocalDateTime.of(2026, 11, 30, 9, 30)
        assertFalse(CronParser.cronMatches("not a cron", t))
        assertFalse(CronParser.cronMatches("* * * *", t))
    }
}
