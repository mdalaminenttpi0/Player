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
    private var glEffectsAttached: Boolean = false
    private var observersStarted: Boolean = false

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
                if (prefs.decoderMode != currentVideoMode || prefs.audioDecoderMode != currentAudioMode) {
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

    fun rebuildDecoders(videoMode: DecoderMode, audioMode: DecoderMode) {
        val oldPlayer = _exoPlayerFlow.value
        if (oldPlayer == null) {
            currentVideoMode = videoMode
            currentAudioMode = audioMode
            return
        }
        if (videoMode == currentVideoMode && audioMode == currentAudioMode) return

        val items = mutableListOf<MediaItem>()
        for (i in 0 until oldPlayer.mediaItemCount) {
            items.add(oldPlayer.getMediaItemAt(i))
        }
        val currentIdx = oldPlayer.currentMediaItemIndex.coerceAtLeast(0)
        val currentPos = oldPlayer.currentPosition.coerceAtLeast(0L)
        val wasPlaying = oldPlayer.playWhenReady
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
            newPlayer.playWhenReady = wasPlaying
            newPlayer.prepare()
            if (wasPlaying) {
                newPlayer.play()
            }
        }
    }

    private fun buildExoPlayer(
        videoMode: DecoderMode,
        audioMode: DecoderMode
    ): ExoPlayer {
        val renderersFactory = object : DefaultRenderersFactory(app) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setAudioProcessors(arrayOf(app.spectrumAnalyzerProcessor))
                    .build()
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
                .setConstrainAudioChannelCountToDeviceCapabilities(false)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedSampleRateAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .build()
        }

        val loadControl = DefaultLoadControl.Builder()
            .setAllocator(DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
            .setBufferDurationsMs(
                8_000,   // minBufferMs
                30_000,  // maxBufferMs
                800,     // bufferForPlaybackMs (fast playback start)
                1_500    // bufferForPlaybackAfterRebufferMs
            )
            .setTargetBufferBytes(96 * 1024 * 1024) // 96MB cap prevents 8K OOM / GC stutters
            .setPrioritizeTimeOverSizeThresholds(false)
            .setBackBuffer(5_000, false)
            .build()

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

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
