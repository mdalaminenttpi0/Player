package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.data.model.AspectRatioMode
import com.example.data.model.DecoderMode
import com.example.data.model.EqPresetsCatalog
import com.example.data.model.PlayerPreferences
import com.example.data.model.RepeatModeOption
import com.example.data.model.ReverbRoomMode
import com.example.data.model.StatusOverlayPosition
import com.example.data.model.SubtitleColorPreset
import com.example.data.model.VisualEnhancerPreset
import com.example.data.model.VisualizerTheme
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private object AuraDataStoreHolder {
    private val lock = Any()
    private val stores = mutableMapOf<String, DataStore<Preferences>>()

    fun get(context: Context): DataStore<Preferences> {
        val appContext = context.applicationContext ?: context
        val file = File(appContext.filesDir, "datastore/aura3d_prefs.preferences_pb")
        return synchronized(lock) {
            stores.getOrPut(file.absolutePath) {
                PreferenceDataStoreFactory.create(
                    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                    produceFile = { file }
                )
            }
        }
    }
}

class PreferencesRepository(private val context: Context) {

    private val dataStore: DataStore<Preferences>
        get() = AuraDataStoreHolder.get(context)

    private object Keys {
        val REMEMBER_SPEED = booleanPreferencesKey("remember_speed")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val LONG_PRESS_SPEED_UP = booleanPreferencesKey("long_press_speed_up")
        val LONG_PRESS_MULTIPLIER = floatPreferencesKey("long_press_multiplier")
        val LONG_PRESS_VIBRATION = booleanPreferencesKey("long_press_vibration")
        val REMEMBER_RATIO = booleanPreferencesKey("remember_ratio")
        val DEFAULT_RATIO = stringPreferencesKey("default_ratio")
        val TAP_RATIO_DIRECT = booleanPreferencesKey("tap_ratio_direct")
        val VISUAL_APPLY_ALL = booleanPreferencesKey("visual_apply_all")
        val ACTIVE_VISUAL_PRESET = stringPreferencesKey("active_visual_preset")
        val ACTIVE_VISUALIZER_THEME = stringPreferencesKey("active_visualizer_theme")
        val ACTIVE_EQ_PRESET_ID = stringPreferencesKey("active_eq_preset_id")
        val ACTIVE_EQ_PRESET_NAME = stringPreferencesKey("active_eq_preset_name")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER_3D = intPreferencesKey("virtualizer_3d")
        val SPATIAL_WIDTH = floatPreferencesKey("spatial_width")
        val SPATIAL_AZIMUTH_DEG = floatPreferencesKey("spatial_azimuth_deg")
        val SPATIAL_ELEVATION_DEG = floatPreferencesKey("spatial_elevation_deg")
        val REVERB_MODE = stringPreferencesKey("reverb_mode")
        val SPATIAL_AUDIO_ENABLED = booleanPreferencesKey("spatial_audio_enabled")
        val DOLBY_ATMOS_ENABLED = booleanPreferencesKey("dolby_atmos_enabled")
        val VOICE_CLARITY_ENABLED = booleanPreferencesKey("voice_clarity_enabled")
        val SPEAKER_CHANNELS_MASK = stringPreferencesKey("speaker_channels_mask")
        val ORBIT_8D_ENABLED = booleanPreferencesKey("orbit_8d_enabled")
        val ORBIT_8D_SPEED = floatPreferencesKey("orbit_8d_speed")
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val AUDIO_DECODER_MODE = stringPreferencesKey("audio_decoder_mode")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val SUBTITLES_ENABLED = booleanPreferencesKey("subtitles_enabled")
        val ENHANCER_AI_UPSCALE = floatPreferencesKey("enhancer_ai_upscale")
        val ENHANCER_SHARPNESS = floatPreferencesKey("enhancer_sharpness")
        val ENHANCER_NOISE_REDUCTION = floatPreferencesKey("enhancer_noise_reduction")
        val ENHANCER_HDR_BOOST = floatPreferencesKey("enhancer_hdr_boost")
        val ENHANCER_MEMC_LEVEL = floatPreferencesKey("enhancer_memc_level")
        val ENHANCER_CONTRAST = floatPreferencesKey("enhancer_contrast")
        val ENHANCER_SATURATION = floatPreferencesKey("enhancer_saturation")
        val ENHANCER_BRIGHTNESS_SHIFT = floatPreferencesKey("enhancer_brightness_shift")
        val SHOW_SCREENSHOT_BTN = booleanPreferencesKey("show_screenshot_btn")
        val AUTO_ROTATE_ENABLED = booleanPreferencesKey("auto_rotate_enabled")
        val SHOW_TIME_BATTERY = booleanPreferencesKey("show_time_battery")
        val TIME_BATTERY_POSITION = stringPreferencesKey("time_battery_position")
        val SUBTITLE_FONT_SIZE_SP = floatPreferencesKey("subtitle_font_size_sp")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color")
        val SUBTITLE_BG_ENABLED = booleanPreferencesKey("subtitle_bg_enabled")
        val SAVED_BRIGHTNESS_PERCENT = intPreferencesKey("saved_brightness_percent")
        val QUICK_PLAY_X_FRACTION = floatPreferencesKey("quick_play_x_fraction")
        val QUICK_PLAY_Y_FRACTION = floatPreferencesKey("quick_play_y_fraction")
        val STORAGE_TREE_URIS = stringSetPreferencesKey("storage_tree_uris")
    }

    val storageFolderUrisFlow: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[Keys.STORAGE_TREE_URIS] ?: emptySet()
    }

    suspend fun addStorageFolderUri(uriString: String) {
        withContext(NonCancellable) {
            dataStore.edit { prefs ->
                val current = prefs[Keys.STORAGE_TREE_URIS] ?: emptySet()
                prefs[Keys.STORAGE_TREE_URIS] = current + uriString
            }
        }
    }

    suspend fun removeStorageFolderUri(uriString: String) {
        withContext(NonCancellable) {
            dataStore.edit { prefs ->
                val current = prefs[Keys.STORAGE_TREE_URIS] ?: emptySet()
                prefs[Keys.STORAGE_TREE_URIS] = current - uriString
            }
        }
    }

    private fun parseBands(csv: String?): List<Float> {
        val defaultBands = EqPresetsCatalog.builtInPresets.first().bandsDb
        if (csv.isNullOrBlank()) return defaultBands
        val parsed = csv.split(',').mapNotNull { it.trim().toFloatOrNull()?.coerceIn(-15f, 15f) }
        return if (parsed.size == 16) parsed else defaultBands
    }

    private fun parseSpeakerMask(mask: String?): List<Boolean> {
        if (mask.isNullOrBlank() || mask.length != 8) return List(8) { true }
        return mask.map { it != '0' }
    }

    private fun readPreferences(prefs: Preferences): PlayerPreferences = PlayerPreferences(
        rememberSpeed = prefs[Keys.REMEMBER_SPEED] ?: true,
        defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
        longPressSpeedUp = prefs[Keys.LONG_PRESS_SPEED_UP] ?: true,
        longPressSpeedMultiplier = prefs[Keys.LONG_PRESS_MULTIPLIER] ?: 4.0f,
        longPressVibration = prefs[Keys.LONG_PRESS_VIBRATION] ?: true,
        rememberRatio = prefs[Keys.REMEMBER_RATIO] ?: true,
        defaultRatio = prefs[Keys.DEFAULT_RATIO]?.let {
            runCatching { AspectRatioMode.valueOf(it) }.getOrNull()
        } ?: AspectRatioMode.FIT,
        tapRatioDirectSwitch = prefs[Keys.TAP_RATIO_DIRECT] ?: false,
        visualEnhancerApplyToAll = prefs[Keys.VISUAL_APPLY_ALL] ?: true,
        activeVisualPreset = prefs[Keys.ACTIVE_VISUAL_PRESET]?.let {
            runCatching { VisualEnhancerPreset.valueOf(it) }.getOrNull()
        } ?: VisualEnhancerPreset.ORIGINAL,
        enhancerAiUpscale = (prefs[Keys.ENHANCER_AI_UPSCALE] ?: 0f).coerceIn(0f, 1f),
        enhancerSharpness = (prefs[Keys.ENHANCER_SHARPNESS] ?: 0f).coerceIn(0f, 1f),
        enhancerNoiseReduction = (prefs[Keys.ENHANCER_NOISE_REDUCTION] ?: 0f).coerceIn(0f, 1f),
        enhancerHdrBoost = (prefs[Keys.ENHANCER_HDR_BOOST] ?: 0f).coerceIn(0f, 1f),
        enhancerMemcLevel = (prefs[Keys.ENHANCER_MEMC_LEVEL] ?: 0f).coerceIn(0f, 1f),
        enhancerContrast = (prefs[Keys.ENHANCER_CONTRAST] ?: 1.0f).coerceIn(0.6f, 1.6f),
        enhancerSaturation = (prefs[Keys.ENHANCER_SATURATION] ?: 1.0f).coerceIn(0f, 1.8f),
        enhancerBrightnessShift = (prefs[Keys.ENHANCER_BRIGHTNESS_SHIFT] ?: 0f).coerceIn(-40f, 40f),
        activeVisualizerTheme = prefs[Keys.ACTIVE_VISUALIZER_THEME]?.let {
            runCatching { VisualizerTheme.valueOf(it) }.getOrNull()
        } ?: VisualizerTheme.VINYL_TURNTABLE_3D,
        activeEqPresetId = prefs[Keys.ACTIVE_EQ_PRESET_ID] ?: "dolby_atmos_cinema",
        activeEqPresetName = prefs[Keys.ACTIVE_EQ_PRESET_NAME] ?: "Dolby Atmos Cinema",
        eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
        eqBandsDb = parseBands(prefs[Keys.EQ_BANDS_CSV]),
        bassBoost = (prefs[Keys.BASS_BOOST] ?: 0).coerceIn(0, 1000),
        virtualizer3D = (prefs[Keys.VIRTUALIZER_3D] ?: 0).coerceIn(0, 1000),
        spatialWidth = (prefs[Keys.SPATIAL_WIDTH] ?: 0.75f).coerceIn(0f, 1f),
        spatialAzimuthDeg = (prefs[Keys.SPATIAL_AZIMUTH_DEG] ?: 0f).coerceIn(-180f, 180f),
        spatialElevationDeg = (prefs[Keys.SPATIAL_ELEVATION_DEG] ?: 20f).coerceIn(0f, 90f),
        reverbMode = prefs[Keys.REVERB_MODE]?.let {
            runCatching { ReverbRoomMode.valueOf(it) }.getOrNull()
        } ?: ReverbRoomMode.NONE,
        spatialAudioEnabled = prefs[Keys.SPATIAL_AUDIO_ENABLED] ?: true,
        dolbyAtmosEnabled = prefs[Keys.DOLBY_ATMOS_ENABLED] ?: true,
        voiceClarityEnabled = prefs[Keys.VOICE_CLARITY_ENABLED] ?: false,
        speakerChannelsEnabled = parseSpeakerMask(prefs[Keys.SPEAKER_CHANNELS_MASK]),
        orbit8dEnabled = prefs[Keys.ORBIT_8D_ENABLED] ?: false,
        orbit8dSpeedDegPerSec = (prefs[Keys.ORBIT_8D_SPEED] ?: 45f).coerceIn(15f, 150f),
        decoderMode = prefs[Keys.DECODER_MODE]?.let {
            runCatching { DecoderMode.valueOf(it) }.getOrNull()
        } ?: DecoderMode.HW_PLUS,
        audioDecoderMode = prefs[Keys.AUDIO_DECODER_MODE]?.let {
            runCatching { DecoderMode.valueOf(it) }.getOrNull()
        } ?: DecoderMode.HW_PLUS,
        repeatMode = prefs[Keys.REPEAT_MODE]?.let {
            runCatching { RepeatModeOption.valueOf(it) }.getOrNull()
        } ?: RepeatModeOption.LOOP_ALL,
        subtitlesEnabled = prefs[Keys.SUBTITLES_ENABLED] ?: true,
        showScreenshotButton = prefs[Keys.SHOW_SCREENSHOT_BTN] ?: true,
        autoRotateEnabled = prefs[Keys.AUTO_ROTATE_ENABLED] ?: true,
        showTimeBatteryOverlay = prefs[Keys.SHOW_TIME_BATTERY] ?: true,
        timeBatteryPosition = prefs[Keys.TIME_BATTERY_POSITION]?.let {
            runCatching { StatusOverlayPosition.valueOf(it) }.getOrNull()
        } ?: StatusOverlayPosition.TOP,
        subtitleFontSizeSp = (prefs[Keys.SUBTITLE_FONT_SIZE_SP] ?: 18f).coerceIn(12f, 40f),
        subtitleColor = prefs[Keys.SUBTITLE_COLOR]?.let {
            runCatching { SubtitleColorPreset.valueOf(it) }.getOrNull()
        } ?: SubtitleColorPreset.WHITE,
        subtitleBackgroundEnabled = prefs[Keys.SUBTITLE_BG_ENABLED] ?: true,
        savedBrightnessPercent = (prefs[Keys.SAVED_BRIGHTNESS_PERCENT] ?: 65).coerceIn(1, 100),
        quickPlayXFraction = (prefs[Keys.QUICK_PLAY_X_FRACTION] ?: 1f).coerceIn(0f, 1f),
        quickPlayYFraction = (prefs[Keys.QUICK_PLAY_Y_FRACTION] ?: 1f).coerceIn(0f, 1f)
    )

    val preferencesFlow: Flow<PlayerPreferences> = dataStore.data.map(::readPreferences)

    suspend fun update(transform: (PlayerPreferences) -> PlayerPreferences) {
        withContext(NonCancellable) {
            dataStore.edit { prefs ->
                val next = transform(readPreferences(prefs))
                prefs[Keys.REMEMBER_SPEED] = next.rememberSpeed
                prefs[Keys.DEFAULT_SPEED] = next.defaultSpeed
                prefs[Keys.LONG_PRESS_SPEED_UP] = next.longPressSpeedUp
                prefs[Keys.LONG_PRESS_MULTIPLIER] = next.longPressSpeedMultiplier
                prefs[Keys.LONG_PRESS_VIBRATION] = next.longPressVibration
                prefs[Keys.REMEMBER_RATIO] = next.rememberRatio
                prefs[Keys.DEFAULT_RATIO] = next.defaultRatio.name
                prefs[Keys.TAP_RATIO_DIRECT] = next.tapRatioDirectSwitch
                prefs[Keys.VISUAL_APPLY_ALL] = next.visualEnhancerApplyToAll
                prefs[Keys.ACTIVE_VISUAL_PRESET] = next.activeVisualPreset.name
                prefs[Keys.ENHANCER_AI_UPSCALE] = next.enhancerAiUpscale.coerceIn(0f, 1f)
                prefs[Keys.ENHANCER_SHARPNESS] = next.enhancerSharpness.coerceIn(0f, 1f)
                prefs[Keys.ENHANCER_NOISE_REDUCTION] = next.enhancerNoiseReduction.coerceIn(0f, 1f)
                prefs[Keys.ENHANCER_HDR_BOOST] = next.enhancerHdrBoost.coerceIn(0f, 1f)
                prefs[Keys.ENHANCER_MEMC_LEVEL] = next.enhancerMemcLevel.coerceIn(0f, 1f)
                prefs[Keys.ENHANCER_CONTRAST] = next.enhancerContrast.coerceIn(0.6f, 1.6f)
                prefs[Keys.ENHANCER_SATURATION] = next.enhancerSaturation.coerceIn(0f, 1.8f)
                prefs[Keys.ENHANCER_BRIGHTNESS_SHIFT] = next.enhancerBrightnessShift.coerceIn(-40f, 40f)
                prefs[Keys.ACTIVE_VISUALIZER_THEME] = next.activeVisualizerTheme.name
                prefs[Keys.ACTIVE_EQ_PRESET_ID] = next.activeEqPresetId
                prefs[Keys.ACTIVE_EQ_PRESET_NAME] = next.activeEqPresetName
                prefs[Keys.EQ_ENABLED] = next.eqEnabled
                prefs[Keys.EQ_BANDS_CSV] = next.eqBandsDb.take(16).joinToString(",")
                prefs[Keys.BASS_BOOST] = next.bassBoost.coerceIn(0, 1000)
                prefs[Keys.VIRTUALIZER_3D] = next.virtualizer3D.coerceIn(0, 1000)
                prefs[Keys.SPATIAL_WIDTH] = next.spatialWidth.coerceIn(0f, 1f)
                prefs[Keys.SPATIAL_AZIMUTH_DEG] = next.spatialAzimuthDeg.coerceIn(-180f, 180f)
                prefs[Keys.SPATIAL_ELEVATION_DEG] = next.spatialElevationDeg.coerceIn(0f, 90f)
                prefs[Keys.REVERB_MODE] = next.reverbMode.name
                prefs[Keys.SPATIAL_AUDIO_ENABLED] = next.spatialAudioEnabled
                prefs[Keys.DOLBY_ATMOS_ENABLED] = next.dolbyAtmosEnabled
                prefs[Keys.VOICE_CLARITY_ENABLED] = next.voiceClarityEnabled
                prefs[Keys.SPEAKER_CHANNELS_MASK] = next.speakerChannelsEnabled.take(8)
                    .joinToString("") { if (it) "1" else "0" }
                    .padEnd(8, '1')
                prefs[Keys.ORBIT_8D_ENABLED] = next.orbit8dEnabled
                prefs[Keys.ORBIT_8D_SPEED] = next.orbit8dSpeedDegPerSec.coerceIn(15f, 150f)
                prefs[Keys.DECODER_MODE] = next.decoderMode.name
                prefs[Keys.AUDIO_DECODER_MODE] = next.audioDecoderMode.name
                prefs[Keys.REPEAT_MODE] = next.repeatMode.name
                prefs[Keys.SUBTITLES_ENABLED] = next.subtitlesEnabled
                prefs[Keys.SHOW_SCREENSHOT_BTN] = next.showScreenshotButton
                prefs[Keys.AUTO_ROTATE_ENABLED] = next.autoRotateEnabled
                prefs[Keys.SHOW_TIME_BATTERY] = next.showTimeBatteryOverlay
                prefs[Keys.TIME_BATTERY_POSITION] = next.timeBatteryPosition.name
                prefs[Keys.SUBTITLE_FONT_SIZE_SP] = next.subtitleFontSizeSp.coerceIn(12f, 40f)
                prefs[Keys.SUBTITLE_COLOR] = next.subtitleColor.name
                prefs[Keys.SUBTITLE_BG_ENABLED] = next.subtitleBackgroundEnabled
                prefs[Keys.SAVED_BRIGHTNESS_PERCENT] = next.savedBrightnessPercent.coerceIn(1, 100)
                prefs[Keys.QUICK_PLAY_X_FRACTION] = next.quickPlayXFraction.coerceIn(0f, 1f)
                prefs[Keys.QUICK_PLAY_Y_FRACTION] = next.quickPlayYFraction.coerceIn(0f, 1f)
            }
        }
    }
}
