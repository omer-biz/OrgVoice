package com.orgvoice.app.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orgvoice.app.data.local.CaptureEntry
import com.orgvoice.app.data.local.CaptureStatus
import com.orgvoice.app.audio.AudioPlayerManager
import com.orgvoice.app.ui.theme.ProcessingAmber
import com.orgvoice.app.ui.theme.SuccessGreen
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Pause

@Composable
fun CaptureCard(
    entry: CaptureEntry,
    playerManager: AudioPlayerManager,
    onDelete: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val statusColor = when (entry.status) {
        CaptureStatus.SYNCED -> SuccessGreen
        CaptureStatus.QUEUED, CaptureStatus.QUEUED_NO_NETWORK -> ProcessingAmber
        CaptureStatus.PROCESSING, CaptureStatus.PROCESSING_GEMINI,
        CaptureStatus.PROCESSING_WRITING, CaptureStatus.PROCESSING_SYNCING -> MaterialTheme.colorScheme.primary
        CaptureStatus.FAILED -> MaterialTheme.colorScheme.error
        CaptureStatus.PAUSED -> MaterialTheme.colorScheme.outline
    }
    
    val statusIcon = when (entry.status) {
        CaptureStatus.SYNCED -> Icons.Default.Check
        CaptureStatus.QUEUED, CaptureStatus.QUEUED_NO_NETWORK -> Icons.Default.HourglassEmpty
        CaptureStatus.PROCESSING, CaptureStatus.PROCESSING_GEMINI,
        CaptureStatus.PROCESSING_WRITING, CaptureStatus.PROCESSING_SYNCING -> Icons.Default.Sync
        CaptureStatus.FAILED -> Icons.Default.Warning
        CaptureStatus.PAUSED -> Icons.Default.Pause
    }

    val statusText = when (entry.status) {
        CaptureStatus.SYNCED -> "Synced"
        CaptureStatus.QUEUED -> "Queued"
        CaptureStatus.QUEUED_NO_NETWORK -> "Queued (No Network)"
        CaptureStatus.PROCESSING -> "Processing"
        CaptureStatus.PROCESSING_GEMINI -> "AI Parsing"
        CaptureStatus.PROCESSING_WRITING -> "Writing File"
        CaptureStatus.PROCESSING_SYNCING -> "Syncing"
        CaptureStatus.FAILED -> "Failed"
        CaptureStatus.PAUSED -> "Paused"
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Left gradient edge based on status
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .defaultMinSize(minHeight = 100.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                statusColor.copy(alpha = 0.8f),
                                statusColor.copy(alpha = 0.2f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (entry.title.startsWith("TODO")) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "TODO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = entry.title.removePrefix("TODO").trim(),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Tags
                if (entry.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        entry.tags.forEach { tag ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Scheduled / Deadline
                if (entry.scheduledDate != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = entry.scheduledDate,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }

                // Body text (Expandable)
                AnimatedVisibility(visible = expanded && entry.orgContent.isNotEmpty()) {
                    Column {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = entry.orgContent,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Divider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(12.dp))

                // Bottom row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // We mock audio player dependency here as it expects MiniAudioPlayer
                    val relativeTime = android.text.format.DateUtils.getRelativeTimeSpanString(entry.timestamp).toString()
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        color = statusColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = "Status",
                                tint = statusColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (entry.status == CaptureStatus.FAILED && !entry.errorMessage.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Error: ${entry.errorMessage}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (entry.status == CaptureStatus.FAILED || entry.status == CaptureStatus.QUEUED || entry.status == CaptureStatus.QUEUED_NO_NETWORK || entry.status == CaptureStatus.PAUSED) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (entry.status == CaptureStatus.PAUSED) {
                            TextButton(onClick = onResume) {
                                Text("Resume")
                            }
                        } else {
                            TextButton(onClick = onPause) {
                                Text("Pause Retry")
                            }
                        }
                        TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }
}
