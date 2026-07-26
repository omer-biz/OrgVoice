package com.orgvoice.app.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.orgvoice.app.OrgVoiceApplication
import com.orgvoice.app.service.AudioRecordingService
import com.orgvoice.app.ui.components.PushToTalkButton
import com.orgvoice.app.ui.components.WaveformVisualizer
import com.orgvoice.app.ui.theme.OrgVoiceTheme
import com.orgvoice.app.worker.OfflineProcessingWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import com.orgvoice.app.data.local.CaptureEntry
import com.orgvoice.app.data.local.CaptureStatus

class WidgetRecordActivity : ComponentActivity() {

    private var audioService: AudioRecordingService? = null
    private var isBound = false
    private var currentAudioUri: android.net.Uri? = null
    private var currentAudioFilename: String = ""

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as AudioRecordingService.LocalBinder
            audioService = binder.getService()
            isBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            audioService = null
            isBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val app = application as OrgVoiceApplication

        lifecycleScope.launch {
            val hasApiKey = app.secureKeyStore.hasApiKey()
            val hasFolder = app.settingsDataStore.orgzlyTreeUri.first() != null
            
            if (!hasApiKey || !hasFolder) {
                Toast.makeText(this@WidgetRecordActivity, "App not configured yet.", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
        }

        Intent(this, AudioRecordingService::class.java).also { intent ->
            bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }

        setContent {
            OrgVoiceTheme {
                val isRecording = audioService?.isRecording?.collectAsState()?.value ?: false
                val duration = audioService?.recordingDurationMs?.collectAsState()?.value ?: 0L
                val amplitude = audioService?.amplitudeFlow?.collectAsState()?.value ?: 0f

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable(enabled = !isRecording) {
                            if (!isRecording) finish()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    ElevatedCard(
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (isRecording) {
                                WaveformVisualizer(
                                    amplitudes = listOf(amplitude),
                                    modifier = Modifier.height(64.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = formatDuration(duration),
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(24.dp))
                            
                            PushToTalkButton(
                                isProcessing = false,
                                onRecordStart = { startRecording() },
                                onRecordStop = { stopRecording() },
                                onRecordCancel = { stopRecording(cancel = true) }
                            )
                            
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            Text(
                                text = if (isRecording) "Release to stop" else "Hold to record",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    private fun startRecording() {
        if (!isBound) return
        val app = application as OrgVoiceApplication
        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        currentAudioFilename = "$timestamp.m4a"
        lifecycleScope.launch {
            val uri = app.orgFileManager.createAudioFile(currentAudioFilename)
            if (uri != null) {
                currentAudioUri = uri
                audioService?.startRecording(uri)
            } else {
                Toast.makeText(this@WidgetRecordActivity, "Storage error. Please check settings.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun stopRecording(cancel: Boolean = false) {
        if (!isBound || currentAudioUri == null) return
        audioService?.stopRecording()
        
        val durationMs = audioService?.recordingDurationMs?.value ?: 0L
        
        if (cancel) {
            currentAudioUri?.let { uri ->
                androidx.documentfile.provider.DocumentFile.fromSingleUri(this, uri)?.delete()
            }
            currentAudioUri = null
            Toast.makeText(this, "Cancelled", Toast.LENGTH_SHORT).show()
        } else {
            val app = application as OrgVoiceApplication
            lifecycleScope.launch {
                val captureId = UUID.randomUUID().toString()
                val durationSec = (durationMs / 1000).toInt()
                val modelName = app.settingsDataStore.llmModel.first()

                val entry = CaptureEntry(
                    id = captureId,
                    title = "New Voice Note",
                    audioUri = currentAudioUri.toString(),
                    orgContent = "",
                    durationSeconds = durationSec,
                    status = CaptureStatus.QUEUED
                )
                app.captureHistoryStore.addCapture(entry)
                
                val workId = OfflineProcessingWorker.enqueue(
                    context = this@WidgetRecordActivity,
                    audioUri = currentAudioUri!!,
                    audioFilename = currentAudioFilename,
                    durationSeconds = durationSec,
                    captureId = captureId,
                    modelName = modelName
                )
                app.captureHistoryStore.updateWorkRequestId(captureId, workId.toString())
                
                Toast.makeText(this@WidgetRecordActivity, "Audio saved for processing", Toast.LENGTH_SHORT).show()
            }
        }
        
        lifecycleScope.launch {
            delay(300)
            finish()
        }
    }
    
    private fun formatDuration(durationMs: Long): String {
        val totalSeconds = durationMs / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isBound) {
            unbindService(connection)
            isBound = false
        }
    }
}
