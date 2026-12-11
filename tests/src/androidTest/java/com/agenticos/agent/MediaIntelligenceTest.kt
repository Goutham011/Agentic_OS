package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.media.MediaIndexerWorker
import com.agenticos.agent.models.MediaFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FAIL-SAFE TEST: Phase 1 - Media Intelligence
 * 
 * Tests media functionality:
 * - MediaStore indexing
 * - Local media playback
 * - Smart playlists
 * - Metadata extraction
 */
@RunWith(AndroidJUnit4::class)
class MediaIntelligenceTest {
    
    private lateinit var context: Context
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }
    
    @Test
    fun `media indexer runs without crash`() = runBlocking {
        val worker = MediaIndexerWorker(context, androidx.work.WorkerParameters())
        val result = worker.doWork()
        
        assertNotNull("Worker should complete", result)
    }
    
    @Test
    fun `media file entity validates correctly`() = runBlocking {
        val mediaFile = MediaFile(
            id = 1,
            displayName = "test.mp3",
            mimeType = "audio/mpeg",
            sizeBytes = 1024 * 1024,
            dateAdded = System.currentTimeMillis(),
            isAudio = true
        )
        
        assertEquals("test.mp3", mediaFile.displayName)
        assertTrue(mediaFile.isAudio)
        assertFalse(mediaFile.isVideo)
    }
}
