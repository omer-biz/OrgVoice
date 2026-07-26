package com.orgvoice.app.service

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.orgvoice.app.widget.WidgetRecordActivity

class RecordingTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState(false)
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, WidgetRecordActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivityAndCollapse(intent)
    }

    override fun onTileAdded() {
        super.onTileAdded()
        updateTileState(false)
    }

    private fun updateTileState(isRecording: Boolean) {
        qsTile?.let { tile ->
            tile.state = if (isRecording) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = if (isRecording) "Recording..." else "OrgVoice"
            tile.subtitle = if (isRecording) "Tap to stop" else "Tap to record"
            tile.updateTile()
        }
    }
}
