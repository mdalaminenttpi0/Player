package com.example.media

import android.os.Build
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.extractor.DefaultExtractorsFactory
import com.example.Aura3DApplication
import com.example.data.model.DecoderMode
import com.example.data.model.VisualEnhancerConfig
import com.example.video.AuraGlVideoEnhancerEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Process-scoped ExoPlayer engine shared directly with [com.example.ui.PlayerViewModel]
 * (zero Binder IPC latency or Surface-passing loss) and wrapped by [AuraPlaybackService]
 * for background playback, lockscreen controls, and media notifications.
 */
@UnstableApi
class AuraPlayerEngine(private val app: Aura3DApplication) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _exoPlayerFlow = MutableStateFlow<ExoPlayer?>(null)
    val exoPlayerFlow: StateFlow<ExoPlayer?> = _exoPlayerFlow.asStateFlow()

    private var currentVideoMode: DecoderMode = DecoderMode.HW_PLUS
    private var currentAudioMode: DecoderMode = DecoderMode.HW_PLUS
    private var lastObservedPrefVideoMode: DecoderMode? = null
    private var lastObservedPrefAudioMode: DecoderMode? = null
    private var glEffectsAttached: Boolean = false
    private var observersStarted: Boolean = false

    val activeVideoMode: DecoderMode
        get() = currentVideoMode

    val activeAudioMode: DecoderMode
        get() = currentAudioMode

    private fun startPreferenceObservers() {
        if (observersStarted) return
        observersStarted = true
        scope.launch {
            app.preferencesRepository.preferencesFlow.collectLatest { prefs ->
                if (prefs.visualEnhancerApplyToAll) {
                    app.visualEnhancerController.updateConfig(prefs.toVisualEnhancerConfig())
                    _exoPlayerFlow.value?.let {
                        syncVisualEffects(app.visualEnhancerController.current(), it)
                    }
                }
                val prefVideoChanged = lastObservedPrefVideoMode == null ||
                    prefs.decoderMode != lastObservedPrefVideoMode
                val prefAudioChanged = lastObservedPrefAudioMode == null ||
                    prefs.audioDecoderMode != lastObservedPrefAudioMode
                lastObservedPrefVideoMode = prefs.decoderMode
                lastObservedPrefAudioMode = prefs.audioDecoderMode
                if ((prefVideoChanged || prefAudioChanged) &&
                    (prefs.decoderMode != currentVideoMode || prefs.audioDecoderMode != currentAudioMode)
                ) {
                    rebuildDecoders(prefs.decoderMode, prefs.audioDecoderMode)
                }
            }
        }
        scope.launch {
            app.visualEnhancerController.configFlow.collectLatest { cfg ->
                _exoPlayerFlow.value?.let { syncVisualEffects(cfg, it) }
            }
        }
    }

    fun seedInitialDecoders(videoMode: DecoderMode, audioMode: DecoderMode) {
        if (_exoPlayerFlow.value == null) {
            currentVideoMode = videoMode
            currentAudioMode = audioMode
        }
    }

    fun ensurePlayer(): ExoPlayer {
        startPreferenceObservers()
        val existing = _exoPlayerFlow.value
        if (existing != null) return existing
        val created = buildExoPlayer(currentVideoMode, currentAudioMode)
        glEffectsAttached = false
        _exoPlayerFlow.value = created
        syncVisualEffects(app.visualEnhancerController.current(), created)
        return created
    }

    fun syncVisualEffects(
        cfg: VisualEnhancerConfig = app.visualEnhancerController.current(),
        targetPlayer: ExoPlayer? = _exoPlayerFlow.value
    ) {
        val player = targetPlayer ?: return
        val runSpatialInGl = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        val needsGlEffect = cfg.hasMemc || (runSpatialInGl && cfg.hasSpatialEnhancement)
        if (needsGlEffect == glEffectsAttached) return
        val effects = if (needsGlEffect) {
            listOf(AuraGlVideoEnhancerEffect(app.visualEnhancerController, runSpatialInGl))
        } else {
            emptyList()
        }
        runCatching { player.setVideoEffects(effects) }
        glEffectsAttached = needsGlEffect
    }

    fun rebuildDecoders(
        videoMode: DecoderMode,
        audioMode: DecoderMode,
        forcePlay: Boolean = false
    ) {
        val oldPlayer = _exoPlayerFlow.value
        if (oldPlayer == null) {
            currentVideoMode = videoMode
            currentAudioMode = audioMode
            return
        }
        if (!forcePlay && videoMode == currentVideoMode && audioMode == currentAudioMode) return

        val items = mutableListOf<MediaItem>()
        for (i in 0 until oldPlayer.mediaItemCount) {
            items.add(oldPlayer.getMediaItemAt(i))
        }
        val currentIdx = oldPlayer.currentMediaItemIndex.coerceAtLeast(0)
        val currentPos = oldPlayer.currentPosition.coerceAtLeast(0L)
        val shouldPlay = forcePlay || oldPlayer.playWhenReady
        val params = oldPlayer.playbackParameters
        val repeat = oldPlayer.repeatMode
        val shuffle = oldPlayer.shuffleModeEnabled
        val trackParams = oldPlayer.trackSelectionParameters
        val volume = oldPlayer.volume

        // Release oldPlayer BEFORE creating newPlayer so shared SpectrumAnalyzerProcessor
        // is never reset after newPlayer has already configured it.
        oldPlayer.release()

        currentVideoMode = videoMode
        currentAudioMode = audioMode
        glEffectsAttached = false
        app.activeVideoDecoderFlow.value = "Auto"
        app.activeAudioDecoderFlow.value = "Auto"

        val newPlayer = buildExoPlayer(videoMode, audioMode)
        _exoPlayerFlow.value = newPlayer
        syncVisualEffects(app.visualEnhancerController.current(), newPlayer)

        newPlayer.trackSelectionParameters = trackParams
        newPlayer.playbackParameters = params
        newPlayer.repeatMode = repeat
        newPlayer.shuffleModeEnabled = shuffle
        newPlayer.volume = volume
        if (items.isNotEmpty()) {
            val safeIdx = currentIdx.coerceIn(0, items.lastIndex)
            newPlayer.setMediaItems(items, safeIdx, currentPos)
            newPlayer.playWhenReady = shouldPlay
            newPlayer.prepare()
            if (shouldPlay) {
                newPlayer.play()
            }
        }
    }

    private fun buildExoPlayer(
        videoMode: DecoderMode,
        audioMode: DecoderMode
    ): ExoPlayer {
        val videoExtMode = when (videoMode) {
            DecoderMode.HARDWARE -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
            DecoderMode.HW_PLUS -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            DecoderMode.SOFTWARE -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        }
        val audioExtMode = when (audioMode) {
            DecoderMode.HARDWARE -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            DecoderMode.HW_PLUS -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            DecoderMode.SOFTWARE -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        }

        val renderersFactory = object : io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory(app) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(
                        arrayOf(
                            app.spatial8DAudioProcessor,
                            app.spectrumAnalyzerProcessor
                        )
                    )
                    .build()
            }

            override fun buildVideoRenderers(
                context: android.content.Context,
                extensionRendererMode: Int,
                mediaCodecSelector: androidx.media3.exoplayer.mediacodec.MediaCodecSelector,
                enableDecoderFallback: Boolean,
                eventHandler: android.os.Handler,
                eventListener: androidx.media3.exoplayer.video.VideoRendererEventListener,
                allowedVideoJoiningTimeMs: Long,
                out: java.util.ArrayList<androidx.media3.exoplayer.Renderer>
            ) {
                super.buildVideoRenderers(
                    context,
                    videoExtMode,
                    mediaCodecSelector,
                    enableDecoderFallback,
                    eventHandler,
                    eventListener,
                    allowedVideoJoiningTimeMs,
                    out
                )
            }

            override fun buildAudioRenderers(
                context: android.content.Context,
                extensionRendererMode: Int,
                mediaCodecSelector: androidx.media3.exoplayer.mediacodec.MediaCodecSelector,
                enableDecoderFallback: Boolean,
                audioSink: AudioSink,
                eventHandler: android.os.Handler,
                eventListener: androidx.media3.exoplayer.audio.AudioRendererEventListener,
                out: java.util.ArrayList<androidx.media3.exoplayer.Renderer>
            ) {
                super.buildAudioRenderers(
                    context,
                    audioExtMode,
                    mediaCodecSelector,
                    enableDecoderFallback,
                    audioSink,
                    eventHandler,
                    eventListener,
                    out
                )
            }
        }.apply {
            setExtensionRendererMode(
                if (videoMode == DecoderMode.SOFTWARE || audioMode == DecoderMode.SOFTWARE) {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                } else {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                }
            )
            setEnableDecoderFallback(true)
            setEnableAudioFloatOutput(false)
            setAllowedVideoJoiningTimeMs(5_000L)
            setMediaCodecSelector(AuraMediaCodecSelector(videoMode, audioMode))
        }

        val trackSelector = DefaultTrackSelector(app).apply {
            parameters = buildUponParameters()
                .setMaxVideoSize(8192, 8192)
                .setMaxVideoFrameRate(120)
                .setMaxVideoBitrate(Int.MAX_VALUE)
                .setAllowMultipleAdaptiveSelections(true)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowVideoNonSeamlessAdaptiveness(true)
                .setAllowVideoMixedDecoderSupportAdaptiveness(true)
                .setConstrainAudioChannelCountToDeviceCapabilities(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedSampleRateAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .build()
        }

        val loadControl = DefaultLoadControl.Builder()
            .setAllocator(DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
            .setBufferDurationsMs(
                4_000,   // minBufferMs (fast MKV/8K ramp-up)
                24_000,  // maxBufferMs
                250,     // bufferForPlaybackMs (near-instant first frame)
                600      // bufferForPlaybackAfterRebufferMs (fast seek recovery)
            )
            .setTargetBufferBytes(128 * 1024 * 1024) // 128MB headroom for 8K streams
            .setPrioritizeTimeOverSizeThresholds(true) // Never stall 8K start waiting to fill byte quota
            .setBackBuffer(3_000, true) // Retain keyframe back-buffer for instant rewind
            .build()

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)

        val mediaSourceFactory = DefaultMediaSourceFactory(app, extractorsFactory)
            .setDataSourceFactory(AuraDownloadUtil.getPlaybackDataSourceFactory(app))

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setSpatializationBehavior(C.SPATIALIZATION_BEHAVIOR_AUTO)
            .build()

        return ExoPlayer.Builder(app, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()
            .apply {
                setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT)
                setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS)
                addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        app.spatialAudioEngine.attachToAudioSession(audioSessionId)
                    }
                })
                addAnalyticsListener(object : AnalyticsListener {
                    override fun onVideoDecoderInitialized(
                        eventTime: AnalyticsListener.EventTime,
                        decoderName: String,
                        initializedTimestampMs: Long,
                        initializationDurationMs: Long
                    ) {
                        app.activeVideoDecoderFlow.value =
                            AuraMediaCodecSelector.formatDecoderDisplay(decoderName)
                    }

                    override fun onAudioDecoderInitialized(
                        eventTime: AnalyticsListener.EventTime,
                        decoderName: String,
                        initializedTimestampMs: Long,
                        initializationDurationMs: Long
                    ) {
                        app.activeAudioDecoderFlow.value =
                            AuraMediaCodecSelector.formatDecoderDisplay(decoderName)
                    }
                })
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    app.spatialAudioEngine.attachToAudioSession(audioSessionId)
                }
            }
    }
}
