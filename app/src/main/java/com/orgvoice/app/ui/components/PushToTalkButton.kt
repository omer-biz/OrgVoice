package com.orgvoice.app.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.orgvoice.app.ui.theme.RecordingRed
import com.orgvoice.app.ui.theme.RecordingRedDark

@Composable
fun PushToTalkButton(
    isProcessing: Boolean,
    onRecordStart: () -> Unit,
    onRecordStop: () -> Unit,
    onRecordCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    var isCancelled by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 1.15f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "Button Scale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "Pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Pulse Alpha"
    )

    val outerPulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Outer Pulse Scale"
    )

    val outerPulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Outer Pulse Alpha"
    )

    val recordingColor = if (isSystemInDarkTheme()) RecordingRedDark else RecordingRed

    Box(
        modifier = modifier
            .size(160.dp)
            .pointerInput(isProcessing) {
                if (isProcessing) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.firstOrNull { it.pressed }
                        if (down != null && !isPressed) {
                            down.consume()
                            isPressed = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRecordStart()
                            
                            isCancelled = false
                            while (isPressed) {
                                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Main)
                                val change = event.changes.firstOrNull()
                                if (change != null) {
                                    if (!change.pressed) {
                                        isPressed = false
                                        if (isCancelled) {
                                            android.util.Log.d("OrgVoice", "Recording cancelled via drag")
                                            onRecordCancel()
                                        } else {
                                            onRecordStop()
                                        }
                                        isCancelled = false
                                    } else {
                                        // Check if user dragged outside bounds
                                        val pos = change.position
                                        if (pos.x < -100f || pos.x > size.width + 100f || pos.y < -100f || pos.y > size.height + 100f) {
                                            if (!isCancelled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            isCancelled = true
                                        } else {
                                            if (isCancelled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            isCancelled = false
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isPressed) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .scale(outerPulseScale)
                    .clip(CircleShape)
                    .background(recordingColor.copy(alpha = outerPulseAlpha))
            )
        }

        val containerColor = if (isCancelled) {
            MaterialTheme.colorScheme.errorContainer
        } else if (isPressed) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.primary
        }

        val contentColor = if (isCancelled) {
            MaterialTheme.colorScheme.onErrorContainer
        } else if (isPressed) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimary
        }

        androidx.compose.material3.Surface(
            modifier = Modifier.size((120 * scale).dp),
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = if (isPressed) 2.dp else 8.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(48.dp),
                        strokeWidth = 4.dp
                    )
                } else {
                    Icon(
                        imageVector = if (isCancelled) androidx.compose.material.icons.Icons.Rounded.Close else androidx.compose.material.icons.Icons.Rounded.Mic,
                        contentDescription = if (isCancelled) "Release to Cancel" else "Hold to Talk",
                        modifier = Modifier.size((48 * scale).dp)
                    )
                }
            }
        }
    }
}
