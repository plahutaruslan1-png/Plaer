package com.waveglass.player.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.waveglass.player.ui.components.ClickableArtistNames
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.waveglass.player.data.model.Track
import com.waveglass.player.data.model.TrackSource
import com.waveglass.player.ui.components.TrackArtworkImage
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import kotlin.math.cos
import kotlin.math.sin

fun Modifier.liquidGlass(
    hazeState: HazeState?,
    shape: Shape = RoundedCornerShape(26.dp),
    tintAlpha: Float = 0.13f,
    blurRadius: Dp = 30.dp,
    borderWidth: Dp = 1.dp
): Modifier = composed {
    val shimmer = if (hazeState != null) {
        val transition = rememberInfiniteTransition(label = "appleGlassSpecular")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Restart),
            label = "specularAngle"
        )
        angle
    } else 0.78f

    // Apple-style refractive rim: crisp top-left white catchlight + soft bottom-right cyan/violet bounce
    val specularBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.72f),
            Color.White.copy(alpha = 0.14f),
            GlassCyan.copy(alpha = 0.28f),
            GlassViolet.copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.36f)
        ),
        start = Offset(220f * cos(shimmer), 220f * sin(shimmer)),
        end = Offset(480f + 220f * cos(shimmer + 3.14f), 480f + 220f * sin(shimmer + 3.14f))
    )

    // Lens-like internal vertical gradient (bright top highlight -> clear glass center -> subtle depth)
    val lensSheen = Brush.verticalGradient(
        0.0f to Color.White.copy(alpha = 0.19f),
        0.28f to Color.White.copy(alpha = 0.04f),
        0.85f to Color.Transparent,
        1.0f to Color.White.copy(alpha = 0.06f)
    )

    this
        .shadow(
            elevation = if (hazeState != null) 14.dp else 4.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.45f),
            spotColor = GlassCyan.copy(alpha = 0.14f)
        )
        .clip(shape)
        .then(
            if (hazeState != null) {
                Modifier.hazeChild(
                    state = hazeState,
                    shape = shape,
                    style = HazeStyle(
                        backgroundColor = Color(0xFF0A0D16),
                        tint = HazeTint(Color.White.copy(alpha = tintAlpha)),
                        blurRadius = blurRadius
                    )
                )
            } else {
                Modifier.background(Color.White.copy(alpha = tintAlpha))
            }
        )
        .background(lensSheen)
        .border(width = borderWidth, brush = specularBorder, shape = shape)
}

/**
 * Apple Liquid Glass interactive button modifier:
 * spring-bounces on press and flashes a luminous radial specular highlight.
 */
fun Modifier.liquidGlassButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    haptic: Boolean = true
): Modifier = composed {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glassButtonScale"
    )
    val reflexAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.42f else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 65 else 260),
        label = "glassButtonReflex"
    )

    this
        .scale(scale)
        .drawWithContent {
            drawContent()
            if (reflexAlpha > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = reflexAlpha),
                            GlassCyan.copy(alpha = reflexAlpha * 0.45f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.35f, size.height * 0.28f),
                        radius = size.maxDimension * 0.9f
                    )
                )
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                if (haptic) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
        )
}

@Composable
fun TrackRowItem(
    track: Track,
    isCurrent: Boolean,
    downloadProgress: Float?,
    hazeState: HazeState?,
    onClick: () -> Unit,
    onDownloadClick: (() -> Unit)? = null,
    onArtistClick: ((String) -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                hazeState = null,
                shape = RoundedCornerShape(22.dp),
                tintAlpha = if (isCurrent) 0.18f else 0.08f
            )
            .liquidGlassButton(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            TrackArtworkImage(
                trackId = track.id,
                artworkUrl = track.artworkUrl,
                contentDescription = track.title,
                modifier = Modifier.matchParentSize()
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = GlassCyan,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (isCurrent) GlassCyan else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onArtistClick != null) {
                    ClickableArtistNames(
                        rawArtist = track.artist,
                        onArtistClick = onArtistClick,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.weight(1f, fill = false)
                    )
                } else {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (track.source == TrackSource.LOCAL) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(GlassViolet.copy(alpha = 0.22f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Свой",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlassViolet
                        )
                    }
                }
            }
        }

        if (onAddToPlaylist != null) {
            IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.PlaylistAdd,
                    contentDescription = "В плейлист",
                    tint = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (track.source == TrackSource.YOUTUBE && onDownloadClick != null) {
            when {
                downloadProgress != null -> {
                    CircularProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier.size(24.dp),
                        color = GlassCyan,
                        strokeWidth = 2.5.dp
                    )
                }
                track.isDownloaded -> {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Скачано",
                        tint = GlassCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
                else -> {
                    IconButton(onClick = onDownloadClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Скачать в офлайн",
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
