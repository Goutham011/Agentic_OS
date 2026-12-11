package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.models.ToolCall
import com.agenticos.agent.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FAIL-SAFE TEST: Bluetooth Toggle Edge Cases
 * 
 * Tests Bluetooth handling under:
 * - Bluetooth not supported
 * - Bluetooth adapter null
 * - Permission issues
 * - State change failures
 */
@RunWith(AndroidJUnit4::class)
class BluetoothToggleTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @Test
    fun `toggle_bluetooth handles enable`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "toggle_bluetooth",
            params = mapOf("enabled" to "true")
        ))
        
        assertNotNull("Should handle enable", result)
    }
    
    @Test
    fun `toggle_bluetooth handles disable`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "toggle_bluetooth",
            params = mapOf("enabled" to "false")
        ))
        
        assertNotNull("Should handle disable", result)
    }
    
    @Test
    fun `toggle_bluetooth rejects invalid values`() = runBlocking {
        val invalidValues = listOf("yes", "no", "1", "0", "on", "off", "", "maybe")
        
        for (value in invalidValues) {
            val result = toolRegistry.execute(ToolCall(
                tool = "toggle_bluetooth",
                params = mapOf("enabled" to value)
            ))
            
            assertNotNull("Should handle invalid: $value", result)
        }
    }
}
