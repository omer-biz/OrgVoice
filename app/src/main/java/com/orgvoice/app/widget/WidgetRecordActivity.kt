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

class WidgetRecordActivity : ComponentActivity() {

    private var audioService: AudioRecordingService? = null
    private var isBound = false
    private var currentAudioFile: File? = null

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
        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        val dir = File(filesDir, "recordings").apply { mkdirs() }
        currentAudioFile = File(dir, "$timestamp.m4a")
        audioService?.startRecording(android.net.Uri.fromFile(currentAudioFile!!))
    }

    private fun stopRecording(cancel: Boolean = false) {
        if (!isBound || currentAudioFile == null) return
        audioService?.stopRecording()
        
        val durationMs = audioService?.recordingDurationMs?.value ?: 0L
        
        if (cancel) {
            currentAudioFile?.delete()
            currentAudioFile = null
            Toast.makeText(this, "Cancelled", Toast.LENGTH_SHORT).show()
        } else {
            // Enqueue offline processing worker
            val request = OneTimeWorkRequestBuilder<OfflineProcessingWorker>()
                .setInputData(workDataOf(
                    "audioFilePath" to currentAudioFile!!.absolutePath,
                    "durationMs" to durationMs
                ))
                .build()
            WorkManager.getInstance(this).enqueue(request)
            Toast.makeText(this, "Audio saved for processing", Toast.LENGTH_SHORT).show()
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
