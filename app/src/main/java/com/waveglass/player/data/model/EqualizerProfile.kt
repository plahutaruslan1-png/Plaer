package com.waveglass.player.data.model

data class EqualizerProfile(
    val name: String = "Flat",
    val bandsDb: List<Float> = List(10) { 0f }, // 31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k Hz
    val bassBoost: Int = 0,     // 0..1000
    val virtualizer: Int = 0,   // 0..1000
    val compressorEnabled: Boolean = true,
    val preampDb: Float = 0f,
    val enabled: Boolean = false
) {
    companion object {
        val FREQUENCIES = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

        val PRESETS = listOf(
            EqualizerProfile("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0, 0, false, 0f, false),
            EqualizerProfile("Bass & Drive", listOf(6.5f, 5.5f, 4.0f, 1.5f, 0f, -0.5f, 1.0f, 2.5f, 3.5f, 4.0f), 650, 250, true),
            EqualizerProfile("Автоакустика", listOf(4.5f, 3.5f, 1.0f, -1.5f, -1.0f, 1.0f, 2.5f, 3.5f, 4.5f, 3.0f), 500, 350, true),
            EqualizerProfile("Вокал и поп", listOf(-1.5f, -1.0f, 0.5f, 2.5f, 4.0f, 4.5f, 3.5f, 2.0f, 1.0f, 0.5f), 150, 200, true),
            EqualizerProfile("Электроника", listOf(5.0f, 4.5f, 2.0f, 0f, -1.5f, 1.0f, 2.5f, 4.0f, 5.0f, 5.5f), 550, 400, true),
            EqualizerProfile("Рок", listOf(4.0f, 3.0f, 1.5f, -1.0f, -1.5f, 1.0f, 3.0f, 4.5f, 5.0f, 4.0f), 300, 200, true)
        )
    }
}
