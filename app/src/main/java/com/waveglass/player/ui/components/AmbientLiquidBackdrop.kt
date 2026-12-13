package com.waveglass.player.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.waveglass.player.ui.theme.DeepSpaceBg
import com.waveglass.player.ui.theme.GlassCyan
import com.waveglass.player.ui.theme.GlassRose
import com.waveglass.player.ui.theme.GlassViolet

@Composable
fun AmbientLiquidBackdrop(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "liquidOrbs")
    val phase1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse),
        label = "orb1"
    )
    val phase2 by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Reverse),
        label = "orb2"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DeepSpaceBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val c1 = Offset(w * (0.2f + 0.55f * phase1), h * (0.14f + 0.12f * phase2))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(GlassCyan.copy(alpha = 0.24f), Color.Transparent),
                    center = c1,
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = c1
            )

            val c2 = Offset(w * (0.8f - 0.5f * phase2), h * (0.45f + 0.18f * phase1))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(GlassViolet.copy(alpha = 0.26f), Color.Transparent),
                    center = c2,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = c2
            )

            val c3 = Offset(w * (0.35f + 0.3f * phase2), h * (0.82f - 0.12f * phase1))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(GlassRose.copy(alpha = 0.14f), Color.Transparent),
                    center = c3,
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = c3
            )
        }
    }
}
