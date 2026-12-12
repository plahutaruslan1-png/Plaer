package com.waveglass.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.waveglass.player.data.model.Track
import com.waveglass.player.ui.theme.GlassCyan
import com.waveglass.player.ui.theme.TrackRowItem
import com.waveglass.player.ui.theme.liquidGlass
import dev.chrisbanes.haze.HazeState

@Composable
fun LibraryScreen(
    downloadedTracks: List<Track>,
    localTracks: List<Track>,
    likedTracks: List<Track>,
    currentTrackId: String?,
    downloadProgress: Map<String, Float>,
    hazeState: HazeState,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onRescanLocal: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Офлайн (${downloadedTracks.size})",
        "Свои (${localTracks.size})",
        "Лайки (${likedTracks.size})"
    )

    val displayed = when (selectedTab) {
        0 -> downloadedTracks
        1 -> localTracks
        else -> likedTracks
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 52.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Медиатека",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            if (selectedTab == 1) {
                Text(
                    text = "Обновить",
                    color = GlassCyan,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onRescanLocal)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(hazeState = hazeState, shape = RoundedCornerShape(18.dp), tintAlpha = 0.12f)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, title ->
                val selected = selectedTab == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) GlassCyan.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { selectedTab = index }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) GlassCyan else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(displayed, key = { it.id }) { track ->
                TrackRowItem(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    downloadProgress = downloadProgress[track.id],
                    hazeState = hazeState,
                    onClick = { onPlayTrack(track, displayed) },
                    onDownloadClick = { onDownloadTrack(track) }
                )
            }
        }
    }
}
