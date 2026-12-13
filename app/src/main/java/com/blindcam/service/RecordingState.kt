package com.blindcam.service

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface RecordingState {
    object Idle : RecordingState
    object Initializing : RecordingState

    data class Active(
        val durationMs: Long = 0L,
        val bytesRecorded: Long = 0L,
        val lensFacing: Int,
        val quality: String,
        val outputUri: Uri? = null,
        val outputFileName: String = "",
        val audioAmplitude: Float = 0f
    ) : RecordingState

    data class Error(
        val message: String,
        val timestamp: Long = System.currentTimeMillis()
    ) : RecordingState
}

object RecordingStateHolder {
    private val _state = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    fun isRecording(): Boolean = _state.value is RecordingState.Active

    fun setIdle() {
        _state.value = RecordingState.Idle
    }

    fun setInitializing() {
        _state.value = RecordingState.Initializing
    }

    fun setActive(
        lensFacing: Int,
        quality: String,
        outputUri: Uri? = null,
        outputFileName: String = ""
    ) {
        _state.value = RecordingState.Active(
            durationMs = 0L,
            bytesRecorded = 0L,
            lensFacing = lensFacing,
            quality = quality,
            outputUri = outputUri,
            outputFileName = outputFileName,
            audioAmplitude = 0f
        )
    }

    fun updateMetrics(durationMs: Long, bytesRecorded: Long, audioAmplitude: Float = 0f) {
        _state.update { current ->
            if (current is RecordingState.Active) {
                current.copy(
                    durationMs = durationMs,
                    bytesRecorded = bytesRecorded,
                    audioAmplitude = audioAmplitude
                )
            } else {
                current
            }
        }
    }

    fun setError(message: String) {
        _state.value = RecordingState.Error(message)
    }
}
