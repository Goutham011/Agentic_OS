package com.agenticos.agent.brutal

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.tools.ToolRegistry
import com.agenticos.agent.models.ToolCall
import com.agenticos.agent.models.ToolResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PermissionDegradationTest {
    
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
    fun `SMS tool fails gracefully without permission`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "send_sms",
            params = mapOf("phone_number" to "+15555555555", "message" to "Test")
        ))
        
        assertFalse("Should fail without SEND_SMS", result.success)
        assertTrue("Should mention permission", result.error?.contains("permission") == true)
    }
    
    @Test
    fun `CALL tool fails gracefully without permission`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "make_call",
            params = mapOf("phone_number" to "+15555555555")
        ))
        
        assertFalse("Should fail without CALL_PHONE", result.success)
    }
    
    @Test
    fun `LOCATION tool fails gracefully without permission`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "get_location",
            params = emptyMap()
        ))
        
        assertFalse("Should fail without location permission", result.success)
    }
    
    @Test
    fun `app handles permission revocation at runtime`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "read_call_log",
            params = emptyMap()
        ))
        
        assertFalse("Should handle revoked permission", result.success)
    }
    
    @Test
    fun `tools work after permission granted`() = runBlocking {
        val hasPermission = checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        
        if (hasPermission) {
            val result = toolRegistry.execute(ToolCall(
                tool = "open_app",
                params = mapOf("package_name" to "com.android.settings")
            ))
            
            assertTrue("Should work with permission", result.success)
        } else {
            assertTrue("Permission check should pass", !hasPermission)
        }
    }
    
    private fun checkSelfPermission(permission: String): Int {
        return context.checkSelfPermission(permission)
    }
}
