package com.waveglass.player.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.waveglass.player.data.model.Track
import com.waveglass.player.data.model.TrackSource

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val source: String,
    val youtubeVideoId: String?,
    val localUri: String?,
    val isLiked: Boolean = false,
    val isDownloaded: Boolean = false,
    val localAudioPath: String? = null,
    val localVideoClipPath: String? = null,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val preferenceScore: Float = 0f,
    val lastPlayedAt: Long = 0L
) {
    fun toDomain(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        artworkUrl = artworkUrl,
        source = TrackSource.valueOf(source),
        youtubeVideoId = youtubeVideoId,
        localUri = localUri,
        isLiked = isLiked,
        isDownloaded = isDownloaded,
        localAudioPath = localAudioPath,
        localVideoClipPath = localVideoClipPath,
        hasVideoClip = youtubeVideoId != null
    )

    companion object {
        fun fromDomain(track: Track): TrackEntity = TrackEntity(
            id = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs,
            artworkUrl = track.artworkUrl,
            source = track.source.name,
            youtubeVideoId = track.youtubeVideoId,
            localUri = track.localUri,
            isLiked = track.isLiked,
            isDownloaded = track.isDownloaded,
            localAudioPath = track.localAudioPath,
            localVideoClipPath = track.localVideoClipPath
        )
    }
}
