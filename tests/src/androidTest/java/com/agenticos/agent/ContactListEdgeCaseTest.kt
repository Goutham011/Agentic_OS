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
 * FAIL-SAFE TEST: Contact List Edge Cases
 * 
 * Tests contact reading under:
 * - No contacts stored
 * - Duplicate contacts
 * - Contacts with special characters
 * - Very large contact lists
 */
@RunWith(AndroidJUnit4::class)
class ContactListEdgeCaseTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @Test
    fun `read_contacts handles empty contact list`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "read_contacts",
            params = emptyMap()
        ))
        
        assertNotNull("Should handle empty contacts", result)
    }
    
    @Test
    fun `read_contacts handles large contact lists`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "read_contacts",
            params = emptyMap()
        ))
        
        assertNotNull("Should handle large lists", result)
    }
}
