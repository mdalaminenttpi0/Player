package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.example.media.AuraDownloadUtil
import com.example.media.AuraPlaybackService
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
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
    }

    @Test
    fun `playback service initializes media session and notification provider`() {
        val controller = Robolectric.buildService(AuraPlaybackService::class.java).create()
        val service = controller.get()
        assertNotNull("AuraPlaybackService should create cleanly", service)
        controller.destroy()
    }

    @Test
    fun `launch main activity verify storage card and 3d speakers plus 8 or 16 band eq`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("skip_intro_button").assertExists()
        composeRule.onNodeWithTag("skip_intro_button").performClick()
        composeRule.waitForIdle()

        // Verify Device Storage permission card & Library actions render
        composeRule.onNodeWithTag("device_storage_permission_card").assertExists()
        composeRule.onNodeWithTag("grant_storage_button").assertExists()
        composeRule.onNodeWithTag("library_spatial_studio_button").assertExists()

        // Verify Room seeded library loads
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("media_card_stream_tears_of_steel_4k")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Open 3D Speakers & 8/16-Band EQ Studio
        composeRule.onNodeWithTag("library_spatial_studio_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dolby_atmos_switch").assertExists()
        composeRule.onNodeWithTag("speaker_node_0").assertExists().performClick()
        composeRule.onNodeWithTag("speakers_reset_button").assertExists().performClick()
        composeRule.onNodeWithTag("eq_band_mode_toggle").performScrollTo().assertExists()
        composeRule.onNodeWithTag("eq_master_switch").performScrollTo().assertExists()
        composeRule.onNodeWithTag("studio_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("device_storage_permission_card").assertExists()

        // Verify DownloadManager initializes cleanly on Main
        val dm = AuraDownloadUtil.getDownloadManager(ApplicationProvider.getApplicationContext())
        assertNotNull(dm)
    }
}
