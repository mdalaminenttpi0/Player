package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.example.audio.SpatialAudioEngine
import com.example.data.local.PreferencesRepository
import com.example.data.model.AspectRatioMode
import com.example.data.model.DecoderMode
import com.example.data.model.PlayerPreferences
import com.example.data.model.RepeatModeOption
import com.example.data.model.ReverbRoomMode
import com.example.data.model.StatusOverlayPosition
import com.example.data.model.SubtitleColorPreset
import com.example.data.model.VisualEnhancerPreset
import com.example.data.model.VisualizerTheme
import com.example.ui.PlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsPersistenceRobolectricTest {

    @Test
    fun `preferences repository and spatial audio state persist across fresh reads`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = PreferencesRepository(context)
        val engine1 = SpatialAudioEngine(context)

        engine1.setDolbyAtmosEnabled(false)
        engine1.setVoiceClarityEnabled(true)
        engine1.setReverbMode(ReverbRoomMode.LARGE_HALL)
        engine1.updateBand(2, 6.5f)
        engine1.setEqEnabled(false)
        engine1.setBassBoost(320)
        engine1.setVirtualizer3D(240)
        engine1.toggleSpeakerChannel(1)
        engine1.setOrbit8dEnabled(true)
        engine1.setOrbit8dSpeed(105f)

        val audioState = engine1.state.value
        repo1.update {
            it.copy(
                activeEqPresetId = audioState.activePresetId,
                activeEqPresetName = audioState.activePresetName,
                eqEnabled = audioState.eqEnabled,
                eqBandsDb = audioState.bandsDb,
                bassBoost = audioState.bassBoost,
                virtualizer3D = audioState.virtualizer3D,
                reverbMode = audioState.reverbMode,
                dolbyAtmosEnabled = audioState.dolbyAtmosEnabled,
                voiceClarityEnabled = audioState.voiceClarityEnabled,
                speakerChannelsEnabled = audioState.speakerChannelsEnabled,
                orbit8dEnabled = audioState.orbit8dEnabled,
                orbit8dSpeedDegPerSec = audioState.orbit8dSpeedDegPerSec,
                decoderMode = DecoderMode.SOFTWARE,
                audioDecoderMode = DecoderMode.SOFTWARE,
                repeatMode = RepeatModeOption.REPEAT_ONE,
                subtitlesEnabled = false,
                autoRotateEnabled = false,
                subtitleFontSizeSp = 26f,
                subtitleColor = SubtitleColorPreset.CYAN,
                subtitleBackgroundEnabled = false,
                savedBrightnessPercent = 82,
                rememberSpeed = true,
                defaultSpeed = 1.75f,
                rememberRatio = true,
                defaultRatio = AspectRatioMode.FILL,
                quickPlayXFraction = 0.25f,
                quickPlayYFraction = 0.72f
            )
        }
        repo1.addStorageFolderUri("content://com.android.externalstorage.documents/tree/primary%3AMovies")

        val repo2 = PreferencesRepository(context)
        val restored = repo2.preferencesFlow.first()
        val folders = repo2.storageFolderUrisFlow.first()

        assertFalse(restored.dolbyAtmosEnabled)
        assertTrue(restored.voiceClarityEnabled)
        assertEquals(ReverbRoomMode.LARGE_HALL, restored.reverbMode)
        assertFalse(restored.eqEnabled)
        assertEquals(6.5f, restored.eqBandsDb[2], 0.01f)
        assertEquals(320, restored.bassBoost)
        assertEquals(240, restored.virtualizer3D)
        assertFalse(restored.speakerChannelsEnabled[1])
        assertTrue(restored.orbit8dEnabled)
        assertEquals(105f, restored.orbit8dSpeedDegPerSec, 0.01f)
        assertEquals(DecoderMode.SOFTWARE, restored.decoderMode)
        assertEquals(DecoderMode.SOFTWARE, restored.audioDecoderMode)
        assertEquals(RepeatModeOption.REPEAT_ONE, restored.repeatMode)
        assertFalse(restored.subtitlesEnabled)
        assertFalse(restored.autoRotateEnabled)
        assertEquals(26f, restored.subtitleFontSizeSp, 0.01f)
        assertEquals(SubtitleColorPreset.CYAN, restored.subtitleColor)
        assertFalse(restored.subtitleBackgroundEnabled)
        assertEquals(82, restored.savedBrightnessPercent)
        assertTrue(restored.rememberSpeed)
        assertEquals(1.75f, restored.defaultSpeed, 0.01f)
        assertTrue(restored.rememberRatio)
        assertEquals(AspectRatioMode.FILL, restored.defaultRatio)
        assertEquals(0.25f, restored.quickPlayXFraction, 0.01f)
        assertEquals(0.72f, restored.quickPlayYFraction, 0.01f)
        assertTrue(folders.contains("content://com.android.externalstorage.documents/tree/primary%3AMovies"))

        val engine2 = SpatialAudioEngine(context)
        engine2.restoreState(
            engine2.state.value.copy(
                activePresetId = restored.activeEqPresetId,
                activePresetName = restored.activeEqPresetName,
                eqEnabled = restored.eqEnabled,
                bandsDb = restored.eqBandsDb,
                bassBoost = restored.bassBoost,
                virtualizer3D = restored.virtualizer3D,
                reverbMode = restored.reverbMode,
                dolbyAtmosEnabled = restored.dolbyAtmosEnabled,
                voiceClarityEnabled = restored.voiceClarityEnabled,
                speakerChannelsEnabled = restored.speakerChannelsEnabled,
                orbit8dEnabled = restored.orbit8dEnabled,
                orbit8dSpeedDegPerSec = restored.orbit8dSpeedDegPerSec
            )
        )
        assertEquals(ReverbRoomMode.LARGE_HALL, engine2.state.value.reverbMode)
        assertTrue(engine2.state.value.voiceClarityEnabled)
        assertFalse(engine2.state.value.speakerChannelsEnabled[1])
        assertTrue(engine2.state.value.orbit8dEnabled)
    }

    @Test
    fun `default rememberSpeed and rememberRatio are enabled for fresh installs`() {
        val defaults = PlayerPreferences()
        assertTrue(defaults.rememberSpeed)
        assertTrue(defaults.rememberRatio)
    }

    @Test
    fun `player viewmodel settings persist and restore across recreated viewmodel`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>() as Aura3DApplication
        val vm1 = PlayerViewModel(app)
        delay(200L)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        vm1.setSpeed(1.5f)
        vm1.setAspectRatio(AspectRatioMode.RATIO_21_9)
        vm1.setRepeatMode(RepeatModeOption.SHUFFLE)
        vm1.setSubtitlesEnabled(false)
        vm1.setBrightnessPercent(44)
        vm1.setVisualEnhancerPreset(VisualEnhancerPreset.HDR, forcePersist = true)
        vm1.setVisualizerTheme(VisualizerTheme.ORBITAL_3D)
        vm1.saveQuickPlayPosition(0.18f, 0.36f)
        vm1.updatePreferences {
            it.copy(
                rememberRatio = false,
                defaultRatio = AspectRatioMode.CINEMA_2_39,
                autoRotateEnabled = false,
                timeBatteryPosition = StatusOverlayPosition.BOTTOM
            )
        }
        vm1.spatialAudioEngine.setOrbit8dEnabled(true)
        vm1.spatialAudioEngine.setOrbit8dSpeed(92f)
        vm1.spatialAudioEngine.setVoiceClarityEnabled(true)

        // Wait for appScope IO DataStore writes to complete
        delay(600L)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // Simulate fresh ViewModel creation after app relaunch (even if visualEnhancerApplyToAll or rememberRatio is false)
        app.preferencesRepository.update { it.copy(visualEnhancerApplyToAll = false) }
        val freshPrefs = app.preferencesRepository.preferencesFlow.first()
        assertEquals(1.5f, freshPrefs.defaultSpeed, 0.01f)
        assertEquals(AspectRatioMode.CINEMA_2_39, freshPrefs.defaultRatio)
        assertEquals(RepeatModeOption.SHUFFLE, freshPrefs.repeatMode)
        assertFalse(freshPrefs.subtitlesEnabled)
        assertEquals(44, freshPrefs.savedBrightnessPercent)
        assertEquals(VisualEnhancerPreset.HDR, freshPrefs.activeVisualPreset)
        assertEquals(VisualizerTheme.ORBITAL_3D, freshPrefs.activeVisualizerTheme)
        assertEquals(0.18f, freshPrefs.quickPlayXFraction, 0.01f)
        assertEquals(0.36f, freshPrefs.quickPlayYFraction, 0.01f)
        assertFalse(freshPrefs.autoRotateEnabled)
        assertEquals(StatusOverlayPosition.BOTTOM, freshPrefs.timeBatteryPosition)
        assertTrue(freshPrefs.orbit8dEnabled)
        assertEquals(92f, freshPrefs.orbit8dSpeedDegPerSec, 0.01f)
        assertTrue(freshPrefs.voiceClarityEnabled)

        val vm2 = PlayerViewModel(app)
        delay(300L)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val restoredUi = vm2.uiState.value
        assertEquals(1.5f, restoredUi.playbackSpeed, 0.01f)
        assertEquals(AspectRatioMode.CINEMA_2_39, restoredUi.activeAspectRatio)
        assertEquals(RepeatModeOption.SHUFFLE, restoredUi.repeatMode)
        assertFalse(restoredUi.subtitlesEnabled)
        assertEquals(44, restoredUi.brightnessPercent)
        assertEquals(VisualEnhancerPreset.HDR, restoredUi.enhancerConfig.preset)
    }
}
