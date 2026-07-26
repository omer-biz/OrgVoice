package com.orgvoice.app.ui.screens

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orgvoice.app.ui.components.PushToTalkButton
import com.orgvoice.app.ui.components.WaveformVisualizer

@Composable
fun RecordScreen(
    isRecording: Boolean,
    isProcessing: Boolean,
    amplitudes: List<Float>,
    recordingDurationMs: Long,
    liveTranscription: String = "",
    onRecordStart: () -> Unit,
    onRecordStop: () -> Unit,
    onRecordCancel: () -> Unit,
    snackbarHostState: SnackbarHostState = SnackbarHostState()
) {
    val infiniteTransition = rememberInfiniteTransition(label = "background_transition")
    
    val surfaceColor = MaterialTheme.colorScheme.surface
    val violetTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
    val recordingTint = MaterialTheme.colorScheme.error.copy(alpha = 0.1f)

    val backgroundColor by infiniteTransition.animateColor(
        initialValue = surfaceColor,
        targetValue = if (isRecording) recordingTint else violetTint,
        animationSpec = InfiniteRepeatableSpec(
            animation = tween(durationMillis = 3000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "background_color"
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isRecording) {
                    WaveformVisualizer(
                        amplitudes = amplitudes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .padding(horizontal = 32.dp)
                    )
                } else {
                    Text(
                        text = "OrgVoice",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                
                Spacer(modifier = Modifier.height(48.dp))
                
                PushToTalkButton(
                    isProcessing = isProcessing,
                    onRecordStart = onRecordStart,
                    onRecordStop = onRecordStop,
                    onRecordCancel = onRecordCancel,
                    modifier = Modifier.padding(bottom = 32.dp)
                )
                
                Spacer(modifier = Modifier.height(48.dp))
                
                when {
                    isProcessing -> {
                        Text(
                            text = "Processing with AI...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    isRecording -> {
                        val minutes = (recordingDurationMs / 1000) / 60
                        val seconds = (recordingDurationMs / 1000) % 60
                        val timeString = String.format("%d:%02d", minutes, seconds)
                        
                        Text(
                            text = timeString,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (liveTranscription.isNotEmpty()) liveTranscription else "Listening...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Drag away to cancel • Release to stop",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        Text(
                            text = "Press and hold to capture",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            
            Text(
                text = "Captured notes will be sent to your inbox.org",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
            )
        }
    }
}
