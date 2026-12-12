package com.waveglass.player.data.model

enum class TrackSource {
    YOUTUBE,
    LOCAL
}

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val source: TrackSource = TrackSource.YOUTUBE,
    val youtubeVideoId: String? = null,
    val localUri: String? = null,
    val isLiked: Boolean = false,
    val isDownloaded: Boolean = false,
    val localAudioPath: String? = null,
    val localVideoClipPath: String? = null,
    val hasVideoClip: Boolean = false
)
