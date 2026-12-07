package com.example.playlistmaker.ui

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlaybackState(
    val playing: Boolean = false,
    val ready: Boolean = false,
    val error: Boolean = false,
)

class PreviewPlayer(context: Context, url: String?) {
    private val player = ExoPlayer.Builder(context.applicationContext).build()
    private val _state = MutableStateFlow(PlaybackState())
    val state = _state.asStateFlow()
    val position: Long
        get() = player.currentPosition

    val duration: Long
        get() = player.duration.coerceAtLeast(0)

    init {
        player.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.value = _state.value.copy(playing = isPlaying)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    _state.value =
                        _state.value.copy(
                            ready =
                                playbackState == Player.STATE_READY ||
                                    playbackState == Player.STATE_ENDED
                        )
                }

                override fun onPlayerError(error: PlaybackException) {
                    _state.value = PlaybackState(error = true)
                }
            }
        )
        if (!url.isNullOrBlank()) {
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
        }
    }

    fun toggle() {
        if (player.isPlaying) player.pause()
        else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            player.play()
        }
    }

    fun seek(fraction: Float) {
        if (duration > 0) player.seekTo((fraction * duration).toLong())
    }

    fun pause() = player.pause()

    fun release() = player.release()
}
