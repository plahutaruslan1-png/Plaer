package com.waveglass.player.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

data class ArtistToken(
    val text: String,
    val isClickable: Boolean
)

fun splitArtistTokens(raw: String): List<ArtistToken> {
    if (raw.isBlank()) return emptyList()
    val sepRegex = Regex(
        "(\\s*,\\s*|\\s*&\\s*|\\s+и\\s+|\\s+feat\\.?\\s+|\\s+ft\\.?\\s+|\\s+x\\s+|\\s+×\\s+|\\s*/\\s*)",
        RegexOption.IGNORE_CASE
    )
    val tokens = mutableListOf<ArtistToken>()
    var lastEnd = 0
    for (match in sepRegex.findAll(raw)) {
        if (match.range.first > lastEnd) {
            val part = raw.substring(lastEnd, match.range.first).trim()
            if (part.isNotEmpty()) {
                val valid = !part.equals("Неизвестный исполнитель", ignoreCase = true) &&
                    !part.equals("Unknown Artist", ignoreCase = true)
                tokens.add(ArtistToken(part, valid))
            }
        }
        tokens.add(ArtistToken(match.value, false))
        lastEnd = match.range.last + 1
    }
    if (lastEnd < raw.length) {
        val tail = raw.substring(lastEnd).trim()
        if (tail.isNotEmpty()) {
            val valid = !tail.equals("Неизвестный исполнитель", ignoreCase = true) &&
                !tail.equals("Unknown Artist", ignoreCase = true)
            tokens.add(ArtistToken(tail, valid))
        }
    }
    return tokens
}

@Composable
fun ClickableArtistNames(
    rawArtist: String,
    onArtistClick: (String) -> Unit,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    underlineOnMultiple: Boolean = true
) {
    val haptics = LocalHapticFeedback.current
    val tokens = remember(rawArtist) { splitArtistTokens(rawArtist) }
    val clickableCount = remember(tokens) { tokens.count { it.isClickable } }

    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tokens.forEach { token ->
            if (token.isClickable) {
                Text(
                    text = token.text,
                    style = style.copy(
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (underlineOnMultiple && clickableCount > 1) TextDecoration.Underline else TextDecoration.None
                    ),
                    color = color,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onArtistClick(token.text)
                        }
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                )
            } else {
                Text(
                    text = token.text,
                    style = style,
                    color = color.copy(alpha = 0.65f),
                    maxLines = 1
                )
            }
        }
    }
}
