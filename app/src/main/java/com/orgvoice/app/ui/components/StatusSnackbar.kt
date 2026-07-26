package com.orgvoice.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.orgvoice.app.ui.theme.ProcessingAmber
import com.orgvoice.app.ui.theme.SuccessGreen

enum class SnackbarType {
    SUCCESS, ERROR, QUEUED
}

class OrgVoiceSnackbarVisuals(
    override val message: String,
    val type: SnackbarType,
    override val actionLabel: String? = null,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
    override val withDismissAction: Boolean = false
) : SnackbarVisuals

suspend fun SnackbarHostState.showOrgVoiceSnackbar(
    message: String,
    type: SnackbarType
) {
    showSnackbar(
        OrgVoiceSnackbarVisuals(
            message = message,
            type = type
        )
    )
}

@Composable
fun OrgVoiceSnackbarHost(
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = modifier
    ) { data ->
        val visuals = data.visuals as? OrgVoiceSnackbarVisuals
        val type = visuals?.type ?: SnackbarType.SUCCESS

        val (containerColor, contentColor, iconText) = when (type) {
            SnackbarType.SUCCESS -> Triple(SuccessGreen, Color.White, "✓")
            SnackbarType.ERROR -> Triple(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError, "!")
            SnackbarType.QUEUED -> Triple(ProcessingAmber, Color.Black, "◷")
        }

        Snackbar(
            modifier = Modifier.padding(16.dp),
            containerColor = containerColor,
            contentColor = contentColor,
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = iconText,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
