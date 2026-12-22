package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AspectRatioMode
import com.example.data.model.DecoderMode
import com.example.data.model.PlayerPreferences
import com.example.data.model.StatusOverlayPosition
import com.example.data.model.SubtitleColorPreset
import com.example.data.model.VisualEnhancerPreset
import com.example.data.model.VisualizerTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "aura3d_prefs")

class PreferencesRepository(private val context: Context) {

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
        val SPATIAL_AUDIO_ENABLED = booleanPreferencesKey("spatial_audio_enabled")
        val DOLBY_ATMOS_ENABLED = booleanPreferencesKey("dolby_atmos_enabled")
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val SHOW_SCREENSHOT_BTN = booleanPreferencesKey("show_screenshot_btn")
        val AUTO_ROTATE_ENABLED = booleanPreferencesKey("auto_rotate_enabled")
        val SHOW_TIME_BATTERY = booleanPreferencesKey("show_time_battery")
        val TIME_BATTERY_POSITION = stringPreferencesKey("time_battery_position")
        val SUBTITLE_FONT_SIZE_SP = floatPreferencesKey("subtitle_font_size_sp")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color")
        val SUBTITLE_BG_ENABLED = booleanPreferencesKey("subtitle_bg_enabled")
        val STORAGE_TREE_URIS = stringSetPreferencesKey("storage_tree_uris")
    }

    val storageFolderUrisFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.STORAGE_TREE_URIS] ?: emptySet()
    }

    suspend fun addStorageFolderUri(uriString: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.STORAGE_TREE_URIS] ?: emptySet()
            prefs[Keys.STORAGE_TREE_URIS] = current + uriString
        }
    }

    suspend fun removeStorageFolderUri(uriString: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.STORAGE_TREE_URIS] ?: emptySet()
            prefs[Keys.STORAGE_TREE_URIS] = current - uriString
        }
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.dataStore.data.map { prefs ->
        PlayerPreferences(
            rememberSpeed = prefs[Keys.REMEMBER_SPEED] ?: false,
            defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            longPressSpeedUp = prefs[Keys.LONG_PRESS_SPEED_UP] ?: true,
            longPressSpeedMultiplier = prefs[Keys.LONG_PRESS_MULTIPLIER] ?: 4.0f,
            longPressVibration = prefs[Keys.LONG_PRESS_VIBRATION] ?: true,
            rememberRatio = prefs[Keys.REMEMBER_RATIO] ?: false,
            defaultRatio = prefs[Keys.DEFAULT_RATIO]?.let {
                runCatching { AspectRatioMode.valueOf(it) }.getOrNull()
            } ?: AspectRatioMode.FIT,
            tapRatioDirectSwitch = prefs[Keys.TAP_RATIO_DIRECT] ?: false,
            visualEnhancerApplyToAll = prefs[Keys.VISUAL_APPLY_ALL] ?: true,
            activeVisualPreset = prefs[Keys.ACTIVE_VISUAL_PRESET]?.let {
                runCatching { VisualEnhancerPreset.valueOf(it) }.getOrNull()
            } ?: VisualEnhancerPreset.ORIGINAL,
            activeVisualizerTheme = prefs[Keys.ACTIVE_VISUALIZER_THEME]?.let {
                runCatching { VisualizerTheme.valueOf(it) }.getOrNull()
            } ?: VisualizerTheme.VINYL_TURNTABLE_3D,
            activeEqPresetId = prefs[Keys.ACTIVE_EQ_PRESET_ID] ?: "dolby_atmos_cinema",
            spatialAudioEnabled = prefs[Keys.SPATIAL_AUDIO_ENABLED] ?: true,
            dolbyAtmosEnabled = prefs[Keys.DOLBY_ATMOS_ENABLED] ?: true,
            decoderMode = prefs[Keys.DECODER_MODE]?.let {
                runCatching { DecoderMode.valueOf(it) }.getOrNull()
            } ?: DecoderMode.HARDWARE,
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
            subtitleBackgroundEnabled = prefs[Keys.SUBTITLE_BG_ENABLED] ?: true
        )
    }

    suspend fun update(transform: (PlayerPreferences) -> PlayerPreferences) {
        context.dataStore.edit { prefs ->
            val current = PlayerPreferences(
                rememberSpeed = prefs[Keys.REMEMBER_SPEED] ?: false,
                defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
                longPressSpeedUp = prefs[Keys.LONG_PRESS_SPEED_UP] ?: true,
                longPressSpeedMultiplier = prefs[Keys.LONG_PRESS_MULTIPLIER] ?: 4.0f,
                longPressVibration = prefs[Keys.LONG_PRESS_VIBRATION] ?: true,
                rememberRatio = prefs[Keys.REMEMBER_RATIO] ?: false,
                defaultRatio = prefs[Keys.DEFAULT_RATIO]?.let {
                    runCatching { AspectRatioMode.valueOf(it) }.getOrNull()
                } ?: AspectRatioMode.FIT,
                tapRatioDirectSwitch = prefs[Keys.TAP_RATIO_DIRECT] ?: false,
                visualEnhancerApplyToAll = prefs[Keys.VISUAL_APPLY_ALL] ?: true,
                activeVisualPreset = prefs[Keys.ACTIVE_VISUAL_PRESET]?.let {
                    runCatching { VisualEnhancerPreset.valueOf(it) }.getOrNull()
                } ?: VisualEnhancerPreset.ORIGINAL,
                activeVisualizerTheme = prefs[Keys.ACTIVE_VISUALIZER_THEME]?.let {
                    runCatching { VisualizerTheme.valueOf(it) }.getOrNull()
                } ?: VisualizerTheme.VINYL_TURNTABLE_3D,
                activeEqPresetId = prefs[Keys.ACTIVE_EQ_PRESET_ID] ?: "dolby_atmos_cinema",
                spatialAudioEnabled = prefs[Keys.SPATIAL_AUDIO_ENABLED] ?: true,
                dolbyAtmosEnabled = prefs[Keys.DOLBY_ATMOS_ENABLED] ?: true,
                decoderMode = prefs[Keys.DECODER_MODE]?.let {
                    runCatching { DecoderMode.valueOf(it) }.getOrNull()
                } ?: DecoderMode.HARDWARE,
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
                subtitleBackgroundEnabled = prefs[Keys.SUBTITLE_BG_ENABLED] ?: true
            )
            val next = transform(current)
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
            prefs[Keys.ACTIVE_VISUALIZER_THEME] = next.activeVisualizerTheme.name
            prefs[Keys.ACTIVE_EQ_PRESET_ID] = next.activeEqPresetId
            prefs[Keys.SPATIAL_AUDIO_ENABLED] = next.spatialAudioEnabled
            prefs[Keys.DOLBY_ATMOS_ENABLED] = next.dolbyAtmosEnabled
            prefs[Keys.DECODER_MODE] = next.decoderMode.name
            prefs[Keys.SHOW_SCREENSHOT_BTN] = next.showScreenshotButton
            prefs[Keys.AUTO_ROTATE_ENABLED] = next.autoRotateEnabled
            prefs[Keys.SHOW_TIME_BATTERY] = next.showTimeBatteryOverlay
            prefs[Keys.TIME_BATTERY_POSITION] = next.timeBatteryPosition.name
            prefs[Keys.SUBTITLE_FONT_SIZE_SP] = next.subtitleFontSizeSp.coerceIn(12f, 40f)
            prefs[Keys.SUBTITLE_COLOR] = next.subtitleColor.name
            prefs[Keys.SUBTITLE_BG_ENABLED] = next.subtitleBackgroundEnabled
        }
    }
}
