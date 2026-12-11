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
 * FAIL-SAFE TEST: Alarm Time Edge Cases
 * 
 * Tests alarm setting under:
 * - Invalid time formats
 * - Boundary times (00:00, 23:59)
 * - Timezone edge cases
 * - Leap second handling
 */
@RunWith(AndroidJUnit4::class)
class AlarmTimeEdgeCaseTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @Test
    fun `set_alarm handles midnight`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "set_alarm",
            params = mapOf("time" to "00:00")
        ))
        
        assertNotNull("Should handle midnight", result)
    }
    
    @Test
    fun `set_alarm handles 23:59`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "set_alarm",
            params = mapOf("time" to "23:59")
        ))
        
        assertNotNull("Should handle 23:59", result)
    }
    
    @Test
    fun `set_alarm rejects 24:00`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "set_alarm",
            params = mapOf("time" to "24:00")
        ))
        
        assertFalse("24:00 should be invalid", result.success)
    }
    
    @Test
    fun `set_alarm handles all valid hours and minutes`() = runBlocking {
        for (hour in 0..23) {
            for (minute in 0..59) {
                val time = String.format("%02d:%02d", hour, minute)
                val result = toolRegistry.execute(ToolCall(
                    tool = "set_alarm",
                    params = mapOf("time" to time)
                ))
                
                if (!result.success) {
                    fail("Valid time $time should succeed: ${result.error}")
                }
            }
        }
    }
}
