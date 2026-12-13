package com.waveglass.player.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.waveglass.player.R
import com.waveglass.player.player.VideoBackgroundPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

private val FALLBACK_DRAWABLES = listOf(
    R.drawable.cover_placeholder_1,
    R.drawable.cover_placeholder_2,
    R.drawable.cover_placeholder_3,
    R.drawable.cover_placeholder_4
)

data class CoverPalette(
    val top: Color = Color(0xFF132A3E),
    val middle: Color = Color(0xFF191536),
    val bottom: Color = Color(0xFF070910)
)

@OptIn(UnstableApi::class)
@Composable
fun VideoOrGradientBackground(
    trackId: String,
    artworkUrl: String?,
    videoUrl: String?,
    audioPositionMs: Long,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val videoPlayer = remember { VideoBackgroundPlayer(context) }
    var palette by remember { mutableStateOf(CoverPalette()) }

    LaunchedEffect(trackId, artworkUrl) {
        palette = extractCoverPalette(context, trackId, artworkUrl)
    }

    LaunchedEffect(videoUrl) {
        videoPlayer.loadFullVideo(videoUrl, audioPositionMs)
    }

    LaunchedEffect(audioPositionMs) {
        videoPlayer.syncToAudioPosition(audioPositionMs)
    }

    LaunchedEffect(isPlaying) {
        videoPlayer.setPaused(!isPlaying)
    }

    DisposableEffect(Unit) {
        onDispose { videoPlayer.release() }
    }

    val animTop by animateColorAsState(palette.top, tween(800), label = "top")
    val animMid by animateColorAsState(palette.middle, tween(800), label = "mid")
    val animBottom by animateColorAsState(palette.bottom, tween(800), label = "bottom")

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to animTop,
                    0.48f to animMid,
                    1.0f to animBottom
                )
            )
    ) {
        if (!videoUrl.isNullOrBlank()) {
            // Render video in upper 64% of screen so 16:9 clips aren't overly cropped,
            // then melt bottom edge into the cover-matched dynamic gradient
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.64f)
                    .align(Alignment.TopCenter)
            ) {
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

                // Dynamic gradient mask hiding top edge lightly and fading bottom edge seamlessly
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to animTop.copy(alpha = 0.65f),
                                0.22f to Color.Transparent,
                                0.65f to animMid.copy(alpha = 0.35f),
                                1.0f to animMid
                            )
                        )
                )
            }
        }
    }
}

private suspend fun extractCoverPalette(
    context: Context,
    trackId: String,
    artworkUrl: String?
): CoverPalette = withContext(Dispatchers.IO) {
    val fallbackRes = FALLBACK_DRAWABLES[abs(trackId.hashCode()) % FALLBACK_DRAWABLES.size]
    val bitmap: Bitmap? = runCatching {
        if (!artworkUrl.isNullOrBlank()) {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(artworkUrl)
                .allowHardware(false)
                .size(64)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                result.drawable.toBitmap(16, 16, Bitmap.Config.ARGB_8888)
            } else null
        } else null
    }.getOrNull() ?: runCatching {
        ContextCompat.getDrawable(context, fallbackRes)?.toBitmap(16, 16, Bitmap.Config.ARGB_8888)
    }.getOrNull()

    if (bitmap == null) return@withContext CoverPalette()

    val topPixel = Color(bitmap.getPixel(8, 3))
    val midPixel = Color(bitmap.getPixel(8, 8))
    val botPixel = Color(bitmap.getPixel(8, 13))

    // Blend slightly toward deep dark so white text & Liquid Glass stay crisp
    val darkAnchor = Color(0xFF070910)
    CoverPalette(
        top = lerp(topPixel, darkAnchor, 0.38f),
        middle = lerp(midPixel, darkAnchor, 0.48f),
        bottom = lerp(botPixel, darkAnchor, 0.78f)
    )
}
