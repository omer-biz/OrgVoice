package com.orgvoice.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun WaveformVisualizer(
    amplitudes: List<Float>,
    modifier: Modifier = Modifier
) {
    val barWidth = 6.dp
    val gap = 3.dp
    val minBarHeight = 4.dp
    val maxBars = 50

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(80.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        val displayAmplitudes = amplitudes.takeLast(maxBars)
        val primaryColor = MaterialTheme.colorScheme.primary

        Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            val barWidthPx = barWidth.toPx()
            val gapPx = gap.toPx()
            val stepPx = barWidthPx + gapPx

            val totalBarsWidth = (displayAmplitudes.size * stepPx) - gapPx
            val startX = (canvasWidth - totalBarsWidth).coerceAtLeast(0f)

            displayAmplitudes.forEachIndexed { index, amplitude ->
                val x = startX + (index * stepPx)
                
                val normalizedAmplitude = amplitude.coerceIn(0f, 1f)
                val targetHeight = (canvasHeight * normalizedAmplitude).coerceAtLeast(minBarHeight.toPx())
                
                // Note: To animate in Canvas directly with animateFloatAsState we would normally
                // map each item to an animated value outside Canvas block, but for simplicity
                // and immediate drawing, we use the value directly. Real animation requires mapping
                // the list outside the canvas.
                val height = targetHeight
                
                val y = (canvasHeight - height) / 2f
                
                // Calculate alpha based on distance from center for subtle gradient
                val centerDistance = Math.abs(x - (canvasWidth / 2f))
                val alphaMultiplier = 1f - (centerDistance / (canvasWidth / 1.2f)).coerceIn(0f, 0.6f)

                drawRoundRect(
                    color = primaryColor.copy(alpha = alphaMultiplier),
                    topLeft = Offset(x, y),
                    size = Size(barWidthPx, height),
                    cornerRadius = CornerRadius(barWidthPx / 2f, barWidthPx / 2f)
                )
            }
        }
    }
}
