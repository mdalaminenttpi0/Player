package com.example.ui

import android.app.Application
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.Aura3DApplication
import com.example.audio.AudioSpectrumSnapshot
import com.example.audio.SpatialAudioState
import com.example.data.model.AspectRatioMode
import com.example.data.model.BookmarkEntry
import com.example.data.model.DecoderMode
import com.example.data.model.EqPreset
import com.example.data.model.MediaEntry
import com.example.data.model.MediaType
import com.example.data.model.PlayerPreferences
import com.example.data.model.RepeatModeOption
import com.example.data.model.ReverbRoomMode
import com.example.data.model.VisualEnhancerPreset
import com.example.data.model.VisualizerTheme
import com.example.media.AuraPlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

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
    BOOKMARKS,
    EQUALIZER_3D
}

data class TrackOptionUi(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val subLabel: String,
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
    val activeDrawer: PlayerDrawerRoute = PlayerDrawerRoute.NONE,
    val brightnessPercent: Int = 65,
    val volumeBoostPercent: Int = 100,
    val customContrast: Float = 1.0f,
    val customSaturation: Float = 1.0f,
    val customBrightnessShift: Float = 0f,
    val subtitlesEnabled: Boolean = true,
    val currentCues: List<String> = emptyList(),
    val audioTracks: List<TrackOptionUi> = emptyList(),
    val subtitleTracks: List<TrackOptionUi> = emptyList(),
    val abRepeatStartMs: Long? = null,
    val abRepeatEndMs: Long? = null,
    val sleepTimerRemainingSec: Int? = null,
    val isLongPressBoosting: Boolean = false,
    val statusMessage: String? = null
)

@UnstableApi
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as Aura3DApplication
    private val mediaRepository = app.mediaRepository
    private val preferencesRepository = app.preferencesRepository
    val spatialAudioEngine = app.spatialAudioEngine

    val spectrumFlow: StateFlow<AudioSpectrumSnapshot> = app.spectrumAnalyzerProcessor.spectrumFlow
    val spatialAudioState: StateFlow<SpatialAudioState> = spatialAudioEngine.state

    val libraryFlow: StateFlow<List<MediaEntry>> = mediaRepository.mediaLibraryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val eqPresetsFlow: StateFlow<List<EqPreset>> = mediaRepository.allEqPresetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferencesFlow: StateFlow<PlayerPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerPreferences())

    val grantedFoldersFlow: StateFlow<Set<String>> = preferencesRepository.storageFolderUrisFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _isScanningStorage = MutableStateFlow(false)
    val isScanningStorageFlow: StateFlow<Boolean> = _isScanningStorage.asStateFlow()

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val bookmarksFlow: StateFlow<List<BookmarkEntry>> = _uiState
        .flatMapLatest { state ->
            val mediaId = state.currentMedia?.id
            if (mediaId != null) mediaRepository.observeBookmarks(mediaId) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _playerFlow = MutableStateFlow<Player?>(null)
    val playerFlow: StateFlow<Player?> = _playerFlow.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var sleepTimerJob: Job? = null
    private var enrichMetadataJob: Job? = null
    private var preBoostSpeed: Float = 1.0f
    private var pendingPlayRequest: Pair<MediaEntry, Boolean>? = null

    init {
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

    private fun connectMediaController() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(app, ComponentName(app, AuraPlaybackService::class.java))
        val future = MediaController.Builder(app, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    _playerFlow.value = controller
                    attachPlayerListeners(controller)
                    pendingPlayRequest?.let { (entry, forceAudio) ->
                        pendingPlayRequest = null
                        playMedia(entry, forceAudio)
                    }
                }
            },
            ContextCompat.getMainExecutor(app)
        )
    }

    private fun attachPlayerListeners(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _uiState.value = _uiState.value.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = player.duration.coerceAtLeast(0L)
                )
                if (playbackState == Player.STATE_READY) {
                    refreshTracksAndMetadata(player)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val id = mediaItem?.mediaId
                val entry = libraryFlow.value.firstOrNull { it.id == id }
                if (entry != null) {
                    _uiState.value = _uiState.value.copy(
                        currentMedia = entry,
                        isAudioOnlyMode = entry.mediaType == MediaType.AUDIO,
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
        })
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
                            val res = if (format.height >= 2160) "4K UHD (${format.width}×${format.height})"
                            else if (format.height > 0) "${format.width}×${format.height}" else "Adaptive"
                            val fps = if (format.frameRate > 0) " • ${format.frameRate.toInt()}fps" else ""
                            val codec = format.sampleMimeType?.substringAfter('/')?.uppercase() ?: "H.264"
                            videoCodecSummary = "$codec • $res$fps"
                        }
                    }
                    C.TRACK_TYPE_AUDIO -> {
                        val lang = format.language?.uppercase() ?: "UND"
                        val ch = when (format.channelCount) {
                            8 -> "7.1 Atmos"
                            6 -> "5.1 Surround"
                            2 -> "2.0 Stereo"
                            1 -> "1.0 Mono"
                            else -> if (format.channelCount > 0) "${format.channelCount}ch" else "Audio"
                        }
                        val codec = when (format.sampleMimeType) {
                            MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Atmos (E-AC3 JOC)"
                            MimeTypes.AUDIO_E_AC3 -> "Dolby Digital Plus"
                            MimeTypes.AUDIO_AC3 -> "Dolby Digital"
                            MimeTypes.AUDIO_AAC -> "AAC"
                            MimeTypes.AUDIO_OPUS -> "Opus"
                            MimeTypes.AUDIO_FLAC -> "FLAC"
                            else -> format.sampleMimeType?.substringAfter('/')?.uppercase() ?: "PCM"
                        }
                        val label = format.label ?: "$lang Audio Track ${audioList.size + 1}"
                        val sub = "$codec • $ch" + if (format.sampleRate > 0) " • ${format.sampleRate / 1000}kHz" else ""
                        if (selected) audioCodecSummary = sub
                        audioList.add(
                            TrackOptionUi(
                                id = "a_${groupIdx}_$i",
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = label,
                                subLabel = sub,
                                isSelected = selected,
                                isSupported = supported
                            )
                        )
                    }
                    C.TRACK_TYPE_TEXT -> {
                        val lang = format.language?.uppercase() ?: "CC"
                        val label = format.label ?: "Subtitle ($lang)"
                        subList.add(
                            TrackOptionUi(
                                id = "s_${groupIdx}_$i",
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = label,
                                subLabel = format.sampleMimeType ?: "Text",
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

    fun playMedia(entry: MediaEntry, forceAudioMode: Boolean = false) {
        val player = _playerFlow.value
        val prefs = preferencesFlow.value
        val queue = libraryFlow.value.ifEmpty { listOf(entry) }
        val startIndex = queue.indexOfFirst { it.id == entry.id }.coerceAtLeast(0)

        _uiState.value = _uiState.value.copy(
            currentMedia = entry,
            isAudioOnlyMode = forceAudioMode || entry.mediaType == MediaType.AUDIO,
            activeAspectRatio = if (prefs.rememberRatio) prefs.defaultRatio else AspectRatioMode.FIT,
            activeDrawer = PlayerDrawerRoute.NONE,
            abRepeatStartMs = null,
            abRepeatEndMs = null
        )

        if (player != null) {
            val mediaItems = queue.map { buildMediaItem(it) }
            player.setMediaItems(mediaItems, startIndex, entry.lastPositionMs)
            val speed = if (prefs.rememberSpeed) prefs.defaultSpeed else 1.0f
            player.setPlaybackSpeed(speed)
            applyRepeatModeToPlayer(player, _uiState.value.repeatMode)
            player.prepare()
            player.play()
        } else {
            pendingPlayRequest = entry to forceAudioMode
            connectMediaController()
        }
    }

    private fun buildMediaItem(entry: MediaEntry): MediaItem {
        val artwork = entry.thumbnailUri?.let { Uri.parse(it) }
            ?: Uri.parse("android.resource://${app.packageName}/${com.example.R.drawable.ic_aura_emblem_1797837308343}")
        val builder = MediaItem.Builder()
            .setMediaId(entry.id)
            .setUri(entry.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(entry.title)
                    .setDisplayTitle(entry.title)
                    .setArtist("${entry.artistOrChannel} • ${entry.resolutionLabel}")
                    .setSubtitle(entry.audioCodecLabel)
                    .setArtworkUri(artwork)
                    .setMediaType(
                        if (entry.mediaType == MediaType.AUDIO) MediaMetadata.MEDIA_TYPE_MUSIC
                        else MediaMetadata.MEDIA_TYPE_VIDEO
                    )
                    .build()
            )
        entry.mimeType?.let { builder.setMimeType(it) }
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
        val player = _playerFlow.value ?: return
        if (player.isPlaying) player.pause() else player.play()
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
        if (preferencesFlow.value.rememberSpeed) {
            viewModelScope.launch {
                preferencesRepository.update { it.copy(defaultSpeed = clamped) }
            }
        }
    }

    fun startLongPressBoost() {
        val prefs = preferencesFlow.value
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

    fun openDrawer(route: PlayerDrawerRoute) {
        _uiState.value = _uiState.value.copy(activeDrawer = route)
    }

    fun closeDrawer() {
        _uiState.value = _uiState.value.copy(activeDrawer = PlayerDrawerRoute.NONE)
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        _uiState.value = _uiState.value.copy(activeAspectRatio = mode)
        if (preferencesFlow.value.rememberRatio) {
            viewModelScope.launch {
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
        _uiState.value = _uiState.value.copy(brightnessPercent = percent.coerceIn(1, 100))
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

    fun selectAudioTrack(option: TrackOptionUi) {
        val player = _playerFlow.value ?: return
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun selectSubtitleTrack(option: TrackOptionUi?) {
        val player = _playerFlow.value ?: return
        if (option == null) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            _uiState.value = _uiState.value.copy(subtitlesEnabled = false)
        } else {
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
                .build()
            _uiState.value = _uiState.value.copy(subtitlesEnabled = true)
        }
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        val player = _playerFlow.value ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .build()
        _uiState.value = _uiState.value.copy(subtitlesEnabled = enabled)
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

    fun addBookmarkAtCurrentPosition(customLabel: String = "") {
        val media = _uiState.value.currentMedia ?: return
        val pos = _playerFlow.value?.currentPosition ?: 0L
        val label = customLabel.ifBlank { "Scene @ ${formatTime(pos)}" }
        viewModelScope.launch {
            mediaRepository.addBookmark(media.id, pos, label)
            showToast("Bookmark saved at ${formatTime(pos)}")
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { mediaRepository.deleteBookmark(id) }
    }

    fun setVisualEnhancerPreset(preset: VisualEnhancerPreset) {
        _uiState.value = _uiState.value.copy(
            customContrast = preset.contrast,
            customSaturation = preset.saturation,
            customBrightnessShift = preset.brightness
        )
        viewModelScope.launch {
            preferencesRepository.update { it.copy(activeVisualPreset = preset) }
        }
    }

    fun setCustomColorTuning(contrast: Float, saturation: Float, brightnessShift: Float) {
        _uiState.value = _uiState.value.copy(
            customContrast = contrast.coerceIn(0.6f, 1.6f),
            customSaturation = saturation.coerceIn(0f, 1.8f),
            customBrightnessShift = brightnessShift.coerceIn(-40f, 40f)
        )
    }

    fun setVisualizerTheme(theme: VisualizerTheme) {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(activeVisualizerTheme = theme) }
        }
    }

    fun updatePreferences(transform: (PlayerPreferences) -> PlayerPreferences) {
        viewModelScope.launch { preferencesRepository.update(transform) }
    }

    fun applyEqPreset(preset: EqPreset) {
        spatialAudioEngine.applyPreset(preset)
        viewModelScope.launch {
            preferencesRepository.update {
                it.copy(
                    activeEqPresetId = preset.id,
                    dolbyAtmosEnabled = preset.dolbyAtmosEnabled
                )
            }
        }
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
        viewModelScope.launch {
            mediaRepository.saveCustomEqPreset(preset)
            spatialAudioEngine.applyPreset(preset)
            showToast("Saved '${preset.name}' preset")
        }
    }

    fun deleteCustomEqPreset(id: String) {
        viewModelScope.launch { mediaRepository.deleteCustomEqPreset(id) }
    }

    fun addLocalMedia(uri: Uri, forcedType: MediaType? = null, autoPlay: Boolean = true) {
        viewModelScope.launch {
            val entry = mediaRepository.addLocalUri(uri, forcedType)
            if (autoPlay) playMedia(entry)
        }
    }

    fun addMultipleLocalMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var lastEntry: MediaEntry? = null
            uris.forEach { uri ->
                lastEntry = mediaRepository.addLocalUri(uri, null)
            }
            showToast("Added ${uris.size} media file(s) from device")
            if (uris.size == 1 && lastEntry != null) {
                playMedia(lastEntry!!)
            }
        }
    }

    fun grantStorageFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isScanningStorage.value = true
            preferencesRepository.addStorageFolderUri(treeUri.toString())
            val count = runCatching { mediaRepository.scanSingleTree(treeUri) }.getOrDefault(0)
            _isScanningStorage.value = false
            if (count > 0) {
                triggerBackgroundMetadataEnrichment()
            }
            showToast(
                if (count > 0) "Synced $count video & audio files from storage"
                else "Folder linked (no media files found here)"
            )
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
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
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
