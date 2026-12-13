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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waveglass.player.data.local.PlaylistWithTracks
import com.waveglass.player.data.model.Track
import com.waveglass.player.ui.components.TrackArtworkImage
import com.waveglass.player.ui.theme.GlassCyan
import com.waveglass.player.ui.theme.GlassRose
import com.waveglass.player.ui.theme.TrackRowItem
import com.waveglass.player.ui.theme.liquidGlass
import com.waveglass.player.ui.theme.liquidGlassButton
import dev.chrisbanes.haze.HazeState

@Composable
fun LibraryScreen(
    downloadedTracks: List<Track>,
    localTracks: List<Track>,
    likedTracks: List<Track>,
    playlists: List<PlaylistWithTracks>,
    currentTrackId: String?,
    downloadProgress: Map<String, Float>,
    hazeState: HazeState,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onRescanLocal: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, String) -> Unit,
    onArtistClick: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var openedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreateRow by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val tabs = listOf(
        "Офлайн (${downloadedTracks.size})",
        "Свои (${localTracks.size})",
        "Лайки (${likedTracks.size})",
        "Плейлисты (${playlists.size})"
    )

    val openedPlaylist = remember(playlists, openedPlaylistId) {
        playlists.firstOrNull { it.playlist.id == openedPlaylistId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 52.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Медиатека",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            when (selectedTab) {
                1 -> Text(
                    text = "Обновить",
                    color = GlassCyan,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRescanLocal()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                3 -> if (openedPlaylist == null) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassCyan.copy(alpha = 0.2f))
                            .liquidGlassButton(onClick = { showCreateRow = !showCreateRow })
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = GlassCyan, modifier = Modifier.size(16.dp))
                        Text("Новый", color = GlassCyan, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(hazeState = hazeState, shape = CircleShape, tintAlpha = 0.12f)
                .horizontalScroll(rememberScrollState())
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, title ->
                val selected = selectedTab == index
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) GlassCyan.copy(alpha = 0.24f) else Color.Transparent)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedTab = index
                            openedPlaylistId = null
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) GlassCyan else Color.White.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
            }
        }

        if (selectedTab == 3) {
            if (showCreateRow && openedPlaylist == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = { Text("Название плейлиста", color = Color.White.copy(alpha = 0.5f)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = GlassCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.22f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(GlassCyan)
                            .liquidGlassButton(
                                onClick = {
                                    val name = newPlaylistName.trim()
                                    if (name.isNotEmpty()) {
                                        onCreatePlaylist(name)
                                        newPlaylistName = ""
                                        showCreateRow = false
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Создать", tint = Color(0xFF041414))
                    }
                }
            }

            if (openedPlaylist != null) {
                val tracks = remember(openedPlaylist) { openedPlaylist.tracks.map { it.toDomain() } }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .liquidGlassButton(onClick = { openedPlaylistId = null })
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Color.White, modifier = Modifier.size(18.dp))
                        Text(openedPlaylist.playlist.name, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    if (tracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(GlassCyan)
                                .liquidGlassButton(onClick = { onPlayTrack(tracks.first(), tracks) })
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF041414), modifier = Modifier.size(18.dp))
                            Text("Играть", color = Color(0xFF041414), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(tracks, key = { it.id }) { track ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                TrackRowItem(
                                    track = track,
                                    isCurrent = track.id == currentTrackId,
                                    downloadProgress = downloadProgress[track.id],
                                    hazeState = hazeState,
                                    onClick = { onPlayTrack(track, tracks) },
                                    onDownloadClick = { onDownloadTrack(track) },
                                    onArtistClick = onArtistClick
                                )
                            }
                            IconButton(onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRemoveFromPlaylist(openedPlaylist.playlist.id, track.id)
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Убрать", tint = GlassRose.copy(alpha = 0.85f))
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(playlists, key = { it.playlist.id }) { item ->
                        val firstTrack = item.tracks.firstOrNull()?.toDomain()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(hazeState = null, shape = RoundedCornerShape(22.dp), tintAlpha = 0.10f)
                                .liquidGlassButton(onClick = { openedPlaylistId = item.playlist.id })
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (firstTrack != null) {
                                    TrackArtworkImage(
                                        trackId = firstTrack.id,
                                        artworkUrl = firstTrack.artworkUrl,
                                        contentDescription = item.playlist.name,
                                        modifier = Modifier.matchParentSize()
                                    )
                                } else {
                                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = GlassCyan)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.playlist.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.tracks.size} треков",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }
                            IconButton(onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDeletePlaylist(item.playlist.id)
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить плейлист", tint = GlassRose.copy(alpha = 0.8f))
                            }
                        }
                    }
                }
            }
        } else {
            val displayed = when (selectedTab) {
                0 -> downloadedTracks
                1 -> localTracks
                else -> likedTracks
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
                        onDownloadClick = { onDownloadTrack(track) },
                        onArtistClick = onArtistClick,
                        onAddToPlaylist = { onAddToPlaylist(track) }
                    )
                }
            }
        }
    }
}
