package com.example.audio

import android.content.Context
import android.media.AudioManager
import android.media.Spatializer
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import android.util.Log
import com.example.data.model.EqPreset
import com.example.data.model.EqPresetsCatalog
import com.example.data.model.ReverbRoomMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.cos
import kotlin.math.sin

data class SpatialHardwareStatus(
    val isApiSupported: Boolean = false,
    val isSpatializerAvailable: Boolean = false,
    val isSpatializerEnabled: Boolean = false,
    val isHeadTrackerAvailable: Boolean = false,
    val immersiveLevelLabel: String = "3D DSP Virtualizer"
)

data class SpatialAudioState(
    val activePresetId: String = "dolby_atmos_cinema",
    val activePresetName: String = "Dolby Atmos Cinema",
    val eqEnabled: Boolean = true,
    val bandsDb: List<Float> = EqPresetsCatalog.builtInPresets.first().bandsDb,
    val bassBoost: Int = 520,         // 0..1000
    val virtualizer3D: Int = 880,     // 0..1000
    val spatialWidth: Float = 0.92f,  // 0f..1f
    val spatialAzimuthDeg: Float = 0f, // -180f..180f
    val spatialElevationDeg: Float = 42f, // 0f..90f
    val reverbMode: ReverbRoomMode = ReverbRoomMode.MEDIUM_HALL,
    val loudnessGainMb: Int = 250,    // 0..1500
    val volumeBoostPercent: Int = 100, // 0..250
    val dolbyAtmosEnabled: Boolean = true,
    val speakerChannelsEnabled: List<Boolean> = List(8) { true }, // FL, C, FR, SR, RR, RL, SL, Sub/Atmos
    val hardwareStatus: SpatialHardwareStatus = SpatialHardwareStatus()
)

class SpatialAudioEngine(private val context: Context) {

    companion object {
        private const val TAG = "SpatialAudioEngine"
        private const val EQ_BAND_COUNT = 16
    }

    private val _state = MutableStateFlow(SpatialAudioState())
    val state: StateFlow<SpatialAudioState> = _state.asStateFlow()

    private var currentSessionId: Int = 0
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var bassBoostEffect: BassBoost? = null
    @Suppress("DEPRECATION")
    private var virtualizerEffect: Virtualizer? = null
    private var presetReverb: PresetReverb? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    init {
        refreshHardwareSpatializerStatus()
    }

    fun refreshHardwareSpatializerStatus() {
        val status = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val spatializer = audioManager?.spatializer
                if (spatializer != null) {
                    val levelLabel = when {
                        spatializer.immersiveAudioLevel == Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_MULTICHANNEL -> "Dolby Atmos / Multi-Ch"
                        spatializer.immersiveAudioLevel > Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_MULTICHANNEL -> "Atmos Bed + Objects"
                        else -> "3D Spatial Virtualizer"
                    }
                    SpatialHardwareStatus(
                        isApiSupported = true,
                        isSpatializerAvailable = spatializer.isAvailable,
                        isSpatializerEnabled = spatializer.isEnabled,
                        isHeadTrackerAvailable = spatializer.isHeadTrackerAvailable,
                        immersiveLevelLabel = levelLabel
                    )
                } else SpatialHardwareStatus(isApiSupported = true)
            } catch (t: Throwable) {
                Log.w(TAG, "Spatializer query failed", t)
                SpatialHardwareStatus()
            }
        } else {
            SpatialHardwareStatus(
                isApiSupported = false,
                immersiveLevelLabel = "Aura3D Spatial Engine"
            )
        }
        _state.value = _state.value.copy(hardwareStatus = status)
    }

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = audioSessionId

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    true, EQ_BAND_COUNT,
                    true, 4,
                    true, EQ_BAND_COUNT,
                    true
                ).build()
                dynamicsProcessing = DynamicsProcessing(0, audioSessionId, config).apply {
                    enabled = true
                }
            } catch (t: Throwable) {
                Log.w(TAG, "DynamicsProcessing init failed, falling back to legacy Equalizer", t)
                initLegacyEqualizer(audioSessionId)
            }
        } else {
            initLegacyEqualizer(audioSessionId)
        }

        try {
            bassBoostEffect = BassBoost(0, audioSessionId).apply { enabled = true }
        } catch (t: Throwable) {
            Log.w(TAG, "BassBoost init failed", t)
        }

        try {
            @Suppress("DEPRECATION")
            virtualizerEffect = Virtualizer(0, audioSessionId).apply { enabled = true }
        } catch (t: Throwable) {
            Log.w(TAG, "Virtualizer init failed", t)
        }

        try {
            presetReverb = PresetReverb(0, audioSessionId).apply { enabled = true }
        } catch (t: Throwable) {
            Log.w(TAG, "PresetReverb init failed", t)
        }

        try {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply { enabled = true }
        } catch (t: Throwable) {
            Log.w(TAG, "LoudnessEnhancer init failed", t)
        }

        applyCurrentParameters()
        refreshHardwareSpatializerStatus()
    }

    private fun initLegacyEqualizer(audioSessionId: Int) {
        try {
            legacyEqualizer = Equalizer(0, audioSessionId).apply { enabled = true }
        } catch (t: Throwable) {
            Log.w(TAG, "Legacy Equalizer init failed", t)
        }
    }

    fun applyPreset(preset: EqPreset) {
        _state.value = _state.value.copy(
            activePresetId = preset.id,
            activePresetName = preset.name,
            eqEnabled = true,
            bandsDb = preset.bandsDb.take(EQ_BAND_COUNT).let {
                if (it.size == EQ_BAND_COUNT) it else it + List(EQ_BAND_COUNT - it.size) { 0f }
            },
            bassBoost = preset.bassBoost,
            virtualizer3D = preset.virtualizer3D,
            spatialWidth = preset.spatialWidth,
            spatialAzimuthDeg = preset.spatialAzimuthDeg,
            spatialElevationDeg = preset.spatialElevationDeg,
            reverbMode = preset.reverbMode,
            loudnessGainMb = preset.loudnessGainMb,
            dolbyAtmosEnabled = preset.dolbyAtmosEnabled
        )
        applyCurrentParameters()
    }

    fun setEqEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(eqEnabled = enabled)
        applyCurrentParameters()
    }

    fun updateBand(index: Int, gainDb: Float) {
        if (index !in 0 until EQ_BAND_COUNT) return
        val clamped = gainDb.coerceIn(-15f, 15f)
        val updated = _state.value.bandsDb.toMutableList()
        updated[index] = clamped
        _state.value = _state.value.copy(
            activePresetId = "custom_live",
            activePresetName = "Custom 16-Band",
            bandsDb = updated
        )
        applyCurrentParameters()
    }

    fun resetFlat() {
        applyPreset(EqPresetsCatalog.builtInPresets.first { it.id == "flat_reference" })
    }

    fun setBassBoost(strength: Int) {
        _state.value = _state.value.copy(bassBoost = strength.coerceIn(0, 1000))
        applyCurrentParameters()
    }

    fun setVirtualizer3D(strength: Int) {
        _state.value = _state.value.copy(virtualizer3D = strength.coerceIn(0, 1000))
        applyCurrentParameters()
    }

    fun setSpatialCoordinates(azimuthDeg: Float, elevationDeg: Float, width: Float) {
        _state.value = _state.value.copy(
            spatialAzimuthDeg = azimuthDeg.coerceIn(-180f, 180f),
            spatialElevationDeg = elevationDeg.coerceIn(0f, 90f),
            spatialWidth = width.coerceIn(0f, 1f)
        )
        applyCurrentParameters()
    }

    fun setReverbMode(mode: ReverbRoomMode) {
        _state.value = _state.value.copy(reverbMode = mode)
        applyCurrentParameters()
    }

    fun setDolbyAtmosEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(dolbyAtmosEnabled = enabled)
        applyCurrentParameters()
    }

    fun setVolumeBoostPercent(percent: Int) {
        _state.value = _state.value.copy(volumeBoostPercent = percent.coerceIn(0, 250))
        applyCurrentParameters()
    }

    fun toggleSpeakerChannel(index: Int) {
        val current = _state.value.speakerChannelsEnabled
        if (index !in current.indices) return
        val updated = current.toMutableList()
        updated[index] = !updated[index]
        _state.value = _state.value.copy(speakerChannelsEnabled = updated)
        applyCurrentParameters()
    }

    fun resetSpeakers() {
        _state.value = _state.value.copy(
            speakerChannelsEnabled = List(8) { true },
            spatialAzimuthDeg = 0f,
            spatialElevationDeg = 42f,
            spatialWidth = 0.92f
        )
        applyCurrentParameters()
    }

    private fun applyCurrentParameters() {
        val current = _state.value
        val speakers = current.speakerChannelsEnabled
        val leftActiveCount = listOf(0, 5, 6).count { speakers.getOrElse(it) { true } }
        val rightActiveCount = listOf(2, 3, 4).count { speakers.getOrElse(it) { true } }
        val centerActive = speakers.getOrElse(1) { true }
        val surroundActiveCount = listOf(3, 4, 5, 6).count { speakers.getOrElse(it) { true } }
        val subAtmosActive = speakers.getOrElse(7) { true }

        // Apply 16-band EQ + Spatial Azimuth/Elevation tonal shaping via DynamicsProcessing (API 28+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                try {
                    dp.enabled = true
                    val eq = DynamicsProcessing.Eq(true, true, EQ_BAND_COUNT)
                    val azimuthRad = Math.toRadians(current.spatialAzimuthDeg.toDouble())
                    val elevationFactor = (current.spatialElevationDeg / 90f)
                    val leftBias = (-sin(azimuthRad) * 2.5).toFloat() + (leftActiveCount - 3) * 1.4f
                    val rightBias = (sin(azimuthRad) * 2.5).toFloat() + (rightActiveCount - 3) * 1.4f
                    val frontPresence = (cos(azimuthRad) * 1.5).toFloat() + if (centerActive) 0f else -2.5f

                    val freqs = EqPresetsCatalog.bandFrequenciesHz
                    for (channel in 0..1) {
                        val channelPanDb = if (channel == 0) leftBias else rightBias
                        for (band in 0 until EQ_BAND_COUNT) {
                            val baseGain = if (current.eqEnabled) current.bandsDb[band] else 0f
                            // Subtle elevation air boost (8k-20kHz) + Atmos spatial contour
                            val heightAirBoost = if (current.dolbyAtmosEnabled && subAtmosActive && band >= 10) {
                                elevationFactor * 2.2f
                            } else 0f
                            val presenceBoost = if (band in 6..9) frontPresence * 0.5f else 0f
                            val totalGain = (baseGain + channelPanDb * 0.4f + heightAirBoost + presenceBoost)
                                .coerceIn(-15f, 15f)
                            val cutoff = if (band == EQ_BAND_COUNT - 1) 22000f else {
                                (freqs[band] + freqs[band + 1]) * 0.5f
                            }
                            eq.getBand(band).apply {
                                isEnabled = true
                                cutoffFrequency = cutoff
                                gain = totalGain
                            }
                        }
                        dp.setPostEqByChannelIndex(channel, eq)
                        dp.setPreEqByChannelIndex(channel, DynamicsProcessing.Eq(true, false, EQ_BAND_COUNT))
                    }

                    // Limiter prevents clipping during +15dB EQ or 250% volume boost
                    val limiter = DynamicsProcessing.Limiter(
                        true,
                        true,
                        0,
                        1f,
                        60f,
                        1.8f,
                        -0.8f,
                        0f
                    )
                    dp.setLimiterAllChannelsTo(limiter)
                } catch (e: Exception) {
                    Log.w(TAG, "Error applying DynamicsProcessing bands", e)
                }
            }
        }

        // Legacy Equalizer fallback (API 24-27)
        legacyEqualizer?.let { eq ->
            try {
                eq.enabled = current.eqEnabled
                val numBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toFloat()
                val maxMb = range[1].toFloat()
                for (b in 0 until numBands) {
                    val mappedIdx = ((b.toFloat() / numBands) * EQ_BAND_COUNT).toInt()
                        .coerceIn(0, EQ_BAND_COUNT - 1)
                    val db = current.bandsDb[mappedIdx]
                    val mb = (db * 100f).coerceIn(minMb, maxMb).toInt().toShort()
                    eq.setBandLevel(b.toShort(), mb)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Legacy equalizer apply failed", e)
            }
        }

        // Bass Boost
        bassBoostEffect?.let { bb ->
            try {
                if (bb.strengthSupported) {
                    val effectiveBass = if (subAtmosActive) current.bassBoost else (current.bassBoost * 0.4f).toInt()
                    bb.setStrength(effectiveBass.coerceIn(0, 1000).toShort())
                }
            } catch (e: Exception) {
                Log.w(TAG, "BassBoost apply failed", e)
            }
        }

        // 3D Virtualizer
        virtualizerEffect?.let { virt ->
            try {
                @Suppress("DEPRECATION")
                if (virt.strengthSupported) {
                    val surroundScale = (surroundActiveCount / 4f).coerceIn(0.15f, 1f)
                    val effectiveStrength = if (current.dolbyAtmosEnabled) {
                        (current.virtualizer3D * current.spatialWidth * surroundScale).toInt().coerceIn(0, 1000)
                    } else 0
                    @Suppress("DEPRECATION")
                    virt.setStrength(effectiveStrength.toShort())
                }
            } catch (e: Exception) {
                Log.w(TAG, "Virtualizer apply failed", e)
            }
        }

        // Reverb
        presetReverb?.let { rev ->
            try {
                rev.preset = if (current.dolbyAtmosEnabled) current.reverbMode.presetId else 0
            } catch (e: Exception) {
                Log.w(TAG, "PresetReverb apply failed", e)
            }
        }

        // Loudness Enhancer (EQ preset gain + 100%-250% cinema boost)
        loudnessEnhancer?.let { le ->
            try {
                val boostExtraMb = ((current.volumeBoostPercent - 100).coerceAtLeast(0)) * 12
                val totalGainMb = (current.loudnessGainMb + boostExtraMb).coerceIn(0, 2400)
                le.setTargetGain(totalGainMb)
            } catch (e: Exception) {
                Log.w(TAG, "LoudnessEnhancer apply failed", e)
            }
        }
    }

    fun releaseEffects() {
        try { dynamicsProcessing?.release() } catch (_: Exception) {}
        try { legacyEqualizer?.release() } catch (_: Exception) {}
        try { bassBoostEffect?.release() } catch (_: Exception) {}
        try { virtualizerEffect?.release() } catch (_: Exception) {}
        try { presetReverb?.release() } catch (_: Exception) {}
        try { loudnessEnhancer?.release() } catch (_: Exception) {}
        dynamicsProcessing = null
        legacyEqualizer = null
        bassBoostEffect = null
        virtualizerEffect = null
        presetReverb = null
        loudnessEnhancer = null
        currentSessionId = 0
    }
}
