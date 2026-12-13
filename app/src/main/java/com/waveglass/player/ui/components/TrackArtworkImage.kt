package com.waveglass.player.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.waveglass.player.R
import kotlin.math.abs

private val PLACEHOLDERS = listOf(
    R.drawable.cover_placeholder_1,
    R.drawable.cover_placeholder_2,
    R.drawable.cover_placeholder_3,
    R.drawable.cover_placeholder_4
)

@Composable
fun TrackArtworkImage(
    trackId: String,
    artworkUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val fallbackRes = remember(trackId) {
        PLACEHOLDERS[abs(trackId.hashCode()) % PLACEHOLDERS.size]
    }
    val fallbackPainter = painterResource(id = fallbackRes)

    AsyncImage(
        model = artworkUrl,
        contentDescription = contentDescription,
        placeholder = fallbackPainter,
        error = fallbackPainter,
        fallback = fallbackPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}
