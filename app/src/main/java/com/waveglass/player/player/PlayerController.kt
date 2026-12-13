package com.waveglass.player.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.waveglass.player.data.local.TrackDao
import com.waveglass.player.data.local.TrackEntity
import com.waveglass.player.data.model.Track
import com.waveglass.player.data.model.TrackSource
import com.waveglass.player.data.model.WaveSettings
import com.waveglass.player.data.wave.MyWaveEngine
import com.waveglass.player.data.youtube.InnerTubeClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class PlayerController(
    private val context: Context,
    private val innerTubeClient: InnerTubeClient,
    private val trackDao: TrackDao,
    private val myWaveEngine: MyWaveEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var mediaController: MediaController? = null
    private var pendingPlayback: Pair<Track, Uri>? = null
    private var hasRetriedCurrent: Boolean = false
    private var progressJob: Job? = null
    private var prefetchJob: Job? = null

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    val queue: StateFlow<List<Track>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    private val _currentVideoUrl = MutableStateFlow<String?>(null)
    val currentVideoUrl: StateFlow<String?> = _currentVideoUrl.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _isWaveMode = MutableStateFlow(false)
    val isWaveMode: StateFlow<Boolean> = _isWaveMode.asStateFlow()

    private val _waveSettings = MutableStateFlow(WaveSettings())
    val waveSettings: StateFlow<WaveSettings> = _waveSettings.asStateFlow()

    private val _isLoadingStream = MutableStateFlow(false)
    val isLoadingStream: StateFlow<Boolean> = _isLoadingStream.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun clearError() { _errorMessage.value = null }

    init {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        future.addListener({
            mediaController = future.get().apply {
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _isPlaying.value = isPlaying
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val track = _currentTrack.value
                        val videoId = track?.youtubeVideoId
                        if (track != null && videoId != null && !hasRetriedCurrent) {
                            hasRetriedCurrent = true
                            retryWithFallback(track, videoId)
                        } else {
                            _errorMessage.value = "Ошибка плеера: ${error.errorCodeName} (${error.cause?.message ?: error.message})"
                            _isLoadingStream.value = false
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) {
                            recordTrackCompletion()
                            playNext(fromUserSkip = false)
                        }
                    }
                })
            }
            pendingPlayback?.let { (t, u) ->
                pendingPlayback = null
                startExoPlayback(t, u)
            }
            startProgressTicker()
        }, ContextCompat.getMainExecutor(context))
    }

    fun updateWaveSettings(settings: WaveSettings) {
        _waveSettings.value = settings
    }

    fun startMyWave(settings: WaveSettings = _waveSettings.value) {
        _waveSettings.value = settings
        _isWaveMode.value = true
        scope.launch {
            _isLoadingStream.value = true
            val waveTracks = myWaveEngine.generateWaveQueue(settings, _currentTrack.value)
            if (waveTracks.isNotEmpty()) {
                playQueue(waveTracks, startIndex = 0, waveMode = true)
            } else {
                _isLoadingStream.value = false
                _errorMessage.value = "Не удалось загрузить треки для Волны. Проверьте интернет или добавьте локальные файлы."
            }
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0, waveMode: Boolean = false) {
        if (tracks.isEmpty()) return
        _isWaveMode.value = waveMode
        _queue.value = tracks
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        _currentIndex.value = safeIndex
        loadAndPlayTrack(tracks[safeIndex])
    }

    fun playSingle(track: Track) {
        playQueue(listOf(track), 0, waveMode = false)
    }

    fun togglePlayPause() {
        val mc = mediaController ?: return
        if (mc.isPlaying) mc.pause() else mc.play()
    }

    fun seekTo(ms: Long) {
        mediaController?.seekTo(ms)
        _positionMs.value = ms
    }

    fun playNext(fromUserSkip: Boolean = true) {
        val list = _queue.value
        if (list.isEmpty()) return
        if (fromUserSkip && _positionMs.value < 15_000L) {
            recordEarlySkip()
        }

        val nextIdx = _currentIndex.value + 1
        if (nextIdx < list.size) {
            _currentIndex.value = nextIdx
            loadAndPlayTrack(list[nextIdx])
            // Replenish wave queue when 3 tracks remain
            if (_isWaveMode.value && list.size - nextIdx <= 3) {
                replenishWave()
            }
        } else if (_isWaveMode.value) {
            startMyWave(_waveSettings.value)
        }
    }

    fun playPrevious() {
        val list = _queue.value
        if (list.isEmpty()) return
        if (_positionMs.value > 4_000L) {
            seekTo(0L)
            return
        }
        val prevIdx = (_currentIndex.value - 1).coerceAtLeast(0)
        _currentIndex.value = prevIdx
        loadAndPlayTrack(list[prevIdx])
    }

    fun toggleLikeCurrent() {
        val track = _currentTrack.value ?: return
        val newLiked = !track.isLiked
        val updated = track.copy(isLiked = newLiked)
        _currentTrack.value = updated
        _queue.value = _queue.value.map { if (it.id == updated.id) updated else it }
        scope.launch(Dispatchers.IO) {
            val existing = trackDao.getTrackById(updated.id)
            if (existing == null) {
                trackDao.upsert(TrackEntity.fromDomain(updated))
            } else {
                trackDao.setLiked(updated.id, newLiked)
            }
        }
    }

    private fun loadAndPlayTrack(track: Track) {
        hasRetriedCurrent = false
        scope.launch {
            _isLoadingStream.value = true
            val dbTrack = kotlinx.coroutines.withContext(Dispatchers.IO) {
                trackDao.getTrackById(track.id)?.toDomain()
            }
            val mergedTrack = dbTrack?.let {
                track.copy(
                    isLiked = it.isLiked,
                    isDownloaded = it.isDownloaded,
                    localAudioPath = it.localAudioPath,
                    localVideoClipPath = it.localVideoClipPath
                )
            } ?: track

            _currentTrack.value = mergedTrack
            _currentVideoUrl.value = null

            // Save to history
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                if (trackDao.getTrackById(mergedTrack.id) == null) {
                    trackDao.upsert(TrackEntity.fromDomain(mergedTrack).copy(lastPlayedAt = System.currentTimeMillis()))
                }
            }

            // 1. Check offline downloaded file first
            val offlineAudio = mergedTrack.localAudioPath?.takeIf { File(it).exists() }
            if (offlineAudio != null) {
                _currentVideoUrl.value = mergedTrack.localVideoClipPath?.takeIf { File(it).exists() }
                startExoPlayback(mergedTrack, Uri.fromFile(File(offlineAudio)))
                prefetchNextTracks()
                _isLoadingStream.value = false
                return@launch
            }

            // 2. Check local device track
            if (mergedTrack.source == TrackSource.LOCAL && mergedTrack.localUri != null) {
                startExoPlayback(mergedTrack, Uri.parse(mergedTrack.localUri))
                prefetchNextTracks()
                _isLoadingStream.value = false
                return@launch
            }

            // 3. Resolve YouTube Music audio + video-only streams
            val videoId = mergedTrack.youtubeVideoId
            if (videoId != null) {
                val streams = innerTubeClient.getStreamUrls(videoId)
                if (streams != null) {
                    _currentVideoUrl.value = streams.videoOnlyUrl
                    val withDuration = if (streams.durationMs > 0) mergedTrack.copy(durationMs = streams.durationMs) else mergedTrack
                    _currentTrack.value = withDuration
                    startExoPlayback(withDuration, Uri.parse(streams.audioUrl))
                    prefetchNextTracks()
                } else {
                    _errorMessage.value = "Нет аудио для «${mergedTrack.title}»: ${innerTubeClient.lastError ?: "поток недоступен"}"
                }
            }
            _isLoadingStream.value = false
        }
    }

    private fun startExoPlayback(track: Track, uri: Uri) {
        val mc = mediaController
        if (mc == null) {
            pendingPlayback = track to uri
            return
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkUri(track.artworkUrl?.let { Uri.parse(it) })
            .build()

        val item = MediaItem.Builder()
            .setUri(uri)
            .setMediaId(track.id)
            .setMediaMetadata(metadata)
            .build()

        mc.setMediaItem(item)
        mc.prepare()
        mc.play()
    }

    private fun retryWithFallback(track: Track, videoId: String) {
        scope.launch {
            _isLoadingStream.value = true
            val fallback = innerTubeClient.getFallbackStreamUrls(videoId)
            if (fallback != null) {
                _currentVideoUrl.value = fallback.videoOnlyUrl
                startExoPlayback(track, Uri.parse(fallback.audioUrl))
            } else {
                _errorMessage.value = "Поток вернул 403, резервные источники тоже не ответили"
            }
            _isLoadingStream.value = false
        }
    }

    private fun prefetchNextTracks() {
        prefetchJob?.cancel()
        prefetchJob = scope.launch(Dispatchers.IO) {
            val list = _queue.value
            val idx = _currentIndex.value
            for (offset in 1..2) {
                val nextTrack = list.getOrNull(idx + offset) ?: continue
                val vid = nextTrack.youtubeVideoId ?: continue
                if (nextTrack.localAudioPath == null) {
                    innerTubeClient.prefetchStream(vid)
                }
            }
        }
    }

    private fun replenishWave() {
        scope.launch {
            val extra = myWaveEngine.generateWaveQueue(_waveSettings.value, _currentTrack.value)
            val existingIds = _queue.value.map { it.id }.toSet()
            val fresh = extra.filterNot { it.id in existingIds }
            if (fresh.isNotEmpty()) {
                _queue.value = _queue.value + fresh
            }
        }
    }

    private fun recordTrackCompletion() {
        val id = _currentTrack.value?.id ?: return
        scope.launch(Dispatchers.IO) {
            trackDao.recordCompletion(id, System.currentTimeMillis())
        }
    }

    private fun recordEarlySkip() {
        val id = _currentTrack.value?.id ?: return
        scope.launch(Dispatchers.IO) {
            trackDao.recordEarlySkip(id, System.currentTimeMillis())
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                mediaController?.let { mc ->
                    _positionMs.value = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration
                    if (dur > 0L) _durationMs.value = dur
                }
                delay(400L)
            }
        }
    }
}
