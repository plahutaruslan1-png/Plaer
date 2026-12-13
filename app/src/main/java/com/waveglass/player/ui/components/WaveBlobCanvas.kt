package com.waveglass.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waveglass.player.data.model.WaveMood
import com.waveglass.player.ui.theme.GlassCyan
import com.waveglass.player.ui.theme.GlassRose
import com.waveglass.player.ui.theme.GlassViolet
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Interactive mathematical polar-harmonic Wave Blob inspired by Yandex Music:
 * r(theta, t) = R0 * (1 + sum_k a_k * sin(k*theta + w_k*t)) + Gaussian touch ripple.
 */
@Composable
fun WaveBlobCanvas(
    mood: WaveMood,
    isPlaying: Boolean,
    isWaveMode: Boolean,
    isLoading: Boolean,
    currentTrackLabel: String?,
    onToggleWave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryTarget = when (mood) {
        WaveMood.MIX -> GlassCyan
        WaveMood.ENERGY -> Color(0xFFFF7A59)
        WaveMood.CHILL -> Color(0xFF60A5FA)
        WaveMood.DRIVE -> GlassRose
        WaveMood.FOCUS -> Color(0xFF34D399)
    }
    val secondaryTarget = when (mood) {
        WaveMood.MIX -> GlassViolet
        WaveMood.ENERGY -> Color(0xFFF59E0B)
        WaveMood.CHILL -> Color(0xFF818CF8)
        WaveMood.DRIVE -> Color(0xFFA855F7)
        WaveMood.FOCUS -> Color(0xFF2DD4BF)
    }

    val c1 by animateColorAsState(primaryTarget, tween(700), label = "blobC1")
    val c2 by animateColorAsState(secondaryTarget, tween(700), label = "blobC2")

    val infinite = rememberInfiniteTransition(label = "waveBlobTime")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(durationMillis = if (isPlaying && isWaveMode) 5200 else 11000, easing = LinearEasing)
        ),
        label = "blobPhase"
    )

    // Smooth beat-like harmonic envelope when music plays
    val energy by animateFloatAsState(
        targetValue = if (isPlaying && isWaveMode) 1f else if (isPlaying) 0.65f else 0.25f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 200f),
        label = "blobEnergy"
    )

    var touchAngle by remember { mutableFloatStateOf(0f) }
    var targetTouchForce by remember { mutableFloatStateOf(0f) }
    val touchForce by animateFloatAsState(
        targetValue = targetTouchForce,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 260f),
        label = "touchForce"
    )

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        touchAngle = atan2(offset.y - cy, offset.x - cx)
                        targetTouchForce = 0f
                        onToggleWave()
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        touchAngle = atan2(offset.y - cy, offset.x - cx)
                        targetTouchForce = 0.22f
                    },
                    onDrag = { change, _ ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        touchAngle = atan2(change.position.y - cy, change.position.x - cx)
                        targetTouchForce = 0.24f
                    },
                    onDragEnd = { targetTouchForce = 0f },
                    onDragCancel = { targetTouchForce = 0f }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.34f
            val beatPulse = 1f + 0.055f * energy * (sin(t * 4f) * 0.6f + cos(t * 7f) * 0.4f)
            val r0 = baseRadius * beatPulse

            // Outer soft ambient aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = 0.34f * energy + 0.12f), c2.copy(alpha = 0.18f), Color.Transparent),
                    center = center,
                    radius = r0 * 1.65f
                ),
                radius = r0 * 1.65f,
                center = center
            )

            // Main morphing harmonic blob
            val mainPath = buildPolarHarmonicPath(
                center = center,
                baseRadius = r0,
                t = t,
                energy = energy,
                phaseShift = 0f,
                touchAngle = touchAngle,
                touchForce = touchForce
            )
            drawPath(
                path = mainPath,
                brush = Brush.sweepGradient(
                    colors = listOf(c1, c2, Color(0xFF38BDF8), c1),
                    center = center
                ),
                alpha = 0.84f
            )

            // Inner translucent core for Liquid Glass depth
            val innerPath = buildPolarHarmonicPath(
                center = center,
                baseRadius = r0 * 0.80f,
                t = t,
                energy = energy * 0.8f,
                phaseShift = 1.4f,
                touchAngle = touchAngle,
                touchForce = touchForce * 0.6f
            )
            drawPath(
                path = innerPath,
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.28f), c2.copy(alpha = 0.35f), Color.Transparent),
                    center = center,
                    radius = r0 * 0.85f
                )
            )

            // Specular glass rim around the main blob
            drawPath(
                path = mainPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.72f),
                        Color.White.copy(alpha = 0.14f),
                        c1.copy(alpha = 0.55f)
                    )
                ),
                style = Stroke(width = 3.dp.toPx())
            )
        }

        // Center label & Play/Pause inside the blob
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 42.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.34f),
                                Color.White.copy(alpha = 0.12f)
                            )
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.18f))
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(34.dp),
                        color = Color.White,
                        strokeWidth = 3.dp
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying && isWaveMode) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Моя волна",
                        tint = Color.White,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Моя волна",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            if (!currentTrackLabel.isNullOrBlank() && isWaveMode) {
                Text(
                    text = currentTrackLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = mood.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.82f)
                )
            }
        }
    }
}

private fun buildPolarHarmonicPath(
    center: Offset,
    baseRadius: Float,
    t: Float,
    energy: Float,
    phaseShift: Float,
    touchAngle: Float,
    touchForce: Float,
    steps: Int = 72
): Path {
    val points = ArrayList<Offset>(steps)
    for (i in 0 until steps) {
        val theta = (2f * PI.toFloat() * i) / steps
        val harmonic =
            0.09f * energy * sin(2f * theta + t + phaseShift) +
            0.065f * energy * cos(3f * theta - 2f * t + phaseShift) +
            0.045f * energy * sin(5f * theta + 3f * t) +
            0.025f * energy * cos(7f * theta - 4f * t)

        // Gaussian angular ripple where the user touches/drags
        val angleDiff = atan2(sin(theta - touchAngle), cos(theta - touchAngle))
        val ripple = touchForce * kotlin.math.exp((-angleDiff * angleDiff / 0.35f).toDouble()).toFloat()

        val r = baseRadius * (1f + harmonic + ripple)
        points.add(Offset(center.x + r * cos(theta), center.y + r * sin(theta)))
    }

    val path = Path()
    val firstMid = Offset(
        (points.last().x + points.first().x) / 2f,
        (points.last().y + points.first().y) / 2f
    )
    path.moveTo(firstMid.x, firstMid.y)

    for (i in 0 until steps) {
        val curr = points[i]
        val next = points[(i + 1) % steps]
        val mid = Offset((curr.x + next.x) / 2f, (curr.y + next.y) / 2f)
        path.quadraticTo(curr.x, curr.y, mid.x, mid.y)
    }
    path.close()
    return path
}
