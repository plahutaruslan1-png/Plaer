package com.waveglass.player.player

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import com.waveglass.player.data.model.EqualizerProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class EqualizerEngine(private val context: Context) {

    private val _profile = MutableStateFlow(EqualizerProfile.PRESETS.first())
    val profile: StateFlow<EqualizerProfile> = _profile.asStateFlow()

    private var currentSessionId: Int = 0
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private val centerFreqsHz = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = audioSessionId

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val created = runCatching {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    1,
                    true, 10,
                    true, 4,
                    true, 10,
                    true
                ).build()
                DynamicsProcessing(0, audioSessionId, config)
            }.getOrNull()
            dynamicsProcessing = created
        }

        if (dynamicsProcessing == null) {
            legacyEqualizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        }

        bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()

        applyProfile(_profile.value)
    }

    fun updateProfile(newProfile: EqualizerProfile) {
        _profile.value = newProfile
        applyProfile(newProfile)
    }

    fun updateBand(index: Int, gainDb: Float) {
        val current = _profile.value
        val updated = current.bandsDb.toMutableList().apply {
            if (index in indices) this[index] = gainDb.coerceIn(-12f, 12f)
        }
        updateProfile(current.copy(name = "Свой", bandsDb = updated))
    }

    private fun applyProfile(p: EqualizerProfile) {
        val active = p.enabled

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                runCatching {
                    dp.enabled = active
                    dp.setInputGainAllChannelsTo(p.preampDb)
                    val preEq = dp.getPreEqByChannelIndex(0)
                    preEq.isEnabled = active
                    for (i in 0 until 10) {
                        val band = preEq.getBand(i)
                        band.isEnabled = true
                        band.cutoffFrequency = centerFreqsHz[i]
                        band.gain = p.bandsDb.getOrElse(i) { 0f }
                        preEq.setBand(i, band)
                    }
                    dp.setPreEqAllChannelsTo(preEq)

                    val limiter = dp.getLimiterByChannelIndex(0)
                    limiter.isEnabled = active && p.compressorEnabled
                    dp.setLimiterAllChannelsTo(limiter)
                }
            }
        }

        legacyEqualizer?.let { eq ->
            runCatching {
                eq.enabled = active
                val bands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minLevel = range[0].toFloat()
                val maxLevel = range[1].toFloat()
                for (b in 0 until bands) {
                    val mappedIdx = (b * 10 / bands).coerceIn(0, 9)
                    val db = p.bandsDb.getOrElse(mappedIdx) { 0f }
                    val normalized = ((db + 12f) / 24f).coerceIn(0f, 1f)
                    val targetLevel = (minLevel + normalized * (maxLevel - minLevel)).toInt().toShort()
                    eq.setBandLevel(b.toShort(), targetLevel)
                }
            }
        }

        bassBoost?.let { bb ->
            runCatching {
                bb.enabled = active && p.bassBoost > 0
                if (bb.strengthSupported) {
                    bb.setStrength(p.bassBoost.coerceIn(0, 1000).toShort())
                }
            }
        }

        virtualizer?.let { virt ->
            runCatching {
                virt.enabled = active && p.virtualizer > 0
                if (virt.strengthSupported) {
                    virt.setStrength(p.virtualizer.coerceIn(0, 1000).toShort())
                }
            }
        }
    }

    private fun releaseEffects() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { legacyEqualizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        dynamicsProcessing = null
        legacyEqualizer = null
        bassBoost = null
        virtualizer = null
    }
}
