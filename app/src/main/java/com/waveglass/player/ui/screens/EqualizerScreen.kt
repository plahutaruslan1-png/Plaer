package com.waveglass.player.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.waveglass.player.data.model.EqualizerProfile
import com.waveglass.player.ui.theme.DeepSpaceBg
import com.waveglass.player.ui.theme.GlassCyan
import com.waveglass.player.ui.theme.GlassViolet
import com.waveglass.player.ui.theme.liquidGlass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

@Composable
fun EqualizerScreen(
    profile: EqualizerProfile,
    onSelectPreset: (EqualizerProfile) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onUpdateProfile: (EqualizerProfile) -> Unit,
    onClose: () -> Unit
) {
    val eqHazeState = remember { HazeState() }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF141B2D), DeepSpaceBg)
                    )
                )
                .haze(state = eqHazeState)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Эквалайзер",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Switch(
                        checked = profile.enabled,
                        onCheckedChange = { onUpdateProfile(profile.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = GlassCyan)
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlass(hazeState = eqHazeState, shape = CircleShape, tintAlpha = 0.16f)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = Color.White)
                    }
                }
            }

            // Presets
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EqualizerProfile.PRESETS.forEach { preset ->
                    val selected = profile.name == preset.name
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) GlassCyan.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
                            .clickable { onSelectPreset(preset.copy(enabled = profile.enabled)) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) GlassCyan else Color.White
                        )
                    }
                }
            }

            // Live Frequency Response Curve
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .liquidGlass(hazeState = eqHazeState, shape = RoundedCornerShape(24.dp), tintAlpha = 0.14f)
                    .padding(16.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val midY = size.height / 2f
                    drawLine(
                        color = Color.White.copy(alpha = 0.15f),
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 2f
                    )
                    val path = Path()
                    val stepX = size.width / (profile.bandsDb.size - 1).coerceAtLeast(1)
                    profile.bandsDb.forEachIndexed { idx, db ->
                        val x = idx * stepX
                        val norm = (-db / 12f).coerceIn(-1f, 1f)
                        val y = midY + norm * (size.height * 0.42f)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(listOf(GlassCyan, GlassViolet)),
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                    profile.bandsDb.forEachIndexed { idx, db ->
                        val x = idx * stepX
                        val norm = (-db / 12f).coerceIn(-1f, 1f)
                        val y = midY + norm * (size.height * 0.42f)
                        drawCircle(color = GlassCyan, radius = 8f, center = Offset(x, y))
                    }
                }
            }

            // 10-band sliders
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(hazeState = eqHazeState, shape = RoundedCornerShape(24.dp), tintAlpha = 0.12f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EqualizerProfile.FREQUENCIES.forEachIndexed { idx, freq ->
                    val db = profile.bandsDb.getOrElse(idx) { 0f }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "$freq Гц",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.weight(0.22f)
                        )
                        Slider(
                            value = db,
                            onValueChange = { onBandChange(idx, it) },
                            valueRange = -12f..12f,
                            modifier = Modifier.weight(0.62f),
                            colors = SliderDefaults.colors(thumbColor = GlassCyan, activeTrackColor = GlassCyan)
                        )
                        Text(
                            text = "%+.1f".format(db),
                            style = MaterialTheme.typography.labelSmall,
                            color = GlassCyan,
                            modifier = Modifier.weight(0.16f)
                        )
                    }
                }
            }

            // BassBoost, Virtualizer & Limiter
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(hazeState = eqHazeState, shape = RoundedCornerShape(24.dp), tintAlpha = 0.12f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Басы (${profile.bassBoost / 10}%)", color = Color.White, style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = profile.bassBoost.toFloat(),
                    onValueChange = { onUpdateProfile(profile.copy(name = "Свой", bassBoost = it.toInt())) },
                    valueRange = 0f..1000f,
                    colors = SliderDefaults.colors(thumbColor = GlassViolet, activeTrackColor = GlassViolet)
                )

                Text("Объём звука (${profile.virtualizer / 10}%)", color = Color.White, style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = profile.virtualizer.toFloat(),
                    onValueChange = { onUpdateProfile(profile.copy(name = "Свой", virtualizer = it.toInt())) },
                    valueRange = 0f..1000f,
                    colors = SliderDefaults.colors(thumbColor = GlassViolet, activeTrackColor = GlassViolet)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Компрессор и лимитер (без хрипов)", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = profile.compressorEnabled,
                        onCheckedChange = { onUpdateProfile(profile.copy(compressorEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = GlassCyan)
                    )
                }
            }
        }
    }
}
