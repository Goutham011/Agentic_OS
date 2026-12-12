package com.agenticos.agent.tools

import com.agenticos.agent.utils.ToolValidation
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Security tests for ReadSmsTool's limit enforcement.
 *
 * Uses the shared [ToolValidation] utility to ensure tests exercise
 * the same code that runs in production.
 */
class ReadSmsToolTest {
    @Test
    fun testLimitParameterIsBounded() {
        // Test that limit parameter is bounded between 1-100
        val validLimit = 50
        assertEquals(50, ToolValidation.coerceSmsLimit("$validLimit"))
    }

    @Test
    fun testLimitParameterCoerced() {
        // Limit above 100 should be coerced down
        val limit = 150
        val coerced = ToolValidation.coerceSmsLimit("$limit")
        assertEquals(100, coerced)
    }

    @Test
    fun testLimitBelowMinimumCoercedUp() {
        val coerced = ToolValidation.coerceSmsLimit("0")
        assertEquals(1, coerced)
    }

    @Test
    fun testLimitNullOrDefault() {
        // Missing or null limit → default 10
        assertEquals(10, ToolValidation.coerceSmsLimit(null))
        assertEquals(10, ToolValidation.coerceSmsLimit(""))
    }

    @Test
    fun testLimitInvalidStringDefaultsTo10() {
        // Non-numeric → default 10
        assertEquals(10, ToolValidation.coerceSmsLimit("abc"))
    }
}
