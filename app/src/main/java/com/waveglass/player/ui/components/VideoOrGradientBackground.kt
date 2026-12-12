package com.waveglass.player.ui.components

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.waveglass.player.player.VideoBackgroundPlayer

@OptIn(UnstableApi::class)
@Composable
fun VideoOrGradientBackground(
    videoUrl: String?,
    trackDurationMs: Long,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val videoPlayer = remember { VideoBackgroundPlayer(context) }

    LaunchedEffect(videoUrl, trackDurationMs) {
        videoPlayer.loadClip(videoUrl, trackDurationMs)
    }

    LaunchedEffect(isPlaying) {
        videoPlayer.setPaused(!isPlaying)
    }

    DisposableEffect(Unit) {
        onDispose { videoPlayer.release() }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "bgGradient")
    val topColor by infiniteTransition.animateColor(
        initialValue = Color(0xFF132A3E),
        targetValue = Color(0xFF28183E),
        animationSpec = infiniteRepeatable(tween(7000), RepeatMode.Reverse),
        label = "topColor"
    )
    val bottomColor by infiniteTransition.animateColor(
        initialValue = Color(0xFF070910),
        targetValue = Color(0xFF101F2E),
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Reverse),
        label = "bottomColor"
    )

    Box(modifier = modifier.fillMaxSize()) {
        if (!videoUrl.isNullOrBlank()) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player = videoPlayer.player
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            // Scrim for crisp readability of Liquid Glass controls
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.55f),
                                Color.Black.copy(alpha = 0.28f),
                                Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(topColor, Color(0xFF0A0D18), bottomColor)
                        )
                    )
            )
        }
    }
}
