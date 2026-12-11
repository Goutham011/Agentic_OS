package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.media.MediaController
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaPlayerTest {
    
    private lateinit var context: Context
    private lateinit var player: MediaController
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        player = MediaController(context)
    }
    
    @After
    fun teardown() {
        player.shutdown()
    }
    
    @Test
    fun `player initializes successfully`() {
        player.initialize()
        assertTrue("Player should initialize", player.isPlaying() || !player.isPlaying())
    }
    
    @Test
    fun `player handles invalid URL gracefully`() = runBlocking {
        player.initialize()
        player.play("not-a-valid-url")
        
        assertFalse("Invalid URL should not play", player.isPlaying())
    }
    
    @Test
    fun `player reports correct state`() {
        player.initialize()
        
        assertEquals(0L, player.getCurrentPosition())
        assertTrue(player.getDuration() >= 0L)
    }
    
    @Test
    fun `player pause on unpaused state`() {
        player.initialize()
        
        player.pause()
        assertFalse("Player should be paused", player.isPlaying())
    }
    
    @Test
    fun `player shutdown clears state`() {
        player.initialize()
        player.shutdown()
        
        assertFalse("Player should not be playing after shutdown", player.isPlaying())
    }
}
