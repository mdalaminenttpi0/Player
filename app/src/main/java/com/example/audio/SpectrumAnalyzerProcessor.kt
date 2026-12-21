package com.example.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class AudioSpectrumSnapshot(
    val bands16: List<Float> = List(16) { 0f },
    val bands32: List<Float> = List(32) { 0f },
    val waveform: List<Float> = List(48) { 0f },
    val bassEnergy: Float = 0f,
    val midEnergy: Float = 0f,
    val trebleEnergy: Float = 0f,
    val leftRms: Float = 0f,
    val rightRms: Float = 0f,
    val peakLevel: Float = 0f,
    val sampleRateHz: Int = 48000,
    val channelCount: Int = 2
)

@UnstableApi
class SpectrumAnalyzerProcessor : BaseAudioProcessor() {

    private val _spectrumFlow = MutableStateFlow(AudioSpectrumSnapshot())
    val spectrumFlow: StateFlow<AudioSpectrumSnapshot> = _spectrumFlow.asStateFlow()

    private val fftSize = 512
    private val sampleBuffer = FloatArray(fftSize)
    private var sampleWriteIdx = 0
    private var leftEnergyAcc = 0f
    private var rightEnergyAcc = 0f
    private var energySampleCount = 0

    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val smoothed16 = FloatArray(16)
    private val smoothed32 = FloatArray(32)
    private var lastEmitTimeMs = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val duplicate = inputBuffer.asReadOnlyBuffer().order(inputBuffer.order())
        outputBuffer.put(inputBuffer)
        outputBuffer.flip()

        analyzePcm(duplicate)
    }

    private fun analyzePcm(buf: ByteBuffer) {
        val channels = max(1, inputAudioFormat.channelCount)
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val bytesPerSample = if (isFloat) 4 else 2
        val frameBytes = bytesPerSample * channels
        val totalFrames = buf.remaining() / frameBytes
        if (totalFrames <= 0) return

        for (frame in 0 until totalFrames) {
            var mono = 0f
            for (ch in 0 until channels) {
                val sample = if (isFloat) {
                    buf.float.coerceIn(-1f, 1f)
                } else {
                    buf.short / 32768f
                }
                mono += sample
                if (ch == 0) leftEnergyAcc += sample * sample
                if (ch == 1 || channels == 1) rightEnergyAcc += sample * sample
            }
            mono /= channels
            energySampleCount++

            sampleBuffer[sampleWriteIdx++] = mono
            if (sampleWriteIdx >= fftSize) {
                sampleWriteIdx = 0
                val now = System.currentTimeMillis()
                if (now - lastEmitTimeMs >= 24L) {
                    lastEmitTimeMs = now
                    computeAndEmitSpectrum()
                }
            }
        }
    }

    private fun computeAndEmitSpectrum() {
        for (i in 0 until fftSize) {
            // Hann window for clean spectral peaks
            val window = (0.5f * (1f - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
            real[i] = sampleBuffer[i] * window
            imag[i] = 0f
        }

        fftInPlace(real, imag)

        val half = fftSize / 2
        val magnitudes = FloatArray(half)
        for (i in 1 until half) {
            val mag = sqrt(real[i] * real[i] + imag[i] * imag[i]) / (fftSize / 4f)
            val db = 20f * log10(max(mag, 1e-5f))
            // Map [-65dB .. 0dB] -> [0f .. 1f]
            magnitudes[i] = ((db + 65f) / 65f).coerceIn(0f, 1f)
        }

        // Group into 32 logarithmic bands
        val bands32 = FloatArray(32)
        for (b in 0 until 32) {
            val startBin = max(1, (Math.pow(half.toDouble(), b / 32.0)).toInt())
            val endBin = max(startBin + 1, (Math.pow(half.toDouble(), (b + 1) / 32.0)).toInt()).coerceAtMost(half)
            var peak = 0f
            for (k in startBin until endBin) {
                if (magnitudes[k] > peak) peak = magnitudes[k]
            }
            smoothed32[b] = smoothed32[b] * 0.55f + peak * 0.45f
            bands32[b] = smoothed32[b]
        }

        val bands16 = FloatArray(16)
        for (b in 0 until 16) {
            val v = (bands32[b * 2] + bands32[b * 2 + 1]) * 0.5f
            smoothed16[b] = smoothed16[b] * 0.5f + v * 0.5f
            bands16[b] = smoothed16[b]
        }

        val bass = (bands16[0] + bands16[1] + bands16[2] + bands16[3]) / 4f
        val mid = (bands16.slice(4..10).sum()) / 7f
        val treble = (bands16.slice(11..15).sum()) / 5f

        val count = max(1, energySampleCount)
        val lRms = sqrt(leftEnergyAcc / count).coerceIn(0f, 1f)
        val rRms = sqrt(rightEnergyAcc / count).coerceIn(0f, 1f)
        leftEnergyAcc = 0f
        rightEnergyAcc = 0f
        energySampleCount = 0

        val waveformStep = fftSize / 48
        val wave = List(48) { idx ->
            sampleBuffer[(idx * waveformStep).coerceIn(0, fftSize - 1)].coerceIn(-1f, 1f)
        }

        _spectrumFlow.value = AudioSpectrumSnapshot(
            bands16 = bands16.toList(),
            bands32 = bands32.toList(),
            waveform = wave,
            bassEnergy = bass,
            midEnergy = mid,
            trebleEnergy = treble,
            leftRms = lRms,
            rightRms = rRms,
            peakLevel = max(lRms, rRms),
            sampleRateHz = inputAudioFormat.sampleRate.takeIf { it > 0 } ?: 48000,
            channelCount = inputAudioFormat.channelCount.takeIf { it > 0 } ?: 2
        )
    }

    override fun onReset() {
        sampleBuffer.fill(0f)
        smoothed16.fill(0f)
        smoothed32.fill(0f)
        sampleWriteIdx = 0
        leftEnergyAcc = 0f
        rightEnergyAcc = 0f
        energySampleCount = 0
        _spectrumFlow.value = AudioSpectrumSnapshot()
    }

    private fun fftInPlace(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tmpR = re[i]; re[i] = re[j]; re[j] = tmpR
                val tmpI = im[i]; im[i] = im[j]; im[j] = tmpI
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenR = cos(ang).toFloat()
            val wLenI = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wR = 1f
                var wI = 0f
                for (k in 0 until len / 2) {
                    val uR = re[i + k]
                    val uI = im[i + k]
                    val vR = re[i + k + len / 2] * wR - im[i + k + len / 2] * wI
                    val vI = re[i + k + len / 2] * wI + im[i + k + len / 2] * wR
                    re[i + k] = uR + vR
                    im[i + k] = uI + vI
                    re[i + k + len / 2] = uR - vR
                    im[i + k + len / 2] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }
}
