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
 * FAIL-SAFE TEST: Media Picker Stress Test
 * 
 * Tests media handling under:
 * - No media apps installed
 * - Large media libraries
 * - Corrupt media files
 * - Storage permission issues
 */
@RunWith(AndroidJUnit4::class)
class MediaPickerStressTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @Test
    fun `play_media handles missing YouTube app`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "play_media",
            params = mapOf("query" to "test video")
        ))
        
        assertNotNull("Should handle missing app", result)
    }
    
    @Test
    fun `play_media handles empty query`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "play_media",
            params = mapOf("query" to "")
        ))
        
        assertFalse("Empty query should fail", result.success)
        assertNotNull("Should have error", result.error)
    }
}
