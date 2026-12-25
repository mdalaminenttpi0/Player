package com.example.data.model

import kotlinx.serialization.Serializable

enum class MediaType {
    VIDEO,
    AUDIO
}

enum class MediaSourceType {
    LOCAL,
    CLOUD_STREAM
}

enum class DownloadStatus {
    NONE,
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

enum class AspectRatioMode(val label: String, val ratioValue: Float?) {
    FIT("Fit", null),
    FILL("Fill", null),
    ORIGINAL("Original", null),
    STRETCH("Stretch", null),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_18_9("18:9", 18f / 9f),
    RATIO_19_5_9("19.5:9", 19.5f / 9f),
    RATIO_20_9("20:9", 20f / 9f),
    RATIO_21_9("21:9", 21f / 9f),
    CINEMA_1_85("1.85:1", 1.85f),
    CINEMA_2_21("2.21:1", 2.21f),
    CINEMA_2_35("2.35:1", 2.35f),
    CINEMA_2_39("2.39:1", 2.39f)
}

enum class RepeatModeOption(val label: String) {
    SEQUENTIAL("Sequential"),
    REPEAT_ONE("Repeat One"),
    SHUFFLE("Shuffle"),
    LOOP_ALL("Loop All"),
    NO_LOOP("No Loop")
}

enum class VisualEnhancerPreset(
    val label: String,
    val subtitle: String,
    val contrast: Float,
    val saturation: Float,
    val brightness: Float,
    val warmth: Float,
    val tintCyan: Float,
    val aiUpscale: Float = 0f,
    val sharpness: Float = 0f,
    val noiseReduction: Float = 0f,
    val hdrBoost: Float = 0f,
    val memcLevel: Float = 0f
) {
    ORIGINAL("Original", "Source bypass", 1.0f, 1.0f, 0.0f, 0.0f, 0.0f, 0f, 0f, 0f, 0f, 0f),
    AI_UPSCALE("AI 4K Upscale", "Super-res + Edge AI", 1.12f, 1.10f, 2f, 0f, 2f, 0.85f, 0.60f, 0.35f, 0.30f, 0f),
    HDR("HDR Pro", "Dynamic tone curve", 1.24f, 1.22f, 4f, 4f, 0f, 0.35f, 0.45f, 0.25f, 0.90f, 0f),
    MEMC_SMOOTH("MEMC Motion", "Smooth frame interp", 1.10f, 1.08f, 1f, 0f, 0f, 0.50f, 0.45f, 0.20f, 0.35f, 0.85f),
    ULTRA_CLEAR("Ultra Clear", "Max detail + denoise", 1.24f, 1.20f, 3f, 2f, 4f, 0.75f, 0.90f, 0.60f, 0.40f, 0f),
    CLEAR("Clean Crisp", "Denoise + clarity", 1.12f, 1.08f, 4f, 0f, 3f, 0.45f, 0.50f, 0.75f, 0.20f, 0f),
    DOLBY_VISION_3D("Dolby Vision", "OLED HDR + MEMC", 1.30f, 1.26f, -2f, 5f, 6f, 0.65f, 0.55f, 0.35f, 0.95f, 0.55f),
    CINEMATIC("Cinematic", "Film curve & grain", 1.20f, 0.94f, -3f, 10f, 3f, 0.30f, 0.35f, 0.40f, 0.60f, 0f),
    ARCTIC_BLUE("Arctic Crisp", "Cool tone + sharp", 1.16f, 1.05f, 2f, -10f, 14f, 0.50f, 0.55f, 0.30f, 0.25f, 0f),
    WARM_GLOW("Warm Glow", "Golden HDR + smooth", 1.12f, 1.18f, 4f, 18f, -4f, 0.30f, 0.35f, 0.50f, 0.50f, 0f)
}

data class VisualEnhancerConfig(
    val preset: VisualEnhancerPreset = VisualEnhancerPreset.ORIGINAL,
    val aiUpscale: Float = 0f,
    val sharpness: Float = 0f,
    val noiseReduction: Float = 0f,
    val hdrBoost: Float = 0f,
    val memcLevel: Float = 0f,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val brightnessShift: Float = 0f,
    val warmth: Float = 0f,
    val tintCyan: Float = 0f
) {
    val hasSpatialEnhancement: Boolean
        get() = aiUpscale > 0.01f ||
            sharpness > 0.01f ||
            noiseReduction > 0.01f ||
            hdrBoost > 0.01f ||
            kotlin.math.abs(contrast - 1f) > 0.01f ||
            kotlin.math.abs(saturation - 1f) > 0.01f ||
            kotlin.math.abs(brightnessShift) > 0.5f ||
            kotlin.math.abs(warmth) > 0.5f ||
            kotlin.math.abs(tintCyan) > 0.5f

    val hasMemc: Boolean
        get() = memcLevel > 0.05f

    val isAnyActive: Boolean
        get() = hasSpatialEnhancement || hasMemc
}

enum class VisualizerTheme(val label: String, val tagline: String) {
    ORBITAL_3D("3D Orbital Sphere", "Dolby Atmos spatial node dome"),
    CYBER_BARS_3D("Cyber Neon 3D", "Isometric 16-band spectrum towers"),
    EMERALD_AURORA("Emerald Aurora", "Layered harmonic wave ribbons"),
    VINYL_TURNTABLE_3D("Vinyl 3D Deck", "Spinning studio turntable & groove ring"),
    ATMOS_SOUNDFIELD("Atmos Soundfield", "7.1.4 3D channel energy matrix"),
    COSMIC_PULSE("Cosmic Pulse", "Depth-projected sub-bass starfield")
}

enum class DecoderMode(val label: String, val shortTag: String, val description: String) {
    HARDWARE("HW Decoder", "HW", "Pure hardware MediaCodec GPU acceleration"),
    HW_PLUS("HW+ Decoder", "HW+", "Hardware video + smart codec/audio fallback"),
    SOFTWARE("SW Decoder", "SW", "Software decoder for multi-audio & 10-bit streams")
}

enum class ReverbRoomMode(val label: String, val presetId: Short) {
    NONE("Off", 0),
    SMALL_ROOM("Studio Room", 1),
    MEDIUM_ROOM("Lounge", 2),
    LARGE_ROOM("Cinema", 3),
    MEDIUM_HALL("Atmos Hall", 4),
    LARGE_HALL("IMAX Arena", 5),
    PLATE("Master Plate", 6)
}

enum class StatusOverlayPosition(val label: String) {
    TOP("Top"),
    BOTTOM("Bottom")
}

enum class SubtitleColorPreset(val label: String, val argb: Long) {
    WHITE("White", 0xFFFFFFFF),
    YELLOW("Gold", 0xFFFFD54F),
    CYAN("Cyan", 0xFF38BDF8),
    EMERALD("Emerald", 0xFF34D399),
    PINK("Pink", 0xFFF472B6),
    ORANGE("Orange", 0xFFFB923C)
}

@Serializable
data class MediaEntry(
    val id: String,
    val title: String,
    val uri: String,
    val mediaType: MediaType,
    val sourceType: MediaSourceType,
    val mimeType: String? = null,
    val durationMs: Long = 0L,
    val resolutionLabel: String = "HD",
    val audioCodecLabel: String = "Stereo AAC",
    val isDolbyAtmos: Boolean = false,
    val is4K: Boolean = false,
    val thumbnailUri: String? = null,
    val subtitleUri: String? = null,
    val artistOrChannel: String = "Aura3D Library",
    val isFavorite: Boolean = false,
    val lastPositionMs: Long = 0L,
    val queueOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val downloadStatus: DownloadStatus = DownloadStatus.NONE,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L
)

@Serializable
data class BookmarkEntry(
    val id: Long = 0L,
    val mediaId: String,
    val timestampMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class EqPreset(
    val id: String,
    val name: String,
    val category: String,
    val bandsDb: List<Float>, // Always 16 bands: 31Hz..20kHz (-15f..+15f dB)
    val bassBoost: Int = 0,   // 0..1000
    val virtualizer3D: Int = 0, // 0..1000
    val spatialWidth: Float = 0.7f, // 0f..1f
    val spatialAzimuthDeg: Float = 0f, // -180f..180f
    val spatialElevationDeg: Float = 25f, // 0f..90f
    val reverbMode: ReverbRoomMode = ReverbRoomMode.NONE,
    val loudnessGainMb: Int = 0, // 0..1500 mB
    val dolbyAtmosEnabled: Boolean = true,
    val isBuiltIn: Boolean = true
)

data class PlayerPreferences(
    val rememberSpeed: Boolean = true,
    val defaultSpeed: Float = 1.0f,
    val longPressSpeedUp: Boolean = true,
    val longPressSpeedMultiplier: Float = 4.0f,
    val longPressVibration: Boolean = true,
    val rememberRatio: Boolean = true,
    val defaultRatio: AspectRatioMode = AspectRatioMode.FIT,
    val tapRatioDirectSwitch: Boolean = false,
    val visualEnhancerApplyToAll: Boolean = true,
    val activeVisualPreset: VisualEnhancerPreset = VisualEnhancerPreset.ORIGINAL,
    val enhancerAiUpscale: Float = 0f,
    val enhancerSharpness: Float = 0f,
    val enhancerNoiseReduction: Float = 0f,
    val enhancerHdrBoost: Float = 0f,
    val enhancerMemcLevel: Float = 0f,
    val enhancerContrast: Float = 1.0f,
    val enhancerSaturation: Float = 1.0f,
    val enhancerBrightnessShift: Float = 0f,
    val activeVisualizerTheme: VisualizerTheme = VisualizerTheme.VINYL_TURNTABLE_3D,
    val activeEqPresetId: String = "dolby_atmos_cinema",
    val activeEqPresetName: String = "Dolby Atmos Cinema",
    val eqEnabled: Boolean = true,
    val eqBandsDb: List<Float> = EqPresetsCatalog.builtInPresets.first().bandsDb,
    val bassBoost: Int = 0,
    val virtualizer3D: Int = 0,
    val spatialWidth: Float = 0.75f,
    val spatialAzimuthDeg: Float = 0f,
    val spatialElevationDeg: Float = 20f,
    val reverbMode: ReverbRoomMode = ReverbRoomMode.NONE,
    val spatialAudioEnabled: Boolean = true,
    val dolbyAtmosEnabled: Boolean = true,
    val voiceClarityEnabled: Boolean = false,
    val speakerChannelsEnabled: List<Boolean> = List(8) { true },
    val orbit8dEnabled: Boolean = false,
    val orbit8dSpeedDegPerSec: Float = 45f,
    val decoderMode: DecoderMode = DecoderMode.HW_PLUS,
    val audioDecoderMode: DecoderMode = DecoderMode.HW_PLUS,
    val repeatMode: RepeatModeOption = RepeatModeOption.LOOP_ALL,
    val subtitlesEnabled: Boolean = true,
    val showScreenshotButton: Boolean = true,
    val autoRotateEnabled: Boolean = true,
    val showTimeBatteryOverlay: Boolean = true,
    val timeBatteryPosition: StatusOverlayPosition = StatusOverlayPosition.TOP,
    val subtitleFontSizeSp: Float = 18f,
    val subtitleColor: SubtitleColorPreset = SubtitleColorPreset.WHITE,
    val subtitleBackgroundEnabled: Boolean = true,
    val savedBrightnessPercent: Int = 65,
    val quickPlayXFraction: Float = 1f,
    val quickPlayYFraction: Float = 1f
) {
    fun toVisualEnhancerConfig(): VisualEnhancerConfig = VisualEnhancerConfig(
        preset = activeVisualPreset,
        aiUpscale = enhancerAiUpscale,
        sharpness = enhancerSharpness,
        noiseReduction = enhancerNoiseReduction,
        hdrBoost = enhancerHdrBoost,
        memcLevel = enhancerMemcLevel,
        contrast = enhancerContrast,
        saturation = enhancerSaturation,
        brightnessShift = enhancerBrightnessShift,
        warmth = activeVisualPreset.warmth,
        tintCyan = activeVisualPreset.tintCyan
    )
}
