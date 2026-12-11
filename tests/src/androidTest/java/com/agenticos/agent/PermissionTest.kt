package com.agenticos.agent

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.models.ToolCall
import com.agenticos.agent.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PermissionTest {
    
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
    fun `SMS requires permission`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "send_sms",
            params = mapOf("phone_number" to "+15555555555", "message" to "Test")
        ))
        
        assertFalse("SMS requires permission", result.success)
    }
    
    @Test
    fun `CALL requires permission`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "make_call",
            params = mapOf("phone_number" to "+15555555555")
        ))
        
        assertFalse("CALL requires permission", result.success)
    }
    
    @Test
    fun `LOCATION requires permission`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "get_location",
            params = emptyMap()
        ))
        
        assertFalse("LOCATION requires permission", result.success)
    }
    
    @Test
    fun `SMS permission check works`() {
        val check = context.checkSelfPermission(Manifest.permission.SEND_SMS)
        assertTrue("Permission check should return valid status", 
            check == PackageManager.PERMISSION_GRANTED || 
            check == PackageManager.PERMISSION_DENIED)
    }
}
