package com.waveglass.player.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import kotlin.math.abs

/**
 * Muted ExoPlayer that plays the full music video in sync with the audio playback position.
 */
class VideoBackgroundPlayer(context: Context) {

    val player: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        volume = 0f
        repeatMode = Player.REPEAT_MODE_OFF
        playWhenReady = true
    }

    private val httpFactory = DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
    private val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
    private var loadedSource: String? = null

    @OptIn(UnstableApi::class)
    fun loadFullVideo(videoUrlOrPath: String?, initialPositionMs: Long = 0L) {
        if (videoUrlOrPath.isNullOrBlank()) {
            loadedSource = null
            player.stop()
            player.clearMediaItems()
            return
        }
        if (loadedSource == videoUrlOrPath) {
            if (!player.isPlaying) player.play()
            return
        }
        loadedSource = videoUrlOrPath

        val mediaItem = MediaItem.fromUri(Uri.parse(videoUrlOrPath))
        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(mediaItem)

        player.setMediaSource(mediaSource)
        player.prepare()
        if (initialPositionMs > 0L) {
            player.seekTo(initialPositionMs)
        }
        player.play()
    }

    fun syncToAudioPosition(audioPositionMs: Long) {
        if (loadedSource == null) return
        val diff = abs(player.currentPosition - audioPositionMs)
        if (diff > 900L) {
            player.seekTo(audioPositionMs.coerceAtLeast(0L))
        }
    }

    fun setPaused(paused: Boolean) {
        if (paused) player.pause() else if (loadedSource != null) player.play()
    }

    fun release() {
        player.release()
    }
}
