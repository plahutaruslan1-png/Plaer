package com.waveglass.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.waveglass.player.data.model.Track
import com.waveglass.player.data.model.WaveMood
import com.waveglass.player.data.model.WaveNovelty
import com.waveglass.player.data.model.WaveSettings
import com.waveglass.player.ui.theme.GlassCyan
import com.waveglass.player.ui.theme.GlassViolet
import com.waveglass.player.ui.theme.TrackRowItem
import com.waveglass.player.ui.theme.liquidGlass
import dev.chrisbanes.haze.HazeState

@Composable
fun WaveHomeScreen(
    waveSettings: WaveSettings,
    isWaveMode: Boolean,
    recentTracks: List<Track>,
    currentTrackId: String?,
    downloadProgress: Map<String, Float>,
    hazeState: HazeState,
    onUpdateSettings: (WaveSettings) -> Unit,
    onStartWave: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onOpenEqualizer: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 160.dp),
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
                        text = "WaveGlass",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "YouTube база + твои треки",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f)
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

        item {
            // Hero "Моя Волна" Liquid Glass card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(28.dp), tintAlpha = 0.16f)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                GlassCyan.copy(alpha = 0.18f),
                                GlassViolet.copy(alpha = 0.22f)
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = GlassCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Моя волна",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = if (isWaveMode) "Поток подстраивается под твой вкус" else "Бесконечный персональный микс",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(GlassCyan)
                                .clickable(onClick = onStartWave),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "Запустить волну",
                                tint = Color(0xFF041414),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    // Mood chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WaveMood.entries.forEach { mood ->
                            val selected = waveSettings.mood == mood
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (selected) GlassCyan.copy(alpha = 0.28f)
                                        else Color.White.copy(alpha = 0.08f)
                                    )
                                    .clickable { onUpdateSettings(waveSettings.copy(mood = mood)) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = mood.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) GlassCyan else Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    // Novelty chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WaveNovelty.entries.forEach { novelty ->
                            val selected = waveSettings.novelty == novelty
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) GlassViolet.copy(alpha = 0.30f)
                                        else Color.White.copy(alpha = 0.06f)
                                    )
                                    .clickable { onUpdateSettings(waveSettings.copy(novelty = novelty)) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = novelty.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.72f)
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
                            text = "Подмешивать мои треки с телефона",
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

        if (recentTracks.isNotEmpty()) {
            item {
                Text(
                    text = "Недавние",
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
                    hazeState = hazeState,
                    onClick = { onPlayTrack(track) },
                    onDownloadClick = { onDownloadTrack(track) }
                )
            }
        }
    }
}
