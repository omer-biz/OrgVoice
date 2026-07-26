package com.orgvoice.app.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Manages audio recording via MediaRecorder.
 */
class AudioRecorderManager(
    private val context: Context,
    private val coroutineScope: CoroutineScope
) {
    private var recorder: MediaRecorder? = null
    private var currentPfd: ParcelFileDescriptor? = null
    private var pollingJob: Job? = null
    private var startTimeMs: Long = 0L

    private val _amplitudeFlow = MutableStateFlow(0f)
    val amplitudeFlow: StateFlow<Float> = _amplitudeFlow.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    /**
     * Configures and starts recording audio to the provided [ParcelFileDescriptor].
     */
    fun startRecording(pfd: ParcelFileDescriptor) {
        if (_isRecording.value) {
            stopRecording()
        }

        currentPfd = pfd

        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        recorder = mediaRecorder

        try {
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mediaRecorder.setAudioSamplingRate(44100)
            mediaRecorder.setAudioEncodingBitRate(128000)
            mediaRecorder.setAudioChannels(1)
            mediaRecorder.setOutputFile(pfd.fileDescriptor)

            mediaRecorder.prepare()
            mediaRecorder.start()

            startTimeMs = System.currentTimeMillis()
            _isRecording.value = true

            startPolling()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            stopRecording()
        }
    }

    /**
     * Stops recording and releases resources.
     */
    fun stopRecording() {
        pollingJob?.cancel()
        pollingJob = null

        try {
            recorder?.apply {
                stop()
                reset()
                release()
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Exception while stopping recording, might be too short", e)
        } finally {
            recorder = null
        }

        try {
            currentPfd?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing ParcelFileDescriptor", e)
        } finally {
            currentPfd = null
        }

        _isRecording.value = false
        _amplitudeFlow.value = 0f
    }

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = coroutineScope.launch(Dispatchers.IO) {
            while (isActive) {
                if (_isRecording.value) {
                    val maxAmp = try {
                        recorder?.maxAmplitude ?: 0
                    } catch (e: Exception) {
                        0
                    }
                    _amplitudeFlow.value = (maxAmp / 32767f).coerceIn(0f, 1f)
                    _recordingDurationMs.value = System.currentTimeMillis() - startTimeMs
                }
                delay(50)
            }
        }
    }

    companion object {
        private const val TAG = "AudioRecorderManager"
    }
}
