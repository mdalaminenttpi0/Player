package com.example.media

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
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
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.Aura3DApplication
import com.example.MainActivity
import com.example.R
import com.example.data.model.DecoderMode
import com.example.data.model.VisualEnhancerConfig
import com.example.video.AuraGlVideoEnhancerEffect
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@UnstableApi
class AuraPlaybackService : MediaSessionService() {

    companion object {
        private const val PLAYBACK_CHANNEL_ID = "aa_player_playback_channel"
        private const val PLAYBACK_NOTIFICATION_ID = 1001
        const val ACTION_SYNC_VISUAL_EFFECTS = "com.example.aura3d.SYNC_VISUAL_EFFECTS"
        const val ACTION_REBUILD_DECODER = "com.example.aura3d.REBUILD_DECODER"
    }

    private var mediaSession: MediaSession? = null
    private var currentExoPlayer: ExoPlayer? = null
    private var currentVideoMode: DecoderMode = DecoderMode.HW_PLUS
    private var currentAudioMode: DecoderMode = DecoderMode.HW_PLUS
    private var glEffectsAttached: Boolean = false

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val app = application as Aura3DApplication

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(PLAYBACK_CHANNEL_ID)
            .setChannelName(R.string.playback_channel_name)
            .setNotificationId(PLAYBACK_NOTIFICATION_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_aa)
            }
        setMediaNotificationProvider(notificationProvider)

        val initialPlayer = buildExoPlayer(app, currentVideoMode, currentAudioMode)
        currentExoPlayer = initialPlayer
        syncVideoEffectsAttachment(initialPlayer, app.visualEnhancerController.current())

        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val seekBackButton = CommandButton.Builder(CommandButton.ICON_SKIP_BACK_10)
            .setPlayerCommand(Player.COMMAND_SEEK_BACK)
            .setDisplayName("Rewind 10s")
            .setSlots(CommandButton.SLOT_BACK_SECONDARY)
            .build()

        val seekForwardButton = CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_10)
            .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
            .setDisplayName("Forward 10s")
            .setSlots(CommandButton.SLOT_FORWARD_SECONDARY)
            .build()

        val sessionCallback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val baseResult = super.onConnect(session, controller)
                val sessionCommands = baseResult.availableSessionCommands.buildUpon()
                    .add(SessionCommand(ACTION_SYNC_VISUAL_EFFECTS, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_REBUILD_DECODER, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .setAvailablePlayerCommands(baseResult.availablePlayerCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    ACTION_SYNC_VISUAL_EFFECTS -> {
                        currentExoPlayer?.let {
                            syncVideoEffectsAttachment(it, app.visualEnhancerController.current())
                        }
                    }
                    ACTION_REBUILD_DECODER -> {
                        val vMode = args.getString("videoMode")?.let {
                            runCatching { DecoderMode.valueOf(it) }.getOrNull()
                        } ?: currentVideoMode
                        val aMode = args.getString("audioMode")?.let {
                            runCatching { DecoderMode.valueOf(it) }.getOrNull()
                        } ?: currentAudioMode
                        if (vMode != currentVideoMode || aMode != currentAudioMode) {
                            rebuildPlayerWithDecoders(app, vMode, aMode)
                        }
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

        mediaSession = MediaSession.Builder(this, initialPlayer)
            .setSessionActivity(pendingIntent)
            .setCallback(sessionCallback)
            .setMediaButtonPreferences(listOf(seekBackButton, seekForwardButton))
            .build()

        serviceScope.launch {
            app.preferencesRepository.preferencesFlow.collectLatest { prefs ->
                if (prefs.visualEnhancerApplyToAll) {
                    app.visualEnhancerController.updateConfig(prefs.toVisualEnhancerConfig())
                    currentExoPlayer?.let {
                        syncVideoEffectsAttachment(it, app.visualEnhancerController.current())
                    }
                }
                if (prefs.decoderMode != currentVideoMode || prefs.audioDecoderMode != currentAudioMode) {
                    rebuildPlayerWithDecoders(app, prefs.decoderMode, prefs.audioDecoderMode)
                }
            }
        }

        serviceScope.launch {
            app.visualEnhancerController.configFlow.collectLatest { cfg ->
                currentExoPlayer?.let {
                    syncVideoEffectsAttachment(it, cfg)
                }
            }
        }
    }

    private fun buildExoPlayer(
        app: Aura3DApplication,
        videoMode: DecoderMode,
        audioMode: DecoderMode
    ): ExoPlayer {
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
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
            setMediaCodecSelector(AuraMediaCodecSelector(videoMode, audioMode))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && videoMode != DecoderMode.SOFTWARE) {
                forceEnableMediaCodecAsynchronousQueueing()
            }
        }

        val trackSelector = DefaultTrackSelector(this).apply {
            parameters = buildUponParameters()
                .setMaxVideoSize(3840, 2160) // Full 4K UHD playback
                .setAllowMultipleAdaptiveSelections(true)
                .setConstrainAudioChannelCountToDeviceCapabilities(false)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedSampleRateAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .build()
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                20_000,
                90_000,
                1_500,
                3_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        val mediaSourceFactory = DefaultMediaSourceFactory(this, extractorsFactory)
            .setDataSourceFactory(AuraDownloadUtil.getCacheDataSourceFactory(this))

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setSpatializationBehavior(C.SPATIALIZATION_BEHAVIOR_AUTO)
            .build()

        return ExoPlayer.Builder(this, renderersFactory)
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

    private fun syncVideoEffectsAttachment(player: ExoPlayer, cfg: VisualEnhancerConfig) {
        val runSpatialInGl = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        val needsGlEffect = cfg.hasMemc || (runSpatialInGl && cfg.hasSpatialEnhancement)
        if (needsGlEffect == glEffectsAttached) return
        val app = application as Aura3DApplication
        val effects = if (needsGlEffect) {
            listOf(AuraGlVideoEnhancerEffect(app.visualEnhancerController, runSpatialInGl))
        } else {
            emptyList()
        }
        runCatching { player.setVideoEffects(effects) }
        glEffectsAttached = needsGlEffect
    }

    private fun rebuildPlayerWithDecoders(
        app: Aura3DApplication,
        videoMode: DecoderMode,
        audioMode: DecoderMode
    ) {
        val oldPlayer = currentExoPlayer ?: return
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

        currentVideoMode = videoMode
        currentAudioMode = audioMode
        glEffectsAttached = false

        val newPlayer = buildExoPlayer(app, videoMode, audioMode)
        currentExoPlayer = newPlayer
        syncVideoEffectsAttachment(newPlayer, app.visualEnhancerController.current())

        mediaSession?.player = newPlayer

        newPlayer.trackSelectionParameters = trackParams
        newPlayer.playbackParameters = params
        newPlayer.repeatMode = repeat
        newPlayer.shuffleModeEnabled = shuffle
        newPlayer.volume = volume
        if (items.isNotEmpty()) {
            val safeIdx = currentIdx.coerceIn(0, items.lastIndex)
            newPlayer.setMediaItems(items, safeIdx, currentPos)
            newPlayer.prepare()
            newPlayer.playWhenReady = wasPlaying
        }

        oldPlayer.release()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        currentExoPlayer = null
        super.onDestroy()
    }
}
