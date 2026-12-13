package com.waveglass.player

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.waveglass.player.data.model.Track
import com.waveglass.player.ui.components.AmbientLiquidBackdrop
import com.waveglass.player.ui.components.MiniPlayerPill
import com.waveglass.player.ui.screens.EqualizerScreen
import com.waveglass.player.ui.screens.LibraryScreen
import com.waveglass.player.ui.screens.NowPlayingScreen
import com.waveglass.player.ui.screens.SearchScreen
import com.waveglass.player.ui.screens.WaveHomeScreen
import com.waveglass.player.ui.theme.DeepSpaceBg
import com.waveglass.player.ui.theme.GlassCyan
import com.waveglass.player.ui.theme.WaveGlassTheme
import com.waveglass.player.ui.theme.liquidGlass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemNavBar()
        setContent {
            WaveGlassTheme {
                WaveGlassRoot()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemNavBar()
    }

    private fun hideSystemNavBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.navigationBars())
    }
}

@Composable
fun WaveGlassRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as WaveGlassApp
    val scope = rememberCoroutineScope()
    val rootHazeState = remember { HazeState() }

    val currentTrack by app.playerController.currentTrack.collectAsState()
    val currentVideoUrl by app.playerController.currentVideoUrl.collectAsState()
    val isPlaying by app.playerController.isPlaying.collectAsState()
    val positionMs by app.playerController.positionMs.collectAsState()
    val durationMs by app.playerController.durationMs.collectAsState()
    val isWaveMode by app.playerController.isWaveMode.collectAsState()
    val isLoadingStream by app.playerController.isLoadingStream.collectAsState()
    val errorMessage by app.playerController.errorMessage.collectAsState()
    val waveSettings by app.playerController.waveSettings.collectAsState()
    val eqProfile by app.equalizerEngine.profile.collectAsState()
    val downloadProgress by app.downloadManager.progressMap.collectAsState()

    val recentEntities by app.database.trackDao().observeRecentTracks().collectAsState(initial = emptyList())
    val downloadedEntities by app.database.trackDao().observeDownloadedTracks().collectAsState(initial = emptyList())
    val likedEntities by app.database.trackDao().observeLikedTracks().collectAsState(initial = emptyList())

    var localTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<Track>>(emptyList()) }

    var selectedNavTab by remember { mutableIntStateOf(0) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        scope.launch { localTracks = app.localMediaScanner.scanAudioFiles() }
    }

    LaunchedEffect(Unit) {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        } else {
            localTracks = app.localMediaScanner.scanAudioFiles()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Live animated Liquid Glass backdrop (sibling layer for Haze)
        AmbientLiquidBackdrop(
            modifier = Modifier
                .fillMaxSize()
                .haze(state = rootHazeState)
        )

        Box(modifier = Modifier.fillMaxSize()) {
            when (selectedNavTab) {
                0 -> WaveHomeScreen(
                    waveSettings = waveSettings,
                    isWaveMode = isWaveMode,
                    isLoadingStream = isLoadingStream,
                    offlineCount = downloadedEntities.size,
                    localCount = localTracks.size,
                    recentTracks = remember(recentEntities) { recentEntities.map { it.toDomain() } },
                    currentTrackId = currentTrack?.id,
                    downloadProgress = downloadProgress,
                    hazeState = rootHazeState,
                    onUpdateSettings = { app.playerController.updateWaveSettings(it) },
                    onStartWave = {
                        app.playerController.startMyWave()
                        showNowPlaying = true
                    },
                    onPlayTrack = { track ->
                        app.playerController.playSingle(track)
                        showNowPlaying = true
                    },
                    onDownloadTrack = { app.downloadManager.downloadTrack(it) },
                    onOpenEqualizer = { showEqualizer = true }
                )

                1 -> SearchScreen(
                    query = searchQuery,
                    isSearching = isSearching,
                    results = searchResults,
                    currentTrackId = currentTrack?.id,
                    downloadProgress = downloadProgress,
                    hazeState = rootHazeState,
                    onQueryChange = { searchQuery = it },
                    onSearchSubmit = {
                        if (searchQuery.isNotBlank()) {
                            scope.launch {
                                isSearching = true
                                val localMatches = localTracks.filter {
                                    it.title.contains(searchQuery, ignoreCase = true) ||
                                        it.artist.contains(searchQuery, ignoreCase = true)
                                }
                                val ytMatches = app.innerTubeClient.searchSongs(searchQuery)
                                searchResults = localMatches + ytMatches
                                isSearching = false
                            }
                        }
                    },
                    onPlayTrack = { track, list ->
                        app.playerController.playQueue(list, list.indexOf(track).coerceAtLeast(0))
                        showNowPlaying = true
                    },
                    onDownloadTrack = { app.downloadManager.downloadTrack(it) }
                )

                2 -> LibraryScreen(
                    downloadedTracks = remember(downloadedEntities) { downloadedEntities.map { it.toDomain() } },
                    localTracks = localTracks,
                    likedTracks = remember(likedEntities) { likedEntities.map { it.toDomain() } },
                    currentTrackId = currentTrack?.id,
                    downloadProgress = downloadProgress,
                    hazeState = rootHazeState,
                    onPlayTrack = { track, list ->
                        app.playerController.playQueue(list, list.indexOf(track).coerceAtLeast(0))
                        showNowPlaying = true
                    },
                    onDownloadTrack = { app.downloadManager.downloadTrack(it) },
                    onRescanLocal = {
                        scope.launch { localTracks = app.localMediaScanner.scanAudioFiles() }
                    }
                )
            }
        }

        // Floating MiniPlayer Pill + Liquid Glass Bottom Navigation (auto-hides in NowPlaying / Equalizer)
        AnimatedVisibility(
            visible = !showNowPlaying && !showEqualizer,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            currentTrack?.let { track ->
                val frac = if (durationMs > 0L) positionMs.toFloat() / durationMs.toFloat() else 0f
                MiniPlayerPill(
                    track = track,
                    isPlaying = isPlaying,
                    progressFraction = frac,
                    hazeState = rootHazeState,
                    onOpenPlayer = { showNowPlaying = true },
                    onTogglePlay = { app.playerController.togglePlayPause() },
                    onNext = { app.playerController.playNext() }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(hazeState = rootHazeState, shape = RoundedCornerShape(28.dp), tintAlpha = 0.22f)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                val navItems = listOf(
                    Triple(0, "Волна", Icons.Rounded.AutoAwesome),
                    Triple(1, "Поиск", Icons.Rounded.Search),
                    Triple(2, "Медиатека", Icons.Rounded.LibraryMusic)
                )
                navItems.forEach { (idx, label, icon) ->
                    val selected = selectedNavTab == idx
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) GlassCyan.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { selectedNavTab = idx }
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) GlassCyan else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) GlassCyan else Color.White.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }
        }

        // Fullscreen NowPlaying Modal
        AnimatedVisibility(
            visible = showNowPlaying && currentTrack != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            currentTrack?.let { track ->
                NowPlayingScreen(
                    track = track,
                    videoUrl = currentVideoUrl,
                    isPlaying = isPlaying,
                    isWaveMode = isWaveMode,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    downloadProgress = downloadProgress[track.id],
                    onClose = { showNowPlaying = false },
                    onTogglePlay = { app.playerController.togglePlayPause() },
                    onNext = { app.playerController.playNext() },
                    onPrevious = { app.playerController.playPrevious() },
                    onSeek = { app.playerController.seekTo(it) },
                    onToggleLike = { app.playerController.toggleLikeCurrent() },
                    onDownload = { app.downloadManager.downloadTrack(track) },
                    onOpenEqualizer = { showEqualizer = true }
                )
            }
        }

        // Fullscreen Equalizer Modal
        AnimatedVisibility(
            visible = showEqualizer,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            EqualizerScreen(
                profile = eqProfile,
                onSelectPreset = { app.equalizerEngine.updateProfile(it) },
                onBandChange = { idx, db -> app.equalizerEngine.updateBand(idx, db) },
                onUpdateProfile = { app.equalizerEngine.updateProfile(it) },
                onClose = { showEqualizer = false }
            )
        }

        // Topmost status / error banner (always visible even over NowPlayingScreen)
        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp)
                    .liquidGlass(hazeState = null, shape = RoundedCornerShape(18.dp), tintAlpha = 0.85f)
                    .clickable { app.playerController.clearError() }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = errorMessage ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFB7185)
                )
            }
        }
    }
}
