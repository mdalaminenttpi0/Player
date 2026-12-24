package com.example.audio

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Real-time PCM DSP processor powering the 8D Speaker Control Ring:
 *  - Continuous 360° 8D auto-orbit rotation or manual azimuth/elevation aiming
 *  - Interaural Time Difference (Haas cross-delay) + constant-power ILD panning
 *  - Front/rear acoustic head-shadow filter when sound moves behind the listener
 *  - Individual 8-speaker ring weighting (FL, C, FR, SR, RR, RL, SL, SUB)
 *  - Stereo Mid/Side spatial width expansion
 */
@UnstableApi
class Spatial8DAudioProcessor : BaseAudioProcessor() {

    data class Config(
        val dolbyAtmosEnabled: Boolean = true,
        val azimuthDeg: Float = 0f,
        val elevationDeg: Float = 20f,
        val spatialWidth: Float = 0.75f,
        val virtualizerStrength: Float = 0f, // 0f..1f
        val orbit8dEnabled: Boolean = false,
        val orbit8dSpeedDegPerSec: Float = 45f,
        val speakersEnabled: List<Boolean> = List(8) { true }
    )

    companion object {
        // Ring speaker azimuth angles matching SPEAKER_RING_SPECS in SpatialAudioEqSheet
        private val SPEAKER_ANGLES_DEG = floatArrayOf(
            -45f,   // 0: FL
            0f,     // 1: C
            45f,    // 2: FR
            90f,    // 3: SR
            135f,   // 4: RR
            -135f,  // 5: RL
            -90f,   // 6: SL
            180f    // 7: SUB / Atmos
        )
        private const val MAX_DELAY_SAMPLES = 128
    }

    @Volatile
    private var config = Config()

    private val _liveAzimuthFlow = MutableStateFlow(0f)
    val liveAzimuthFlow: StateFlow<Float> = _liveAzimuthFlow.asStateFlow()

    @Volatile
    private var orbitAzimuthDeg: Float = 0f
    private var lastUiEmitMs: Long = 0L

    // Audio-thread only DSP state (zero heap allocations during queueInput)
    private val leftDelayRing = FloatArray(MAX_DELAY_SAMPLES)
    private val rightDelayRing = FloatArray(MAX_DELAY_SAMPLES)
    private var ringWriteIdx = 0
    private var rearLpLeft = 0f
    private var rearLpRight = 0f
    private var subLpLeft = 0f
    private var subLpRight = 0f

    fun updateConfig(newConfig: Config) {
        val prevOrbit = config.orbit8dEnabled
        config = newConfig
        if (!newConfig.orbit8dEnabled) {
            orbitAzimuthDeg = newConfig.azimuthDeg
            _liveAzimuthFlow.value = newConfig.azimuthDeg
        } else if (!prevOrbit) {
            orbitAzimuthDeg = newConfig.azimuthDeg
            _liveAzimuthFlow.value = orbitAzimuthDeg
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> inputAudioFormat
            else -> AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun onReset() {
        leftDelayRing.fill(0f)
        rightDelayRing.fill(0f)
        ringWriteIdx = 0
        rearLpLeft = 0f
        rearLpRight = 0f
        subLpLeft = 0f
        subLpRight = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val cfg = config
        val channels = max(1, inputAudioFormat.channelCount)
        val hasDisabledSpeaker = cfg.speakersEnabled.any { !it }
        val isNeutral = !cfg.dolbyAtmosEnabled || (
            !cfg.orbit8dEnabled &&
                abs(cfg.azimuthDeg) < 0.5f &&
                !hasDisabledSpeaker &&
                cfg.virtualizerStrength <= 0.01f &&
                cfg.spatialWidth <= 0.05f
            )

        // Pure pass-through when 8D/spatial is disabled or neutral
        if (isNeutral || channels != 2) {
            if (channels != 2 && cfg.dolbyAtmosEnabled && (hasDisabledSpeaker || cfg.orbit8dEnabled || abs(cfg.azimuthDeg) > 1f)) {
                processGenericGain(inputBuffer, remaining, channels, cfg)
                return
            }
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        val frameBytes = channels * 2 // PCM_16BIT * 2 channels
        val frames = remaining / frameBytes
        if (frames <= 0) return

        val out = replaceOutputBuffer(frames * frameBytes)

        val elRad = Math.toRadians(cfg.elevationDeg.coerceIn(0f, 90f).toDouble()).toFloat()
        val horizProjection = cos(elRad).coerceIn(0.25f, 1.0f)

        val leftSpeakerActiveCount = listOf(0, 5, 6).count { cfg.speakersEnabled.getOrElse(it) { true } }
        val rightSpeakerActiveCount = listOf(2, 3, 4).count { cfg.speakersEnabled.getOrElse(it) { true } }
        val centerOn = cfg.speakersEnabled.getOrElse(1) { true }
        val subOn = cfg.speakersEnabled.getOrElse(7) { true }

        val leftSpeakerScale = 0.22f + 0.78f * (leftSpeakerActiveCount / 3f)
        val rightSpeakerScale = 0.22f + 0.78f * (rightSpeakerActiveCount / 3f)
        val centerBias = if (centerOn) 1.0f else 0.58f
        val subGain = if (subOn) 1.0f else 0.28f

        val widthExpand = (cfg.spatialWidth * 0.42f + cfg.virtualizerStrength * 0.30f).coerceIn(0f, 0.75f)
        val subAlpha = (2.0 * PI * 110.0 / sampleRate).toFloat().coerceIn(0.005f, 0.35f)

        val degPerSample = if (cfg.orbit8dEnabled) {
            cfg.orbit8dSpeedDegPerSec / sampleRate.toFloat()
        } else 0f

        var curAzDeg = if (cfg.orbit8dEnabled) orbitAzimuthDeg else cfg.azimuthDeg

        // Block-rate spatial coefficients when not rotating, or updated smoothly every 32 frames when orbiting
        var blockPanL = 1f
        var blockPanR = 1f
        var blockDelayL = 0
        var blockDelayR = 0
        var blockRearMix = 0f
        var blockRingSectorScale = 1f

        fun recomputeSpatialForAngle(deg: Float) {
            val azRad = Math.toRadians(deg.toDouble()).toFloat()
            val s = sin(azRad) * horizProjection
            val c = cos(azRad)

            // Constant-power + directional attenuation for strong audible 8D L/R sweep
            val panNorm = ((s + 1f) * 0.5f).coerceIn(0f, 1f)
            val orbitDepth = if (cfg.orbit8dEnabled || abs(deg) > 1f) 0.78f else 0f
            val equalL = cos(panNorm * (PI.toFloat() * 0.5f))
            val equalR = sin(panNorm * (PI.toFloat() * 0.5f))
            blockPanL = ((1f - orbitDepth) + orbitDepth * equalL * 1.32f).coerceIn(0.25f, 1.35f)
            blockPanR = ((1f - orbitDepth) + orbitDepth * equalR * 1.32f).coerceIn(0.25f, 1.35f)

            // Interaural Time Difference (up to 0.46ms)
            val maxItdSamples = min(MAX_DELAY_SAMPLES - 2, (sampleRate * 0.00046f).roundToInt().coerceAtLeast(1))
            val itdSamples = (abs(s) * maxItdSamples).roundToInt()
            if (s >= 0f) {
                // Sound is on the right -> right ear arrives first, left ear delayed
                blockDelayL = itdSamples
                blockDelayR = 0
            } else {
                // Sound is on the left -> left ear arrives first, right ear delayed
                blockDelayL = 0
                blockDelayR = itdSamples
            }

            // Rear shadow warmth when virtual sound moves behind listener (cos < 0)
            blockRearMix = ((-c).coerceIn(0f, 1f)) * 0.65f

            // Attenuate beam if aimed straight at a muted speaker in the 8D Ring
            var weightSum = 0f
            var activeWeightSum = 0f
            for (idx in 0 until 8) {
                val spRad = Math.toRadians(SPEAKER_ANGLES_DEG[idx].toDouble()).toFloat()
                val alignment = max(0f, cos(azRad - spRad))
                val w = alignment * alignment
                weightSum += w
                if (cfg.speakersEnabled.getOrElse(idx) { true }) {
                    activeWeightSum += w
                }
            }
            blockRingSectorScale = if (weightSum > 0.01f) {
                (0.32f + 0.68f * (activeWeightSum / weightSum)).coerceIn(0.32f, 1.0f)
            } else 1f
        }

        recomputeSpatialForAngle(curAzDeg)
        val rearAlpha = (2.0 * PI * 3200.0 / sampleRate).toFloat().coerceIn(0.05f, 0.75f)

        for (i in 0 until frames) {
            if (cfg.orbit8dEnabled && (i and 31) == 0 && i > 0) {
                curAzDeg += degPerSample * 32f
                if (curAzDeg > 180f) curAzDeg -= 360f
                if (curAzDeg < -180f) curAzDeg += 360f
                recomputeSpatialForAngle(curAzDeg)
            }

            val rawL = inputBuffer.getShort().toFloat()
            val rawR = inputBuffer.getShort().toFloat()

            // Mid/Side spatial width & center speaker control
            val mid = (rawL + rawR) * 0.5f * centerBias
            val side = (rawL - rawR) * 0.5f * (1f + widthExpand)

            val wideL = mid + side
            val wideR = mid - side

            // Write circular Haas ITD delay buffer
            leftDelayRing[ringWriteIdx] = wideL
            rightDelayRing[ringWriteIdx] = wideR

            val readLIdx = (ringWriteIdx - blockDelayL + MAX_DELAY_SAMPLES) % MAX_DELAY_SAMPLES
            val readRIdx = (ringWriteIdx - blockDelayR + MAX_DELAY_SAMPLES) % MAX_DELAY_SAMPLES
            ringWriteIdx = (ringWriteIdx + 1) % MAX_DELAY_SAMPLES

            var outL = leftDelayRing[readLIdx] * blockPanL * leftSpeakerScale * blockRingSectorScale
            var outR = rightDelayRing[readRIdx] * blockPanR * rightSpeakerScale * blockRingSectorScale

            // Rear head-shadow low-pass filter
            rearLpLeft += rearAlpha * (outL - rearLpLeft)
            rearLpRight += rearAlpha * (outR - rearLpRight)
            if (blockRearMix > 0.01f) {
                outL = outL * (1f - blockRearMix) + rearLpLeft * blockRearMix
                outR = outR * (1f - blockRearMix) + rearLpRight * blockRearMix
            }

            // SUB / Atmos low-frequency trim when SUB node is toggled off
            if (!subOn) {
                subLpLeft += subAlpha * (outL - subLpLeft)
                subLpRight += subAlpha * (outR - subLpRight)
                outL = (outL - subLpLeft) + subLpLeft * subGain
                outR = (outR - subLpRight) + subLpRight * subGain
            }

            out.putShort(outL.roundToInt().coerceIn(-32767, 32767).toShort())
            out.putShort(outR.roundToInt().coerceIn(-32767, 32767).toShort())
        }

        if (cfg.orbit8dEnabled) {
            val tailFrames = frames and 31
            if (tailFrames > 0) {
                curAzDeg += degPerSample * tailFrames
                if (curAzDeg > 180f) curAzDeg -= 360f
                if (curAzDeg < -180f) curAzDeg += 360f
            }
            orbitAzimuthDeg = curAzDeg
            val nowMs = SystemClock.elapsedRealtime()
            if (nowMs - lastUiEmitMs >= 32L) {
                lastUiEmitMs = nowMs
                _liveAzimuthFlow.value = curAzDeg
            }
        }

        out.flip()
    }

    private fun processGenericGain(
        inputBuffer: ByteBuffer,
        remaining: Int,
        channels: Int,
        cfg: Config
    ) {
        val frameBytes = channels * 2
        val frames = remaining / frameBytes
        if (frames <= 0) return
        val out = replaceOutputBuffer(frames * frameBytes)
        val activeRatio = (cfg.speakersEnabled.count { it } / 8f).coerceIn(0.25f, 1f)
        for (f in 0 until frames) {
            for (c in 0 until channels) {
                val sample = (inputBuffer.getShort() * activeRatio).roundToInt().coerceIn(-32767, 32767)
                out.putShort(sample.toShort())
            }
        }
        out.flip()
    }
}
