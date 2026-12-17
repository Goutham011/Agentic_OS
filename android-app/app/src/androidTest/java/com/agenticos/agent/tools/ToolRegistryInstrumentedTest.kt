package com.agenticos.agent.tools

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.core.api.ToolCall
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented tests for [ToolRegistry] and all 13 registered tools.
 *
 * Permission enforcement is tested against a fresh test app that has no
 * runtime permissions granted: every permission-gated tool must refuse to
 * execute until the caller grants the required permission.
 */
@RunWith(AndroidJUnit4::class)
class ToolRegistryInstrumentedTest {
    private lateinit var context: Context
    private lateinit var registry: ToolRegistry

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        registry = ToolRegistry(context, knowledgeGraphService = null)
    }

    private fun expectedToolNames() =
        listOf(
            "open_app", "list_apps", "send_sms", "read_sms", "make_call",
            "set_alarm", "play_media", "toggle_wifi", "toggle_bluetooth",
            "set_ringer_mode", "web_search", "summarize_url", "get_location",
            "storage_janitor", "battery_health", "app_hibernation", "permission_auditor",
        )

    // ===== Registration =====

    @Test
    fun testAllBaseToolsRegistered() {
        // 17 base tools (knowledge graph tool only registered when a KnowledgeGraphService is provided)
        assertEquals(17, registry.getAll().size)
        for (name in expectedToolNames()) {
            assertNotNull("Tool $name missing from registry", registry.get(name))
        }
    }

    @Test
    fun testUnknownToolReturnsNull() {
        assertNull(registry.get("nonexistent_tool"))
    }

    // ===== Permission enforcement =====

    @Test
    fun testPermissionGatedToolsRefuseWithoutPermission() {
        val permissionGated =
            listOf(
                "send_sms", "read_sms", "make_call",
                "toggle_wifi", "toggle_bluetooth", "set_ringer_mode", "get_location",
            )
        for (name in permissionGated) {
            requireNotNull(registry.get(name)) { "Tool $name must be registered" }
            // A test device/emulator without granted runtime permissions must refuse
            val result =
                runBlocking {
                    registry.execute(
                        ToolCall(tool = name, params = JsonObject(mapOf()), speak = null),
                    )
                }
            assertFalse(
                "Tool $name should not succeed without its required permissions",
                result.success,
            )
            assertNotNull(result.error)
        }
    }

    @Test
    fun testUnknownToolExecutionFails() {
        val result =
            runBlocking {
                registry.execute(
                    ToolCall(tool = "nonexistent", params = JsonObject(emptyMap()), speak = null),
                )
            }
        assertFalse(result.success)
        assertTrue(result.error?.contains("Unknown tool") == true)
    }

    @Test
    fun testSchemaJsonIsWellFormed() {
        val json = registry.getSchemaJson()
        val parsed = Json.parseToJsonElement(json)
        assertTrue("Schema should be a JSON array", parsed is kotlinx.serialization.json.JsonArray)
        val array = parsed as kotlinx.serialization.json.JsonArray
        assertEquals(17, array.size)
    }

    // ===== Input validation (no permission required for these tools) =====

    @Test
    fun testOpenAppWithMissingParameterFails() {
        val tool = registry.get("open_app")!!
        val result =
            runBlocking {
                tool.execute(emptyMap())
            }
        assertFalse(result.success)
        assertTrue(result.error?.contains("package_name required") == true)
    }

    @Test
    fun testSetAlarmInvalidTimeFormatFails() {
        val tool = registry.get("set_alarm")!!
        val result =
            runBlocking {
                tool.execute(mapOf("time" to "99:99"))
            }
        assertFalse(result.success)
    }

    @Test
    fun testSetAlarmValidTime() {
        val tool = registry.get("set_alarm")!!
        val result =
            runBlocking {
                tool.execute(mapOf("time" to "07:30"))
            }
        // May succeed or fail depending on device; must be a well-formed result
        assertNotNull(result.error ?: result.summary)
    }

    @Test
    fun testGetLocationStubIsReportedHonestly() {
        val tool = registry.get("get_location")!!
        val result = runBlocking { tool.execute(emptyMap()) }
        assertFalse(result.success)
        assertTrue(
            "Stub must report itself as not implemented, not fake success",
            result.error?.contains("not fully implemented") == true,
        )
    }

    @Test
    fun testSummarizeUrlRejectsInternalHosts() {
        val tool = registry.get("summarize_url")!!
        val result =
            runBlocking {
                tool.execute(mapOf("url" to "http://127.0.0.1/admin"))
            }
        assertFalse(result.success)
        assertTrue(result.error?.contains("Blocked") == true)
    }

    @Test
    fun testSummarizeUrlRejectsMetadataEndpoint() {
        val tool = registry.get("summarize_url")!!
        val result =
            runBlocking {
                tool.execute(mapOf("url" to "http://169.254.169.254/latest/meta-data/"))
            }
        assertFalse(result.success)
    }

    @Test
    fun testMakeCallInvalidPhoneRejected() {
        val tool = registry.get("make_call")!!
        val result =
            runBlocking {
                tool.execute(mapOf("phone_number" to "12345")) // too short
            }
        // Either fails on permission or on validation; must not succeed
        assertFalse(result.success)
    }

    @Test
    fun testMakeCallUnicodeDigitsRejected() {
        val tool = registry.get("make_call")!!
        val result =
            runBlocking {
                tool.execute(mapOf("phone_number" to "٥٥٥١٢٣")) // Arabic-Indic digits
            }
        assertFalse(result.success)
    }
}
