package com.waveglass.player.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ClippingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource

/**
 * Lightweight muted ExoPlayer that loops a 45-second segment (30-60s window)
 * of the track's music video behind the Now Playing Liquid Glass screen.
 */
class VideoBackgroundPlayer(context: Context) {

    val player: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        volume = 0f
        repeatMode = Player.REPEAT_MODE_ONE
        playWhenReady = true
    }

    private val dataSourceFactory = DefaultDataSource.Factory(context)
    private var loadedSource: String? = null

    @OptIn(UnstableApi::class)
    fun loadClip(videoUrlOrPath: String?, trackDurationMs: Long = 0L) {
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

        // Pick a 45-second highlight clip (skipping typical 20-25s intro if track is long enough)
        val startUs = if (trackDurationMs > 90_000L) 25_000_000L else 0L
        val endUs = startUs + 45_000_000L

        val clipped = ClippingMediaSource(
            mediaSource,
            startUs,
            endUs,
            true,
            false,
            false
        )

        player.setMediaSource(clipped)
        player.prepare()
        player.play()
    }

    fun setPaused(paused: Boolean) {
        if (paused) player.pause() else if (loadedSource != null) player.play()
    }

    fun release() {
        player.release()
    }
}
