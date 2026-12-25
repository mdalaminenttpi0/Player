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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class SpatialHardwareStatus(
    val isApiSupported: Boolean = false,
    val isSpatializerAvailable: Boolean = false,
    val isSpatializerEnabled: Boolean = false,
    val isHeadTrackerAvailable: Boolean = false,
    val immersiveLevelLabel: String = "Studio Pure Audio"
)

data class SpatialAudioState(
    val activePresetId: String = "dolby_atmos_cinema",
    val activePresetName: String = "Dolby Atmos Cinema",
    val eqEnabled: Boolean = true,
    val bandsDb: List<Float> = EqPresetsCatalog.builtInPresets.first().bandsDb,
    val bassBoost: Int = 0,           // 0..1000 (0 = clean transparent low end)
    val virtualizer3D: Int = 0,       // 0..1000 (0 = no comb-filter phase coloration)
    val spatialWidth: Float = 0.75f,  // 0f..1f
    val spatialAzimuthDeg: Float = 0f, // -180f..180f
    val spatialElevationDeg: Float = 20f, // 0f..90f
    val reverbMode: ReverbRoomMode = ReverbRoomMode.NONE,
    val loudnessGainMb: Int = 0,      // 0..1500 (0 = zero noise-floor pumping)
    val volumeBoostPercent: Int = 100, // 0..250
    val dolbyAtmosEnabled: Boolean = true,
    val voiceClarityEnabled: Boolean = false,
    val speakerChannelsEnabled: List<Boolean> = List(8) { true }, // FL, C, FR, SR, RR, RL, SL, Sub/Atmos
    val orbit8dEnabled: Boolean = false,
    val orbit8dSpeedDegPerSec: Float = 45f,
    val hardwareStatus: SpatialHardwareStatus = SpatialHardwareStatus()
)

class SpatialAudioEngine(
    private val context: Context,
    private val spatial8dProcessor: Spatial8DAudioProcessor? = null,
    private val onStateChangedPersist: ((SpatialAudioState) -> Unit)? = null
) {

    companion object {
        private const val TAG = "SpatialAudioEngine"
        private const val EQ_BAND_COUNT = 16
        private const val MAX_SAFE_VIRTUALIZER = 320
        private const val MAX_SAFE_BASS = 600
        private const val MAX_SAFE_LOUDNESS_MB = 900
    }

    private val _state = MutableStateFlow(SpatialAudioState())
    val state: StateFlow<SpatialAudioState> = _state.asStateFlow()

    val liveAzimuthFlow: StateFlow<Float>?
        get() = spatial8dProcessor?.liveAzimuthFlow

    @Volatile
    var hasUserEdits: Boolean = false
        private set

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
        syncProcessorConfig(_state.value)
    }

    fun restoreState(restored: SpatialAudioState) {
        _state.value = restored.copy(hardwareStatus = _state.value.hardwareStatus)
        applyCurrentParameters(persist = false)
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
                        else -> "Studio Pure Audio"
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
                immersiveLevelLabel = "Studio Pure Audio"
            )
        }
        _state.value = _state.value.copy(hardwareStatus = status)
    }

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = audioSessionId
        applyCurrentParameters(persist = false)
        refreshHardwareSpatializerStatus()
    }

    private fun ensureEqEffect(): Boolean {
        val sessionId = currentSessionId
        if (sessionId == 0) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (dynamicsProcessing == null && legacyEqualizer == null) {
                try {
                    // Use VARIANT_FAVOR_TIME_RESOLUTION (IIR time-domain) instead of STFT frequency-domain
                    // to eliminate watery / bubbling spectral artifacts and CPU spikes.
                    val config = DynamicsProcessing.Config.Builder(
                        DynamicsProcessing.VARIANT_FAVOR_TIME_RESOLUTION,
                        2,
                        false, 0,
                        false, 0,
                        true, EQ_BAND_COUNT,
                        true
                    ).build()
                    dynamicsProcessing = DynamicsProcessing(0, sessionId, config).apply {
                        enabled = false
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "DynamicsProcessing init failed, falling back to legacy Equalizer", t)
                    initLegacyEqualizer(sessionId)
                }
            }
            return dynamicsProcessing != null || legacyEqualizer != null
        } else {
            if (legacyEqualizer == null) {
                initLegacyEqualizer(sessionId)
            }
            return legacyEqualizer != null
        }
    }

    private fun initLegacyEqualizer(audioSessionId: Int) {
        try {
            legacyEqualizer = Equalizer(0, audioSessionId).apply { enabled = false }
        } catch (t: Throwable) {
            Log.w(TAG, "Legacy Equalizer init failed", t)
        }
    }

    private fun ensureBassBoost(): BassBoost? {
        val sessionId = currentSessionId
        if (sessionId == 0) return null
        if (bassBoostEffect == null) {
            try {
                bassBoostEffect = BassBoost(0, sessionId).apply { enabled = false }
            } catch (t: Throwable) {
                Log.w(TAG, "BassBoost init failed", t)
            }
        }
        return bassBoostEffect
    }

    @Suppress("DEPRECATION")
    private fun ensureVirtualizer(): Virtualizer? {
        val sessionId = currentSessionId
        if (sessionId == 0) return null
        if (virtualizerEffect == null) {
            try {
                virtualizerEffect = Virtualizer(0, sessionId).apply { enabled = false }
            } catch (t: Throwable) {
                Log.w(TAG, "Virtualizer init failed", t)
            }
        }
        return virtualizerEffect
    }

    private fun ensurePresetReverb(): PresetReverb? {
        val sessionId = currentSessionId
        if (sessionId == 0) return null
        if (presetReverb == null) {
            try {
                presetReverb = PresetReverb(0, sessionId).apply { enabled = false }
            } catch (t: Throwable) {
                Log.w(TAG, "PresetReverb init failed", t)
            }
        }
        return presetReverb
    }

    private fun ensureLoudnessEnhancer(): LoudnessEnhancer? {
        val sessionId = currentSessionId
        if (sessionId == 0) return null
        if (loudnessEnhancer == null) {
            try {
                loudnessEnhancer = LoudnessEnhancer(sessionId).apply { enabled = false }
            } catch (t: Throwable) {
                Log.w(TAG, "LoudnessEnhancer init failed", t)
            }
        }
        return loudnessEnhancer
    }

    fun applyPreset(preset: EqPreset) {
        _state.value = _state.value.copy(
            activePresetId = preset.id,
            activePresetName = preset.name,
            eqEnabled = true,
            bandsDb = preset.bandsDb.take(EQ_BAND_COUNT).let {
                if (it.size == EQ_BAND_COUNT) it else it + List(EQ_BAND_COUNT - it.size) { 0f }
            },
            bassBoost = preset.bassBoost.coerceIn(0, MAX_SAFE_BASS),
            virtualizer3D = preset.virtualizer3D.coerceIn(0, MAX_SAFE_VIRTUALIZER),
            spatialWidth = preset.spatialWidth,
            spatialAzimuthDeg = preset.spatialAzimuthDeg,
            spatialElevationDeg = preset.spatialElevationDeg,
            reverbMode = preset.reverbMode,
            loudnessGainMb = preset.loudnessGainMb.coerceIn(0, 450),
            dolbyAtmosEnabled = preset.dolbyAtmosEnabled
        )
        applyCurrentParameters()
    }

    fun setEqEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(eqEnabled = enabled)
        applyCurrentParameters()
    }

    fun setVoiceClarityEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(voiceClarityEnabled = enabled)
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
        _state.value = _state.value.copy(
            voiceClarityEnabled = false,
            speakerChannelsEnabled = List(8) { true }
        )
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

    fun setOrbit8dEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(orbit8dEnabled = enabled)
        applyCurrentParameters()
    }

    fun setOrbit8dSpeed(degPerSec: Float) {
        _state.value = _state.value.copy(orbit8dSpeedDegPerSec = degPerSec.coerceIn(15f, 150f))
        applyCurrentParameters()
    }

    fun resetSpeakers() {
        _state.value = _state.value.copy(
            speakerChannelsEnabled = List(8) { true },
            spatialAzimuthDeg = 0f,
            spatialElevationDeg = 20f,
            spatialWidth = 0.75f,
            orbit8dEnabled = false,
            orbit8dSpeedDegPerSec = 45f
        )
        applyCurrentParameters()
    }

    private fun syncProcessorConfig(current: SpatialAudioState) {
        spatial8dProcessor?.updateConfig(
            Spatial8DAudioProcessor.Config(
                dolbyAtmosEnabled = current.dolbyAtmosEnabled,
                azimuthDeg = current.spatialAzimuthDeg,
                elevationDeg = current.spatialElevationDeg,
                spatialWidth = current.spatialWidth,
                virtualizerStrength = (current.virtualizer3D / 1000f).coerceIn(0f, 1f),
                orbit8dEnabled = current.orbit8dEnabled,
                orbit8dSpeedDegPerSec = current.orbit8dSpeedDegPerSec,
                speakersEnabled = current.speakerChannelsEnabled
            )
        )
    }

    private fun applyCurrentParameters(persist: Boolean = true) {
        val current = _state.value
        if (persist) {
            hasUserEdits = true
            onStateChangedPersist?.invoke(current)
        }
        syncProcessorConfig(current)
        val speakers = current.speakerChannelsEnabled
        val leftActiveCount = listOf(0, 5, 6).count { speakers.getOrElse(it) { true } }
        val rightActiveCount = listOf(2, 3, 4).count { speakers.getOrElse(it) { true } }
        val centerActive = speakers.getOrElse(1) { true }
        val surroundActiveCount = listOf(3, 4, 5, 6).count { speakers.getOrElse(it) { true } }
        val subAtmosActive = speakers.getOrElse(7) { true }

        val hasNonFlatEq = current.eqEnabled && current.bandsDb.any { abs(it) > 0.15f }
        val hasSpeakerOrPanMod = abs(current.spatialAzimuthDeg) > 1f || speakers.any { !it }
        val needsEqStage = hasNonFlatEq || current.voiceClarityEnabled || hasSpeakerOrPanMod

        if (needsEqStage && ensureEqEffect()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dynamicsProcessing?.let { dp ->
                    try {
                        val eq = DynamicsProcessing.Eq(true, true, EQ_BAND_COUNT)
                        val azimuthRad = Math.toRadians(current.spatialAzimuthDeg.toDouble())
                        val leftBias = (-sin(azimuthRad) * 1.5).toFloat() + (leftActiveCount - 3) * 1.0f
                        val rightBias = (sin(azimuthRad) * 1.5).toFloat() + (rightActiveCount - 3) * 1.0f
                        val frontPresence = (cos(azimuthRad) * 1.0).toFloat() + if (centerActive) 0f else -2.0f

                        // Gentle speech clarity shelf (no harsh 2kHz radio spike)
                        val voiceContourDb = floatArrayOf(
                            -1.5f, -1.0f, -0.3f, 0.0f, 0.5f, 1.2f, 1.8f, 2.0f,
                            2.0f, 1.6f, 1.0f, 0.5f, 0.0f, 0.0f, 0.0f, 0.0f
                        )

                        val freqs = EqPresetsCatalog.bandFrequenciesHz
                        var maxPositiveGain = 0f
                        for (channel in 0..1) {
                            val channelPanDb = if (channel == 0) leftBias else rightBias
                            for (band in 0 until EQ_BAND_COUNT) {
                                val baseGain = if (current.eqEnabled) current.bandsDb[band] else 0f
                                val voiceGain = if (current.voiceClarityEnabled) voiceContourDb[band] else 0f
                                val presenceBoost = if (band in 6..9 && hasSpeakerOrPanMod) frontPresence * 0.5f else 0f
                                val totalGain = (baseGain + voiceGain + channelPanDb * 0.3f + presenceBoost)
                                    .coerceIn(-15f, 15f)
                                if (totalGain > maxPositiveGain) maxPositiveGain = totalGain
                                val cutoff = if (band == EQ_BAND_COUNT - 1) 22000f else {
                                    (freqs[band] + freqs[band + 1]) * 0.5f
                                }
                                eq.getBand(band).apply {
                                    isEnabled = abs(totalGain) > 0.1f
                                    cutoffFrequency = cutoff
                                    gain = totalGain
                                }
                            }
                            dp.setPostEqByChannelIndex(channel, eq)
                        }

                        val headroomDb = -(maxPositiveGain * 0.45f).coerceIn(0f, 4.5f)
                        dp.setInputGainAllChannelsTo(headroomDb)

                        val limiter = DynamicsProcessing.Limiter(
                            true,
                            maxPositiveGain > 2.5f,
                            0,
                            10f,
                            200f,
                            2.5f,
                            -0.5f,
                            0f
                        )
                        dp.setLimiterAllChannelsTo(limiter)
                        dp.enabled = true
                    } catch (e: Exception) {
                        Log.w(TAG, "Error applying DynamicsProcessing bands", e)
                    }
                }
            }

            legacyEqualizer?.let { eq ->
                try {
                    eq.enabled = true
                    val numBands = eq.numberOfBands.toInt()
                    val range = eq.bandLevelRange
                    val minMb = range[0].toFloat()
                    val maxMb = range[1].toFloat()
                    for (b in 0 until numBands) {
                        val mappedIdx = ((b.toFloat() / numBands) * EQ_BAND_COUNT).toInt()
                            .coerceIn(0, EQ_BAND_COUNT - 1)
                        val voiceBoost = if (current.voiceClarityEnabled && mappedIdx in 6..9) 1.8f else 0f
                        val db = (if (current.eqEnabled) current.bandsDb[mappedIdx] else 0f) + voiceBoost
                        val mb = (db * 100f).coerceIn(minMb, maxMb).toInt().toShort()
                        eq.setBandLevel(b.toShort(), mb)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Legacy equalizer apply failed", e)
                }
            }
        } else {
            // Pure transparent bypass when flat
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    dynamicsProcessing?.enabled = false
                }
            } catch (_: Exception) {}
            try {
                legacyEqualizer?.enabled = false
            } catch (_: Exception) {}
        }

        // Bass Boost — lazy-attached, strictly disabled when 0
        val rawBass = if (subAtmosActive) current.bassBoost else (current.bassBoost * 0.35f).toInt()
        val effectiveBass = if (current.voiceClarityEnabled) {
            rawBass.coerceAtMost(350)
        } else rawBass.coerceAtMost(MAX_SAFE_BASS)

        if (effectiveBass > 0) {
            ensureBassBoost()?.let { bb ->
                try {
                    if (bb.strengthSupported) {
                        bb.setStrength(effectiveBass.coerceIn(0, 1000).toShort())
                        bb.enabled = true
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "BassBoost apply failed", e)
                }
            }
        } else {
            try { bassBoostEffect?.enabled = false } catch (_: Exception) {}
        }

        // 3D Virtualizer — lazy-attached and strictly disabled unless user sets virtualizer3D > 0
        val surroundScale = (surroundActiveCount / 4f).coerceIn(0.2f, 1f)
        val effectiveVirt = if (current.dolbyAtmosEnabled && current.virtualizer3D > 0) {
            (current.virtualizer3D * current.spatialWidth * surroundScale)
                .toInt()
                .coerceIn(0, MAX_SAFE_VIRTUALIZER)
        } else 0

        if (effectiveVirt > 0) {
            ensureVirtualizer()?.let { virt ->
                try {
                    @Suppress("DEPRECATION")
                    if (virt.strengthSupported) {
                        @Suppress("DEPRECATION")
                        virt.setStrength(effectiveVirt.toShort())
                        virt.enabled = true
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Virtualizer apply failed", e)
                }
            }
        } else {
            try { virtualizerEffect?.enabled = false } catch (_: Exception) {}
        }

        // Reverb — lazy-attached and strictly disabled when NONE
        val useReverb = current.dolbyAtmosEnabled && current.reverbMode != ReverbRoomMode.NONE
        if (useReverb) {
            ensurePresetReverb()?.let { rev ->
                try {
                    rev.preset = current.reverbMode.presetId
                    rev.enabled = true
                } catch (e: Exception) {
                    Log.w(TAG, "PresetReverb apply failed", e)
                }
            }
        } else {
            try { presetReverb?.enabled = false } catch (_: Exception) {}
        }

        // Loudness Enhancer — lazy-attached ONLY when user explicitly boosts volume > 100% or selects preset gain
        val boostExtraMb = ((current.volumeBoostPercent - 100).coerceAtLeast(0)) * 5
        val totalGainMb = (current.loudnessGainMb + boostExtraMb).coerceIn(0, MAX_SAFE_LOUDNESS_MB)
        if (totalGainMb > 0) {
            ensureLoudnessEnhancer()?.let { le ->
                try {
                    le.setTargetGain(totalGainMb)
                    le.enabled = true
                } catch (e: Exception) {
                    Log.w(TAG, "LoudnessEnhancer apply failed", e)
                }
            }
        } else {
            try { loudnessEnhancer?.enabled = false } catch (_: Exception) {}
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
