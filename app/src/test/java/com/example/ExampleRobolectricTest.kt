package com.example

import android.app.Application
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSessionService
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.Spatial8DAudioProcessor
import com.example.audio.SpatialAudioEngine
import com.example.audio.SpectrumAnalyzerProcessor
import com.example.data.local.AuraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.model.AspectRatioMode
import com.example.data.model.DecoderMode
import com.example.data.model.EqPresetsCatalog
import com.example.data.model.MediaSourceType
import com.example.data.model.MediaType
import com.example.data.model.PlayerPreferences
import com.example.data.model.ReverbRoomMode
import com.example.data.model.VisualEnhancerConfig
import com.example.data.model.VisualEnhancerPreset
import com.example.data.repository.MediaRepository
import com.example.media.AuraDownloadUtil
import com.example.media.AuraMediaCodecSelector
import com.example.media.AuraPlaybackService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read string and verify emblem drawable resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected AA player app_name", appName == "AA player")

        val rawStream = context.resources.openRawResource(R.drawable.ic_aura_emblem_1797837308343)
        val bytes = rawStream.use { it.readBytes() }
        assertTrue("Emblem drawable must be non-empty", bytes.isNotEmpty())
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertNotNull("Emblem drawable must decode cleanly", decoded)

        val engine = SpatialAudioEngine(context)
        assertFalse("Voice clarity contour defaults off for transparent audio", engine.state.value.voiceClarityEnabled)
        assertEquals("Bass boost must default to 0 to prevent mud", 0, engine.state.value.bassBoost)
        assertEquals("Virtualizer must default to 0 to prevent watery comb filtering", 0, engine.state.value.virtualizer3D)
        assertEquals("Loudness enhancer must default to 0 to prevent noise floor pumping", 0, engine.state.value.loudnessGainMb)
        assertEquals("Reverb must default to NONE to avoid noise", ReverbRoomMode.NONE, engine.state.value.reverbMode)
        assertTrue("Auto-rotate must default to true", PlayerPreferences().autoRotateEnabled)

        // Verify 16-band EQ supports full +/- 15 dB range matching UI spline & faders
        engine.updateBand(0, 14.5f)
        assertEquals(14.5f, engine.state.value.bandsDb[0], 0.01f)
        engine.updateBand(1, -18.0f)
        assertEquals(-15.0f, engine.state.value.bandsDb[1], 0.01f)
        val imaxPreset = EqPresetsCatalog.builtInPresets.first { it.id == "imax_theater" }
        engine.applyPreset(imaxPreset)
        assertEquals("imax_theater", engine.state.value.activePresetId)
        engine.resetFlat()
        assertEquals("flat_reference", engine.state.value.activePresetId)

        // Verify SpectrumAnalyzerProcessor performs bit-exact passthrough without mutating audio
        val analyzer = SpectrumAnalyzerProcessor()
        analyzer.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        analyzer.flush()
        val inputBuf = ByteBuffer.allocateDirect(1024 * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until 2048) {
            inputBuf.putShort((i % 5000).toShort())
        }
        inputBuf.flip()
        val expectedCopy = ByteArray(inputBuf.remaining())
        inputBuf.duplicate().get(expectedCopy)
        analyzer.queueInput(inputBuf)
        val outBuf = analyzer.getOutput()
        val actualOut = ByteArray(outBuf.remaining())
        outBuf.get(actualOut)
        assertTrue("SpectrumAnalyzerProcessor must pass PCM samples identically", expectedCopy.contentEquals(actualOut))

        // Verify Spatial8DAudioProcessor actively transforms 8D stereo PCM output & tracks orbit azimuth
        val spatial8d = Spatial8DAudioProcessor()
        val spatialEngine = SpatialAudioEngine(context, spatial8d)
        spatial8d.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        spatial8d.flush()
        spatialEngine.setOrbit8dEnabled(true)
        spatialEngine.setOrbit8dSpeed(90f)
        spatialEngine.toggleSpeakerChannel(2) // Mute Front Right
        val stereoIn = ByteBuffer.allocateDirect(4096 * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until 4096) {
            stereoIn.putShort(8000)
            stereoIn.putShort(8000)
        }
        stereoIn.flip()
        spatial8d.queueInput(stereoIn)
        val spatialOut = spatial8d.getOutput()
        assertEquals(4096 * 4, spatialOut.remaining())
        val firstL = spatialOut.getShort().toInt()
        val firstR = spatialOut.getShort().toInt()
        assertTrue("8D Speaker Ring must actively alter stereo channels", firstL != firstR || firstL != 8000)
        assertTrue("8D Auto-Orbit must advance live azimuth", spatial8d.liveAzimuthFlow.value > 0.1f)
        spatialEngine.resetSpeakers()
        assertFalse("Reset speakers must reset Auto-Orbit", spatialEngine.state.value.orbit8dEnabled)

        // Verify DecoderMode + AuraMediaCodecSelector helpers + MediaCodecVideoRenderer fallback classifiers
        assertEquals(DecoderMode.HW_PLUS, PlayerPreferences().decoderMode)
        assertEquals(DecoderMode.HW_PLUS, PlayerPreferences().audioDecoderMode)
        assertTrue(AuraMediaCodecSelector.isSoftwareCodecName("c2.android.aac.decoder"))
        assertTrue(AuraMediaCodecSelector.isSoftwareCodecName("OMX.google.h264.decoder"))
        assertFalse(AuraMediaCodecSelector.isSoftwareCodecName("c2.qti.avc.decoder"))
        assertTrue(AuraMediaCodecSelector.formatDecoderDisplay("c2.android.mp3.decoder").contains("(SW)"))
        assertTrue(AuraMediaCodecSelector.formatDecoderDisplay("c2.qti.hevc.decoder").contains("(HW)"))

        val videoRendererErr = androidx.media3.exoplayer.ExoPlaybackException.createForRenderer(
            RuntimeException("MediaCodecVideoDecoderException"),
            "MediaCodecVideoRenderer",
            0,
            androidx.media3.common.Format.Builder()
                .setSampleMimeType(androidx.media3.common.MimeTypes.VIDEO_H264)
                .setContainerMimeType(androidx.media3.common.MimeTypes.VIDEO_MATROSKA)
                .setWidth(1920)
                .setHeight(1080)
                .build(),
            C.FORMAT_HANDLED,
            false,
            androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
        )
        assertTrue(
            "MediaCodecVideoRenderer error must trigger decoder fallback",
            com.example.ui.PlayerViewModel.isDecoderOrRendererError(videoRendererErr)
        )
        assertFalse(
            "MediaCodecVideoRenderer error must NOT be treated as audio-only",
            com.example.ui.PlayerViewModel.isAudioRendererError(videoRendererErr)
        )
        val audioRendererErr = androidx.media3.exoplayer.ExoPlaybackException.createForRenderer(
            RuntimeException("AudioTrack init failed"),
            "MediaCodecAudioRenderer",
            1,
            null,
            C.FORMAT_HANDLED,
            false,
            androidx.media3.common.PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED
        )
        assertTrue(com.example.ui.PlayerViewModel.isDecoderOrRendererError(audioRendererErr))
        assertTrue(com.example.ui.PlayerViewModel.isAudioRendererError(audioRendererErr))
        val networkErr = androidx.media3.common.PlaybackException(
            "Network down",
            null,
            androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
        )
        assertFalse(com.example.ui.PlayerViewModel.isDecoderOrRendererError(networkErr))

        // Verify Visual Enhancer presets & VisualEnhancerConfig activation flags
        val originalCfg = VisualEnhancerConfig(preset = VisualEnhancerPreset.ORIGINAL)
        assertFalse(originalCfg.hasSpatialEnhancement)
        assertFalse(originalCfg.hasMemc)
        assertFalse(originalCfg.isAnyActive)

        val aiUpscaleCfg = VisualEnhancerConfig(
            preset = VisualEnhancerPreset.AI_UPSCALE,
            aiUpscale = VisualEnhancerPreset.AI_UPSCALE.aiUpscale,
            sharpness = VisualEnhancerPreset.AI_UPSCALE.sharpness,
            noiseReduction = VisualEnhancerPreset.AI_UPSCALE.noiseReduction,
            hdrBoost = VisualEnhancerPreset.AI_UPSCALE.hdrBoost,
            memcLevel = VisualEnhancerPreset.AI_UPSCALE.memcLevel
        )
        assertTrue(aiUpscaleCfg.hasSpatialEnhancement)
        assertTrue(aiUpscaleCfg.isAnyActive)

        val memcCfg = VisualEnhancerConfig(
            preset = VisualEnhancerPreset.MEMC_SMOOTH,
            memcLevel = VisualEnhancerPreset.MEMC_SMOOTH.memcLevel
        )
        assertTrue(memcCfg.hasMemc)
        assertTrue(memcCfg.isAnyActive)

        // 8K frames must bypass heavy GL FBO allocation for smooth zero-copy playback
        val enhancerCtrl = com.example.video.VisualEnhancerController().apply { updateConfig(aiUpscaleCfg) }
        val glEffect8k = com.example.video.AuraGlVideoEnhancerEffect(enhancerCtrl, runSpatialPass = true)
        assertTrue("8K frames must bypass offscreen GL FBO copies", glEffect8k.isNoOp(7680, 4320))
        assertFalse("1080p frames should run GL enhancement when enabled", glEffect8k.isNoOp(1920, 1080))
    }

    @Test
    fun `playback service initializes media session grants notification commands and controls player`() {
        val app = ApplicationProvider.getApplicationContext<Aura3DApplication>()
        val controller = Robolectric.buildService(AuraPlaybackService::class.java).create()
        try {
            val service = controller.get()
            assertNotNull("AuraPlaybackService should create cleanly", service)
            val legacyController = androidx.media3.session.MediaSession.ControllerInfo.createTestOnlyControllerInfo(
                "com.android.systemui",
                0,
                0,
                0, // controllerVersion = 0 (legacy/SystemUI/BT/MediaNotification)
                0,
                true,
                android.os.Bundle.EMPTY,
                false
            )
            // Verify session has active MediaSession & callback grants full notification/SystemUI/legacy commands
            val session = service.onGetSession(legacyController)!!
            assertNotNull("MediaSession should be active", session)
            assertTrue(
                "MediaSession must be registered with MediaSessionService for background notifications",
                service.sessions.contains(session)
            )
            assertTrue(
                "Rewind & Forward buttons should use SLOT_OVERFLOW to preserve Previous & Next",
                session.mediaButtonPreferences.all { it.slots.contains(CommandButton.SLOT_OVERFLOW) }
            )

            // Populate ExoPlayer with 2 items so Next / Previous / Play / Pause are testable
            val exo = app.playerEngine.ensurePlayer()
            exo.setMediaItems(
                listOf(
                    MediaItem.Builder().setMediaId("track_1").setUri("https://example.com/1.mp4").build(),
                    MediaItem.Builder().setMediaId("track_2").setUri("https://example.com/2.mp4").build()
                )
            )
            exo.prepare()
            exo.pause()

            // Bind real Media3 MediaController over session token (exercises onConnect + MediaSessionStub)
            val future = MediaController.Builder(app, session.token).buildAsync()
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            val mediaController = future.get()
            try {
                assertTrue(
                    "MediaController must appear in session.connectedControllers",
                    session.connectedControllers.isNotEmpty()
                )
                assertTrue(
                    "onConnect must grant custom visual effects sync command",
                    mediaController.availableSessionCommands.commands.any {
                        it.customAction == AuraPlaybackService.ACTION_SYNC_VISUAL_EFFECTS
                    }
                )
                assertTrue(
                    "onConnect must grant custom decoder rebuild command",
                    mediaController.availableSessionCommands.commands.any {
                        it.customAction == AuraPlaybackService.ACTION_REBUILD_DECODER
                    }
                )
                // Previously broken because super.onConnect returned Player.Commands.EMPTY!
                assertTrue(
                    "MediaController must be granted COMMAND_PLAY_PAUSE",
                    mediaController.isCommandAvailable(Player.COMMAND_PLAY_PAUSE)
                )
                assertTrue(
                    "MediaController must be granted COMMAND_SEEK_TO_NEXT",
                    mediaController.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT)
                )
                assertTrue(
                    "MediaController must be granted COMMAND_SEEK_TO_PREVIOUS",
                    mediaController.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS)
                )
                assertTrue(
                    "MediaController must be granted COMMAND_STOP",
                    mediaController.isCommandAvailable(Player.COMMAND_STOP)
                )

                mediaController.play()
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                assertTrue("Notification Play must set ExoPlayer playWhenReady=true", exo.playWhenReady)

                mediaController.pause()
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                assertFalse("Notification Pause must set ExoPlayer playWhenReady=false", exo.playWhenReady)

                mediaController.seekToNextMediaItem()
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                assertEquals("Notification Next must advance to index 1", 1, exo.currentMediaItemIndex)

                mediaController.seekToPreviousMediaItem()
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                assertEquals("Notification Previous must return to index 0", 0, exo.currentMediaItemIndex)

                // Also exercise real ACTION_MEDIA_BUTTON PendingIntent dispatch into MediaSessionService
                val playPauseIntent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                    putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
                }
                service.onStartCommand(playPauseIntent, 0, 1)
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                assertTrue("ACTION_MEDIA_BUTTON Play/Pause must start playback", exo.playWhenReady)
            } finally {
                MediaController.releaseFuture(future)
            }
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `launch main activity verify storage card voice clarity studio and all player functions`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val serviceController = Robolectric.buildService(AuraPlaybackService::class.java).create()
        try {
            val service = serviceController.get()
            val binder = service.onBind(Intent(MediaSessionService.SERVICE_INTERFACE))
            Shadows.shadowOf(app).setComponentNameAndServiceForBindService(
                ComponentName(app, AuraPlaybackService::class.java),
                binder
            )

            composeRule.waitForIdle()
            composeRule.onNodeWithTag("skip_intro_button").assertDoesNotExist()
            composeRule.mainClock.advanceTimeBy(9_500L)
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("library_settings_button")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()

            // Verify Main Screen shows ONLY Folders, Video/Audio pages switcher, and Settings icon
            composeRule.onNodeWithTag("library_settings_button").assertExists()
            composeRule.onNodeWithTag("library_page_video").assertExists()
            composeRule.onNodeWithTag("library_page_audio").assertExists()
            composeRule.onNodeWithTag("folders_grid").assertExists()
            composeRule.onNodeWithTag("folder_card_action_grant_storage").assertExists().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("storage_access_dialog").assertExists()
            composeRule.onNodeWithTag("storage_dialog_pick_folder_button").assertExists()
            composeRule.onNodeWithTag("storage_dialog_pick_files_button").assertExists()
            composeRule.onNodeWithTag("storage_dialog_photo_picker_button").assertExists()
            composeRule.onNodeWithTag("storage_dialog_close_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("library_search_input").assertDoesNotExist()

            // Verify Room seeded library folder appears
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("folder_card_cloud_streams")
                    .fetchSemanticsNodes().isNotEmpty()
            }

            // Verify Video page only shows Video items inside Cloud Streams, and Audio page only shows Audio items
            composeRule.onNodeWithTag("folder_card_cloud_streams").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("media_card_stream_tears_of_steel_4k").assertExists()
            composeRule.onNodeWithTag("media_card_stream_audio_soundhelix_1").assertDoesNotExist()
            composeRule.onNodeWithTag("folder_back_button").performClick()
            composeRule.waitForIdle()

            // Switch to Audio page and verify Audio items + Audio Player launch
            composeRule.onNodeWithTag("library_page_audio").performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 3_000L) {
                composeRule.onAllNodesWithTag("folder_card_cloud_streams")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("folder_card_cloud_streams").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("media_card_stream_audio_soundhelix_1").assertExists()
            composeRule.onNodeWithTag("media_card_stream_tears_of_steel_4k").assertDoesNotExist()
            composeRule.onNodeWithTag("media_card_stream_audio_soundhelix_1").performClick()
            composeRule.waitForIdle()
            val auraApp = app as Aura3DApplication
            val audioPlayer = auraApp.playerEngine.exoPlayerFlow.value
            assertNotNull("Audio playback must bind ExoPlayer immediately", audioPlayer)
            assertTrue("Audio queue must be populated", (audioPlayer?.mediaItemCount ?: 0) > 0)
            assertEquals("stream_audio_soundhelix_1", audioPlayer?.currentMediaItem?.mediaId)
            assertTrue("Audio playWhenReady must be true", audioPlayer?.playWhenReady == true)
            composeRule.onNodeWithTag("audio_play_pause_button").assertExists()
            composeRule.onNodeWithText("Save Offline").assertDoesNotExist()
            composeRule.onNodeWithText("Offline Ready").assertDoesNotExist()
            composeRule.onNodeWithTag("audio_mode_back_button").performClick()
            composeRule.waitForIdle()

            // Return to Video page
            composeRule.onNodeWithTag("folder_back_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("library_page_video").performClick()
            composeRule.waitForIdle()

            // Open Settings screen via Settings Icon and verify all settings + 3D Studio + Subtitle + Time/Battery live inside it
            composeRule.onNodeWithTag("library_settings_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_dolby_atmos_switch").assertExists()
            composeRule.onNodeWithTag("settings_voice_clarity_switch").assertExists()
            composeRule.onNodeWithTag("settings_grant_storage_button").performScrollTo().assertExists()

            // Verify Cloud Stream URL dialog validation
            composeRule.onNodeWithTag("settings_add_stream_button").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("cloud_stream_confirm_button").performClick()
            composeRule.onNodeWithText("Enter a valid http:// or https:// media URL").assertIsDisplayed()
            composeRule.onNodeWithText("Cancel").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("settings_auto_rotate_switch").performScrollTo().assertExists()
            composeRule.onNodeWithTag("settings_time_battery_switch").performScrollTo().assertExists()
            composeRule.onNodeWithTag("settings_time_pos_BOTTOM").performScrollTo().performClick()
            composeRule.onNodeWithTag("settings_time_pos_TOP").performScrollTo().performClick()
            composeRule.onNodeWithTag("settings_subtitle_size_slider").performScrollTo().assertExists()
            composeRule.onNodeWithTag("settings_subtitle_color_CYAN").performScrollTo().performClick()

            // Verify Video & Audio Decoder toggles in Settings
            composeRule.onNodeWithTag("settings_video_decoder_SOFTWARE").performScrollTo().performClick()
            composeRule.onNodeWithTag("settings_audio_decoder_SOFTWARE").performScrollTo().performClick()
            composeRule.onNodeWithTag("settings_video_decoder_HW_PLUS").performScrollTo().performClick()
            composeRule.onNodeWithTag("settings_audio_decoder_HW_PLUS").performScrollTo().performClick()

            // Open 8D Speaker Control & 8/16-Band EQ Studio from Settings
            composeRule.onNodeWithTag("settings_open_3d_studio").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("dolby_atmos_switch").assertExists()
            composeRule.onNodeWithTag("voice_clarity_switch").assertExists().performClick()
            composeRule.onNodeWithTag("voice_clarity_switch").performClick()
            composeRule.onNodeWithTag("orbit_8d_switch").assertExists().performClick()
            composeRule.onNodeWithTag("orbit_8d_speed_slider").assertExists()
            composeRule.onNodeWithTag("speakers_8d_ring").assertExists()
            composeRule.onNodeWithTag("speaker_node_0").assertExists().performClick()
            composeRule.onNodeWithTag("speakers_reset_button").assertExists().performClick()
            composeRule.onNodeWithTag("eq_band_mode_toggle").performScrollTo().assertExists()
            composeRule.onNodeWithTag("eq_master_switch").performScrollTo().assertExists()
            composeRule.onNodeWithTag("studio_done_button").performScrollTo().performClick()
            composeRule.waitForIdle()

            // Back from Settings to Folders Main Screen
            composeRule.onNodeWithTag("settings_back_button").performClick()
            composeRule.waitForIdle()

            // Open Cloud Streams folder and play a video into PlayerScreen
            composeRule.onNodeWithTag("folder_card_cloud_streams").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("media_card_stream_tears_of_steel_4k").performClick()
            composeRule.waitForIdle()
            val videoPlayer = auraApp.playerEngine.exoPlayerFlow.value
            assertNotNull("Video playback must bind ExoPlayer immediately", videoPlayer)
            assertTrue("Video queue must be populated", (videoPlayer?.mediaItemCount ?: 0) > 0)
            assertEquals("stream_tears_of_steel_4k", videoPlayer?.currentMediaItem?.mediaId)
            assertTrue("Video playWhenReady must be true", videoPlayer?.playWhenReady == true)
            composeRule.onNodeWithTag("video_gesture_surface").assertExists()
            composeRule.onNodeWithTag("time_battery_overlay").assertExists()
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
                composeRule.activity.requestedOrientation
            )

            fun ensureControlVisible(tag: String) {
                if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()) {
                    composeRule.onNodeWithTag("video_gesture_surface").performTouchInput {
                        down(center)
                        advanceEventTime(20L)
                        up()
                    }
                    composeRule.mainClock.advanceTimeBy(450L)
                    Shadows.shadowOf(android.os.Looper.getMainLooper())
                        .idleFor(java.time.Duration.ofMillis(450L))
                    composeRule.waitForIdle()
                }
                composeRule.waitUntil(timeoutMillis = 3_000L) {
                    composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
                }
            }

            // Verify pinch-to-zoom shows zoom scale HUD & pill, and vertical swipe STILL adjusts brightness/volume while zoomed
            composeRule.onNodeWithTag("video_gesture_surface").performTouchInput {
                pinch(
                    start0 = Offset(centerX - 40f, centerY),
                    end0 = Offset(centerX - 180f, centerY),
                    start1 = Offset(centerX + 40f, centerY),
                    end1 = Offset(centerX + 180f, centerY),
                    durationMillis = 200L
                )
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("zoom_scale_hud").assertExists()

            // Wait for zoom HUD to hide, then swipe vertically with 1 finger anywhere on right/left halves while STILL zoomed in -> volume & brightness HUD
            composeRule.mainClock.advanceTimeBy(1300L)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("zoom_scale_hud").assertDoesNotExist()
            composeRule.onNodeWithTag("video_gesture_surface").performTouchInput {
                swipe(
                    start = Offset(width * 0.58f, height * 0.62f),
                    end = Offset(width * 0.58f, height * 0.28f),
                    durationMillis = 160L
                )
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("gesture_hud_pill").assertExists()
            composeRule.mainClock.advanceTimeBy(900L)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("video_gesture_surface").performTouchInput {
                swipe(
                    start = Offset(width * 0.42f, height * 0.62f),
                    end = Offset(width * 0.42f, height * 0.28f),
                    durationMillis = 160L
                )
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("gesture_hud_pill").assertExists()
            composeRule.mainClock.advanceTimeBy(2600L)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("zoom_reset_pill").assertDoesNotExist()

            // Verify Subtitle customization drawer controls
            ensureControlVisible("player_subtitles_button")
            composeRule.onNodeWithTag("player_subtitles_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("subtitle_size_increase").performClick()
            composeRule.onNodeWithTag("subtitle_color_YELLOW").performClick()
            composeRule.onNodeWithTag("drawer_back_button").performClick()
            composeRule.waitForIdle()

            // Verify GPU Visual Enhancer drawer (AI Upscale, HDR, MEMC, Sharpness, Denoise, Compare)
            ensureControlVisible("player_enhancer_button")
            composeRule.onNodeWithTag("player_enhancer_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("enhancer_preset_AI_UPSCALE").assertExists().performClick()
            composeRule.onNodeWithTag("enhancer_preset_MEMC_SMOOTH").performScrollTo().performClick()
            composeRule.onNodeWithTag("enhancer_split_compare_button").performClick()
            composeRule.onNodeWithTag("enhancer_upscale_slider").assertExists()
            composeRule.onNodeWithTag("drawer_back_button").performClick()
            composeRule.waitForIdle()

            // Verify Audio Track & Audio Decoder drawer
            ensureControlVisible("player_audio_track_button")
            composeRule.onNodeWithTag("player_audio_track_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("audio_decoder_SOFTWARE").assertExists().performClick()
            composeRule.onNodeWithTag("audio_decoder_HW_PLUS").assertExists().performClick()
            composeRule.onNodeWithTag("drawer_back_button").performClick()
            composeRule.waitForIdle()

            // Verify Playback Speed drawer
            ensureControlVisible("player_speed_pill")
            composeRule.onNodeWithTag("player_speed_pill").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("2x").performClick()
            composeRule.onNodeWithText("1x").performClick()
            composeRule.onNodeWithTag("drawer_back_button").performClick()
            composeRule.waitForIdle()

            // Verify Queue drawer
            ensureControlVisible("player_queue_pill")
            composeRule.onNodeWithTag("player_queue_pill").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Loop All").performClick()
            composeRule.onNodeWithText("Sequence").performClick()
            composeRule.onNodeWithTag("drawer_back_button").performClick()
            composeRule.waitForIdle()

            // Verify Tools (Brightness/Volume/Decoders/Clock Position/Properties) drawer
            ensureControlVisible("player_tools_pill")
            composeRule.onNodeWithTag("player_tools_pill").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("video_decoder_SOFTWARE").performScrollTo().performClick()
            composeRule.onNodeWithTag("video_decoder_HW_PLUS").performScrollTo().performClick()
            composeRule.onNodeWithTag("tools_time_pos_BOTTOM").performScrollTo().performClick()
            composeRule.onNodeWithTag("tools_time_pos_TOP").performScrollTo().performClick()
            composeRule.onNodeWithTag("drawer_back_button").performClick()
            composeRule.waitForIdle()

            // Verify More Options -> A-B Repeat, Sleep Timer (and no Bookmarks)
            ensureControlVisible("player_more_button")
            composeRule.onNodeWithTag("player_more_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("more_option_bookmarks").assertDoesNotExist()
            composeRule.onNodeWithTag("more_option_ab_repeat").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Set Point A").performClick()
            composeRule.onNodeWithText("Clear AB Loop").performClick()
            composeRule.onNodeWithTag("drawer_back_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("more_option_timer").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("15 min").performScrollTo().performClick()
            composeRule.onNodeWithText("Off").performScrollTo().performClick()
            composeRule.onNodeWithTag("drawer_back_button").performClick()
            composeRule.waitForIdle()

            // Verify 3D Audio Mode Turntable & Visualizer Themes + Back to Video
            ensureControlVisible("player_audio_mode_pill")
            composeRule.onNodeWithTag("player_audio_mode_pill").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("visualizer_theme_CYBER_BARS_3D").performClick()
            composeRule.onNodeWithTag("visualizer_theme_ATMOS_SOUNDFIELD").performClick()
            composeRule.onNodeWithTag("back_to_video_button").performClick()
            composeRule.waitForIdle()

            // Verify Screen Lock freezes Auto-Rotate and keeps Time & Battery visible
            ensureControlVisible("player_lock_button")
            composeRule.onNodeWithTag("player_lock_button").performClick()
            composeRule.waitForIdle()
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_LOCKED,
                composeRule.activity.requestedOrientation
            )
            composeRule.onNodeWithTag("time_battery_overlay").assertExists()

            // Unlock restores Auto-Rotate
            ensureControlVisible("player_unlock_button")
            composeRule.onNodeWithTag("player_unlock_button").performClick()
            composeRule.waitForIdle()
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
                composeRule.activity.requestedOrientation
            )

            // Back from PlayerScreen to LibraryScreen -> verify compact draggable Quick Play icon moves & returns to player
            ensureControlVisible("player_back_button")
            composeRule.onNodeWithTag("player_back_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("quick_play_bar").assertDoesNotExist()
            val quickPlayBefore = composeRule.onNodeWithTag("quick_play_button")
                .assertExists()
                .fetchSemanticsNode()
                .boundsInRoot
            composeRule.onNodeWithTag("quick_play_button").performTouchInput {
                swipe(
                    start = center,
                    end = Offset(centerX - 180f, centerY - 220f),
                    durationMillis = 200L
                )
            }
            composeRule.waitForIdle()
            val quickPlayAfter = composeRule.onNodeWithTag("quick_play_button")
                .fetchSemanticsNode()
                .boundsInRoot
            assertTrue(
                "Quick Play floating icon must be draggable",
                quickPlayAfter.left < quickPlayBefore.left || quickPlayAfter.top < quickPlayBefore.top
            )
            composeRule.onNodeWithTag("quick_play_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("video_gesture_surface").assertExists()

            // Verify DownloadManager & scheme-routing playback DataSource initialize cleanly
            val dm = AuraDownloadUtil.getDownloadManager(app)
            assertNotNull(dm)
            val ds = AuraDownloadUtil.getPlaybackDataSourceFactory(app).createDataSource()
            assertNotNull(ds)
        } finally {
            serviceController.destroy()
        }
    }

    @Test
    fun `scanSingleTree streams all video and audio folders immediately and enriches in background`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authority = "com.example.test.docs"
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val fakeProvider = object : ContentProvider() {
            override fun onCreate(): Boolean = true
            override fun query(
                uri: Uri,
                projection: Array<out String>?,
                selection: String?,
                selectionArgs: Array<out String>?,
                sortOrder: String?
            ): Cursor {
                val cursor = MatrixCursor(cols)
                val parentDocId = DocumentsContract.getDocumentId(uri)
                when (parentDocId) {
                    "primary:" -> {
                        cursor.addRow(arrayOf("primary:Movies", "Movies", DocumentsContract.Document.MIME_TYPE_DIR))
                        cursor.addRow(arrayOf("primary:Music", "Music", DocumentsContract.Document.MIME_TYPE_DIR))
                        cursor.addRow(arrayOf("primary:.hidden", ".hidden", DocumentsContract.Document.MIME_TYPE_DIR))
                    }
                    "primary:Movies" -> {
                        cursor.addRow(arrayOf("primary:Movies/clip.mp4", "clip.mp4", "video/mp4"))
                        cursor.addRow(arrayOf("primary:Movies/movie.mkv", "movie.mkv", "video/x-matroska"))
                    }
                    "primary:Music" -> {
                        cursor.addRow(arrayOf("primary:Music/song.mp3", "song.mp3", "audio/mpeg"))
                        cursor.addRow(arrayOf("primary:Music/lossless.flac", "lossless.flac", null))
                    }
                }
                return cursor
            }
            override fun getType(uri: Uri): String? = null
            override fun insert(uri: Uri, values: ContentValues?): Uri? = null
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
            override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
        }
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(authority, fakeProvider)

        val db = Room.inMemoryDatabaseBuilder(context, AuraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MediaRepository(context, db)
            val treeUri = DocumentsContract.buildTreeDocumentUri(authority, "primary:")
            val count = repo.scanSingleTree(treeUri)
            assertEquals("Expected 4 discovered media files across Movies and Music", 4, count)

            val items = repo.mediaLibraryFlow.first().filter { it.sourceType == MediaSourceType.LOCAL }
            assertEquals(4, items.size)
            assertEquals(2, items.count { it.artistOrChannel == "Movies" && it.mediaType == MediaType.VIDEO })
            assertEquals(2, items.count { it.artistOrChannel == "Music" && it.mediaType == MediaType.AUDIO })
            assertTrue("Must never store wildcard MIME types", items.none { it.mimeType?.endsWith("/*") == true })

            val enriched = repo.enrichPendingLocalMetadata()
            assertEquals(4, enriched)

            // Also verify ensureSeeded() migrates legacy 403 gtv-videos-bucket sample URLs while preserving favorites
            assertTrue(
                "SampleCloudCatalog must not contain deprecated 403 gtv-videos-bucket URLs",
                com.example.data.model.SampleCloudCatalog.defaultStreams.none {
                    it.uri.contains("gtv-videos-bucket/sample", ignoreCase = true)
                }
            )
            db.mediaDao().upsertMedia(
                com.example.data.local.MediaEntity(
                    id = "stream_tears_of_steel_4k",
                    title = "Old Tears of Steel",
                    uri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                    mediaType = MediaType.VIDEO.name,
                    sourceType = MediaSourceType.CLOUD_STREAM.name,
                    mimeType = "video/mp4",
                    isFavorite = true,
                    queueOrder = 0
                )
            )
            repo.ensureSeeded()
            val migratedEntry = db.mediaDao().findById("stream_tears_of_steel_4k")
            assertNotNull(migratedEntry)
            assertFalse(
                "Stale 403 sample URL must be migrated in existing DB",
                migratedEntry!!.uri.contains("gtv-videos-bucket/sample", ignoreCase = true)
            )
            assertTrue("Favorite flag must be preserved during sample stream migration", migratedEntry.isFavorite)

            // Verify Main Storage & Download URI parent folder resolution
            val downloadDocUri = DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents",
                "primary:Download/sample.mkv"
            )
            val rootDocUri = DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents",
                "primary:root_clip.mkv"
            )
            val downloadsProviderUri = DocumentsContract.buildDocumentUri(
                "com.android.providers.downloads.documents",
                "msf:1042"
            )
            assertEquals("Download", repo.resolveFolderName(downloadDocUri))
            assertEquals("Main Storage", repo.resolveFolderName(rootDocUri))
            assertEquals("Download", repo.resolveFolderName(downloadsProviderUri))

            // Verify addLocalUriIfMedia accepts MKV from Main Storage root and skips non-media files
            val addedRootMkv = repo.addLocalUriIfMedia(rootDocUri, null)
            assertNotNull("MKV in Main Storage root must be imported", addedRootMkv)
            assertEquals(MediaType.VIDEO, addedRootMkv!!.mediaType)
            assertEquals("Main Storage", addedRootMkv.artistOrChannel)

            val nonMediaUri = DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents",
                "primary:notes.txt"
            )
            assertEquals(null, repo.addLocalUriIfMedia(nonMediaUri, null))
        } finally {
            db.close()
        }
    }
}
