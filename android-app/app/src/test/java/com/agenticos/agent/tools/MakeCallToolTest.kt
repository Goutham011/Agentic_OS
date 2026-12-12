package com.agenticos.agent.tools

import com.agenticos.agent.utils.ToolValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Security tests for MakeCallTool phone number validation.
 *
 * Uses the shared [ToolValidation] utility to ensure tests exercise
 * the same code that runs in production.
 */
class MakeCallToolTest {
    @Test
    fun testPhoneSanitizationRemovesSpecialChars() {
        val rawInput = "555.123.4567"
        val sanitized = ToolValidation.sanitizePhone(rawInput)
        assertEquals("5551234567", sanitized)
    }

    @Test
    fun testInternationalPrefixPreserved() {
        val rawInput = "+1-555-123-4567"
        val sanitized = ToolValidation.sanitizePhone(rawInput)
        assertEquals("+1-555-123-4567", sanitized)
    }

    @Test
    fun testPhoneInvalidCharactersRemoved() {
        val rawInput = "555 ABC 1234"
        val sanitized = ToolValidation.sanitizePhone(rawInput)
        assertEquals("5551234", sanitized)
    }

    @Test
    fun testUnicodeDigitsAreStripped() {
        // Arabic-Indic digits should be stripped, preventing validation bypass
        val rawInput = "٥٥٥١٢٣٤٥٦٧" // Arabic-Indic "5551234567"
        val sanitized = ToolValidation.sanitizePhone(rawInput)
        assertTrue("Arabic-Indic digits should be stripped", sanitized.isEmpty() || sanitized == rawInput.replace(Regex("[^0-9+()-]"), ""))
    }

    @Test
    fun testValidPhoneLengthRange() {
        val validNumbers = listOf("123456", "12345678901234567890", "+1-555-123-4567")
        for (raw in validNumbers) {
            val sanitized = ToolValidation.sanitizePhone(raw)
            assertTrue("Number $sanitized should be valid", ToolValidation.isValidPhone(sanitized))
        }
    }

    @Test
    fun testInvalidPhoneTooShort() {
        val rawInput = "12345"
        val sanitized = ToolValidation.sanitizePhone(rawInput)
        assertFalse("Number $sanitized should be invalid (too short)", ToolValidation.isValidPhone(sanitized))
    }

    @Test
    fun testInvalidPhoneTooLong() {
        val rawInput = "1".repeat(21)
        val sanitized = ToolValidation.sanitizePhone(rawInput)
        assertFalse("Number $sanitized should be invalid (too long)", ToolValidation.isValidPhone(sanitized))
    }

    @Test
    fun testPhoneEmptyValidation() {
        val raw = ""
        val sanitized = ToolValidation.sanitizePhone(raw)
        assertTrue("Empty phone should be invalid", !ToolValidation.isValidPhone(sanitized))
    }
}
