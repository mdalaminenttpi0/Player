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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSessionService
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.SpatialAudioEngine
import com.example.audio.SpectrumAnalyzerProcessor
import com.example.data.local.AuraDatabase
import com.example.data.model.MediaSourceType
import com.example.data.model.MediaType
import com.example.data.model.PlayerPreferences
import com.example.data.model.ReverbRoomMode
import com.example.data.repository.MediaRepository
import com.example.media.AuraDownloadUtil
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
    }

    @Test
    fun `playback service initializes media session and notification provider`() {
        val controller = Robolectric.buildService(AuraPlaybackService::class.java).create()
        try {
            val service = controller.get()
            assertNotNull("AuraPlaybackService should create cleanly", service)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `launch main activity verify storage card voice clarity studio and player auto rotate`() {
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

            // Open Settings screen via Settings Icon and verify all settings + 3D Studio + Subtitle + Time/Battery live inside it
            composeRule.onNodeWithTag("library_settings_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_dolby_atmos_switch").assertExists()
            composeRule.onNodeWithTag("settings_voice_clarity_switch").assertExists()
            composeRule.onNodeWithTag("settings_grant_storage_button").performScrollTo().assertExists()
            composeRule.onNodeWithTag("settings_auto_rotate_switch").performScrollTo().assertExists()
            composeRule.onNodeWithTag("settings_time_battery_switch").performScrollTo().assertExists()
            composeRule.onNodeWithTag("settings_time_pos_BOTTOM").performScrollTo().performClick()
            composeRule.onNodeWithTag("settings_time_pos_TOP").performScrollTo().performClick()
            composeRule.onNodeWithTag("settings_subtitle_size_slider").performScrollTo().assertExists()
            composeRule.onNodeWithTag("settings_subtitle_color_CYAN").performScrollTo().performClick()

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
            composeRule.onNodeWithTag("time_battery_overlay").assertExists()
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
                composeRule.activity.requestedOrientation
            )

            fun ensureControlVisible(tag: String) {
                if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()) {
                    composeRule.onNodeWithTag("video_gesture_surface").performClick()
                    composeRule.mainClock.advanceTimeBy(450L)
                    composeRule.waitForIdle()
                }
                composeRule.waitUntil(timeoutMillis = 3_000L) {
                    composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
                }
            }

            // Verify Subtitle customization drawer controls
            ensureControlVisible("player_subtitles_button")
            composeRule.onNodeWithTag("player_subtitles_button").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("subtitle_size_increase").performClick()
            composeRule.onNodeWithTag("subtitle_color_YELLOW").performClick()
            composeRule.onNodeWithTag("drawer_back_button").performClick()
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

            // Verify DownloadManager initializes cleanly on Main
            val dm = AuraDownloadUtil.getDownloadManager(app)
            assertNotNull(dm)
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
                        cursor.addRow(arrayOf("primary:Music/lossless.flac", "lossless.flac", "audio/flac"))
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

            val enriched = repo.enrichPendingLocalMetadata()
            assertEquals(4, enriched)
        } finally {
            db.close()
        }
    }
}
