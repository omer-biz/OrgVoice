package com.orgvoice.app.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.orgvoice.app.audio.AudioPlayerManager
import com.orgvoice.app.audio.PlaybackInfo

@Composable
fun MiniAudioPlayer(
    audioUri: Uri,
    durationSeconds: Int,
    playerManager: AudioPlayerManager,
    modifier: Modifier = Modifier
) {
    val playbackState by playerManager.playbackState.collectAsState()
    
    val isPlayingThis = playbackState.currentUri == audioUri && playbackState.isPlaying
    val progress = if (playbackState.currentUri == audioUri && playbackState.durationMs > 0) {
        playbackState.currentPositionMs.toFloat() / playbackState.durationMs.toFloat()
    } else 0f
    
    val formattedDuration = remember(durationSeconds) {
        val m = durationSeconds / 60
        val s = durationSeconds % 60
        String.format("%d:%02d", m, s)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                if (isPlayingThis) {
                    playerManager.pause()
                } else {
                    playerManager.play(audioUri)
                }
            },
            modifier = Modifier
                .size(32.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
        ) {
            // Using placeholder Text/Box for icons if vector icons are missing
            Text(
                text = if (isPlayingThis) "||" else "▶",
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelSmall
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        LinearProgressIndicator(
            progress = progress,
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = formattedDuration,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
