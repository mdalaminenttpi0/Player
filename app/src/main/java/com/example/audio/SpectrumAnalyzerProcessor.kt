package com.example.audio

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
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
    private val workerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val isComputingFft = AtomicBoolean(false)

    // Written ONLY by audio thread when !isComputingFft; read ONLY by workerScope while isComputingFft == true
    private val stagingSamples = FloatArray(fftSize)
    private var stagingLeftEnergy = 0f
    private var stagingRightEnergy = 0f
    private var stagingCount = 0
    private var stagingSampleRate = 48000
    private var stagingChannelCount = 2
    private var lastSampleElapsedMs = 0L

    // Worker-only FFT buffers (zero per-frame allocations on audio thread)
    private val hannWindow = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }
    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val magnitudes = FloatArray(fftSize / 2)
    private val smoothed16 = FloatArray(16)
    private val smoothed32 = FloatArray(32)
    private val bandStartBins = IntArray(32) { b ->
        max(1, (fftSize / 2).toDouble().pow(b / 32.0).toInt())
    }
    private val bandEndBins = IntArray(32) { b ->
        val start = max(1, (fftSize / 2).toDouble().pow(b / 32.0).toInt())
        max(start + 1, (fftSize / 2).toDouble().pow((b + 1) / 32.0).toInt()).coerceAtMost(fftSize / 2)
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        // Always copy PCM bytes directly with zero blocking or DSP mutation
        val nowMs = SystemClock.elapsedRealtime()
        val shouldTapForVisualizer = !isComputingFft.get() && (nowMs - lastSampleElapsedMs >= 33L)
        val duplicate = if (shouldTapForVisualizer) {
            inputBuffer.asReadOnlyBuffer().order(inputBuffer.order())
        } else null

        val outputBuffer = replaceOutputBuffer(remaining)
        outputBuffer.put(inputBuffer)
        outputBuffer.flip()

        if (duplicate != null) {
            tapSamplesNonBlocking(duplicate, nowMs)
        }
    }

    private fun tapSamplesNonBlocking(buf: ByteBuffer, nowMs: Long) {
        val channels = max(1, inputAudioFormat.channelCount)
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val bytesPerSample = if (isFloat) 4 else 2
        val frameBytes = bytesPerSample * channels
        val totalFrames = buf.remaining() / frameBytes
        if (totalFrames <= 0) return

        val stride = max(1, totalFrames / fftSize)
        var writeIdx = 0
        var lAcc = 0f
        var rAcc = 0f
        var frameIdx = 0
        val basePos = buf.position()

        while (frameIdx < totalFrames && writeIdx < fftSize) {
            val byteOffset = basePos + frameIdx * frameBytes
            val lSample = if (isFloat) {
                buf.getFloat(byteOffset).coerceIn(-1f, 1f)
            } else {
                buf.getShort(byteOffset) / 32768f
            }
            val rSample = if (channels > 1) {
                val rOffset = byteOffset + bytesPerSample
                if (isFloat) {
                    buf.getFloat(rOffset).coerceIn(-1f, 1f)
                } else {
                    buf.getShort(rOffset) / 32768f
                }
            } else lSample

            stagingSamples[writeIdx++] = (lSample + rSample) * 0.5f
            lAcc += lSample * lSample
            rAcc += rSample * rSample
            frameIdx += stride
        }

        if (writeIdx == 0) return
        while (writeIdx < fftSize) {
            stagingSamples[writeIdx++] = 0f
        }

        stagingLeftEnergy = lAcc
        stagingRightEnergy = rAcc
        stagingCount = max(1, frameIdx / stride)
        stagingSampleRate = inputAudioFormat.sampleRate.takeIf { it > 0 } ?: 48000
        stagingChannelCount = channels
        lastSampleElapsedMs = nowMs

        if (isComputingFft.compareAndSet(false, true)) {
            workerScope.launch {
                try {
                    computeAndEmitSpectrum()
                } finally {
                    isComputingFft.set(false)
                }
            }
        }
    }

    private fun computeAndEmitSpectrum() {
        for (i in 0 until fftSize) {
            real[i] = stagingSamples[i] * hannWindow[i]
            imag[i] = 0f
        }

        fftInPlace(real, imag)

        val half = fftSize / 2
        for (i in 1 until half) {
            val mag = sqrt(real[i] * real[i] + imag[i] * imag[i]) / (fftSize / 4f)
            val db = 20f * log10(max(mag, 1e-5f))
            magnitudes[i] = ((db + 65f) / 65f).coerceIn(0f, 1f)
        }

        val bands32 = FloatArray(32)
        for (b in 0 until 32) {
            var peak = 0f
            for (k in bandStartBins[b] until bandEndBins[b]) {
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
        val mid = (bands16[4] + bands16[5] + bands16[6] + bands16[7] + bands16[8] + bands16[9] + bands16[10]) / 7f
        val treble = (bands16[11] + bands16[12] + bands16[13] + bands16[14] + bands16[15]) / 5f

        val count = max(1, stagingCount)
        val lRms = sqrt(stagingLeftEnergy / count).coerceIn(0f, 1f)
        val rRms = sqrt(stagingRightEnergy / count).coerceIn(0f, 1f)

        val waveformStep = fftSize / 48
        val wave = List(48) { idx ->
            stagingSamples[(idx * waveformStep).coerceIn(0, fftSize - 1)].coerceIn(-1f, 1f)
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
            sampleRateHz = stagingSampleRate,
            channelCount = stagingChannelCount
        )
    }

    override fun onReset() {
        smoothed16.fill(0f)
        smoothed32.fill(0f)
        if (!isComputingFft.get()) {
            stagingSamples.fill(0f)
        }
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
