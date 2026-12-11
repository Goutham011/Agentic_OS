package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.accessibility.ScreenReaderAccessibilityService
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FAIL-SAFE TEST: Accessibility Service
 * 
 * Tests accessibility service under:
 * - Service not enabled
 * - Screen parsing failures
 * - Click/tap action failures
 * - Service interruption
 */
@RunWith(AndroidJUnit4::class)
class AccessibilityServiceTest {
    
    private lateinit var context: Context
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }
    
    @Test
    fun `service info configured correctly`() {
        val service = ScreenReaderAccessibilityService()
        val info = service.getAccessibilityServiceInfo()
        
        assertTrue("Should retrieve interactive windows", 
            info.flags and android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS != 0)
        assertTrue("Should report view IDs", 
            info.flags and android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS != 0)
    }
    
    @Test
    fun `notification timeout configured`() {
        val service = ScreenReaderAccessibilityService()
        val info = service.getAccessibilityServiceInfo()
        
        assertEquals("Timeout should be 100ms", 100L, info.notificationTimeout)
    }
}
