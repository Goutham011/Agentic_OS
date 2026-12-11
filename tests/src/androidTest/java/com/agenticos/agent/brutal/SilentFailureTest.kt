package com.agenticos.agent.brutal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.models.ToolCall
import com.agenticos.agent.models.ToolResult
import com.agenticos.agent.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SilentFailureTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @After
    fun teardown() {}
    
    @Test
    fun `tools return errors explicitly, never fail silently`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "send_sms",
            params = emptyMap()
        ))
        
        assertFalse("Should explicitly fail, not silently succeed", result.success)
        assertNotNull("Should contain error message", result.error)
        assertTrue("Error should not be empty", result.error?.isNotBlank() == true)
    }
    
    @Test
    fun `database operations are observable`() = runBlocking {
        val db = AgenticDatabase.getInstance(context)
        val before = db.entityDao().getAll().size
        
        db.entityDao().insert(
            com.agenticos.agent.kg.Entity("observable", com.agenticos.agent.kg.EntityType.PERSON, "Test")
        )
        
        val after = db.entityDao().getAll().size
        assertTrue("Database changes must be observable", after > before)
        db.entityDao().clearAll()
    }
    
    @Test
    fun `tool execution always returns a result`() = runBlocking {
        val result: ToolResult = toolRegistry.execute(ToolCall("invalid_tool", emptyMap()))
        
        assertNotNull("Must always return a result object", result)
        assertFalse("Invalid tools must fail", result.success)
    }
    
    @Test
    fun `errors contain actionable information`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "open_app",
            params = mapOf("package_name" to "nonexistent.app")
        ))
        
        if (!result.success) {
            val error = result.error ?: ""
            assertTrue("Error should contain 'not found' or similar",
                error.contains("not found", ignoreCase = true) ||
                error.contains("invalid", ignoreCase = true) ||
                error.contains("required", ignoreCase = true)
            )
        }
    }
    
    @Test
    fun `tool results always have summary or error`() = runBlocking {
        val result = toolRegistry.execute(ToolCall("list_apps", emptyMap()))
        
        if (result.success) {
            assertNotNull("Successful results should have summary", result.summary)
        } else {
            assertNotNull("Failed results should have error", result.error)
        }
    }
}
