package com.waveglass.player.data.wave

import com.waveglass.player.data.local.LocalMediaScanner
import com.waveglass.player.data.local.TrackDao
import com.waveglass.player.data.model.Track
import com.waveglass.player.data.model.WaveMood
import com.waveglass.player.data.model.WaveNovelty
import com.waveglass.player.data.model.WaveSettings
import com.waveglass.player.data.youtube.InnerTubeClient

class MyWaveEngine(
    private val trackDao: TrackDao,
    private val innerTubeClient: InnerTubeClient,
    private val localMediaScanner: LocalMediaScanner
) {
    suspend fun generateWaveQueue(settings: WaveSettings, currentSeed: Track? = null): List<Track> {
        val skippedIds = trackDao.getDislikedOrSkippedIds().toSet()
        val preferred = trackDao.getTopPreferredTracks().map { it.toDomain() }

        val seedVideoId = currentSeed?.youtubeVideoId
            ?: preferred.firstOrNull { it.youtubeVideoId != null }?.youtubeVideoId

        val ytTracks = mutableListOf<Track>()

        if (seedVideoId != null && settings.mood == WaveMood.MIX && settings.novelty != WaveNovelty.DISCOVERY) {
            ytTracks += innerTubeClient.getRadioQueue(seedVideoId)
        }

        if (ytTracks.size < 12) {
            val query = when (settings.novelty) {
                WaveNovelty.FAMILIAR -> preferred.firstOrNull()?.let { "${it.artist} ${settings.mood.queryHint}" }
                    ?: settings.mood.queryHint
                WaveNovelty.DISCOVERY -> "new indie hits ${settings.mood.queryHint}"
                WaveNovelty.BALANCED -> {
                    val artistHint = preferred.randomOrNull()?.artist
                    if (artistHint != null && settings.mood == WaveMood.MIX) "$artistHint mix"
                    else settings.mood.queryHint
                }
            }
            val searched = innerTubeClient.searchSongs(query)
            val firstId = searched.firstOrNull()?.youtubeVideoId
            ytTracks += searched
            if (firstId != null) {
                ytTracks += innerTubeClient.getRadioQueue(firstId)
            }
        }

        val filteredYt = ytTracks
            .distinctBy { it.id }
            .filterNot { it.id in skippedIds }
            .shuffled()

        if (!settings.includeLocalTracks) return filteredYt

        val localTracks = localMediaScanner.scanAudioFiles()
            .filterNot { it.id in skippedIds }
            .shuffled()
            .take(6)

        if (localTracks.isEmpty()) return filteredYt

        // Interleave local tracks every 3 YouTube tracks for a seamless personal wave
        val blended = mutableListOf<Track>()
        var localIdx = 0
        filteredYt.forEachIndexed { index, track ->
            blended.add(track)
            if ((index + 1) % 3 == 0 && localIdx < localTracks.size) {
                blended.add(localTracks[localIdx++])
            }
        }
        while (localIdx < localTracks.size) {
            blended.add(localTracks[localIdx++])
        }
        return blended
    }
}
