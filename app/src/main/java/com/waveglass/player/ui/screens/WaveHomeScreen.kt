package com.waveglass.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.waveglass.player.data.model.Track
import com.waveglass.player.data.model.WaveMood
import com.waveglass.player.data.model.WaveNovelty
import com.waveglass.player.data.model.WaveSettings
import com.waveglass.player.ui.components.WaveBlobCanvas
import com.waveglass.player.ui.theme.GlassCyan
import com.waveglass.player.ui.theme.GlassViolet
import com.waveglass.player.ui.theme.TrackRowItem
import com.waveglass.player.ui.theme.liquidGlass
import com.waveglass.player.ui.theme.liquidGlassButton
import dev.chrisbanes.haze.HazeState

@Composable
fun WaveHomeScreen(
    waveSettings: WaveSettings,
    isWaveMode: Boolean,
    isPlaying: Boolean,
    isLoadingStream: Boolean,
    currentTrackLabel: String?,
    offlineCount: Int,
    localCount: Int,
    recentTracks: List<Track>,
    currentTrackId: String?,
    downloadProgress: Map<String, Float>,
    hazeState: HazeState,
    onUpdateSettings: (WaveSettings) -> Unit,
    onToggleWavePlay: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onOpenEqualizer: () -> Unit,
    onArtistClick: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit
) {
    var showWaveTweaks by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "ДЛЯ ТЕБЯ",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlassCyan.copy(alpha = 0.85f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "WaveGlass",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        onClick = { showWaveTweaks = !showWaveTweaks },
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlass(hazeState = hazeState, shape = CircleShape, tintAlpha = 0.16f)
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = "Настроить волну",
                            tint = if (showWaveTweaks) GlassCyan else Color.White
                        )
                    }
                    IconButton(
                        onClick = onOpenEqualizer,
                        modifier = Modifier
                            .size(44.dp)
                            .liquidGlass(hazeState = hazeState, shape = CircleShape, tintAlpha = 0.16f)
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = "Эквалайзер", tint = GlassCyan)
                    }
                }
            }
        }

        // Yandex Music–style Interactive Mathematical Wave Blob
        item {
            WaveBlobCanvas(
                mood = waveSettings.mood,
                isPlaying = isPlaying,
                isWaveMode = isWaveMode,
                isLoading = isLoadingStream,
                currentTrackLabel = currentTrackLabel,
                onToggleWave = onToggleWavePlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
            )
        }

        // Mood selector pills directly below the blob
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WaveMood.entries.forEach { mood ->
                    val selected = waveSettings.mood == mood
                    Box(
                        modifier = Modifier
                            .liquidGlass(
                                hazeState = hazeState,
                                shape = CircleShape,
                                tintAlpha = if (selected) 0.26f else 0.11f
                            )
                            .liquidGlassButton(onClick = { onUpdateSettings(waveSettings.copy(mood = mood)) })
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = mood.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) GlassCyan else Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Optional expandable Wave tweaks (Novelty + Local mix)
        if (showWaveTweaks) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(24.dp), tintAlpha = 0.15f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Настройка потока",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WaveNovelty.entries.forEach { novelty ->
                            val selected = waveSettings.novelty == novelty
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) GlassViolet.copy(alpha = 0.30f)
                                        else Color.White.copy(alpha = 0.06f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) GlassViolet.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onUpdateSettings(waveSettings.copy(novelty = novelty)) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = novelty.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.74f)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Подмешивать треки с телефона",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Switch(
                            checked = waveSettings.includeLocalTracks,
                            onCheckedChange = {
                                onUpdateSettings(waveSettings.copy(includeLocalTracks = it))
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = GlassCyan)
                        )
                    }
                }
            }
        }

        // Quick Library Glass Stats
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(22.dp), tintAlpha = 0.12f)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = GlassCyan)
                    Column {
                        Text("$offlineCount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("В офлайне", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.68f))
                    }
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(22.dp), tintAlpha = 0.12f)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = GlassViolet)
                    Column {
                        Text("$localCount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Своих треков", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.68f))
                    }
                }
            }
        }

        if (recentTracks.isNotEmpty()) {
            item {
                Text(
                    text = "Недавно играли",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
            items(recentTracks, key = { it.id }) { track ->
                TrackRowItem(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    downloadProgress = downloadProgress[track.id],
                    hazeState = null,
                    onClick = { onPlayTrack(track) },
                    onDownloadClick = { onDownloadTrack(track) },
                    onArtistClick = onArtistClick,
                    onAddToPlaylist = { onAddToPlaylist(track) }
                )
            }
        }
    }
}
