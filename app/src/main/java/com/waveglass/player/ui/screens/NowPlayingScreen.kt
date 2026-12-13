package com.waveglass.player.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.waveglass.player.data.lyrics.LyricsRepository
import com.waveglass.player.data.lyrics.TrackLyrics
import com.waveglass.player.data.model.Track
import com.waveglass.player.data.model.TrackSource
import com.waveglass.player.ui.components.ClickableArtistNames
import com.waveglass.player.ui.components.TrackArtworkImage
import com.waveglass.player.ui.components.VideoOrGradientBackground
import com.waveglass.player.ui.theme.GlassCyan
import com.waveglass.player.ui.theme.GlassRose
import com.waveglass.player.ui.theme.formatDuration
import com.waveglass.player.ui.theme.liquidGlass
import com.waveglass.player.ui.theme.liquidGlassButton
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlin.math.roundToInt

@Composable
fun NowPlayingScreen(
    track: Track,
    videoUrl: String?,
    isPlaying: Boolean,
    isWaveMode: Boolean,
    positionMs: Long,
    durationMs: Long,
    downloadProgress: Float?,
    lyricsRepository: LyricsRepository,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleLike: () -> Unit,
    onDownload: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onArtistClick: (String) -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val playerHazeState = remember { HazeState() }
    val haptics = LocalHapticFeedback.current

    var showLyrics by remember { mutableStateOf(false) }
    var lyrics by remember(track.id) { mutableStateOf<TrackLyrics?>(null) }
    var isLoadingLyrics by remember(track.id) { mutableStateOf(false) }

    var verticalDragY by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = verticalDragY,
        animationSpec = spring(),
        label = "playerDismissDrag"
    )
    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 300f),
        label = "appleArtworkScale"
    )

    LaunchedEffect(track.id, showLyrics) {
        if (showLyrics && lyrics == null && !isLoadingLyrics) {
            isLoadingLyrics = true
            lyrics = lyricsRepository.getLyrics(track.id, track.title, track.artist)
            isLoadingLyrics = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, animatedDragY.roundToInt().coerceAtLeast(0)) }
            .graphicsLayer {
                val progress = (animatedDragY / 750f).coerceIn(0f, 0.14f)
                scaleX = 1f - progress
                scaleY = 1f - progress
                alpha = 1f - progress * 1.4f
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (verticalDragY > 170f) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClose()
                        }
                        verticalDragY = 0f
                    },
                    onDragCancel = { verticalDragY = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (verticalDragY + dragAmount >= 0f) {
                            verticalDragY += dragAmount * 0.7f
                        }
                    }
                )
            }
    ) {
        VideoOrGradientBackground(
            trackId = track.id,
            artworkUrl = track.artworkUrl,
            videoUrl = videoUrl,
            audioPositionMs = positionMs,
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
            // Apple-style top grabber pill
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 4.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.36f))
            )

            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClose()
                    },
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
                            videoUrl != null -> "Клип • Синхронно"
                            isWaveMode -> "Моя волна"
                            track.source == TrackSource.LOCAL -> "Свой файл"
                            else -> "YouTube Music"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showLyrics = !showLyrics
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlass(
                                hazeState = playerHazeState,
                                shape = CircleShape,
                                tintAlpha = if (showLyrics) 0.30f else 0.18f
                            )
                    ) {
                        Icon(
                            Icons.Rounded.Lyrics,
                            contentDescription = "Текст песни",
                            tint = if (showLyrics) GlassCyan else Color.White
                        )
                    }

                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenEqualizer()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlass(hazeState = playerHazeState, shape = CircleShape, tintAlpha = 0.18f)
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = "Эквалайзер", tint = GlassCyan)
                    }
                }
            }

            // Center: Lyrics view OR Swipeable Artwork
            if (showLyrics) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 14.dp)
                        .liquidGlass(hazeState = playerHazeState, shape = RoundedCornerShape(28.dp), tintAlpha = 0.22f)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoadingLyrics -> {
                            CircularProgressIndicator(color = GlassCyan)
                        }
                        lyrics == null || lyrics?.isEmpty == true -> {
                            Text(
                                text = "Текст для этого трека не найден",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                        lyrics!!.syncedLines.isNotEmpty() -> {
                            val synced = lyrics!!.syncedLines
                            val listState = rememberLazyListState()
                            val activeIndex = remember(positionMs, synced) {
                                synced.indexOfLast { it.timeMs <= positionMs + 300L }
                            }
                            LaunchedEffect(activeIndex) {
                                if (activeIndex >= 0) {
                                    listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
                                }
                            }
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(synced) { idx, line ->
                                    val isActive = idx == activeIndex
                                    Text(
                                        text = line.text,
                                        style = if (isActive) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isActive) Color.White else Color.White.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSeek(line.timeMs)
                                            }
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        else -> {
                            val plain = lyrics!!.plainLines
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(plain) { _, line ->
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                var swipeX by remember(track.id) { mutableFloatStateOf(0f) }
                val gestureModifier = Modifier.pointerInput(track.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (swipeX < -100f) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onNext()
                            } else if (swipeX > 100f) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPrevious()
                            }
                            swipeX = 0f
                        },
                        onDragCancel = { swipeX = 0f },
                        onHorizontalDrag = { _, dragAmount -> swipeX += dragAmount }
                    )
                }

                if (videoUrl.isNullOrBlank()) {
                    AnimatedContent(
                        targetState = track.id,
                        transitionSpec = {
                            (slideInHorizontally { it / 3 } + fadeIn()).togetherWith(
                                slideOutHorizontally { -it / 3 } + fadeOut()
                            )
                        },
                        label = "artworkSlide"
                    ) { _ ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .height(300.dp)
                                .graphicsLayer {
                                    scaleX = artworkScale
                                    scaleY = artworkScale
                                }
                                .then(gestureModifier)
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
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .then(gestureModifier)
                    )
                }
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
                        ClickableArtistNames(
                            rawArtist = track.artist,
                            onArtistClick = onArtistClick,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    IconButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddToPlaylist()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistAdd,
                            contentDescription = "В плейлист",
                            tint = Color.White
                        )
                    }

                    IconButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleLike()
                    }) {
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
                                IconButton(onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDownload()
                                }) {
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
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPrevious()
                        },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Назад", tint = Color.White, modifier = Modifier.size(36.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(GlassCyan)
                            .liquidGlassButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onTogglePlay()
                                },
                                haptic = false
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color(0xFF041414),
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNext()
                        },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Вперёд", tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                }
            }
        }
    }
}
