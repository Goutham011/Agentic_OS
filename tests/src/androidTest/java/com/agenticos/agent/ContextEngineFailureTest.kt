package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.core.ContextEngine
import com.agenticos.agent.models.NotificationEvent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FAIL-SAFE TEST: Context Engine Failure Modes
 * 
 * Tests context collection under:
 * - Accessibility service not enabled
 * - Notification listener not enabled
 * - Screen content too large
 * - Rapid context updates
 */
@RunWith(AndroidJUnit4::class)
class ContextEngineFailureTest {
    
    private lateinit var context: Context
    private lateinit var contextEngine: ContextEngine
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        contextEngine = ContextEngine(context)
    }
    
    @Test
    fun `context summary returns defaults when no data`() = runBlocking {
        val summary = contextEngine.buildContextSummary()
        
        assertEquals("Battery should default to 100", 100, summary.batteryLevel)
        assertFalse("Should not be charging by default", summary.isCharging)
        assertNull("Screen content should be null", summary.screenContent)
        assertNull("Foreground app should be null", summary.foregroundApp)
    }
    
    @Test
    fun `handles large screen content without OOM`() = runBlocking {
        val largeText = "x".repeat(100000)
        
        contextEngine.updateScreenContent("com.test", largeText, System.currentTimeMillis())
        val summary = contextEngine.buildContextSummary()
        
        assertEquals("Should truncate to 500 chars", 500, summary.screenContent?.length ?: 0)
    }
    
    @Test
    fun `handles many notifications without overflow`() = runBlocking {
        repeat(100) { i ->
            val notif = NotificationEvent(
                packageName = "com.test$i",
                title = "Title $i",
                text = "Text $i",
                isCall = false,
                isSms = false,
                timestamp = System.currentTimeMillis()
            )
            contextEngine.updateNotification(notif)
        }
        
        val summary = contextEngine.buildContextSummary()
        
        assertTrue("Should limit to 5 notifications", summary.recentNotifications.size <= 5)
    }
    
    @Test
    fun `location updates work correctly`() = runBlocking {
        contextEngine.updateLocation(37.7749, -122.4194)
        val summary = contextEngine.buildContextSummary()
        
        assertNotNull("Location should be set", summary.location)
        assertEquals(37.7749, summary.location?.latitude, 0.0001)
        assertEquals(-122.4194, summary.location?.longitude, 0.0001)
    }
    
    @Test
    fun `battery updates reflected immediately`() = runBlocking {
        contextEngine.updateBattery(50, true)
        val summary = contextEngine.buildContextSummary()
        
        assertEquals(50, summary.batteryLevel)
        assertTrue(summary.isCharging)
        
        contextEngine.updateBattery(100, false)
        val summary2 = contextEngine.buildContextSummary()
        
        assertEquals(100, summary2.batteryLevel)
        assertFalse(summary2.isCharging)
    }
}
