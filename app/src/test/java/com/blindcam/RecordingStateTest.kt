package com.blindcam

import androidx.camera.core.CameraSelector
import com.blindcam.service.RecordingState
import com.blindcam.service.RecordingStateHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RecordingStateTest {

    @Before
    fun setup() {
        RecordingStateHolder.setIdle()
    }

    @Test
    fun testInitialStateIsIdle() {
        assertEquals(RecordingState.Idle, RecordingStateHolder.state.value)
        assertFalse(RecordingStateHolder.isRecording())
    }

    @Test
    fun testInitializingTransition() {
        RecordingStateHolder.setInitializing()
        assertEquals(RecordingState.Initializing, RecordingStateHolder.state.value)
        assertFalse(RecordingStateHolder.isRecording())
    }

    @Test
    fun testActiveStateAndMetricsUpdate() {
        RecordingStateHolder.setActive(
            lensFacing = CameraSelector.LENS_FACING_BACK,
            quality = "FHD",
            outputFileName = "BlindCam_test.mp4"
        )
        assertTrue(RecordingStateHolder.isRecording())

        val activeState = RecordingStateHolder.state.value as RecordingState.Active
        assertEquals(CameraSelector.LENS_FACING_BACK, activeState.lensFacing)
        assertEquals("FHD", activeState.quality)
        assertEquals("BlindCam_test.mp4", activeState.outputFileName)
        assertEquals(0L, activeState.durationMs)
        assertEquals(0L, activeState.bytesRecorded)
        assertEquals(0f, activeState.audioAmplitude, 0.001f)

        // Update metrics
        RecordingStateHolder.updateMetrics(durationMs = 5000L, bytesRecorded = 12000000L, audioAmplitude = 0.75f)
        val updatedState = RecordingStateHolder.state.value as RecordingState.Active
        assertEquals(5000L, updatedState.durationMs)
        assertEquals(12000000L, updatedState.bytesRecorded)
        assertEquals(0.75f, updatedState.audioAmplitude, 0.001f)
    }

    @Test
    fun testActiveStateWith4KQuality() {
        RecordingStateHolder.setActive(
            lensFacing = CameraSelector.LENS_FACING_BACK,
            quality = "4K"
        )
        assertTrue(RecordingStateHolder.isRecording())
        val activeState = RecordingStateHolder.state.value as RecordingState.Active
        assertEquals("4K", activeState.quality)
    }

    @Test
    fun testErrorTransition() {
        RecordingStateHolder.setError("Storage error")
        assertFalse(RecordingStateHolder.isRecording())
        val errorState = RecordingStateHolder.state.value as RecordingState.Error
        assertEquals("Storage error", errorState.message)
    }
}
