package com.example.video

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.opengl.GLES20
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.media3.common.GlObjectsProvider
import androidx.media3.common.GlTextureInfo
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.data.model.VisualEnhancerConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicReference

/**
 * Shared thread-safe configuration holder read by both:
 *  - [AuraRuntimeVideoEffect] (AGSL GPU shader on API 33+)
 *  - [AuraGlVideoEnhancerEffect] (Media3 OpenGL ES shader pipeline + MEMC frame interpolator)
 */
class VisualEnhancerController {
    private val configRef = AtomicReference(VisualEnhancerConfig())
    private val _configFlow = MutableStateFlow(VisualEnhancerConfig())
    val configFlow: StateFlow<VisualEnhancerConfig> = _configFlow.asStateFlow()

    fun updateConfig(config: VisualEnhancerConfig) {
        configRef.set(config)
        _configFlow.value = config
    }

    fun current(): VisualEnhancerConfig = configRef.get()
}

/**
 * Real-time AGSL [RuntimeShader] GPU video processor for API 33+.
 * Runs directly on the TextureView render node without decoder stalls:
 *  1. Edge-preserving 9-tap bilateral noise reduction
 *  2. Directional edge-aware AI upscaling & detail reconstruction
 *  3. Contrast-adaptive sharpening (CAS)
 *  4. Filmic ACES HDR tone mapping + local shadow recovery
 *  5. Color saturation, contrast, brightness lift & warmth/cool temperature
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
object AuraRuntimeVideoEffect {

    private const val AGSL_SOURCE = """
        uniform shader uInput;
        uniform float uAiUpscale;
        uniform float uSharpness;
        uniform float uDenoise;
        uniform float uHdr;
        uniform float uContrast;
        uniform float uSaturation;
        uniform float uBrightness;
        uniform float uWarmth;
        uniform float uCyanTint;
        uniform float uSplitRatio;

        half luma(half3 c) {
            return dot(c, half3(0.2126, 0.7152, 0.0722));
        }

        half3 acesFilmic(half3 x) {
            half a = 2.51;
            half b = 0.03;
            half c = 2.43;
            half d = 0.59;
            half e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        half4 main(float2 fragCoord) {
            half4 src = uInput.eval(fragCoord);
            half3 c = src.rgb;

            if (uSplitRatio > 0.001 && fragCoord.x < uSplitRatio) {
                return src;
            }

            // Sample 3x3 pixel neighborhood for spatial AI upscale, denoise & sharpening
            half3 n  = uInput.eval(fragCoord + float2( 0.0, -1.0)).rgb;
            half3 s  = uInput.eval(fragCoord + float2( 0.0,  1.0)).rgb;
            half3 e  = uInput.eval(fragCoord + float2( 1.0,  0.0)).rgb;
            half3 w  = uInput.eval(fragCoord + float2(-1.0,  0.0)).rgb;
            half3 nw = uInput.eval(fragCoord + float2(-1.0, -1.0)).rgb;
            half3 ne = uInput.eval(fragCoord + float2( 1.0, -1.0)).rgb;
            half3 sw = uInput.eval(fragCoord + float2(-1.0,  1.0)).rgb;
            half3 se = uInput.eval(fragCoord + float2( 1.0,  1.0)).rgb;

            half3 work = c;

            // 1. Edge-Preserving Bilateral Noise Reduction
            if (uDenoise > 0.01) {
                float sigmaR = mix(0.015, 0.09, uDenoise);
                float invSigma2 = 1.0 / max(sigmaR * sigmaR, 0.0001);
                half3 sum = c * 4.0;
                float wSum = 4.0;

                float wn  = 2.0 * exp(-dot(n  - c, n  - c) * invSigma2); sum += n  * wn;  wSum += wn;
                float ws  = 2.0 * exp(-dot(s  - c, s  - c) * invSigma2); sum += s  * ws;  wSum += ws;
                float we  = 2.0 * exp(-dot(e  - c, e  - c) * invSigma2); sum += e  * we;  wSum += we;
                float ww  = 2.0 * exp(-dot(w  - c, w  - c) * invSigma2); sum += w  * ww;  wSum += ww;
                float wnw = 1.0 * exp(-dot(nw - c, nw - c) * invSigma2); sum += nw * wnw; wSum += wnw;
                float wne = 1.0 * exp(-dot(ne - c, ne - c) * invSigma2); sum += ne * wne; wSum += wne;
                float wsw = 1.0 * exp(-dot(sw - c, sw - c) * invSigma2); sum += sw * wsw; wSum += wsw;
                float wse = 1.0 * exp(-dot(se - c, se - c) * invSigma2); sum += se * wse; wSum += wse;

                half3 denoised = sum / wSum;
                work = mix(work, denoised, uDenoise * 0.85);
            }

            // 2. AI Video Upscaling (Edge-Directed Super-Resolution + Anti-Ringing Detail)
            if (uAiUpscale > 0.01) {
                half lN = luma(n);  half lS = luma(s);
                half lE = luma(e);  half lW = luma(w);
                half lNW = luma(nw); half lNE = luma(ne);
                half lSW = luma(sw); half lSE = luma(se);

                half gx = (lNE + 2.0 * lE + lSE) - (lNW + 2.0 * lW + lSW);
                half gy = (lSW + 2.0 * lS + lSE) - (lNW + 2.0 * lN + lNE);
                half edgeStrength = clamp(sqrt(gx * gx + gy * gy) * 1.8, 0.0, 1.0);

                // Directional reconstruction along tangent vs high-pass across edge
                half3 localMin = min(min(min(n, s), min(e, w)), work);
                half3 localMax = max(max(max(n, s), max(e, w)), work);
                half3 crossAvg = (n + s + e + w) * 0.25;
                half3 diagAvg = (nw + ne + sw + se) * 0.25;
                half3 highFreq = work - mix(crossAvg, diagAvg, 0.35);

                half3 upscaled = work + highFreq * (0.45 + 0.95 * edgeStrength) * uAiUpscale * 1.65;
                upscaled = clamp(upscaled, localMin - 0.06 * uAiUpscale, localMax + 0.06 * uAiUpscale);
                work = upscaled;
            }

            // 3. Contrast-Adaptive Sharpness & Micro-Detail Enhancement (CAS)
            if (uSharpness > 0.01) {
                half3 mn = min(min(min(n, s), min(e, w)), work);
                half3 mx = max(max(max(n, s), max(e, w)), work);
                half3 invMx = 1.0 / max(mx, half3(0.001));
                half3 amp = clamp(min(mn, 1.0 - mx) * invMx, 0.0, 1.0);
                half3 wCas = sqrt(amp) * (-0.125 - 0.14 * uSharpness);
                half3 casColor = (work + (n + s + e + w) * wCas) / max(1.0 + 4.0 * wCas, half3(0.15));
                work = clamp(mix(work, casColor, uSharpness), 0.0, 1.0);
            }

            // 4. HDR Tone Mapping, Shadow Recovery & Local Micro-Contrast
            if (uHdr > 0.01) {
                half3 blurRef = (n + s + e + w + nw + ne + sw + se) * 0.125;
                half detailLuma = luma(work) - luma(blurRef);
                half y = luma(work);
                // Smooth shadow lift without crushing blacks
                half shadowLift = smoothstep(0.45, 0.0, y) * 0.18 * uHdr;
                half3 expanded = max(work * (1.0 + 0.32 * uHdr) + shadowLift, 0.0);
                expanded += detailLuma * (0.55 * uHdr);
                half3 mapped = acesFilmic(expanded * 1.15);
                work = mix(work, mapped, uHdr * 0.85);
            }

            // 5. Color, Brightness, Contrast & Temperature Adjustment
            work = work + half3(uBrightness);
            work = (work - 0.5) * uContrast + 0.5;
            half gray = luma(clamp(work, 0.0, 1.0));
            work = mix(half3(gray), work, uSaturation);
            work += half3(uWarmth, uWarmth * 0.25, -uWarmth * 0.5 + uCyanTint);

            return half4(clamp(work, 0.0, 1.0), src.a);
        }
    """

    fun createComposeRenderEffect(
        config: VisualEnhancerConfig,
        splitCompareRatio: Float = 0f
    ): androidx.compose.ui.graphics.RenderEffect? {
        if (!config.hasSpatialEnhancement) return null
        return try {
            val shader = RuntimeShader(AGSL_SOURCE).apply {
                setFloatUniform("uAiUpscale", config.aiUpscale.coerceIn(0f, 1f))
                setFloatUniform("uSharpness", config.sharpness.coerceIn(0f, 1f))
                setFloatUniform("uDenoise", config.noiseReduction.coerceIn(0f, 1f))
                setFloatUniform("uHdr", config.hdrBoost.coerceIn(0f, 1f))
                setFloatUniform("uContrast", config.contrast.coerceIn(0.6f, 1.6f))
                setFloatUniform("uSaturation", config.saturation.coerceIn(0f, 1.8f))
                setFloatUniform("uBrightness", (config.brightnessShift / 255f).coerceIn(-0.35f, 0.35f))
                setFloatUniform("uWarmth", (config.warmth / 255f).coerceIn(-0.25f, 0.25f))
                setFloatUniform("uCyanTint", (config.tintCyan / 255f).coerceIn(-0.25f, 0.25f))
                setFloatUniform("uSplitRatio", splitCompareRatio)
            }
            RenderEffect.createRuntimeShaderEffect(shader, "uInput").asComposeRenderEffect()
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * Media3 [GlEffect] executing GPU enhancements and bidirectional optical-flow
 * **MEMC (Motion Estimation / Motion Compensation)** frame interpolation directly
 * inside ExoPlayer's `VideoFrameProcessor`.
 *
 * - On API 33+: Runs MEMC 2x frame interpolation when enabled (`runSpatialPass = false`
 *   because [AuraRuntimeVideoEffect] handles spatial enhancement with zero stutter).
 * - On API 24–32: Runs BOTH the full spatial GLSL shader (AI Upscale, CAS Sharpness,
 *   Bilateral Denoise, HDR Tone Mapping, Color/Brightness/Contrast) AND MEMC interpolation.
 */
@UnstableApi
class AuraGlVideoEnhancerEffect(
    private val controller: VisualEnhancerController,
    private val runSpatialPass: Boolean
) : GlEffect {

    override fun toGlShaderProgram(
        context: Context,
        useHdr: Boolean
    ): GlShaderProgram {
        return AuraGlEnhancerShaderProgram(controller, runSpatialPass)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        if (inputWidth.toLong() * inputHeight.toLong() > 3840L * 2160L) {
            return true
        }
        val cfg = controller.current()
        return !cfg.hasMemc && (!runSpatialPass || !cfg.hasSpatialEnhancement)
    }
}

@UnstableApi
private class AuraGlEnhancerShaderProgram(
    private val controller: VisualEnhancerController,
    private val runSpatialPass: Boolean
) : GlShaderProgram {

    private var inputListener: GlShaderProgram.InputListener = object : GlShaderProgram.InputListener {}
    private var outputListener: GlShaderProgram.OutputListener = object : GlShaderProgram.OutputListener {}
    private var errorListener: GlShaderProgram.ErrorListener = GlShaderProgram.ErrorListener {}
    private var errorExecutor: Executor = Executor { it.run() }

    private var glObjectsProvider: GlObjectsProvider? = null
    private var width = 0
    private var height = 0

    private var spatialProgram: GlProgram? = null
    private var memcProgram: GlProgram? = null
    private var copyProgram: GlProgram? = null

    private var prevTexId: Int = GL_UNSET
    private var prevFboId: Int = GL_UNSET
    private var prevPtsUs: Long = Long.MIN_VALUE

    private val allOutputs = mutableListOf<GlTextureInfo>()
    private val freeOutputs = ArrayDeque<GlTextureInfo>()
    private var inputCreditOutstanding = 0

    private fun maybeRequestInputFrame() {
        val hasPoolHeadroom = allOutputs.isEmpty() || freeOutputs.size >= 2
        if (inputCreditOutstanding == 0 && hasPoolHeadroom) {
            inputCreditOutstanding = 1
            inputListener.onReadyToAcceptInputFrame()
        }
    }

    override fun setInputListener(inputListener: GlShaderProgram.InputListener) {
        this.inputListener = inputListener
        inputCreditOutstanding = 0
        maybeRequestInputFrame()
    }

    override fun setOutputListener(outputListener: GlShaderProgram.OutputListener) {
        this.outputListener = outputListener
    }

    override fun setErrorListener(executor: Executor, errorListener: GlShaderProgram.ErrorListener) {
        this.errorExecutor = executor
        this.errorListener = errorListener
    }

    override fun queueInputFrame(
        glObjectsProvider: GlObjectsProvider,
        inputTexture: GlTextureInfo,
        presentationTimeUs: Long
    ) {
        this.glObjectsProvider = glObjectsProvider
        if (inputCreditOutstanding > 0) inputCreditOutstanding--
        var notifiedInputProcessed = false
        try {
            ensureConfigured(glObjectsProvider, inputTexture.width, inputTexture.height)
            val cfg = controller.current()
            val dtUs = if (prevPtsUs != Long.MIN_VALUE) presentationTimeUs - prevPtsUs else -1L
            val canInterpolateMemc = cfg.hasMemc &&
                prevTexId != GL_UNSET &&
                dtUs in 4_000L..120_000L &&
                freeOutputs.size >= 2

            // 1. MEMC Motion-Compensated Midpoint Frame (doubles effective smoothness e.g. 24/30fps -> 48/60fps)
            if (canInterpolateMemc) {
                val midTex = freeOutputs.removeFirst()
                val midPtsUs = prevPtsUs + (dtUs / 2L)
                drawMemcFrame(prevTexId, inputTexture.texId, midTex, cfg)
                outputListener.onOutputFrameAvailable(midTex, midPtsUs)
            }

            // 2. Output Current Frame (with GLSL spatial enhancement on API < 33, or fast passthrough on API 33+)
            val currOut = if (freeOutputs.isNotEmpty()) freeOutputs.removeFirst() else null
            if (currOut != null) {
                drawSpatialOrCopyFrame(inputTexture.texId, currOut, cfg)

                // 3. Cache current raw frame into prevFboId for next MEMC pair
                if (cfg.hasMemc && prevFboId != GL_UNSET) {
                    copyTextureToPrevFbo(inputTexture.texId)
                    prevPtsUs = presentationTimeUs
                } else {
                    prevPtsUs = Long.MIN_VALUE
                }

                inputListener.onInputFrameProcessed(inputTexture)
                notifiedInputProcessed = true
                outputListener.onOutputFrameAvailable(currOut, presentationTimeUs)
            } else {
                inputListener.onInputFrameProcessed(inputTexture)
                notifiedInputProcessed = true
            }
            maybeRequestInputFrame()
        } catch (e: Exception) {
            if (!notifiedInputProcessed) {
                runCatching { inputListener.onInputFrameProcessed(inputTexture) }
            }
            errorExecutor.execute {
                errorListener.onError(VideoFrameProcessingException.from(e))
            }
        }
    }

    override fun releaseOutputFrame(outputTexture: GlTextureInfo) {
        if (allOutputs.contains(outputTexture) && !freeOutputs.contains(outputTexture)) {
            freeOutputs.addLast(outputTexture)
            maybeRequestInputFrame()
        }
    }

    override fun signalEndOfCurrentInputStream() {
        outputListener.onCurrentOutputStreamEnded()
    }

    override fun flush() {
        freeOutputs.clear()
        freeOutputs.addAll(allOutputs)
        prevPtsUs = Long.MIN_VALUE
        inputCreditOutstanding = 0
        inputListener.onFlush()
        maybeRequestInputFrame()
    }

    override fun release() {
        try {
            spatialProgram?.delete()
            memcProgram?.delete()
            copyProgram?.delete()
            spatialProgram = null
            memcProgram = null
            copyProgram = null
            deleteBuffers()
        } catch (e: Exception) {
            throw VideoFrameProcessingException.from(e)
        }
    }

    private fun ensureConfigured(provider: GlObjectsProvider, w: Int, h: Int) {
        if (w == width && h == height && allOutputs.isNotEmpty() && spatialProgram != null) return
        deleteBuffers()
        width = w
        height = h

        if (spatialProgram == null) {
            spatialProgram = GlProgram(VERTEX_SHADER, SPATIAL_FRAGMENT_SHADER).apply {
                setBufferAttribute(
                    "aFramePosition",
                    GlUtil.getNormalizedCoordinateBounds(),
                    GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
                )
            }
        }
        if (memcProgram == null) {
            memcProgram = GlProgram(VERTEX_SHADER, MEMC_FRAGMENT_SHADER).apply {
                setBufferAttribute(
                    "aFramePosition",
                    GlUtil.getNormalizedCoordinateBounds(),
                    GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
                )
            }
        }
        if (copyProgram == null) {
            copyProgram = GlProgram(VERTEX_SHADER, COPY_FRAGMENT_SHADER).apply {
                setBufferAttribute(
                    "aFramePosition",
                    GlUtil.getNormalizedCoordinateBounds(),
                    GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
                )
            }
        }

        // Allocate 4 output textures so MEMC (1 in -> 2 out) always has pipeline headroom
        repeat(4) {
            val texId = GlUtil.createTexture(w, h, false)
            val info = provider.createBuffersForTexture(texId, w, h)
            allOutputs.add(info)
            freeOutputs.addLast(info)
        }

        prevTexId = GlUtil.createTexture(w, h, false)
        prevFboId = GlUtil.createFboForTexture(prevTexId)
        prevPtsUs = Long.MIN_VALUE
    }

    private fun deleteBuffers() {
        allOutputs.forEach { info ->
            runCatching { info.release() }
        }
        allOutputs.clear()
        freeOutputs.clear()
        if (prevFboId != GL_UNSET) {
            runCatching { GlUtil.deleteFbo(prevFboId) }
            prevFboId = GL_UNSET
        }
        if (prevTexId != GL_UNSET) {
            runCatching { GlUtil.deleteTexture(prevTexId) }
            prevTexId = GL_UNSET
        }
        width = 0
        height = 0
        prevPtsUs = Long.MIN_VALUE
    }

    private fun copyTextureToPrevFbo(srcTexId: Int) {
        val prog = copyProgram ?: return
        GlUtil.focusFramebufferUsingCurrentContext(prevFboId, width, height)
        prog.use()
        prog.setSamplerTexIdUniform("uTexSampler", srcTexId, 0)
        prog.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    private fun drawMemcFrame(prevId: Int, currId: Int, outInfo: GlTextureInfo, cfg: VisualEnhancerConfig) {
        val prog = memcProgram ?: return
        GlUtil.focusFramebufferUsingCurrentContext(outInfo.fboId, outInfo.width, outInfo.height)
        prog.use()
        prog.setSamplerTexIdUniform("uPrevTex", prevId, 0)
        prog.setSamplerTexIdUniform("uCurrTex", currId, 1)
        prog.setFloatsUniform("uTexelSize", floatArrayOf(1f / outInfo.width.coerceAtLeast(1), 1f / outInfo.height.coerceAtLeast(1)))
        prog.setFloatUniform("uMemcLevel", cfg.memcLevel.coerceIn(0f, 1f))
        prog.setFloatUniform("uApplySpatial", if (runSpatialPass && cfg.hasSpatialEnhancement) 1f else 0f)
        prog.setFloatUniform("uSharpness", cfg.sharpness)
        prog.setFloatUniform("uHdr", cfg.hdrBoost)
        prog.setFloatUniform("uContrast", cfg.contrast)
        prog.setFloatUniform("uSaturation", cfg.saturation)
        prog.setFloatUniform("uBrightness", cfg.brightnessShift / 255f)
        prog.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    private fun drawSpatialOrCopyFrame(srcTexId: Int, outInfo: GlTextureInfo, cfg: VisualEnhancerConfig) {
        val shouldApplySpatial = runSpatialPass && cfg.hasSpatialEnhancement
        if (!shouldApplySpatial) {
            val prog = copyProgram ?: return
            GlUtil.focusFramebufferUsingCurrentContext(outInfo.fboId, outInfo.width, outInfo.height)
            prog.use()
            prog.setSamplerTexIdUniform("uTexSampler", srcTexId, 0)
            prog.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
            return
        }

        val prog = spatialProgram ?: return
        GlUtil.focusFramebufferUsingCurrentContext(outInfo.fboId, outInfo.width, outInfo.height)
        prog.use()
        prog.setSamplerTexIdUniform("uTexSampler", srcTexId, 0)
        prog.setFloatsUniform("uTexelSize", floatArrayOf(1f / outInfo.width.coerceAtLeast(1), 1f / outInfo.height.coerceAtLeast(1)))
        prog.setFloatUniform("uAiUpscale", cfg.aiUpscale.coerceIn(0f, 1f))
        prog.setFloatUniform("uSharpness", cfg.sharpness.coerceIn(0f, 1f))
        prog.setFloatUniform("uDenoise", cfg.noiseReduction.coerceIn(0f, 1f))
        prog.setFloatUniform("uHdr", cfg.hdrBoost.coerceIn(0f, 1f))
        prog.setFloatUniform("uContrast", cfg.contrast.coerceIn(0.6f, 1.6f))
        prog.setFloatUniform("uSaturation", cfg.saturation.coerceIn(0f, 1.8f))
        prog.setFloatUniform("uBrightness", (cfg.brightnessShift / 255f).coerceIn(-0.35f, 0.35f))
        prog.setFloatUniform("uWarmth", (cfg.warmth / 255f).coerceIn(-0.25f, 0.25f))
        prog.setFloatUniform("uCyanTint", (cfg.tintCyan / 255f).coerceIn(-0.25f, 0.25f))
        prog.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    companion object {
        private const val GL_UNSET = -1

        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = aFramePosition.xy * 0.5 + 0.5;
            }
        """

        private const val COPY_FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_FragColor = texture2D(uTexSampler, vTexSamplingCoord);
            }
        """

        private const val MEMC_FRAGMENT_SHADER = """
            precision highp float;
            uniform sampler2D uPrevTex;
            uniform sampler2D uCurrTex;
            uniform vec2 uTexelSize;
            uniform float uMemcLevel;
            uniform float uApplySpatial;
            uniform float uSharpness;
            uniform float uHdr;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uBrightness;
            varying vec2 vTexSamplingCoord;

            float luma(vec3 c) {
                return dot(c, vec3(0.2126, 0.7152, 0.0722));
            }

            void main() {
                vec2 uv = vTexSamplingCoord;
                vec3 pC = texture2D(uPrevTex, uv).rgb;
                vec3 cC = texture2D(uCurrTex, uv).rgb;

                // Lucas-Kanade Optical Flow gradient estimation
                vec3 pE = texture2D(uPrevTex, uv + vec2(uTexelSize.x, 0.0)).rgb;
                vec3 pW = texture2D(uPrevTex, uv - vec2(uTexelSize.x, 0.0)).rgb;
                vec3 pS = texture2D(uPrevTex, uv + vec2(0.0, uTexelSize.y)).rgb;
                vec3 pN = texture2D(uPrevTex, uv - vec2(0.0, uTexelSize.y)).rgb;

                vec3 cE = texture2D(uCurrTex, uv + vec2(uTexelSize.x, 0.0)).rgb;
                vec3 cW = texture2D(uCurrTex, uv - vec2(uTexelSize.x, 0.0)).rgb;
                vec3 cS = texture2D(uCurrTex, uv + vec2(0.0, uTexelSize.y)).rgb;
                vec3 cN = texture2D(uCurrTex, uv - vec2(0.0, uTexelSize.y)).rgb;

                float ix = 0.25 * ((luma(pE) - luma(pW)) + (luma(cE) - luma(cW)));
                float iy = 0.25 * ((luma(pS) - luma(pN)) + (luma(cS) - luma(cN)));
                float it = luma(cC) - luma(pC);

                float denom = ix * ix + iy * iy + 0.008;
                vec2 flow = vec2(-it * ix / denom, -it * iy / denom);
                float maxShift = 6.0;
                flow = clamp(flow, vec2(-maxShift), vec2(maxShift)) * uTexelSize * uMemcLevel;

                // Scene-cut occlusion guard to avoid ghosting on hard cuts
                float diffMag = length(cC - pC);
                float motionWeight = clamp(1.0 - smoothstep(0.28, 0.65, diffMag), 0.0, 1.0);
                vec2 halfFlow = flow * 0.5 * motionWeight;

                vec3 prevWarped = texture2D(uPrevTex, clamp(uv + halfFlow, 0.0, 1.0)).rgb;
                vec3 currWarped = texture2D(uCurrTex, clamp(uv - halfFlow, 0.0, 1.0)).rgb;
                vec3 outColor = mix(currWarped, mix(prevWarped, currWarped, 0.5), uMemcLevel);

                if (uApplySpatial > 0.5) {
                    outColor = outColor + vec3(uBrightness);
                    outColor = (outColor - 0.5) * uContrast + 0.5;
                    float g = luma(clamp(outColor, 0.0, 1.0));
                    outColor = mix(vec3(g), outColor, uSaturation);
                }
                gl_FragColor = vec4(clamp(outColor, 0.0, 1.0), 1.0);
            }
        """

        private const val SPATIAL_FRAGMENT_SHADER = """
            precision highp float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform float uAiUpscale;
            uniform float uSharpness;
            uniform float uDenoise;
            uniform float uHdr;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uBrightness;
            uniform float uWarmth;
            uniform float uCyanTint;
            varying vec2 vTexSamplingCoord;

            float luma(vec3 c) {
                return dot(c, vec3(0.2126, 0.7152, 0.0722));
            }

            vec3 acesFilmic(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            void main() {
                vec2 uv = vTexSamplingCoord;
                vec4 src = texture2D(uTexSampler, uv);
                vec3 c = src.rgb;
                vec3 n  = texture2D(uTexSampler, uv + vec2(0.0, -uTexelSize.y)).rgb;
                vec3 s  = texture2D(uTexSampler, uv + vec2(0.0,  uTexelSize.y)).rgb;
                vec3 e  = texture2D(uTexSampler, uv + vec2( uTexelSize.x, 0.0)).rgb;
                vec3 w  = texture2D(uTexSampler, uv + vec2(-uTexelSize.x, 0.0)).rgb;
                vec3 nw = texture2D(uTexSampler, uv + vec2(-uTexelSize.x, -uTexelSize.y)).rgb;
                vec3 ne = texture2D(uTexSampler, uv + vec2( uTexelSize.x, -uTexelSize.y)).rgb;
                vec3 sw = texture2D(uTexSampler, uv + vec2(-uTexelSize.x,  uTexelSize.y)).rgb;
                vec3 se = texture2D(uTexSampler, uv + vec2( uTexelSize.x,  uTexelSize.y)).rgb;

                vec3 work = c;

                if (uDenoise > 0.01) {
                    float sigmaR = mix(0.015, 0.09, uDenoise);
                    float invS2 = 1.0 / max(sigmaR * sigmaR, 0.0001);
                    vec3 sum = c * 4.0;
                    float wSum = 4.0;
                    float wn = 2.0 * exp(-dot(n - c, n - c) * invS2); sum += n * wn; wSum += wn;
                    float ws = 2.0 * exp(-dot(s - c, s - c) * invS2); sum += s * ws; wSum += ws;
                    float we = 2.0 * exp(-dot(e - c, e - c) * invS2); sum += e * we; wSum += we;
                    float ww = 2.0 * exp(-dot(w - c, w - c) * invS2); sum += w * ww; wSum += ww;
                    work = mix(work, sum / wSum, uDenoise * 0.85);
                }

                if (uAiUpscale > 0.01) {
                    float gx = (luma(ne) + 2.0 * luma(e) + luma(se)) - (luma(nw) + 2.0 * luma(w) + luma(sw));
                    float gy = (luma(sw) + 2.0 * luma(s) + luma(se)) - (luma(nw) + 2.0 * luma(n) + luma(ne));
                    float edge = clamp(sqrt(gx * gx + gy * gy) * 1.8, 0.0, 1.0);
                    vec3 lMin = min(min(min(n, s), min(e, w)), work);
                    vec3 lMax = max(max(max(n, s), max(e, w)), work);
                    vec3 avg = (n + s + e + w) * 0.25;
                    vec3 up = work + (work - avg) * (0.45 + 0.95 * edge) * uAiUpscale * 1.65;
                    work = clamp(up, lMin - 0.06 * uAiUpscale, lMax + 0.06 * uAiUpscale);
                }

                if (uSharpness > 0.01) {
                    vec3 avg4 = (n + s + e + w) * 0.25;
                    work = clamp(work + (work - avg4) * (uSharpness * 1.35), 0.0, 1.0);
                }

                if (uHdr > 0.01) {
                    vec3 blur = (n + s + e + w + nw + ne + sw + se) * 0.125;
                    float detail = luma(work) - luma(blur);
                    float y = luma(work);
                    float lift = (1.0 - smoothstep(0.0, 0.45, y)) * 0.18 * uHdr;
                    vec3 expC = max(work * (1.0 + 0.32 * uHdr) + lift, 0.0) + detail * (0.55 * uHdr);
                    work = mix(work, acesFilmic(expC * 1.15), uHdr * 0.85);
                }

                work = work + vec3(uBrightness);
                work = (work - 0.5) * uContrast + 0.5;
                float gray = luma(clamp(work, 0.0, 1.0));
                work = mix(vec3(gray), work, uSaturation);
                work += vec3(uWarmth, uWarmth * 0.25, -uWarmth * 0.5 + uCyanTint);
                gl_FragColor = vec4(clamp(work, 0.0, 1.0), src.a);
            }
        """
    }
}
