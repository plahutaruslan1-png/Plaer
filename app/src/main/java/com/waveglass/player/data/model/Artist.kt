package com.waveglass.player.data.model

data class ArtistSummary(
    val browseId: String,
    val name: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null
)

data class AlbumSummary(
    val browseId: String,
    val title: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null
)

data class ArtistProfile(
    val browseId: String,
    val name: String,
    val subtitle: String = "",
    val description: String? = null,
    val thumbnailUrl: String? = null,
    val topTracks: List<Track> = emptyList(),
    val albums: List<AlbumSummary> = emptyList()
)
