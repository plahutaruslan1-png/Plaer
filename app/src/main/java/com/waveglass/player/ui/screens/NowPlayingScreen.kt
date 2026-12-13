package com.waveglass.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.waveglass.player.data.model.Track
import com.waveglass.player.data.model.TrackSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import com.waveglass.player.ui.components.TrackArtworkImage
import com.waveglass.player.ui.components.VideoOrGradientBackground
import com.waveglass.player.ui.theme.GlassCyan
import com.waveglass.player.ui.theme.GlassRose
import com.waveglass.player.ui.theme.formatDuration
import com.waveglass.player.ui.theme.liquidGlass
import com.waveglass.player.ui.theme.liquidGlassButton
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

@Composable
fun NowPlayingScreen(
    track: Track,
    videoUrl: String?,
    isPlaying: Boolean,
    isWaveMode: Boolean,
    positionMs: Long,
    durationMs: Long,
    downloadProgress: Float?,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleLike: () -> Unit,
    onDownload: () -> Unit,
    onOpenEqualizer: () -> Unit
) {
    val playerHazeState = remember { HazeState() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        // 30-60s looping video clip or dynamic gradient background
        VideoOrGradientBackground(
            trackId = track.id,
            artworkUrl = track.artworkUrl,
            videoUrl = videoUrl,
            trackDurationMs = durationMs,
            isPlaying = isPlaying,
            modifier = Modifier
                .fillMaxSize()
                .haze(state = playerHazeState)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(44.dp)
                        .liquidGlass(hazeState = playerHazeState, shape = CircleShape, tintAlpha = 0.18f)
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Свернуть", tint = Color.White)
                }

                Box(
                    modifier = Modifier
                        .liquidGlass(hazeState = playerHazeState, shape = RoundedCornerShape(18.dp), tintAlpha = 0.16f)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = when {
                            videoUrl != null -> "Видео-фон • 45с"
                            isWaveMode -> "Моя волна"
                            track.source == TrackSource.LOCAL -> "Свой файл"
                            else -> "YouTube Music"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }

                IconButton(
                    onClick = onOpenEqualizer,
                    modifier = Modifier
                        .size(44.dp)
                        .liquidGlass(hazeState = playerHazeState, shape = CircleShape, tintAlpha = 0.18f)
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = "Эквалайзер", tint = GlassCyan)
                }
            }

            // Center artwork (subtle when video plays so video shines through)
            if (videoUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(300.dp)
                        .liquidGlass(hazeState = playerHazeState, shape = RoundedCornerShape(30.dp), tintAlpha = 0.14f),
                    contentAlignment = Alignment.Center
                ) {
                    TrackArtworkImage(
                        trackId = track.id,
                        artworkUrl = track.artworkUrl,
                        contentDescription = track.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(30.dp))
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // Bottom Liquid Glass control deck
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(hazeState = playerHazeState, shape = RoundedCornerShape(32.dp), tintAlpha = 0.20f)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(onClick = onToggleLike) {
                        Icon(
                            imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Лайк",
                            tint = if (track.isLiked) GlassRose else Color.White
                        )
                    }

                    if (track.source == TrackSource.YOUTUBE) {
                        when {
                            downloadProgress != null -> {
                                CircularProgressIndicator(
                                    progress = { downloadProgress },
                                    modifier = Modifier.size(24.dp),
                                    color = GlassCyan,
                                    strokeWidth = 2.5.dp
                                )
                            }
                            track.isDownloaded -> {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Офлайн", tint = GlassCyan)
                            }
                            else -> {
                                IconButton(onClick = onDownload) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Скачать", tint = Color.White)
                                }
                            }
                        }
                    }
                }

                // Seekbar
                val safeDuration = durationMs.coerceAtLeast(1L)
                Column {
                    Slider(
                        value = positionMs.coerceIn(0L, safeDuration).toFloat(),
                        onValueChange = { onSeek(it.toLong()) },
                        valueRange = 0f..safeDuration.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = GlassCyan,
                            activeTrackColor = GlassCyan,
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatDuration(positionMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                        Text(formatDuration(durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                    }
                }

                // Transport buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Назад", tint = Color.White, modifier = Modifier.size(36.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(GlassCyan)
                            .liquidGlassButton(onClick = onTogglePlay),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color(0xFF041414),
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Вперёд", tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                }
            }
        }
    }
}
