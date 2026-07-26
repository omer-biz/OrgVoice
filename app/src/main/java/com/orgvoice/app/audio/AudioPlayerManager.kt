package com.orgvoice.app.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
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
 * Data class representing the current playback state.
 */
data class PlaybackInfo(
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val currentUri: Uri? = null
)

/**
 * Manages audio playback via ExoPlayer.
 */
class AudioPlayerManager(
    private val context: Context,
    private val coroutineScope: CoroutineScope
) {
    private var exoPlayer: ExoPlayer? = null

    private val _playbackState = MutableStateFlow(PlaybackInfo())
    val playbackState: StateFlow<PlaybackInfo> = _playbackState.asStateFlow()

    private var progressJob: Job? = null
    private var _currentlyPlayingUri: Uri? = null

    val currentlyPlayingUri: Uri?
        get() = _currentlyPlayingUri

    private fun getPlayer(): ExoPlayer {
        if (exoPlayer == null) {
            exoPlayer = ExoPlayer.Builder(context).build().apply {
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        updateState { it.copy(isPlaying = isPlaying) }
                        if (isPlaying) {
                            startProgressPolling()
                        } else {
                            stopProgressPolling()
                            updateProgressState()
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            updateState { it.copy(durationMs = duration.coerceAtLeast(0L)) }
                        } else if (playbackState == Player.STATE_ENDED) {
                            updateState {
                                it.copy(
                                    isPlaying = false,
                                    currentPositionMs = duration.coerceAtLeast(0L)
                                )
                            }
                            stopProgressPolling()
                        }
                    }
                })
            }
        }
        return exoPlayer!!
    }

    /**
     * Prepares and starts playback of the given [uri].
     */
    fun play(uri: Uri) {
        val player = getPlayer()
        if (_currentlyPlayingUri != uri) {
            _currentlyPlayingUri = uri
            updateState { it.copy(currentUri = uri) }
            val mediaItem = MediaItem.fromUri(uri)
            player.setMediaItem(mediaItem)
            player.prepare()
        }
        player.play()
    }

    /**
     * Pauses the current playback.
     */
    fun pause() {
        exoPlayer?.pause()
    }

    /**
     * Stops the current playback and resets the player state.
     */
    fun stop() {
        exoPlayer?.stop()
        stopProgressPolling()
        _currentlyPlayingUri = null
        updateState {
            it.copy(
                isPlaying = false,
                currentPositionMs = 0L,
                currentUri = null
            )
        }
    }

    /**
     * Seeks playback to the specified [positionMs].
     */
    fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs)
        updateProgressState()
    }

    /**
     * Releases the player and associated resources.
     */
    fun release() {
        stopProgressPolling()
        exoPlayer?.release()
        exoPlayer = null
        _currentlyPlayingUri = null
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = coroutineScope.launch(Dispatchers.Main) {
            while (isActive) {
                updateProgressState()
                delay(200)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun updateProgressState() {
        exoPlayer?.let { player ->
            updateState {
                it.copy(
                    currentPositionMs = player.currentPosition.coerceAtLeast(0L),
                    durationMs = player.duration.coerceAtLeast(0L)
                )
            }
        }
    }

    private inline fun updateState(update: (PlaybackInfo) -> PlaybackInfo) {
        _playbackState.value = update(_playbackState.value)
    }
}
