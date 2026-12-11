package com.agenticos.agent.llm

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Behavioral tests for [RuleBasedLLMManager] — the rule-based command
 * interpreter that maps free-form text to tool calls.
 *
 * This replaces the obsolete `RuleBasedParserTest`, which targeted a deleted
 * `RuleBasedParser`/`ContextSummary` API. All original cases are preserved
 * against the current public API (`inferWithContext` → [com.agenticos.agent.models.LLMResponse]).
 *
 * Note: this verifies command interpretation only. Permission enforcement
 * lives in the tool execution layer (ToolRegistry) and is covered by the
 * instrumentation test `ToolRegistryInstrumentedTest`.
 */
class RuleBasedLLMManagerTest {

    private val parser = RuleBasedLLMManager()

    private fun parse(prompt: String) = runBlocking { parser.infer(prompt) }

    /** Extracts a string value from JsonObject params, or null if missing/non-string. */
    private fun JsonObject?.string(key: String): String? =
        this?.get(key)?.let { if (it is JsonPrimitive) it.content else it.toString() }

    // ===== App launch =====

    @Test
    fun testAppLaunchYoutube() {
        val response = parse("open youtube")
        assertEquals("open_app", response.tool)
        assertEquals("com.google.android.youtube", response.params?.string("package_name"))
    }

    @Test
    fun testAppLaunchSpotify() {
        val response = parse("open spotify")
        assertEquals("open_app", response.tool)
        assertEquals("com.spotify.music", response.params?.string("package_name"))
    }

    @Test
    fun testAppLaunchChrome() {
        val response = parse("launch chrome")
        assertEquals("open_app", response.tool)
        assertEquals("com.android.chrome", response.params?.string("package_name"))
    }

    @Test
    fun testCaseInsensitive() {
        val response = parse("OPEN YOUTUBE")
        assertEquals("open_app", response.tool)
    }

    @Test
    fun testMalformedAppInputDoesNotCrash() {
        // Unknown app names must not silently fall back to YouTube;
        // the manager declines and tells the user which apps it knows.
        val response = parse("open app?!@#$%^&*()")
        assertNull(response.tool)
        assertTrue(response.speak?.contains("do not know") == true)
    }

    // ===== Weather / news / content intents =====

    @Test
    fun testWeatherCommandRoutesToWebSearch() {
        val response = parse("what is the weather today?")
        assertEquals("web_search", response.tool)
        assertNotNull(response.params?.string("query"))
        assertTrue(response.needsInternet)
    }

    @Test
    fun testNewsCommandRoutesToWebSearch() {
        val response = parse("latest news")
        assertEquals("web_search", response.tool)
    }

    // ===== Generic web search =====

    @Test
    fun testWebSearchExtraction() {
        val response = parse("search for android development")
        assertEquals("web_search", response.tool)
        assertEquals("android development", response.params?.string("query"))
    }

    @Test
    fun testLookUpExtraction() {
        val response = parse("look up kotlin coroutine best practices")
        assertEquals("web_search", response.tool)
        assertEquals("kotlin coroutine best practices", response.params?.string("query"))
    }

    // ===== SMS / call disambiguation =====

    @Test
    fun testTextWithContentKeywordDisambiguatesToSearch() {
        // "text me weather news" must route to web search, not SMS
        val response = parse("text me weather news")
        assertEquals("web_search", response.tool)
    }

    @Test
    fun testSendSmsAsksForMissingParameters() {
        val response = parse("text john")
        assertEquals("send_sms", response.tool)
        // Missing recipient/message → clarification, not execution
        assertEquals("", response.params?.string("phone_number"))
        assertEquals("", response.params?.string("message"))
        assertNotNull(response.speak)
    }

    @Test
    fun testMakeCallAsksForRecipient() {
        val response = parse("call mom")
        assertEquals("make_call", response.tool)
        assertEquals("", response.params?.string("phone_number"))
    }

    // ===== Alarm / time extraction =====

    @Test
    fun testTimeExtractionFromPhrase() {
        val response = parse("set alarm for 7:30 am")
        assertEquals("set_alarm", response.tool)
        assertEquals("07:30", response.params?.string("time"))
    }

    @Test
    fun testAlarmWithoutTimeFallsBack() {
        val response = parse("set alarm for tomorrow morning")
        // No parseable time → no set_alarm call is made
        assertNull(response.tool)
    }

    // ===== Media =====

    @Test
    fun testMediaQueryExtraction() {
        val response = parse("play some music")
        assertEquals("play_media", response.tool)
        assertEquals("some music", response.params?.string("query"))
    }

    // ===== Toggles / ringer =====

    @Test
    fun testWifiToggleOn() {
        val response = parse("turn on wifi")
        assertEquals("toggle_wifi", response.tool)
        assertEquals("true", response.params?.string("enabled"))
    }

    @Test
    fun testWifiToggleOff() {
        val response = parse("turn off wifi")
        assertEquals("toggle_wifi", response.tool)
        assertEquals("false", response.params?.string("enabled"))
    }

    @Test
    fun testBluetoothToggleOn() {
        val response = parse("turn on bluetooth")
        assertEquals("toggle_bluetooth", response.tool)
        assertEquals("true", response.params?.string("enabled"))
    }

    @Test
    fun testRingerModeSilent() {
        val response = parse("put the phone on silent")
        assertEquals("set_ringer_mode", response.tool)
        assertEquals("silent", response.params?.string("mode"))
    }

    @Test
    fun testRingerModeVibrate() {
        val response = parse("set vibrate")
        assertEquals("set_ringer_mode", response.tool)
        assertEquals("vibrate", response.params?.string("mode"))
    }

    // ===== Summarize URL =====

    @Test
    fun testSummarizeUrlExtraction() {
        val response = parse("summarize https://example.com/article")
        assertEquals("summarize_url", response.tool)
        assertEquals("https://example.com/article", response.params?.string("url"))
        assertTrue(response.needsInternet)
    }

    // ===== Fallback / unrecognized =====

    @Test
    fun testDefaultResponseForUnrecognized() {
        val response = parse("xyzzy123 plugh")
        assertNull(response.tool)
        // Low-confidence fallback explains what the assistant can do
        assertNotNull(response.speak)
    }

    @Test
    fun testUnsupportedCommandReturnsCapabilityHelp() {
        val response = parse("do my taxes")
        assertNull(response.tool)
        assertTrue(response.speak?.contains("What would you like", ignoreCase = true) == true)
    }

    @Test
    fun testEmptyInputReturnsFallback() {
        val response = parse("")
        assertNull(response.tool)
    }

    @Test
    fun testKnownVsUnknownCommandDistinction() {
        val known = parse("open youtube")
        val unknown = parse("xyzzy123 plugh")
        // High-confidence mapping vs low-confidence fallback
        assertEquals("open_app", known.tool)
        assertNull(unknown.tool)
        assertFalse(known.needsInternet)
    }
}