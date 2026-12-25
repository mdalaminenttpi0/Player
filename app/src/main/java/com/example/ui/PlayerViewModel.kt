package com.example.ui

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlaybackException
import com.example.Aura3DApplication
import com.example.audio.AudioSpectrumSnapshot
import com.example.audio.SpatialAudioState
import com.example.data.model.AspectRatioMode
import com.example.data.model.DecoderMode
import com.example.data.model.EqPreset
import com.example.data.model.MediaEntry
import com.example.data.model.MediaType
import com.example.data.model.PlayerPreferences
import com.example.data.model.RepeatModeOption
import com.example.data.model.ReverbRoomMode
import com.example.data.model.VisualEnhancerConfig
import com.example.data.model.VisualEnhancerPreset
import com.example.data.model.VisualizerTheme
import com.example.media.AuraPlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

enum class PlayerDrawerRoute {
    NONE,
    QUEUE,
    MORE_OPTIONS,
    VISUAL_ENHANCER,
    COLOR_TUNER,
    SPEED,
    ADVANCED_SPEED,
    RATIO,
    SUBTITLE,
    AUDIO_TRACK,
    TOOLS_BRIGHTNESS_VOLUME,
    PROPERTIES,
    TIMER,
    AB_REPEAT,
    EQUALIZER_3D
}

data class TrackOptionUi(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val subLabel: String,
    val languageCode: String?,
    val isSelected: Boolean,
    val isSupported: Boolean
)

data class PlayerUiState(
    val currentMedia: MediaEntry? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isMuted: Boolean = false,
    val isAudioOnlyMode: Boolean = false,
    val isControlsLocked: Boolean = false,
    val isControlsVisible: Boolean = true,
    val activeAspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val repeatMode: RepeatModeOption = RepeatModeOption.LOOP_ALL,
    val videoWidth: Int = 1920,
    val videoHeight: Int = 1080,
    val videoCodecInfo: String = "HEVC / H.265 10-bit",
    val audioTrackInfo: String = "Dolby Digital Plus Atmos",
    val activeVideoDecoder: String = "Auto",
    val activeAudioDecoder: String = "Auto",
    val activeDrawer: PlayerDrawerRoute = PlayerDrawerRoute.NONE,
    val brightnessPercent: Int = 65,
    val volumeBoostPercent: Int = 100,
    val customContrast: Float = 1.0f,
    val customSaturation: Float = 1.0f,
    val customBrightnessShift: Float = 0f,
    val enhancerConfig: VisualEnhancerConfig = VisualEnhancerConfig(),
    val splitCompareEnabled: Boolean = false,
    val subtitlesEnabled: Boolean = true,
    val currentCues: List<String> = emptyList(),
    val audioTracks: List<TrackOptionUi> = emptyList(),
    val subtitleTracks: List<TrackOptionUi> = emptyList(),
    val abRepeatStartMs: Long? = null,
    val abRepeatEndMs: Long? = null,
    val sleepTimerRemainingSec: Int? = null,
    val isLongPressBoosting: Boolean = false,
    val statusMessage: String? = null,
    val playbackErrorMessage: String? = null
)

@UnstableApi
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as Aura3DApplication
    private val mediaRepository = app.mediaRepository
    private val preferencesRepository = app.preferencesRepository
    val spatialAudioEngine = app.spatialAudioEngine

    val spectrumFlow: StateFlow<AudioSpectrumSnapshot> = app.spectrumAnalyzerProcessor.spectrumFlow
    val spatialAudioState: StateFlow<SpatialAudioState> = spatialAudioEngine.state
    val live8dAzimuthFlow: StateFlow<Float> = spatialAudioEngine.liveAzimuthFlow ?: MutableStateFlow(0f)
    val activeVideoDecoderFlow: StateFlow<String> = app.activeVideoDecoderFlow.asStateFlow()
    val activeAudioDecoderFlow: StateFlow<String> = app.activeAudioDecoderFlow.asStateFlow()
    val enhancerConfigFlow: StateFlow<VisualEnhancerConfig> = app.visualEnhancerController.configFlow

    val libraryFlow: StateFlow<List<MediaEntry>> = mediaRepository.mediaLibraryFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val eqPresetsFlow: StateFlow<List<EqPreset>> = mediaRepository.allEqPresetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferencesFlow: StateFlow<PlayerPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerPreferences())

    val grantedFoldersFlow: StateFlow<Set<String>> = preferencesRepository.storageFolderUrisFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _isScanningStorage = MutableStateFlow(false)
    val isScanningStorageFlow: StateFlow<Boolean> = _isScanningStorage.asStateFlow()

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _playerFlow = MutableStateFlow<Player?>(null)
    val playerFlow: StateFlow<Player?> = _playerFlow.asStateFlow()

    private var attachedPlayer: Player? = null
    private var attachedListener: Player.Listener? = null
    private var sleepTimerJob: Job? = null
    private var enrichMetadataJob: Job? = null
    private var preBoostSpeed: Float = 1.0f
    private var autoSwFallbackMediaKey: String? = null
    private var autoSwFallbackBothKey: String? = null
    private var lastPlaybackErrorWasDecoder: Boolean = false
    @Volatile
    private var lastLoadedPrefs: PlayerPreferences? = null

    init {
        viewModelScope.launch {
            app.playerEngine.exoPlayerFlow.collectLatest { enginePlayer ->
                if (enginePlayer != null && enginePlayer !== attachedPlayer) {
                    bindDirectPlayer(enginePlayer)
                }
            }
        }
        viewModelScope.launch {
            var isFirstEmission = true
            preferencesRepository.preferencesFlow.collect { prefs ->
                val prev = lastLoadedPrefs
                lastLoadedPrefs = prefs
                if (isFirstEmission) {
                    isFirstEmission = false
                    val initialCfg = prefs.toVisualEnhancerConfig()
                    app.visualEnhancerController.updateConfig(initialCfg)
                    if (!app.spatialAudioEngine.hasUserEdits) {
                        val currentAudio = app.spatialAudioEngine.state.value
                        app.spatialAudioEngine.restoreState(
                            currentAudio.copy(
                                activePresetId = prefs.activeEqPresetId,
                                activePresetName = prefs.activeEqPresetName,
                                eqEnabled = prefs.eqEnabled,
                                bandsDb = prefs.eqBandsDb,
                                bassBoost = prefs.bassBoost,
                                virtualizer3D = prefs.virtualizer3D,
                                spatialWidth = prefs.spatialWidth,
                                spatialAzimuthDeg = prefs.spatialAzimuthDeg,
                                spatialElevationDeg = prefs.spatialElevationDeg,
                                reverbMode = prefs.reverbMode,
                                dolbyAtmosEnabled = prefs.dolbyAtmosEnabled,
                                voiceClarityEnabled = prefs.voiceClarityEnabled,
                                speakerChannelsEnabled = prefs.speakerChannelsEnabled,
                                orbit8dEnabled = prefs.orbit8dEnabled,
                                orbit8dSpeedDegPerSec = prefs.orbit8dSpeedDegPerSec
                            )
                        )
                    }
                    _uiState.value = _uiState.value.copy(
                        brightnessPercent = prefs.savedBrightnessPercent,
                        playbackSpeed = prefs.defaultSpeed,
                        activeAspectRatio = prefs.defaultRatio,
                        repeatMode = prefs.repeatMode,
                        subtitlesEnabled = prefs.subtitlesEnabled,
                        enhancerConfig = initialCfg,
                        customContrast = initialCfg.contrast,
                        customSaturation = initialCfg.saturation,
                        customBrightnessShift = initialCfg.brightnessShift
                    )
                    _playerFlow.value?.let { player ->
                        player.setPlaybackSpeed(prefs.defaultSpeed)
                        applyRepeatModeToPlayer(player, prefs.repeatMode)
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !prefs.subtitlesEnabled)
                            .build()
                    }
                } else if (prev != null) {
                    if (prefs.defaultRatio != prev.defaultRatio) {
                        _uiState.value = _uiState.value.copy(activeAspectRatio = prefs.defaultRatio)
                    }
                    if (prefs.defaultSpeed != prev.defaultSpeed) {
                        _playerFlow.value?.setPlaybackSpeed(prefs.defaultSpeed)
                        _uiState.value = _uiState.value.copy(playbackSpeed = prefs.defaultSpeed)
                    }
                    if (prefs.repeatMode != prev.repeatMode) {
                        _playerFlow.value?.let { applyRepeatModeToPlayer(it, prefs.repeatMode) }
                        _uiState.value = _uiState.value.copy(repeatMode = prefs.repeatMode)
                    }
                    if (prefs.subtitlesEnabled != prev.subtitlesEnabled) {
                        _playerFlow.value?.let { p ->
                            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !prefs.subtitlesEnabled)
                                .build()
                        }
                        _uiState.value = _uiState.value.copy(subtitlesEnabled = prefs.subtitlesEnabled)
                    }
                    if (prefs.savedBrightnessPercent != prev.savedBrightnessPercent) {
                        _uiState.value = _uiState.value.copy(brightnessPercent = prefs.savedBrightnessPercent)
                    }
                }
            }
        }
        viewModelScope.launch {
            mediaRepository.ensureSeeded()
            val folders = preferencesRepository.storageFolderUrisFlow.first()
            if (folders.isNotEmpty()) {
                _isScanningStorage.value = true
                runCatching { mediaRepository.scanStorageTrees(folders) }
                _isScanningStorage.value = false
                triggerBackgroundMetadataEnrichment()
            }
        }
        viewModelScope.launch {
            app.activeVideoDecoderFlow.collect { dec ->
                _uiState.value = _uiState.value.copy(activeVideoDecoder = dec)
            }
        }
        viewModelScope.launch {
            app.activeAudioDecoderFlow.collect { dec ->
                _uiState.value = _uiState.value.copy(activeAudioDecoder = dec)
            }
        }
        startPositionTicker()
        syncSystemVolumeInitial()
    }

    private fun triggerBackgroundMetadataEnrichment() {
        enrichMetadataJob?.cancel()
        enrichMetadataJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching { mediaRepository.enrichPendingLocalMetadata() }
        }
    }

    private fun syncSystemVolumeInitial() {
        val am = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val pct = ((curVol.toFloat() / maxVol) * 100f).toInt().coerceIn(0, 100)
        _uiState.value = _uiState.value.copy(volumeBoostPercent = pct)
    }

    private fun ensurePlaybackServiceStarted() {
        runCatching {
            app.startService(Intent(app, AuraPlaybackService::class.java))
        }
    }

    private fun bindDirectPlayer(player: Player) {
        if (attachedPlayer === player) return
        attachedListener?.let { oldListener ->
            runCatching { attachedPlayer?.removeListener(oldListener) }
        }
        attachedPlayer = player
        _playerFlow.value = player
        attachPlayerListeners(player)
    }

    private fun attachPlayerListeners(player: Player) {
        _uiState.value = _uiState.value.copy(
            isPlaying = player.isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            durationMs = player.duration.coerceAtLeast(0L)
        )
        refreshTracksAndMetadata(player)
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    lastPlaybackErrorWasDecoder = false
                }
                _uiState.value = _uiState.value.copy(
                    isPlaying = isPlaying,
                    playbackErrorMessage = if (isPlaying) null else _uiState.value.playbackErrorMessage
                )
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    lastPlaybackErrorWasDecoder = false
                }
                _uiState.value = _uiState.value.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = player.duration.coerceAtLeast(0L),
                    playbackErrorMessage = if (playbackState == Player.STATE_READY) null else _uiState.value.playbackErrorMessage
                )
                if (playbackState == Player.STATE_READY) {
                    refreshTracksAndMetadata(player)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val id = mediaItem?.mediaId
                if (id != null && id != autoSwFallbackMediaKey) {
                    autoSwFallbackMediaKey = null
                    autoSwFallbackBothKey = null
                    lastPlaybackErrorWasDecoder = false
                }
                val entry = libraryFlow.value.firstOrNull { it.id == id }
                if (entry != null) {
                    val keepAudioMode = reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED &&
                        _uiState.value.isAudioOnlyMode
                    _uiState.value = _uiState.value.copy(
                        currentMedia = entry,
                        isAudioOnlyMode = keepAudioMode || entry.mediaType == MediaType.AUDIO,
                        currentPositionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.coerceAtLeast(0L),
                        currentCues = emptyList(),
                        abRepeatStartMs = null,
                        abRepeatEndMs = null
                    )
                }
            }

            override fun onCues(cueGroup: CueGroup) {
                val cueTexts = cueGroup.cues
                    .mapNotNull { it.text?.toString()?.trim() }
                    .filter { it.isNotEmpty() }
                _uiState.value = _uiState.value.copy(currentCues = cueTexts)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    _uiState.value = _uiState.value.copy(
                        videoWidth = videoSize.width,
                        videoHeight = videoSize.height
                    )
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTracksAndMetadata(player, tracks)
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                _uiState.value = _uiState.value.copy(playbackSpeed = playbackParameters.speed)
            }

            override fun onPlayerError(error: PlaybackException) {
                _uiState.value = _uiState.value.copy(isBuffering = false, isPlaying = false)
                val cfg = _uiState.value.enhancerConfig
                if ((error.errorCode == PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSING_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSOR_INIT_FAILED) &&
                    (cfg.hasMemc || cfg.hasSpatialEnhancement)
                ) {
                    applyVisualEnhancerConfig(VisualEnhancerConfig(), persist = false)
                    player.prepare()
                    player.play()
                    showToast("Bypassed GPU video effect for device compatibility")
                    return
                }

                val isDecoderErr = isDecoderOrRendererError(error)
                lastPlaybackErrorWasDecoder = isDecoderErr
                if (isDecoderErr) {
                    val activeVideo = app.playerEngine.activeVideoMode
                    val activeAudio = app.playerEngine.activeAudioMode
                    val audioOnlyErr = isAudioRendererError(error)
                    val targetVideo = if (audioOnlyErr) activeVideo else DecoderMode.SOFTWARE
                    val targetAudio = if (audioOnlyErr) DecoderMode.SOFTWARE else activeAudio
                    val currentMediaKey = _uiState.value.currentMedia?.id
                        ?: player.currentMediaItem?.mediaId
                        ?: "__active__"

                    if ((targetVideo != activeVideo || targetAudio != activeAudio) &&
                        autoSwFallbackMediaKey != currentMediaKey
                    ) {
                        autoSwFallbackMediaKey = currentMediaKey
                        setDecoders(targetVideo, targetAudio, forcePlay = true, persist = false)
                        showToast("Switched to SW Decoder for stream compatibility")
                        return
                    }
                    if ((activeVideo != DecoderMode.SOFTWARE || activeAudio != DecoderMode.SOFTWARE) &&
                        autoSwFallbackBothKey != currentMediaKey
                    ) {
                        autoSwFallbackBothKey = currentMediaKey
                        setDecoders(DecoderMode.SOFTWARE, DecoderMode.SOFTWARE, forcePlay = true, persist = false)
                        showToast("Switched to SW Decoder for stream compatibility")
                        return
                    }
                }

                var cause: Throwable? = error.cause
                var httpCode: Int? = null
                while (cause != null) {
                    if (cause is HttpDataSource.InvalidResponseCodeException) {
                        httpCode = cause.responseCode
                        break
                    }
                    cause = cause.cause
                }
                val message = when {
                    httpCode != null -> "Stream rejected request (HTTP $httpCode). Try Retry or Next track."
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "Network unavailable or timed out. Check connection and Retry."
                    else -> error.localizedMessage ?: "Playback error (${error.errorCodeName})"
                }
                _uiState.value = _uiState.value.copy(playbackErrorMessage = message)
                showToast(message)
            }
        }
        attachedListener = listener
        player.addListener(listener)
    }

    private fun refreshTracksAndMetadata(player: Player, tracks: Tracks = player.currentTracks) {
        val audioList = mutableListOf<TrackOptionUi>()
        val subList = mutableListOf<TrackOptionUi>()
        var videoCodecSummary = _uiState.value.videoCodecInfo
        var audioCodecSummary = _uiState.value.audioTrackInfo

        tracks.groups.forEachIndexed { groupIdx, group ->
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val selected = group.isTrackSelected(i)
                val supported = group.isTrackSupported(i)
                when (group.type) {
                    C.TRACK_TYPE_VIDEO -> {
                        if (selected) {
                            val maxDim = maxOf(format.width, format.height)
                            val res = when {
                                maxDim >= 7680 || format.height >= 4320 -> "8K UHD (${format.width}×${format.height})"
                                maxDim >= 3840 || format.height >= 2160 -> "4K UHD (${format.width}×${format.height})"
                                format.height > 0 -> "${format.width}×${format.height}"
                                else -> "Adaptive"
                            }
                            val fps = if (format.frameRate > 0) " • ${format.frameRate.toInt()}fps" else ""
                            val codec = format.sampleMimeType?.substringAfter('/')?.uppercase() ?: "H.264"
                            videoCodecSummary = "$codec • $res$fps"
                        }
                    }
                    C.TRACK_TYPE_AUDIO -> {
                        val rawLang = format.language?.takeIf { it.isNotBlank() && it != "und" }
                        val displayLang = rawLang?.let { code ->
                            runCatching {
                                Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH)
                                    .takeIf { it.isNotBlank() && !it.equals("und", true) }
                            }.getOrNull() ?: code.uppercase()
                        }
                        val ch = when (format.channelCount) {
                            8 -> "7.1 Surround"
                            6 -> "5.1 Surround"
                            2 -> "2.0 Stereo"
                            1 -> "1.0 Mono"
                            else -> if (format.channelCount > 0) "${format.channelCount}ch" else "Audio"
                        }
                        val codec = when (format.sampleMimeType) {
                            MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Atmos (E-AC3 JOC)"
                            MimeTypes.AUDIO_E_AC3 -> "Dolby Digital Plus (E-AC3)"
                            MimeTypes.AUDIO_AC3 -> "Dolby Digital (AC3)"
                            MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, "audio/vnd.dts.hd;profile=uhd" -> "DTS Surround"
                            MimeTypes.AUDIO_TRUEHD -> "Dolby TrueHD"
                            MimeTypes.AUDIO_AAC -> "AAC"
                            MimeTypes.AUDIO_OPUS -> "Opus"
                            MimeTypes.AUDIO_FLAC -> "FLAC"
                            MimeTypes.AUDIO_VORBIS -> "Vorbis"
                            MimeTypes.AUDIO_ALAC -> "ALAC"
                            MimeTypes.AUDIO_MPEG -> "MP3"
                            else -> format.sampleMimeType?.substringAfter('/')?.uppercase() ?: "PCM"
                        }
                        val trackNum = audioList.size + 1
                        val customLabel = format.label?.trim()?.takeIf { it.isNotBlank() }
                        val label = when {
                            customLabel != null && displayLang != null &&
                                !customLabel.contains(displayLang, ignoreCase = true) ->
                                "$displayLang • $customLabel"
                            customLabel != null -> customLabel
                            displayLang != null -> "$displayLang (Track $trackNum)"
                            else -> "Audio Track $trackNum"
                        }
                        val compatTag = if (!supported) " • Needs SW Decoder" else ""
                        val sub = "$codec • $ch" +
                            (if (format.sampleRate > 0) " • ${format.sampleRate / 1000}kHz" else "") +
                            compatTag
                        if (selected) audioCodecSummary = sub
                        audioList.add(
                            TrackOptionUi(
                                id = "a_${groupIdx}_$i",
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = label,
                                subLabel = sub,
                                languageCode = rawLang,
                                isSelected = selected,
                                isSupported = supported
                            )
                        )
                    }
                    C.TRACK_TYPE_TEXT -> {
                        val rawLang = format.language?.takeIf { it.isNotBlank() && it != "und" }
                        val lang = rawLang?.uppercase() ?: "CC"
                        val label = format.label ?: "Subtitle ($lang)"
                        subList.add(
                            TrackOptionUi(
                                id = "s_${groupIdx}_$i",
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = label,
                                subLabel = format.sampleMimeType ?: "Text",
                                languageCode = rawLang,
                                isSelected = selected,
                                isSupported = supported
                            )
                        )
                    }
                }
            }
        }
        _uiState.value = _uiState.value.copy(
            audioTracks = audioList,
            subtitleTracks = subList,
            videoCodecInfo = videoCodecSummary,
            audioTrackInfo = audioCodecSummary
        )
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            var tickCounter = 0
            while (true) {
                val player = _playerFlow.value
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(0L)
                    val buf = player.bufferedPosition.coerceAtLeast(0L)
                    val current = _uiState.value
                    _uiState.value = current.copy(
                        currentPositionMs = pos,
                        durationMs = dur,
                        bufferedPositionMs = buf
                    )

                    // AB Repeat Loop Enforcement
                    val a = current.abRepeatStartMs
                    val b = current.abRepeatEndMs
                    if (a != null && b != null && b > a && pos >= b) {
                        player.seekTo(a)
                    }

                    // Persist resume position every ~3 seconds
                    tickCounter++
                    if (tickCounter % 12 == 0 && player.isPlaying) {
                        current.currentMedia?.id?.let { mediaId ->
                            mediaRepository.updateResumePosition(mediaId, pos)
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    fun playMedia(
        entry: MediaEntry,
        forceAudioMode: Boolean = false,
        preserveUiControls: Boolean = false
    ) {
        autoSwFallbackMediaKey = null
        autoSwFallbackBothKey = null
        lastPlaybackErrorWasDecoder = false
        val activePlayer = app.playerEngine.ensurePlayer()
        bindDirectPlayer(activePlayer)
        ensurePlaybackServiceStarted()

        val prefs = lastLoadedPrefs ?: preferencesFlow.value
        val sameTypeAndBucket = libraryFlow.value.filter { item ->
            item.mediaType == entry.mediaType &&
                item.sourceType == entry.sourceType &&
                item.artistOrChannel == entry.artistOrChannel
        }.ifEmpty {
            libraryFlow.value.filter { it.mediaType == entry.mediaType }
        }.ifEmpty {
            listOf(entry)
        }

        val rawIdx = sameTypeAndBucket.indexOfFirst { it.id == entry.id }
        val baseQueue = if (rawIdx >= 0) sameTypeAndBucket else listOf(entry) + sameTypeAndBucket
        val targetIdx = baseQueue.indexOfFirst { it.id == entry.id }.coerceAtLeast(0)

        val maxWindow = 40
        val queue = if (baseQueue.size > maxWindow) {
            val half = maxWindow / 2
            val start = (targetIdx - half).coerceIn(0, (baseQueue.size - maxWindow).coerceAtLeast(0))
            val end = (start + maxWindow).coerceAtMost(baseQueue.size)
            baseQueue.subList(start, end)
        } else {
            baseQueue
        }
        val startIndex = queue.indexOfFirst { it.id == entry.id }.coerceAtLeast(0)

        if (!preserveUiControls) {
            _uiState.value = _uiState.value.copy(
                currentMedia = entry,
                isAudioOnlyMode = forceAudioMode || entry.mediaType == MediaType.AUDIO,
                activeAspectRatio = prefs.defaultRatio,
                repeatMode = prefs.repeatMode,
                subtitlesEnabled = prefs.subtitlesEnabled,
                activeDrawer = PlayerDrawerRoute.NONE,
                abRepeatStartMs = null,
                abRepeatEndMs = null
            )
        }

        val mediaItems = queue.map { buildMediaItem(it) }
        val startPosMs = if (entry.lastPositionMs > 0L &&
            (entry.durationMs <= 0L || entry.lastPositionMs < entry.durationMs - 2_000L)
        ) {
            entry.lastPositionMs
        } else {
            0L
        }
        activePlayer.setMediaItems(mediaItems, startIndex, startPosMs)
        val speed = if (preserveUiControls) {
            _uiState.value.playbackSpeed
        } else {
            prefs.defaultSpeed
        }
        activePlayer.setPlaybackSpeed(speed)
        applyRepeatModeToPlayer(activePlayer, _uiState.value.repeatMode)
        activePlayer.trackSelectionParameters = activePlayer.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !_uiState.value.subtitlesEnabled)
            .build()
        activePlayer.playWhenReady = true
        activePlayer.prepare()
        activePlayer.play()
        _uiState.value = _uiState.value.copy(
            isBuffering = activePlayer.playbackState == Player.STATE_BUFFERING,
            playbackErrorMessage = null
        )
    }

    fun retryPlayback() {
        val player = _playerFlow.value
        val current = _uiState.value.currentMedia
        val wasDecoderError = lastPlaybackErrorWasDecoder
        autoSwFallbackMediaKey = null
        autoSwFallbackBothKey = null
        lastPlaybackErrorWasDecoder = false
        _uiState.value = _uiState.value.copy(playbackErrorMessage = null, isBuffering = true)
        if (player == null || player.mediaItemCount == 0) {
            if (current != null) {
                playMedia(current, forceAudioMode = _uiState.value.isAudioOnlyMode, preserveUiControls = true)
            }
            return
        }
        ensurePlaybackServiceStarted()
        if (wasDecoderError && (app.playerEngine.activeVideoMode != DecoderMode.SOFTWARE ||
                app.playerEngine.activeAudioMode != DecoderMode.SOFTWARE)
        ) {
            setDecoders(DecoderMode.SOFTWARE, DecoderMode.SOFTWARE, forcePlay = true, persist = false)
            return
        }
        player.playWhenReady = true
        player.prepare()
        player.play()
    }

    private fun buildMediaItem(entry: MediaEntry): MediaItem {
        val builder = MediaItem.Builder()
            .setMediaId(entry.id)
            .setUri(entry.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(entry.title)
                    .setDisplayTitle(entry.title)
                    .setArtist("${entry.artistOrChannel} • ${entry.resolutionLabel}")
                    .setSubtitle(entry.audioCodecLabel)
                    .apply {
                        entry.thumbnailUri?.let { setArtworkUri(Uri.parse(it)) }
                    }
                    .setMediaType(
                        if (entry.mediaType == MediaType.AUDIO) MediaMetadata.MEDIA_TYPE_MUSIC
                        else MediaMetadata.MEDIA_TYPE_VIDEO
                    )
                    .build()
            )

        // Only attach explicit adaptive manifest MIME types so progressive local/remote
        // containers are sniffed cleanly by DefaultExtractorsFactory (never wildcard video/*).
        val cleanMime = entry.mimeType?.trim()
        if (cleanMime != null && (
                cleanMime.equals(MimeTypes.APPLICATION_M3U8, ignoreCase = true) ||
                    cleanMime.equals(MimeTypes.APPLICATION_MPD, ignoreCase = true) ||
                    cleanMime.equals(MimeTypes.APPLICATION_SS, ignoreCase = true)
                )
        ) {
            builder.setMimeType(cleanMime)
        }

        entry.subtitleUri?.let { subUri ->
            val subMime = when {
                subUri.endsWith(".vtt", true) -> MimeTypes.TEXT_VTT
                subUri.endsWith(".ass", true) || subUri.endsWith(".ssa", true) -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUri))
                .setMimeType(subMime)
                .setLanguage("en")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        return builder.build()
    }

    fun togglePlayPause() {
        val current = _uiState.value.currentMedia
        val player = _playerFlow.value ?: app.playerEngine.ensurePlayer().also {
            bindDirectPlayer(it)
        }
        if (player.mediaItemCount == 0 && current != null) {
            playMedia(current, forceAudioMode = _uiState.value.isAudioOnlyMode, preserveUiControls = true)
            return
        }
        _uiState.value = _uiState.value.copy(playbackErrorMessage = null)
        when {
            player.isPlaying -> player.pause()
            player.playbackState == Player.STATE_ENDED -> {
                ensurePlaybackServiceStarted()
                player.seekTo(0L)
                player.play()
            }
            player.playbackState == Player.STATE_IDLE -> {
                ensurePlaybackServiceStarted()
                player.prepare()
                player.play()
            }
            else -> {
                ensurePlaybackServiceStarted()
                player.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val player = _playerFlow.value ?: return
        val clamped = positionMs.coerceIn(0L, player.duration.coerceAtLeast(0L))
        player.seekTo(clamped)
        _uiState.value = _uiState.value.copy(currentPositionMs = clamped)
    }

    fun seekBy(deltaMs: Long) {
        val player = _playerFlow.value ?: return
        seekTo(player.currentPosition + deltaMs)
    }

    fun previousTrack() {
        val player = _playerFlow.value ?: return
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() else player.seekTo(0L)
    }

    fun nextTrack() {
        val player = _playerFlow.value ?: return
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
    }

    fun toggleMute() {
        val player = _playerFlow.value ?: return
        val nextMute = !_uiState.value.isMuted
        player.volume = if (nextMute) 0f else 1f
        _uiState.value = _uiState.value.copy(isMuted = nextMute)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 8.0f)
        _playerFlow.value?.setPlaybackSpeed(clamped)
        _uiState.value = _uiState.value.copy(playbackSpeed = clamped)
        if ((lastLoadedPrefs ?: preferencesFlow.value).rememberSpeed) {
            app.appScope.launch {
                preferencesRepository.update { it.copy(defaultSpeed = clamped) }
            }
        }
    }

    fun startLongPressBoost() {
        val prefs = lastLoadedPrefs ?: preferencesFlow.value
        if (!prefs.longPressSpeedUp || _uiState.value.isLongPressBoosting) return
        preBoostSpeed = _uiState.value.playbackSpeed
        _playerFlow.value?.setPlaybackSpeed(prefs.longPressSpeedMultiplier)
        _uiState.value = _uiState.value.copy(
            isLongPressBoosting = true,
            playbackSpeed = prefs.longPressSpeedMultiplier
        )
    }

    fun endLongPressBoost() {
        if (!_uiState.value.isLongPressBoosting) return
        _playerFlow.value?.setPlaybackSpeed(preBoostSpeed)
        _uiState.value = _uiState.value.copy(
            isLongPressBoosting = false,
            playbackSpeed = preBoostSpeed
        )
    }

    fun setAudioOnlyMode(audioOnly: Boolean) {
        _uiState.value = _uiState.value.copy(isAudioOnlyMode = audioOnly, activeDrawer = PlayerDrawerRoute.NONE)
    }

    fun setControlsLocked(locked: Boolean) {
        _uiState.value = _uiState.value.copy(isControlsLocked = locked, activeDrawer = PlayerDrawerRoute.NONE)
    }

    fun setControlsVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(isControlsVisible = visible)
    }

    fun handleVideoSurfaceTap() {
        val current = _uiState.value
        if (current.activeDrawer != PlayerDrawerRoute.NONE) {
            _uiState.value = current.copy(activeDrawer = PlayerDrawerRoute.NONE)
        } else {
            _uiState.value = current.copy(isControlsVisible = !current.isControlsVisible)
        }
    }

    fun openDrawer(route: PlayerDrawerRoute) {
        _uiState.value = _uiState.value.copy(activeDrawer = route)
    }

    fun closeDrawer() {
        _uiState.value = _uiState.value.copy(activeDrawer = PlayerDrawerRoute.NONE)
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        _uiState.value = _uiState.value.copy(activeAspectRatio = mode)
        if ((lastLoadedPrefs ?: preferencesFlow.value).rememberRatio) {
            app.appScope.launch {
                preferencesRepository.update { it.copy(defaultRatio = mode) }
            }
        }
    }

    fun cycleAspectRatio() {
        val all = AspectRatioMode.entries
        val idx = all.indexOf(_uiState.value.activeAspectRatio)
        setAspectRatio(all[(idx + 1) % all.size])
    }

    fun setRepeatMode(option: RepeatModeOption) {
        _uiState.value = _uiState.value.copy(repeatMode = option)
        _playerFlow.value?.let { applyRepeatModeToPlayer(it, option) }
        app.appScope.launch {
            preferencesRepository.update { it.copy(repeatMode = option) }
        }
    }

    private fun applyRepeatModeToPlayer(player: Player, option: RepeatModeOption) {
        when (option) {
            RepeatModeOption.SEQUENTIAL -> {
                player.shuffleModeEnabled = false
                player.repeatMode = Player.REPEAT_MODE_OFF
            }
            RepeatModeOption.REPEAT_ONE -> {
                player.shuffleModeEnabled = false
                player.repeatMode = Player.REPEAT_MODE_ONE
            }
            RepeatModeOption.SHUFFLE -> {
                player.shuffleModeEnabled = true
                player.repeatMode = Player.REPEAT_MODE_ALL
            }
            RepeatModeOption.LOOP_ALL -> {
                player.shuffleModeEnabled = false
                player.repeatMode = Player.REPEAT_MODE_ALL
            }
            RepeatModeOption.NO_LOOP -> {
                player.shuffleModeEnabled = false
                player.repeatMode = Player.REPEAT_MODE_OFF
            }
        }
    }

    fun setBrightnessPercent(percent: Int) {
        val clamped = percent.coerceIn(1, 100)
        val changed = _uiState.value.brightnessPercent != clamped
        _uiState.value = _uiState.value.copy(brightnessPercent = clamped)
        if (changed) {
            app.appScope.launch {
                preferencesRepository.update { it.copy(savedBrightnessPercent = clamped) }
            }
        }
    }

    fun setVolumeBoostPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 250)
        _uiState.value = _uiState.value.copy(volumeBoostPercent = clamped)
        spatialAudioEngine.setVolumeBoostPercent(clamped)

        // Update system music stream for 0..100 range
        val am = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetSys = ((clamped.coerceAtMost(100) / 100f) * maxVol).toInt().coerceIn(0, maxVol)
        try {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, targetSys, 0)
        } catch (_: SecurityException) {
        }
    }

    fun setDecoders(
        videoMode: DecoderMode,
        audioMode: DecoderMode,
        forcePlay: Boolean = false,
        persist: Boolean = true
    ) {
        _uiState.value = _uiState.value.copy(playbackErrorMessage = null)
        if (persist) {
            app.appScope.launch {
                preferencesRepository.update {
                    it.copy(decoderMode = videoMode, audioDecoderMode = audioMode)
                }
            }
        }
        app.playerEngine.rebuildDecoders(videoMode, audioMode, forcePlay = forcePlay)
        showToast("Video: ${videoMode.shortTag} • Audio: ${audioMode.shortTag}")
    }

    fun selectAudioTrack(option: TrackOptionUi) {
        val player = _playerFlow.value ?: return
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return

        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex)))
            .setPreferredAudioLanguage(option.languageCode)

        player.trackSelectionParameters = builder.build()

        // Mark immediate UI feedback while ExoPlayer completes track transition
        _uiState.value = _uiState.value.copy(
            audioTracks = _uiState.value.audioTracks.map { track ->
                track.copy(isSelected = track.id == option.id)
            },
            audioTrackInfo = option.subLabel
        )

        val activePrefs = lastLoadedPrefs ?: preferencesFlow.value
        if (!option.isSupported && activePrefs.audioDecoderMode != DecoderMode.SOFTWARE) {
            setDecoders(activePrefs.decoderMode, DecoderMode.SOFTWARE)
            showToast("Audio: ${option.label} (SW Decoder activated)")
        } else {
            showToast("Audio: ${option.label}")
        }
    }

    fun selectSubtitleTrack(option: TrackOptionUi?) {
        val player = _playerFlow.value
        if (option == null) {
            player?.let { p ->
                p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            }
            _uiState.value = _uiState.value.copy(subtitlesEnabled = false)
            app.appScope.launch {
                preferencesRepository.update { it.copy(subtitlesEnabled = false) }
            }
        } else {
            val group = player?.currentTracks?.groups?.getOrNull(option.groupIndex)
            if (group != null) {
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .addOverride(TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex)))
                    .build()
            }
            _uiState.value = _uiState.value.copy(subtitlesEnabled = true)
            app.appScope.launch {
                preferencesRepository.update { it.copy(subtitlesEnabled = true) }
            }
        }
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        _playerFlow.value?.let { player ->
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
                .build()
        }
        _uiState.value = _uiState.value.copy(subtitlesEnabled = enabled)
        app.appScope.launch {
            preferencesRepository.update { it.copy(subtitlesEnabled = enabled) }
        }
    }

    fun attachExternalSubtitle(uri: Uri) {
        val current = _uiState.value.currentMedia ?: return
        val pos = _playerFlow.value?.currentPosition ?: current.lastPositionMs
        viewModelScope.launch {
            mediaRepository.attachSubtitle(current.id, uri.toString())
            val updated = current.copy(subtitleUri = uri.toString(), lastPositionMs = pos)
            playMedia(updated, forceAudioMode = _uiState.value.isAudioOnlyMode)
            showToast("Subtitle attached")
        }
    }

    fun setAbPointA() {
        val pos = _playerFlow.value?.currentPosition ?: return
        _uiState.value = _uiState.value.copy(abRepeatStartMs = pos, abRepeatEndMs = null)
    }

    fun setAbPointB() {
        val pos = _playerFlow.value?.currentPosition ?: return
        val a = _uiState.value.abRepeatStartMs ?: 0L
        if (pos > a + 500L) {
            _uiState.value = _uiState.value.copy(abRepeatEndMs = pos)
        } else {
            showToast("Point B must be after Point A")
        }
    }

    fun clearAbRepeat() {
        _uiState.value = _uiState.value.copy(abRepeatStartMs = null, abRepeatEndMs = null)
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _uiState.value = _uiState.value.copy(sleepTimerRemainingSec = null)
            return
        }
        sleepTimerJob = viewModelScope.launch {
            var remaining = minutes * 60
            while (remaining > 0) {
                _uiState.value = _uiState.value.copy(sleepTimerRemainingSec = remaining)
                delay(1000L)
                remaining--
            }
            _uiState.value = _uiState.value.copy(sleepTimerRemainingSec = null)
            _playerFlow.value?.pause()
            showToast("Sleep timer finished")
        }
    }

    fun setVisualEnhancerPreset(preset: VisualEnhancerPreset, forcePersist: Boolean = false) {
        val config = VisualEnhancerConfig(
            preset = preset,
            aiUpscale = preset.aiUpscale,
            sharpness = preset.sharpness,
            noiseReduction = preset.noiseReduction,
            hdrBoost = preset.hdrBoost,
            memcLevel = preset.memcLevel,
            contrast = preset.contrast,
            saturation = preset.saturation,
            brightnessShift = preset.brightness,
            warmth = preset.warmth,
            tintCyan = preset.tintCyan
        )
        applyVisualEnhancerConfig(
            config,
            persist = forcePersist || (lastLoadedPrefs ?: preferencesFlow.value).visualEnhancerApplyToAll
        )
        showToast("Enhancer: ${preset.label}")
    }

    fun setCustomColorTuning(contrast: Float, saturation: Float, brightnessShift: Float) {
        val current = _uiState.value.enhancerConfig
        applyVisualEnhancerConfig(
            current.copy(
                contrast = contrast.coerceIn(0.6f, 1.6f),
                saturation = saturation.coerceIn(0f, 1.8f),
                brightnessShift = brightnessShift.coerceIn(-40f, 40f)
            ),
            persist = (lastLoadedPrefs ?: preferencesFlow.value).visualEnhancerApplyToAll
        )
    }

    fun updateEnhancerFeatures(
        aiUpscale: Float = _uiState.value.enhancerConfig.aiUpscale,
        sharpness: Float = _uiState.value.enhancerConfig.sharpness,
        noiseReduction: Float = _uiState.value.enhancerConfig.noiseReduction,
        hdrBoost: Float = _uiState.value.enhancerConfig.hdrBoost,
        memcLevel: Float = _uiState.value.enhancerConfig.memcLevel,
        contrast: Float = _uiState.value.enhancerConfig.contrast,
        saturation: Float = _uiState.value.enhancerConfig.saturation,
        brightnessShift: Float = _uiState.value.enhancerConfig.brightnessShift
    ) {
        val current = _uiState.value.enhancerConfig
        applyVisualEnhancerConfig(
            current.copy(
                aiUpscale = aiUpscale.coerceIn(0f, 1f),
                sharpness = sharpness.coerceIn(0f, 1f),
                noiseReduction = noiseReduction.coerceIn(0f, 1f),
                hdrBoost = hdrBoost.coerceIn(0f, 1f),
                memcLevel = memcLevel.coerceIn(0f, 1f),
                contrast = contrast.coerceIn(0.6f, 1.6f),
                saturation = saturation.coerceIn(0f, 1.8f),
                brightnessShift = brightnessShift.coerceIn(-40f, 40f)
            ),
            persist = (lastLoadedPrefs ?: preferencesFlow.value).visualEnhancerApplyToAll
        )
    }

    fun toggleSplitCompare() {
        _uiState.value = _uiState.value.copy(splitCompareEnabled = !_uiState.value.splitCompareEnabled)
    }

    private fun applyVisualEnhancerConfig(config: VisualEnhancerConfig, persist: Boolean) {
        app.visualEnhancerController.updateConfig(config)
        _uiState.value = _uiState.value.copy(
            enhancerConfig = config,
            customContrast = config.contrast,
            customSaturation = config.saturation,
            customBrightnessShift = config.brightnessShift
        )
        app.playerEngine.syncVisualEffects(config)
        if (persist) {
            app.appScope.launch {
                preferencesRepository.update {
                    it.copy(
                        activeVisualPreset = config.preset,
                        enhancerAiUpscale = config.aiUpscale,
                        enhancerSharpness = config.sharpness,
                        enhancerNoiseReduction = config.noiseReduction,
                        enhancerHdrBoost = config.hdrBoost,
                        enhancerMemcLevel = config.memcLevel,
                        enhancerContrast = config.contrast,
                        enhancerSaturation = config.saturation,
                        enhancerBrightnessShift = config.brightnessShift
                    )
                }
            }
        }
    }

    fun setVisualizerTheme(theme: VisualizerTheme) {
        app.appScope.launch {
            preferencesRepository.update { it.copy(activeVisualizerTheme = theme) }
        }
    }

    fun updatePreferences(transform: (PlayerPreferences) -> PlayerPreferences) {
        app.appScope.launch { preferencesRepository.update(transform) }
    }

    fun saveQuickPlayPosition(xFraction: Float, yFraction: Float) {
        val clampedX = xFraction.coerceIn(0f, 1f)
        val clampedY = yFraction.coerceIn(0f, 1f)
        app.appScope.launch {
            preferencesRepository.update {
                it.copy(quickPlayXFraction = clampedX, quickPlayYFraction = clampedY)
            }
        }
    }

    fun applyEqPreset(preset: EqPreset) {
        spatialAudioEngine.applyPreset(preset)
    }

    fun saveCurrentAsCustomEqPreset(name: String) {
        val st = spatialAudioState.value
        val preset = EqPreset(
            id = "custom_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "My 3D Curve" },
            category = "Custom",
            bandsDb = st.bandsDb,
            bassBoost = st.bassBoost,
            virtualizer3D = st.virtualizer3D,
            spatialWidth = st.spatialWidth,
            spatialAzimuthDeg = st.spatialAzimuthDeg,
            spatialElevationDeg = st.spatialElevationDeg,
            reverbMode = st.reverbMode,
            loudnessGainMb = st.loudnessGainMb,
            dolbyAtmosEnabled = st.dolbyAtmosEnabled,
            isBuiltIn = false
        )
        spatialAudioEngine.applyPreset(preset)
        app.appScope.launch {
            mediaRepository.saveCustomEqPreset(preset)
        }
        showToast("Saved '${preset.name}' preset")
    }

    fun deleteCustomEqPreset(id: String) {
        app.appScope.launch { mediaRepository.deleteCustomEqPreset(id) }
    }

    fun addLocalMedia(uri: Uri, forcedType: MediaType? = null, autoPlay: Boolean = true) {
        viewModelScope.launch {
            if (autoPlay) _uiState.value = _uiState.value.copy(isBuffering = true)
            val entry = withContext(app.appScope.coroutineContext) {
                mediaRepository.addLocalUri(uri, forcedType)
            }
            if (autoPlay) playMedia(entry)
        }
    }

    fun addMultipleLocalMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            if (uris.size == 1) _uiState.value = _uiState.value.copy(isBuffering = true)
            val added = withContext(app.appScope.coroutineContext) {
                uris.mapNotNull { uri -> mediaRepository.addLocalUriIfMedia(uri, null) }
            }
            if (added.isEmpty()) {
                _uiState.value = _uiState.value.copy(isBuffering = false)
                showToast("No supported video or audio files selected")
                return@launch
            }
            showToast("Added ${added.size} media file(s) from device")
            if (added.size == 1) {
                playMedia(added.first())
            }
        }
    }

    fun grantStorageFolder(treeUri: Uri) {
        app.appScope.launch {
            _isScanningStorage.value = true
            preferencesRepository.addStorageFolderUri(treeUri.toString())
            val scanResult = runCatching { mediaRepository.scanSingleTree(treeUri) }
            val count = scanResult.getOrDefault(0)
            _isScanningStorage.value = false
            withContext(Dispatchers.Main) {
                if (count > 0) {
                    triggerBackgroundMetadataEnrichment()
                }
                showToast(
                    if (count > 0) "Synced $count video & audio files from folder"
                    else "Folder linked (use Pick Files for Downloads/root)"
                )
            }
        }
    }

    fun removeStorageFolder(treeUriString: String) {
        app.appScope.launch {
            preferencesRepository.removeStorageFolderUri(treeUriString)
        }
    }

    fun rescanDeviceStorage() {
        viewModelScope.launch {
            val folders = grantedFoldersFlow.value
            if (folders.isEmpty()) {
                showToast("Grant folder access first to scan device storage")
                return@launch
            }
            _isScanningStorage.value = true
            val count = runCatching { mediaRepository.scanStorageTrees(folders) }.getOrDefault(0)
            _isScanningStorage.value = false
            if (count > 0) {
                triggerBackgroundMetadataEnrichment()
            }
            showToast("Scanned device storage: $count files synced")
        }
    }

    fun addCloudStream(
        title: String,
        url: String,
        mediaType: MediaType,
        resolutionLabel: String,
        isDolbyAtmos: Boolean,
        autoPlay: Boolean = true
    ) {
        viewModelScope.launch {
            val entry = mediaRepository.addCloudStream(title, url, mediaType, resolutionLabel, isDolbyAtmos)
            if (autoPlay) playMedia(entry)
        }
    }

    fun toggleFavorite(entry: MediaEntry) {
        viewModelScope.launch {
            mediaRepository.toggleFavorite(entry.id, entry.isFavorite)
            if (_uiState.value.currentMedia?.id == entry.id) {
                _uiState.value = _uiState.value.copy(
                    currentMedia = entry.copy(isFavorite = !entry.isFavorite)
                )
            }
        }
    }

    fun startOfflineDownload(entry: MediaEntry) {
        mediaRepository.startDownload(entry)
        showToast("Downloading '${entry.title}' for offline playback")
    }

    fun removeOfflineDownload(entry: MediaEntry) {
        mediaRepository.removeDownload(entry.id)
        showToast("Removed offline copy")
    }

    fun removeMediaFromLibrary(entry: MediaEntry) {
        viewModelScope.launch {
            mediaRepository.deleteMedia(entry.id)
            if (_uiState.value.currentMedia?.id == entry.id) {
                _playerFlow.value?.stop()
                _uiState.value = _uiState.value.copy(currentMedia = null)
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val list = libraryFlow.value.toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        viewModelScope.launch {
            mediaRepository.reorderQueue(list.map { it.id })
        }
    }

    fun saveVideoFrameBitmap(bitmap: Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            val filename = "Aura3D_Frame_${System.currentTimeMillis()}.png"
            val saved = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Aura3D")
                    }
                    val uri = app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    uri?.let {
                        app.contentResolver.openOutputStream(it)?.use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                        }
                        true
                    } ?: false
                } else {
                    val dir = File(app.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Aura3D")
                    if (!dir.exists()) dir.mkdirs()
                    FileOutputStream(File(dir, filename)).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                    true
                }
            } catch (_: Exception) {
                false
            }
            withContext(Dispatchers.Main) {
                showToast(if (saved) "Frame saved to Pictures/Aura3D" else "Could not save screenshot")
            }
        }
    }

    fun showToast(msg: String) {
        _uiState.value = _uiState.value.copy(statusMessage = msg)
    }

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }

    override fun onCleared() {
        attachedListener?.let { listener ->
            runCatching { attachedPlayer?.removeListener(listener) }
        }
        attachedListener = null
        attachedPlayer = null
        super.onCleared()
    }

    companion object {
        internal fun isDecoderOrRendererError(error: PlaybackException): Boolean {
            if (error is ExoPlaybackException && error.type == ExoPlaybackException.TYPE_RENDERER) {
                return true
            }
            return when (error.errorCode) {
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
                PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
                PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED,
                PlaybackException.ERROR_CODE_AUDIO_TRACK_OFFLOAD_INIT_FAILED,
                PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSOR_INIT_FAILED,
                PlaybackException.ERROR_CODE_VIDEO_FRAME_PROCESSING_FAILED -> true
                else -> {
                    val text = buildString {
                        append(error.message ?: "")
                        var c = error.cause
                        var depth = 0
                        while (c != null && depth < 5) {
                            append(' ').append(c::class.java.simpleName).append(' ').append(c.message ?: "")
                            c = c.cause
                            depth++
                        }
                    }
                    text.contains("MediaCodec", ignoreCase = true) ||
                        text.contains("Decoder", ignoreCase = true) ||
                        text.contains("AudioTrack", ignoreCase = true) ||
                        text.contains("Renderer error", ignoreCase = true)
                }
            }
        }

        internal fun isAudioRendererError(error: PlaybackException): Boolean {
            if (error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_OFFLOAD_INIT_FAILED
            ) {
                return true
            }
            val exo = error as? ExoPlaybackException
            if (exo != null && exo.type == ExoPlaybackException.TYPE_RENDERER) {
                val rendererName = exo.rendererName ?: ""
                if (rendererName.contains("Audio", ignoreCase = true)) return true
                if (rendererName.contains("Video", ignoreCase = true)) return false
            }
            val msg = error.message ?: ""
            return msg.contains("AudioRenderer", ignoreCase = true) ||
                msg.contains("AudioTrack", ignoreCase = true)
        }
    }
}

fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) {
        "%d:%02d:%02d".format(hrs, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}
