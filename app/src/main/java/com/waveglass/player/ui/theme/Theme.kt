package com.waveglass.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val DeepSpaceBg = Color(0xFF070910)
val GlassCyan = Color(0xFF5EEAD4)
val GlassViolet = Color(0xFFA78BFA)
val GlassRose = Color(0xFFFB7185)

private val WaveGlassColors = darkColorScheme(
    primary = GlassCyan,
    secondary = GlassViolet,
    tertiary = GlassRose,
    background = DeepSpaceBg,
    surface = Color(0xFF101420),
    onPrimary = Color(0xFF041414),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF1F5F9)
)

@Composable
fun WaveGlassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WaveGlassColors,
        content = content
    )
}
