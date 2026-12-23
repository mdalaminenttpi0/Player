package com.example.media

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.BackgroundExecutor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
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
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.Executor

@UnstableApi
class AuraPlaybackService : MediaSessionService() {

    companion object {
        private const val PLAYBACK_CHANNEL_ID = "aa_player_playback_channel"
        private const val PLAYBACK_NOTIFICATION_ID = 1001
        const val ACTION_SYNC_VISUAL_EFFECTS = "com.example.aura3d.SYNC_VISUAL_EFFECTS"
        const val ACTION_REBUILD_DECODER = "com.example.aura3d.REBUILD_DECODER"
        const val EXTRA_OPEN_PLAYER = "extra_open_player"
    }

    private var mediaSession: MediaSession? = null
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

        val initialPlayer = app.playerEngine.ensurePlayer()

        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_PLAYER, true)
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
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

        val seekForwardButton = CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_10)
            .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
            .setDisplayName("Forward 10s")
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

        val sessionCallback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val allowPlaybackControls =
                    session.isMediaNotificationController(controller) ||
                        session.isAutomotiveController(controller) ||
                        session.isAutoCompanionController(controller) ||
                        controller.isTrusted ||
                        controller.packageName == packageName ||
                        controller.packageName == "com.android.systemui" ||
                        controller.controllerVersion == 0

                if (!allowPlaybackControls) {
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                        .build()
                }

                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(ACTION_SYNC_VISUAL_EFFECTS, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_REBUILD_DECODER, Bundle.EMPTY))
                    .build()

                return MediaSession.ConnectionResult.AcceptedResultBuilder()
                    .setAvailableSessionCommands(sessionCommands)
                    .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
                    .build()
            }

            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<MediaItem>
            ): ListenableFuture<MutableList<MediaItem>> {
                val resolved = mediaItems.map { item ->
                    if (item.localConfiguration != null) {
                        item
                    } else {
                        val fallbackUri = item.requestMetadata.mediaUri
                        if (fallbackUri != null) {
                            item.buildUpon().setUri(fallbackUri).build()
                        } else {
                            item
                        }
                    }
                }.toMutableList()
                return Futures.immediateFuture(resolved)
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    ACTION_SYNC_VISUAL_EFFECTS -> {
                        app.playerEngine.syncVisualEffects()
                    }
                    ACTION_REBUILD_DECODER -> {
                        val vMode = args.getString("videoMode")?.let {
                            runCatching { DecoderMode.valueOf(it) }.getOrNull()
                        }
                        val aMode = args.getString("audioMode")?.let {
                            runCatching { DecoderMode.valueOf(it) }.getOrNull()
                        }
                        if (vMode != null && aMode != null) {
                            app.playerEngine.rebuildDecoders(vMode, aMode)
                        }
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

        val session = buildMediaSessionSafely(
            initialPlayer = initialPlayer,
            pendingIntent = pendingIntent,
            sessionCallback = sessionCallback,
            mediaButtonPreferences = listOf(seekBackButton, seekForwardButton)
        )
        mediaSession = session
        addSession(session)
        if (initialPlayer.mediaItemCount > 0) {
            triggerNotificationUpdate()
        }

        serviceScope.launch {
            app.playerEngine.exoPlayerFlow.collectLatest { activePlayer ->
                val currentSession = mediaSession
                if (activePlayer != null && currentSession != null && currentSession.player !== activePlayer) {
                    currentSession.player = activePlayer
                    triggerNotificationUpdate()
                }
            }
        }
    }

    private fun hasAndroidAutoConnectionProvider(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.resolveContentProvider(
                    "androidx.car.app.connection",
                    PackageManager.ComponentInfoFlags.of(0L)
                ) != null
            } else {
                @Suppress("DEPRECATION")
                packageManager.resolveContentProvider("androidx.car.app.connection", 0) != null
            }
        }.getOrDefault(false)
    }

    private fun buildMediaSessionSafely(
        initialPlayer: ExoPlayer,
        pendingIntent: PendingIntent,
        sessionCallback: MediaSession.Callback,
        mediaButtonPreferences: List<CommandButton>
    ): MediaSession {
        val buildSession = {
            MediaSession.Builder(this, initialPlayer)
                .setSessionActivity(pendingIntent)
                .setCallback(sessionCallback)
                .setMediaButtonPreferences(mediaButtonPreferences)
                .build()
        }
        if (hasAndroidAutoConnectionProvider()) {
            return buildSession()
        }
        val originalExecutor = BackgroundExecutor.get()
        val guardedExecutor = Executor { command ->
            if (!command.javaClass.name.contains("AndroidAutoConnectionStateObserver")) {
                originalExecutor.execute(command)
            }
        }
        BackgroundExecutor.set(guardedExecutor)
        return try {
            buildSession()
        } finally {
            BackgroundExecutor.set(originalExecutor)
        }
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
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
