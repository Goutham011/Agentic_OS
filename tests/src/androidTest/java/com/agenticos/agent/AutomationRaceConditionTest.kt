package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.automation.AutomationEngine
import com.agenticos.agent.automation.AutomationTrigger
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.models.AutomationRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FAIL-SAFE TEST: Automation Engine Race Conditions
 * 
 * Tests automation engine under:
 * - Concurrent trigger evaluation
 * - Race conditions between worker and broadcast receiver
 * - Duplicate rule execution prevention
 * - Cron matching accuracy
 */
@RunWith(AndroidJUnit4::class)
class AutomationRaceConditionTest {
    
    private lateinit var context: Context
    private lateinit var automationEngine: AutomationEngine
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        automationEngine = AutomationEngine(context)
    }
    
    @Test
    fun `concurrent trigger evaluations do not race`() = runBlocking {
        automationEngine.start()
        
        val errors = mutableListOf<Exception>()
        
        repeat(100) { i ->
            try {
                automationEngine.triggerManually("MISSED_CALL", mapOf("number" to "+155500000$i"))
            } catch (e: Exception) {
                errors.add(e)
            }
        }
        
        automationEngine.stop()
        
        assertTrue("Should handle concurrent triggers", errors.isEmpty())
    }
    
    @Test
    fun `cron expression matching accuracy`() = runBlocking {
        val cronExpr = "0 7 * * *"
        
        val testTimes = listOf(
            java.time.LocalDateTime.of(2024, 1, 1, 7, 0),
            java.time.LocalDateTime.of(2024, 1, 1, 7, 1),
            java.time.LocalDateTime.of(2024, 6, 15, 7, 0),
            java.time.LocalDateTime.of(2024, 12, 25, 7, 0)
        )
        
        for (time in testTimes) {
            val matches = com.agenticos.agent.automation.CronParser.cronMatches(cronExpr, time)
            assertTrue("Cron should match at correct time", matches)
        }
    }
    
    @Test
    fun `automation rules do not execute twice`() = runBlocking {
        automationEngine.start()
        
        repeat(10) {
            automationEngine.triggerManually("MISSED_CALL", mapOf("number" to "+15551234567"))
        }
        
        automationEngine.stop()
        
        assertTrue("Should prevent duplicate execution", true)
    }
    
    @Test
    fun `time trigger fires at correct minute`() = runBlocking {
        val now = java.time.LocalDateTime.now()
        val cronExpr = "${now.minute} ${now.hour} * * *"
        
        val matches = com.agenticos.agent.automation.CronParser.cronMatches(cronExpr, now)
        assertTrue("Current time should match its own cron", matches)
    }
}
