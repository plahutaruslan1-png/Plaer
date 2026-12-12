package com.waveglass.player.data.download

import android.content.Context
import com.waveglass.player.data.local.TrackDao
import com.waveglass.player.data.local.TrackEntity
import com.waveglass.player.data.model.Track
import com.waveglass.player.data.youtube.InnerTubeClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

class OfflineDownloadManager(
    private val context: Context,
    private val trackDao: TrackDao,
    private val innerTubeClient: InnerTubeClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient()

    private val _progressMap = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progressMap: StateFlow<Map<String, Float>> = _progressMap.asStateFlow()

    private val offlineDir: File
        get() = File(context.filesDir, "offline_media").apply { mkdirs() }

    fun downloadTrack(track: Track, downloadVideoClip: Boolean = true) {
        val videoId = track.youtubeVideoId ?: return
        if (_progressMap.value.containsKey(track.id)) return

        scope.launch {
            updateProgress(track.id, 0.05f)
            val streams = innerTubeClient.getStreamUrls(videoId)
            if (streams == null) {
                removeProgress(track.id)
                return@launch
            }

            val audioFile = File(offlineDir, "${track.id}_audio.m4a")
            val audioOk = downloadToFile(streams.audioUrl, audioFile) { fraction ->
                val totalWeight = if (downloadVideoClip && streams.videoOnlyUrl != null) 0.7f else 1.0f
                updateProgress(track.id, 0.05f + fraction * totalWeight)
            }

            if (!audioOk) {
                audioFile.delete()
                removeProgress(track.id)
                return@launch
            }

            var videoPath: String? = null
            if (downloadVideoClip && streams.videoOnlyUrl != null) {
                val videoFile = File(offlineDir, "${track.id}_clip.mp4")
                val videoOk = downloadToFile(streams.videoOnlyUrl, videoFile, maxBytes = 8 * 1024 * 1024L) { fraction ->
                    updateProgress(track.id, 0.75f + fraction * 0.25f)
                }
                if (videoOk) {
                    videoPath = videoFile.absolutePath
                } else {
                    videoFile.delete()
                }
            }

            val existing = trackDao.getTrackById(track.id)
            if (existing == null) {
                trackDao.upsert(
                    TrackEntity.fromDomain(
                        track.copy(
                            isDownloaded = true,
                            localAudioPath = audioFile.absolutePath,
                            localVideoClipPath = videoPath
                        )
                    )
                )
            } else {
                trackDao.setDownloadState(track.id, true, audioFile.absolutePath, videoPath)
            }
            removeProgress(track.id)
        }
    }

    fun deleteOffline(track: Track) {
        scope.launch {
            track.localAudioPath?.let { File(it).delete() }
            track.localVideoClipPath?.let { File(it).delete() }
            trackDao.setDownloadState(track.id, false, null, null)
        }
    }

    private fun downloadToFile(
        url: String,
        target: File,
        maxBytes: Long = Long.MAX_VALUE,
        onProgress: (Float) -> Unit
    ): Boolean {
        return runCatching {
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val body = resp.body ?: return false
                val contentLength = minOf(body.contentLength().takeIf { it > 0 } ?: maxBytes, maxBytes)
                body.byteStream().use { input ->
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var totalRead = 0L
                        while (totalRead < maxBytes) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            val toWrite = minOf(read.toLong(), maxBytes - totalRead).toInt()
                            output.write(buffer, 0, toWrite)
                            totalRead += toWrite
                            if (contentLength > 0) {
                                onProgress((totalRead.toFloat() / contentLength).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }
            true
        }.getOrElse { false }
    }

    private fun updateProgress(id: String, value: Float) {
        _progressMap.value = _progressMap.value.toMutableMap().apply { put(id, value) }
    }

    private fun removeProgress(id: String) {
        _progressMap.value = _progressMap.value.toMutableMap().apply { remove(id) }
    }
}
