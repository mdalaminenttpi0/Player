package com.example

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSessionService
import androidx.test.core.app.ApplicationProvider
import com.example.audio.SpatialAudioEngine
import com.example.data.model.PlayerPreferences
import com.example.data.model.ReverbRoomMode
import com.example.media.AuraDownloadUtil
import com.example.media.AuraPlaybackService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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
        assertTrue("Voice clarity should be enabled by default", engine.state.value.voiceClarityEnabled)
        assertEquals("Reverb must default to NONE to avoid noise", ReverbRoomMode.NONE, engine.state.value.reverbMode)
        assertTrue("Auto-rotate must default to true", PlayerPreferences().autoRotateEnabled)
    }

    @Test
    fun `playback service initializes media session and notification provider`() {
        val controller = Robolectric.buildService(AuraPlaybackService::class.java).create()
        val service = controller.get()
        assertNotNull("AuraPlaybackService should create cleanly", service)
        controller.destroy()
    }

    @Test
    fun `launch main activity verify storage card voice clarity studio and player auto rotate`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val serviceController = Robolectric.buildService(AuraPlaybackService::class.java).create()
        val service = serviceController.get()
        val binder = service.onBind(Intent(MediaSessionService.SERVICE_INTERFACE))
        Shadows.shadowOf(app).setComponentNameAndServiceForBindService(
            ComponentName(app, AuraPlaybackService::class.java),
            binder
        )

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("skip_intro_button").assertExists()
        composeRule.onNodeWithTag("skip_intro_button").performClick()
        composeRule.waitForIdle()

        // Verify Main Screen shows ONLY Folders and Settings icon (no search bar, no extra pills)
        composeRule.onNodeWithTag("library_settings_button").assertExists()
        composeRule.onNodeWithTag("folders_grid").assertExists()
        composeRule.onNodeWithTag("folder_card_action_grant_storage").assertExists()
        composeRule.onNodeWithTag("library_search_input").assertDoesNotExist()

        // Verify Room seeded library folder appears
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("folder_card_cloud_streams")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Open Settings screen via Settings Icon and verify all settings + 3D Studio live inside it
        composeRule.onNodeWithTag("library_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_dolby_atmos_switch").assertExists()
        composeRule.onNodeWithTag("settings_voice_clarity_switch").assertExists()
        composeRule.onNodeWithTag("settings_grant_storage_button").performScrollTo().assertExists()
        composeRule.onNodeWithTag("settings_auto_rotate_switch").performScrollTo().assertExists()

        // Open 3D Speakers & 8/16-Band EQ Studio from Settings
        composeRule.onNodeWithTag("settings_open_3d_studio").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dolby_atmos_switch").assertExists()
        composeRule.onNodeWithTag("voice_clarity_switch").assertExists().performClick()
        composeRule.onNodeWithTag("voice_clarity_switch").performClick()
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
        composeRule.onNodeWithTag("video_gesture_surface").assertExists()
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
            composeRule.activity.requestedOrientation
        )

        // Verify DownloadManager initializes cleanly on Main
        val dm = AuraDownloadUtil.getDownloadManager(app)
        assertNotNull(dm)
        serviceController.destroy()
    }
}
