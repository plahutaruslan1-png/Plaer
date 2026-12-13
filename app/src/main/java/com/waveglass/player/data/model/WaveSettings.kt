package com.waveglass.player.data.model

enum class WaveMood(val label: String, val queryHint: String) {
    MIX("Всё подряд", "top music mix"),
    ENERGY("Бодрость", "energetic workout electronic pop"),
    CHILL("Спокойствие", "chill lo-fi ambient indie"),
    DRIVE("В дорогу", "drive synthwave rock phonk"),
    FOCUS("Фокус", "deep focus instrumental beats")
}

enum class WaveNovelty(val label: String) {
    BALANCED("Баланс"),
    FAMILIAR("Знакомое"),
    DISCOVERY("Открытия")
}

data class WaveSettings(
    val mood: WaveMood = WaveMood.MIX,
    val novelty: WaveNovelty = WaveNovelty.BALANCED,
    val includeLocalTracks: Boolean = false
)
