package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Filter
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioSpectrumSnapshot
import com.example.audio.SpatialAudioState
import com.example.data.model.AspectRatioMode
import com.example.data.model.BookmarkEntry
import com.example.data.model.DecoderMode
import com.example.data.model.EqPreset
import com.example.data.model.MediaEntry
import com.example.data.model.PlayerPreferences
import com.example.data.model.RepeatModeOption
import com.example.data.model.ReverbRoomMode
import com.example.data.model.StatusOverlayPosition
import com.example.data.model.SubtitleColorPreset
import com.example.data.model.VisualEnhancerPreset
import com.example.ui.PlayerDrawerRoute
import com.example.ui.PlayerUiState
import com.example.ui.TrackOptionUi
import com.example.ui.formatTime
import com.example.ui.theme.AtmosGold
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.SpatialCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun PlayerOverlayDrawerHost(
    route: PlayerDrawerRoute,
    uiState: PlayerUiState,
    preferences: PlayerPreferences,
    queue: List<MediaEntry>,
    bookmarks: List<BookmarkEntry>,
    spatialAudioState: SpatialAudioState,
    spectrum: AudioSpectrumSnapshot,
    eqPresets: List<EqPreset>,
    onClose: () -> Unit,
    onNavigateDrawer: (PlayerDrawerRoute) -> Unit,
    onPlayMedia: (MediaEntry) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveFromQueue: (MediaEntry) -> Unit,
    onRepeatModeChange: (RepeatModeOption) -> Unit,
    onSelectAudioTrack: (TrackOptionUi) -> Unit,
    onSelectSubtitleTrack: (TrackOptionUi?) -> Unit,
    onToggleSubtitles: (Boolean) -> Unit,
    onOpenSubtitleFile: () -> Unit,
    onToggleBackgroundAudio: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenAudioOutputPicker: () -> Unit,
    onToggleFavorite: (MediaEntry) -> Unit,
    onAddBookmark: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onSetAbA: () -> Unit,
    onSetAbB: () -> Unit,
    onClearAb: () -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onUpdatePrefs: ((PlayerPreferences) -> PlayerPreferences) -> Unit,
    onAspectRatioChange: (AspectRatioMode) -> Unit,
    onVisualPresetChange: (VisualEnhancerPreset) -> Unit,
    onCustomColorTuning: (Float, Float, Float) -> Unit,
    onEnhancerFeaturesChange: (Float, Float, Float, Float, Float, Float, Float, Float) -> Unit,
    onToggleSplitCompare: () -> Unit,
    onDecoderModesChange: (DecoderMode, DecoderMode) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onVolumeBoostChange: (Int) -> Unit,
    onShareCurrent: () -> Unit,
    onApplyEqPreset: (EqPreset) -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onEqEnabledChange: (Boolean) -> Unit,
    onDolbyAtmosToggle: (Boolean) -> Unit,
    onVoiceClarityToggle: (Boolean) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onSpatialCoordinatesChange: (Float, Float, Float) -> Unit,
    onToggleSpeakerChannel: (Int) -> Unit,
    onResetSpeakers: () -> Unit,
    onReverbChange: (ReverbRoomMode) -> Unit,
    onResetEqFlat: () -> Unit,
    onSaveCustomEqPreset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xEB0A0E13))
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        when (route) {
            PlayerDrawerRoute.QUEUE -> QueueDrawer(
                queue = queue,
                currentMediaId = uiState.currentMedia?.id,
                repeatMode = uiState.repeatMode,
                onBack = onClose,
                onToggleLoopAll = {
                    val next = if (uiState.repeatMode == RepeatModeOption.LOOP_ALL) {
                        RepeatModeOption.SEQUENTIAL
                    } else RepeatModeOption.LOOP_ALL
                    onRepeatModeChange(next)
                },
                onPlayItem = onPlayMedia,
                onMoveItem = onMoveQueueItem,
                onRemoveItem = onRemoveFromQueue
            )
            PlayerDrawerRoute.MORE_OPTIONS -> MoreOptionsDrawer(
                uiState = uiState,
                onBack = onClose,
                onNavigate = onNavigateDrawer,
                onBackgroundPlay = onToggleBackgroundAudio,
                onPopUpPlay = onEnterPip,
                onCast = onOpenAudioOutputPicker,
                onDeleteCurrent = { uiState.currentMedia?.let(onRemoveFromQueue) },
                onAddBookmark = onAddBookmark,
                onToggleFavorite = { uiState.currentMedia?.let(onToggleFavorite) },
                onRepeatModeChange = onRepeatModeChange
            )
            PlayerDrawerRoute.VISUAL_ENHANCER -> VisualEnhancerDrawer(
                activePreset = uiState.enhancerConfig.preset,
                config = uiState.enhancerConfig,
                splitCompareEnabled = uiState.splitCompareEnabled,
                applyToAll = preferences.visualEnhancerApplyToAll,
                onBack = onClose,
                onSelectPreset = onVisualPresetChange,
                onFeaturesChange = onEnhancerFeaturesChange,
                onToggleSplitCompare = onToggleSplitCompare,
                onApplyToAllChange = { checked -> onUpdatePrefs { it.copy(visualEnhancerApplyToAll = checked) } },
                onOpenColorTuner = { onNavigateDrawer(PlayerDrawerRoute.COLOR_TUNER) }
            )
            PlayerDrawerRoute.COLOR_TUNER -> ColorTunerDrawer(
                contrast = uiState.customContrast,
                saturation = uiState.customSaturation,
                brightnessShift = uiState.customBrightnessShift,
                onBack = { onNavigateDrawer(PlayerDrawerRoute.VISUAL_ENHANCER) },
                onTuningChange = onCustomColorTuning
            )
            PlayerDrawerRoute.SPEED -> SpeedDrawer(
                currentSpeed = uiState.playbackSpeed,
                onBack = onClose,
                onSpeedChange = onSpeedChange,
                onOpenAdvanced = { onNavigateDrawer(PlayerDrawerRoute.ADVANCED_SPEED) }
            )
            PlayerDrawerRoute.ADVANCED_SPEED -> AdvancedSpeedDrawer(
                preferences = preferences,
                onBack = { onNavigateDrawer(PlayerDrawerRoute.SPEED) },
                onUpdatePrefs = onUpdatePrefs
            )
            PlayerDrawerRoute.RATIO -> RatioDrawer(
                activeRatio = uiState.activeAspectRatio,
                preferences = preferences,
                onBack = onClose,
                onSelectRatio = onAspectRatioChange,
                onUpdatePrefs = onUpdatePrefs
            )
            PlayerDrawerRoute.SUBTITLE -> SubtitleDrawer(
                enabled = uiState.subtitlesEnabled,
                tracks = uiState.subtitleTracks,
                preferences = preferences,
                onBack = onClose,
                onToggleEnabled = onToggleSubtitles,
                onSelectTrack = onSelectSubtitleTrack,
                onOpenFile = onOpenSubtitleFile,
                onUpdatePrefs = onUpdatePrefs
            )
            PlayerDrawerRoute.AUDIO_TRACK -> AudioTrackDrawer(
                tracks = uiState.audioTracks,
                audioInfo = uiState.audioTrackInfo,
                activeAudioDecoder = uiState.activeAudioDecoder,
                audioDecoderMode = preferences.audioDecoderMode,
                onBack = onClose,
                onSelectTrack = onSelectAudioTrack,
                onAudioDecoderChange = { audioMode ->
                    onDecoderModesChange(preferences.decoderMode, audioMode)
                },
                onOpen3DSound = { onNavigateDrawer(PlayerDrawerRoute.EQUALIZER_3D) }
            )
            PlayerDrawerRoute.TOOLS_BRIGHTNESS_VOLUME -> ToolsBrightnessVolumeDrawer(
                uiState = uiState,
                preferences = preferences,
                onBack = onClose,
                onBrightnessChange = onBrightnessChange,
                onVolumeChange = onVolumeBoostChange,
                onDecoderModesChange = onDecoderModesChange,
                onScreenshotToggle = { show -> onUpdatePrefs { it.copy(showScreenshotButton = show) } },
                onAutoRotateToggle = { enabled -> onUpdatePrefs { it.copy(autoRotateEnabled = enabled) } },
                onUpdatePrefs = onUpdatePrefs,
                onOpenColorTuner = { onNavigateDrawer(PlayerDrawerRoute.COLOR_TUNER) },
                onShare = onShareCurrent,
                onOpenProperties = { onNavigateDrawer(PlayerDrawerRoute.PROPERTIES) }
            )
            PlayerDrawerRoute.PROPERTIES -> PropertiesDrawer(
                uiState = uiState,
                preferences = preferences,
                onBack = { onNavigateDrawer(PlayerDrawerRoute.TOOLS_BRIGHTNESS_VOLUME) }
            )
            PlayerDrawerRoute.TIMER -> TimerDrawer(
                remainingSec = uiState.sleepTimerRemainingSec,
                onBack = onClose,
                onSelectMinutes = onStartSleepTimer
            )
            PlayerDrawerRoute.AB_REPEAT -> AbRepeatDrawer(
                startMs = uiState.abRepeatStartMs,
                endMs = uiState.abRepeatEndMs,
                currentMs = uiState.currentPositionMs,
                onBack = { onNavigateDrawer(PlayerDrawerRoute.MORE_OPTIONS) },
                onSetA = onSetAbA,
                onSetB = onSetAbB,
                onClear = onClearAb
            )
            PlayerDrawerRoute.BOOKMARKS -> BookmarksDrawer(
                bookmarks = bookmarks,
                onBack = { onNavigateDrawer(PlayerDrawerRoute.MORE_OPTIONS) },
                onAddBookmark = onAddBookmark,
                onJump = onSeekTo,
                onDelete = onDeleteBookmark
            )
            PlayerDrawerRoute.EQUALIZER_3D -> Column(modifier = Modifier.fillMaxSize()) {
                DrawerHeader(title = "3D Speakers & 16-Band EQ", onBack = onClose)
                SpatialAudioEqStudioContent(
                    audioState = spatialAudioState,
                    spectrum = spectrum,
                    presets = eqPresets,
                    onApplyPreset = onApplyEqPreset,
                    onBandChange = onEqBandChange,
                    onEqEnabledChange = onEqEnabledChange,
                    onDolbyAtmosToggle = onDolbyAtmosToggle,
                    onVoiceClarityToggle = onVoiceClarityToggle,
                    onBassBoostChange = onBassBoostChange,
                    onVirtualizerChange = onVirtualizerChange,
                    onSpatialCoordinatesChange = onSpatialCoordinatesChange,
                    onToggleSpeakerChannel = onToggleSpeakerChannel,
                    onResetSpeakers = onResetSpeakers,
                    onReverbChange = onReverbChange,
                    onResetFlat = onResetEqFlat,
                    onSaveCustomPreset = onSaveCustomEqPreset,
                    onDone = onClose
                )
            }
            PlayerDrawerRoute.NONE -> Unit
        }
    }
}

@Composable
private fun DrawerHeader(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("drawer_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing()
    }
}

@Composable
private fun QueueDrawer(
    queue: List<MediaEntry>,
    currentMediaId: String?,
    repeatMode: RepeatModeOption,
    onBack: () -> Unit,
    onToggleLoopAll: () -> Unit,
    onPlayItem: (MediaEntry) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (MediaEntry) -> Unit
) {
    DrawerHeader(
        title = "Queue (${queue.size})",
        onBack = onBack,
        trailing = {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleLoopAll)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (repeatMode == RepeatModeOption.LOOP_ALL) "Loop All" else "Sequence",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (repeatMode == RepeatModeOption.LOOP_ALL) EmeraldPrimary else TextSecondary
                )
                Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = null,
                    tint = if (repeatMode == RepeatModeOption.LOOP_ALL) EmeraldPrimary else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(queue, key = { _, item -> item.id }) { index, item ->
            val isCurrent = item.id == currentMediaId
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isCurrent) EmeraldPrimary.copy(alpha = 0.14f) else ObsidianCard.copy(alpha = 0.65f),
                border = if (isCurrent) BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlayItem(item) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = { if (index > 0) onMoveItem(index, index - 1) },
                            enabled = index > 0
                        ) {
                            Icon(
                                Icons.Rounded.ArrowUpward,
                                contentDescription = "Move up",
                                tint = if (index > 0) TextSecondary else TextSecondary.copy(alpha = 0.25f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(width = 56.dp, height = 38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianBlack),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCurrent) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (isCurrent) EmeraldBright else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isCurrent) EmeraldBright else TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.resolutionLabel} • ${formatTime(item.durationMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }

                    IconButton(onClick = { onRemoveItem(item) }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove from queue",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class QuickActionGridItem(
    val label: String,
    val icon: ImageVector,
    val highlighted: Boolean = false,
    val tag: String = "",
    val onClick: () -> Unit
)

@Composable
private fun MoreOptionGridCell(
    action: QuickActionGridItem,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = action.onClick)
            .padding(vertical = 4.dp)
            .let { base -> if (action.tag.isNotEmpty()) base.testTag(action.tag) else base }
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (action.highlighted) EmeraldPrimary else Color.Transparent)
                .border(
                    1.dp,
                    if (action.highlighted) EmeraldBright else GlassBorder,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.label,
                tint = if (action.highlighted) ObsidianBlack else TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = action.label,
            style = MaterialTheme.typography.bodySmall,
            color = if (action.highlighted) EmeraldBright else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MoreOptionsDrawer(
    uiState: PlayerUiState,
    onBack: () -> Unit,
    onNavigate: (PlayerDrawerRoute) -> Unit,
    onBackgroundPlay: () -> Unit,
    onPopUpPlay: () -> Unit,
    onCast: () -> Unit,
    onDeleteCurrent: () -> Unit,
    onAddBookmark: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRepeatModeChange: (RepeatModeOption) -> Unit
) {
    val isFav = uiState.currentMedia?.isFavorite == true
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "Play Options", onBack = onBack)
        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {

        val topGrid = listOf(
            QuickActionGridItem("Audio Track", Icons.Rounded.Audiotrack, tag = "more_option_audio_track") { onNavigate(PlayerDrawerRoute.AUDIO_TRACK) },
            QuickActionGridItem("Subtitle", Icons.Rounded.ClosedCaption, tag = "more_option_subtitle") { onNavigate(PlayerDrawerRoute.SUBTITLE) },
            QuickActionGridItem("Background", Icons.Rounded.Headphones, uiState.isAudioOnlyMode, "more_option_background", onBackgroundPlay),
            QuickActionGridItem("Pop-up Play", Icons.Rounded.PictureInPictureAlt, tag = "more_option_pip", onClick = onPopUpPlay),
            QuickActionGridItem("Audio Output", Icons.Rounded.Cast, tag = "more_option_cast", onClick = onCast),
            QuickActionGridItem("Remove", Icons.Rounded.DeleteOutline, tag = "more_option_remove", onClick = onDeleteCurrent),
            QuickActionGridItem("Bookmarks", Icons.Rounded.Bookmarks, tag = "more_option_bookmarks") { onNavigate(PlayerDrawerRoute.BOOKMARKS) },
            QuickActionGridItem(
                if (isFav) "Favorited" else "Favorites",
                if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                isFav,
                "more_option_favorite",
                onToggleFavorite
            )
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            topGrid.chunked(4).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { action ->
                        MoreOptionGridCell(action = action, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        HorizontalDivider(color = GlassBorder, modifier = Modifier.padding(vertical = 10.dp))
        Text("Play option", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Spacer(Modifier.height(10.dp))

        val playOptions = listOf(
            QuickActionGridItem(
                "AB Repeat",
                Icons.Rounded.AllInclusive,
                uiState.abRepeatStartMs != null,
                "more_option_ab_repeat"
            ) { onNavigate(PlayerDrawerRoute.AB_REPEAT) },
            QuickActionGridItem("16-Band EQ", Icons.Rounded.Equalizer, true, "more_option_16band_eq") {
                onNavigate(PlayerDrawerRoute.EQUALIZER_3D)
            },
            QuickActionGridItem(
                "Timer",
                Icons.Rounded.Timer,
                uiState.sleepTimerRemainingSec != null,
                "more_option_timer"
            ) { onNavigate(PlayerDrawerRoute.TIMER) },
            QuickActionGridItem("Visual Enhancer", Icons.Rounded.HighQuality, tag = "more_option_visual_enhancer") {
                onNavigate(PlayerDrawerRoute.VISUAL_ENHANCER)
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            playOptions.forEach { action ->
                MoreOptionGridCell(action = action, modifier = Modifier.weight(1f))
            }
        }

        HorizontalDivider(color = GlassBorder, modifier = Modifier.padding(vertical = 12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Repeat Mode", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(uiState.repeatMode.label, style = MaterialTheme.typography.labelLarge, color = EmeraldBright)
        }
        Spacer(Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ObsidianCard,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val modes = listOf(
                    RepeatModeOption.SEQUENTIAL to Icons.Rounded.ArrowDownward,
                    RepeatModeOption.REPEAT_ONE to Icons.Rounded.RepeatOne,
                    RepeatModeOption.SHUFFLE to Icons.Rounded.Shuffle,
                    RepeatModeOption.LOOP_ALL to Icons.Rounded.Repeat,
                    RepeatModeOption.NO_LOOP to Icons.Rounded.Close
                )
                modes.forEach { (mode, icon) ->
                    val selected = uiState.repeatMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) EmeraldPrimary else Color.Transparent)
                            .clickable { onRepeatModeChange(mode) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.label,
                            tint = if (selected) ObsidianBlack else TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                onAddBookmark()
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Save Bookmark at ${formatTime(uiState.currentPositionMs)}")
        }
        }
    }
}

@Composable
private fun VisualEnhancerDrawer(
    activePreset: VisualEnhancerPreset,
    config: com.example.data.model.VisualEnhancerConfig,
    splitCompareEnabled: Boolean,
    applyToAll: Boolean,
    onBack: () -> Unit,
    onSelectPreset: (VisualEnhancerPreset) -> Unit,
    onFeaturesChange: (Float, Float, Float, Float, Float, Float, Float, Float) -> Unit,
    onToggleSplitCompare: () -> Unit,
    onApplyToAllChange: (Boolean) -> Unit,
    onOpenColorTuner: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(
            title = "AI Visual Enhancer",
            onBack = onBack,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (splitCompareEnabled) EmeraldPrimary else ObsidianCard,
                        border = BorderStroke(1.dp, if (splitCompareEnabled) EmeraldBright else GlassBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleSplitCompare)
                            .testTag("enhancer_split_compare_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Compare",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (splitCompareEnabled) ObsidianBlack else TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(onClick = onOpenColorTuner) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Custom color tuning", tint = SpatialCyan)
                    }
                }
            }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

        // Live GPU Pipeline Status Banner
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (config.isAnyActive) EmeraldPrimary.copy(alpha = 0.14f) else ObsidianCard,
            border = BorderStroke(1.dp, if (config.isAnyActive) EmeraldPrimary.copy(alpha = 0.55f) else GlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (config.isAnyActive) "GPU Video Engine Active" else "GPU Video Engine Bypassed (Original)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (config.isAnyActive) EmeraldBright else TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "AI ${(config.aiUpscale * 100).roundToInt()}% • Sharp ${(config.sharpness * 100).roundToInt()}% • Denoise ${(config.noiseReduction * 100).roundToInt()}% • HDR ${(config.hdrBoost * 100).roundToInt()}% • MEMC ${(config.memcLevel * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        // Preset Cards Horizontal Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VisualEnhancerPreset.entries.forEach { preset ->
                val selected = preset == activePreset
                val gradient = when (preset) {
                    VisualEnhancerPreset.ORIGINAL -> listOf(Color(0xFF232830), Color(0xFF15181E))
                    VisualEnhancerPreset.AI_UPSCALE -> listOf(Color(0xFF00D07E), Color(0xFF0C3B42))
                    VisualEnhancerPreset.HDR -> listOf(Color(0xFFFF7E36), Color(0xFF243B6B))
                    VisualEnhancerPreset.MEMC_SMOOTH -> listOf(Color(0xFF38BDF8), Color(0xFF1E3A8A))
                    VisualEnhancerPreset.ULTRA_CLEAR -> listOf(Color(0xFFE03E52), Color(0xFF2B2240))
                    VisualEnhancerPreset.CLEAR -> listOf(Color(0xFF1DB954), Color(0xFF0E4D2D))
                    VisualEnhancerPreset.DOLBY_VISION_3D -> listOf(Color(0xFF00D07E), Color(0xFF007299))
                    VisualEnhancerPreset.CINEMATIC -> listOf(Color(0xFF9C7A3C), Color(0xFF27221B))
                    VisualEnhancerPreset.ARCTIC_BLUE -> listOf(Color(0xFF00B4DB), Color(0xFF004E92))
                    VisualEnhancerPreset.WARM_GLOW -> listOf(Color(0xFFFF9A00), Color(0xFF8A3800))
                }

                Box(
                    modifier = Modifier
                        .width(124.dp)
                        .height(78.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(gradient))
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) Color.White else GlassBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectPreset(preset) }
                        .padding(10.dp)
                        .testTag("enhancer_preset_${preset.name}")
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(16.dp)
                        )
                    }
                    Column(modifier = Modifier.align(Alignment.BottomStart)) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = preset.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = GlassBorder)

        // 1. AI Video Upscaling
        EnhancerSliderRow(
            title = "1. AI Video Upscaling (Super-Res)",
            valueText = "${(config.aiUpscale * 100).roundToInt()}%",
            value = config.aiUpscale,
            range = 0f..1f,
            accent = EmeraldPrimary,
            testTag = "enhancer_upscale_slider",
            onValueChange = { v ->
                onFeaturesChange(
                    v, config.sharpness, config.noiseReduction, config.hdrBoost,
                    config.memcLevel, config.contrast, config.saturation, config.brightnessShift
                )
            }
        )

        // 2. Sharpness & Detail Enhancement
        EnhancerSliderRow(
            title = "2. Sharpness & Detail (CAS)",
            valueText = "${(config.sharpness * 100).roundToInt()}%",
            value = config.sharpness,
            range = 0f..1f,
            accent = SpatialCyan,
            testTag = "enhancer_sharpness_slider",
            onValueChange = { v ->
                onFeaturesChange(
                    config.aiUpscale, v, config.noiseReduction, config.hdrBoost,
                    config.memcLevel, config.contrast, config.saturation, config.brightnessShift
                )
            }
        )

        // 3. HDR Dynamic Range Tone Mapping
        EnhancerSliderRow(
            title = "3. HDR Tone Mapping & Shadow Lift",
            valueText = "${(config.hdrBoost * 100).roundToInt()}%",
            value = config.hdrBoost,
            range = 0f..1f,
            accent = AtmosGold,
            testTag = "enhancer_hdr_slider",
            onValueChange = { v ->
                onFeaturesChange(
                    config.aiUpscale, config.sharpness, config.noiseReduction, v,
                    config.memcLevel, config.contrast, config.saturation, config.brightnessShift
                )
            }
        )

        // 4. MEMC Motion Smoothing
        EnhancerSliderRow(
            title = "4. MEMC Motion Interpolation",
            valueText = "${(config.memcLevel * 100).roundToInt()}%",
            value = config.memcLevel,
            range = 0f..1f,
            accent = Color(0xFF38BDF8),
            testTag = "enhancer_memc_slider",
            onValueChange = { v ->
                onFeaturesChange(
                    config.aiUpscale, config.sharpness, config.noiseReduction, config.hdrBoost,
                    v, config.contrast, config.saturation, config.brightnessShift
                )
            }
        )

        // 5. Bilateral Noise Reduction
        EnhancerSliderRow(
            title = "5. Noise Reduction (Bilateral Denoise)",
            valueText = "${(config.noiseReduction * 100).roundToInt()}%",
            value = config.noiseReduction,
            range = 0f..1f,
            accent = EmeraldBright,
            testTag = "enhancer_denoise_slider",
            onValueChange = { v ->
                onFeaturesChange(
                    config.aiUpscale, config.sharpness, v, config.hdrBoost,
                    config.memcLevel, config.contrast, config.saturation, config.brightnessShift
                )
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenColorTuner,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("Color / Contrast / Bright")
            }
            OutlinedButton(
                onClick = { onSelectPreset(VisualEnhancerPreset.ORIGINAL) },
                modifier = Modifier.weight(0.7f).heightIn(min = 48.dp)
            ) {
                Text("Reset All")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Apply to all videos", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Switch(
                checked = applyToAll,
                onCheckedChange = onApplyToAllChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBlack,
                    checkedTrackColor = EmeraldPrimary
                )
            )
        }
        }
    }
}

@Composable
private fun EnhancerSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth().testTag(testTag),
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent)
        )
    }
}

@Composable
private fun ColorTunerDrawer(
    contrast: Float,
    saturation: Float,
    brightnessShift: Float,
    onBack: () -> Unit,
    onTuningChange: (Float, Float, Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "Color Filter Tuner", onBack = onBack)
        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {

        Text("Contrast (${(contrast * 100).roundToInt()}%)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Slider(
            value = contrast,
            onValueChange = { onTuningChange(it, saturation, brightnessShift) },
            valueRange = 0.6f..1.6f,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = EmeraldPrimary)
        )
        Spacer(Modifier.height(10.dp))

        Text("Saturation (${(saturation * 100).roundToInt()}%)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Slider(
            value = saturation,
            onValueChange = { onTuningChange(contrast, it, brightnessShift) },
            valueRange = 0f..1.8f,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = SpatialCyan)
        )
        Spacer(Modifier.height(10.dp))

        Text("Luminance Lift (${brightnessShift.roundToInt()})", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Slider(
            value = brightnessShift,
            onValueChange = { onTuningChange(contrast, saturation, it) },
            valueRange = -40f..40f,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = AtmosGold)
        )
        Spacer(Modifier.height(16.dp))

        OutlinedButton(
            onClick = { onTuningChange(1.0f, 1.0f, 0f) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Reset Neutral")
        }
        }
    }
}

@Composable
private fun SpeedDrawer(
    currentSpeed: Float,
    onBack: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onOpenAdvanced: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "Speed", onBack = onBack)
        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {

        Text(
            text = String.format("%.2fx", currentSpeed),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Slider(
            value = currentSpeed,
            onValueChange = onSpeedChange,
            valueRange = 0.25f..8.0f,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = EmeraldPrimary)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("0.25", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("8.0", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Spacer(Modifier.height(16.dp))

        val presets = listOf(0.25f, 0.5f, 1.0f, 1.25f, 1.5f, 2.0f, 4.0f, 8.0f)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            presets.chunked(4).forEach { rowSpeeds ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowSpeeds.forEach { spd ->
                        val selected = kotlin.math.abs(currentSpeed - spd) < 0.04f
                        val label = if (spd % 1f == 0f) "${spd.toInt()}x" else "${spd}x"
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = if (selected) EmeraldPrimary else ObsidianCard,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { onSpeedChange(spd) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) ObsidianBlack else TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenAdvanced)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Advanced settings", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextSecondary)
        }
        }
    }
}

@Composable
private fun AdvancedSpeedDrawer(
    preferences: PlayerPreferences,
    onBack: () -> Unit,
    onUpdatePrefs: ((PlayerPreferences) -> PlayerPreferences) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "Advanced settings", onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

        SettingsToggleRow(
            title = "Remember speed",
            subtitle = "Remember speed for all videos.",
            checked = preferences.rememberSpeed,
            onCheckedChange = { v -> onUpdatePrefs { it.copy(rememberSpeed = v) } }
        )

        HorizontalDivider(color = GlassBorder)

        SettingsToggleRow(
            title = "Long press to speed up",
            subtitle = "Hold anywhere on the player to boost speed.",
            checked = preferences.longPressSpeedUp,
            onCheckedChange = { v -> onUpdatePrefs { it.copy(longPressSpeedUp = v) } }
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Long-press speed", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2.0f, 3.0f, 4.0f, 6.0f).forEach { mult ->
                    val selected = preferences.longPressSpeedMultiplier == mult
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) EmeraldPrimary else ObsidianCard,
                        modifier = Modifier
                            .height(48.dp)
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onUpdatePrefs { it.copy(longPressSpeedMultiplier = mult) } }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "${mult.toInt()}x",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ObsidianBlack else TextPrimary
                            )
                        }
                    }
                }
            }
        }

        SettingsToggleRow(
            title = "Long press vibration",
            subtitle = "Haptic pulse when speed boost triggers.",
            checked = preferences.longPressVibration,
            onCheckedChange = { v -> onUpdatePrefs { it.copy(longPressVibration = v) } }
        )
        }
    }
}

@Composable
private fun RatioDrawer(
    activeRatio: AspectRatioMode,
    preferences: PlayerPreferences,
    onBack: () -> Unit,
    onSelectRatio: (AspectRatioMode) -> Unit,
    onUpdatePrefs: ((PlayerPreferences) -> PlayerPreferences) -> Unit
) {
    val screenModes = listOf(
        AspectRatioMode.FIT,
        AspectRatioMode.FILL,
        AspectRatioMode.ORIGINAL,
        AspectRatioMode.STRETCH
    )
    val standardModes = listOf(
        AspectRatioMode.RATIO_16_9,
        AspectRatioMode.RATIO_4_3,
        AspectRatioMode.RATIO_18_9,
        AspectRatioMode.RATIO_19_5_9,
        AspectRatioMode.RATIO_20_9,
        AspectRatioMode.RATIO_21_9
    )
    val cinemaModes = listOf(
        AspectRatioMode.CINEMA_1_85,
        AspectRatioMode.CINEMA_2_21,
        AspectRatioMode.CINEMA_2_35,
        AspectRatioMode.CINEMA_2_39
    )

    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "Ratio", onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

        Text("Screen", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            screenModes.forEach { mode ->
                val selected = activeRatio == mode
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectRatio(mode) }
                        .padding(vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (selected) EmeraldPrimary else ObsidianCard),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = mode.label,
                            tint = if (selected) ObsidianBlack else TextPrimary
                        )
                    }
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) EmeraldBright else TextSecondary
                    )
                }
            }
        }

        Text("Standard", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            standardModes.forEach { mode ->
                RatioCircleChip(mode = mode, selected = activeRatio == mode, onClick = { onSelectRatio(mode) })
            }
        }

        Text("Cinema", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            cinemaModes.forEach { mode ->
                RatioCircleChip(mode = mode, selected = activeRatio == mode, onClick = { onSelectRatio(mode) })
            }
        }

        HorizontalDivider(color = GlassBorder)
        SettingsToggleRow(
            title = "Remember ratio",
            subtitle = "Remember ratio for all videos.",
            checked = preferences.rememberRatio,
            onCheckedChange = { v -> onUpdatePrefs { it.copy(rememberRatio = v) } }
        )
        SettingsToggleRow(
            title = "Tap ratios to switch directly",
            subtitle = "Tap aspect icon to cycle, long press for full menu.",
            checked = preferences.tapRatioDirectSwitch,
            onCheckedChange = { v -> onUpdatePrefs { it.copy(tapRatioDirectSwitch = v) } }
        )
        }
    }
}

@Composable
private fun RatioCircleChip(mode: AspectRatioMode, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (selected) EmeraldPrimary else ObsidianCard,
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = mode.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ObsidianBlack else TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SubtitleDrawer(
    enabled: Boolean,
    tracks: List<TrackOptionUi>,
    preferences: PlayerPreferences,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectTrack: (TrackOptionUi?) -> Unit,
    onOpenFile: () -> Unit,
    onUpdatePrefs: ((PlayerPreferences) -> PlayerPreferences) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(
            title = "Subtitle",
            onBack = onBack,
            trailing = {
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBlack,
                        checkedTrackColor = EmeraldPrimary
                    )
                )
            }
        )
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

        OutlinedButton(
            onClick = onOpenFile,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Open Subtitle File (.srt / .vtt / .ass)")
        }

        HorizontalDivider(color = GlassBorder)
        Text("Subtitle Style & Size", style = MaterialTheme.typography.titleMedium, color = TextPrimary)

        // Live preview box
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF0A0E12),
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (preferences.subtitleBackgroundEnabled) Color(0xAA000000) else Color.Transparent
                ) {
                    Text(
                        text = "Sample Subtitle Preview",
                        color = Color(preferences.subtitleColor.argb),
                        fontSize = preferences.subtitleFontSizeSp.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Font Size slider + steppers (12sp..40sp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Font Size", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text(
                    text = "${preferences.subtitleFontSizeSp.roundToInt()} sp",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldBright
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            onUpdatePrefs {
                                it.copy(subtitleFontSizeSp = (it.subtitleFontSizeSp - 2f).coerceIn(12f, 40f))
                            }
                        }
                        .testTag("subtitle_size_decrease")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("A-", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
                Slider(
                    value = preferences.subtitleFontSizeSp,
                    onValueChange = { sz ->
                        onUpdatePrefs { it.copy(subtitleFontSizeSp = sz.coerceIn(12f, 40f)) }
                    },
                    valueRange = 12f..40f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = EmeraldPrimary)
                )
                Surface(
                    shape = CircleShape,
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            onUpdatePrefs {
                                it.copy(subtitleFontSizeSp = (it.subtitleFontSizeSp + 2f).coerceIn(12f, 40f))
                            }
                        }
                        .testTag("subtitle_size_increase")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("A+", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        }

        // Subtitle Color swatches
        Text("Subtitle Color", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SubtitleColorPreset.entries.forEach { preset ->
                val selected = preferences.subtitleColor == preset
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(preset.argb),
                        border = BorderStroke(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) EmeraldPrimary else GlassBorder
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                onUpdatePrefs { it.copy(subtitleColor = preset) }
                            }
                            .testTag("subtitle_color_${preset.name}")
                    ) {
                        if (selected) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = preset.label,
                                    tint = ObsidianBlack,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) EmeraldBright else TextSecondary
                    )
                }
            }
        }

        SettingsToggleRow(
            title = "Subtitle Dark Backdrop",
            subtitle = "Adds a semi-transparent background behind subtitle text",
            checked = preferences.subtitleBackgroundEnabled,
            onCheckedChange = { bg -> onUpdatePrefs { it.copy(subtitleBackgroundEnabled = bg) } }
        )

        HorizontalDivider(color = GlassBorder)
        Text("Embedded & Loaded Tracks", style = MaterialTheme.typography.titleMedium, color = TextPrimary)

        if (tracks.isEmpty()) {
            Text(
                text = "No embedded subtitle tracks detected in this media. Use 'Open Subtitle File' above to load an external track.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectTrack(null) }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = !enabled || tracks.none { it.isSelected },
                    onClick = { onSelectTrack(null) },
                    colors = RadioButtonDefaults.colors(selectedColor = EmeraldPrimary)
                )
                Text("Off", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            }
            tracks.forEach { track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = track.isSupported) { onSelectTrack(track) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = enabled && track.isSelected,
                        onClick = { onSelectTrack(track) },
                        enabled = track.isSupported,
                        colors = RadioButtonDefaults.colors(selectedColor = EmeraldPrimary)
                    )
                    Column {
                        Text(track.label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Text(track.subLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun AudioTrackDrawer(
    tracks: List<TrackOptionUi>,
    audioInfo: String,
    activeAudioDecoder: String,
    audioDecoderMode: DecoderMode,
    onBack: () -> Unit,
    onSelectTrack: (TrackOptionUi) -> Unit,
    onAudioDecoderChange: (DecoderMode) -> Unit,
    onOpen3DSound: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "Audio Tracks & Decoder", onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Active Stream Format", style = MaterialTheme.typography.labelSmall, color = SpatialCyan)
                Text(audioInfo, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    text = "Audio Decoder: $activeAudioDecoder (${audioDecoderMode.shortTag})",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldBright
                )
            }
        }

        // Audio Decoder selector (HW / HW+ / SW) directly inside Audio Track drawer
        Text("Audio Decoder Mode", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DecoderMode.entries.forEach { mode ->
                val selected = audioDecoderMode == mode
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) EmeraldPrimary else ObsidianCard,
                    border = BorderStroke(1.dp, if (selected) EmeraldBright else GlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onAudioDecoderChange(mode) }
                        .testTag("audio_decoder_${mode.name}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = mode.shortTag,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) ObsidianBlack else TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Text(
            text = "Audio Tracks (${tracks.size})",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary
        )

        if (tracks.isEmpty()) {
            Text(
                text = "Single default audio stream active.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        } else {
            tracks.forEach { track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (track.isSelected) EmeraldPrimary.copy(alpha = 0.16f) else ObsidianCard)
                        .border(
                            width = 1.dp,
                            color = if (track.isSelected) EmeraldPrimary else GlassBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectTrack(track) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("audio_track_${track.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = track.isSelected,
                        onClick = { onSelectTrack(track) },
                        colors = RadioButtonDefaults.colors(selectedColor = EmeraldPrimary)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Text(
                            text = track.subLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (track.isSupported) EmeraldBright else AtmosGold
                        )
                    }
                }
            }
        }

        Button(
            onClick = onOpen3DSound,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = ObsidianBlack)
        ) {
            Icon(Icons.Rounded.Equalizer, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Open 3D Sound Image & 16-Band EQ")
        }
        }
    }
}

@Composable
private fun ToolsBrightnessVolumeDrawer(
    uiState: PlayerUiState,
    preferences: PlayerPreferences,
    onBack: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onVolumeChange: (Int) -> Unit,
    onDecoderModesChange: (DecoderMode, DecoderMode) -> Unit,
    onScreenshotToggle: (Boolean) -> Unit,
    onAutoRotateToggle: (Boolean) -> Unit,
    onUpdatePrefs: ((PlayerPreferences) -> PlayerPreferences) -> Unit,
    onOpenColorTuner: () -> Unit,
    onShare: () -> Unit,
    onOpenProperties: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "Display, Decoder & Boost", onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

        Column {
            Text("Brightness", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.BrightnessHigh, contentDescription = null, tint = TextSecondary)
                Slider(
                    value = uiState.brightnessPercent.toFloat(),
                    onValueChange = { onBrightnessChange(it.roundToInt()) },
                    valueRange = 1f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = EmeraldPrimary)
                )
                Text("${uiState.brightnessPercent}", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
            }
        }

        Column {
            Text("Volume & Cinema Boost", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = TextSecondary)
                Slider(
                    value = uiState.volumeBoostPercent.toFloat(),
                    onValueChange = { onVolumeChange(it.roundToInt()) },
                    valueRange = 0f..250f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = EmeraldPrimary)
                )
                Text("${uiState.volumeBoostPercent}%", style = MaterialTheme.typography.labelLarge, color = EmeraldBright)
            }
        }

        HorizontalDivider(color = GlassBorder)
        Text(
            text = "Video Decoder (${uiState.activeVideoDecoder})",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DecoderMode.entries.forEach { mode ->
                val selected = preferences.decoderMode == mode
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) EmeraldPrimary else ObsidianCard,
                    border = BorderStroke(1.dp, if (selected) EmeraldBright else GlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onDecoderModesChange(mode, preferences.audioDecoderMode) }
                        .testTag("video_decoder_${mode.name}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            mode.shortTag,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) ObsidianBlack else TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Text(
            text = "Audio Decoder (${uiState.activeAudioDecoder})",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DecoderMode.entries.forEach { mode ->
                val selected = preferences.audioDecoderMode == mode
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) SpatialCyan else ObsidianCard,
                    border = BorderStroke(1.dp, if (selected) SpatialCyan else GlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onDecoderModesChange(preferences.decoderMode, mode) }
                        .testTag("tools_audio_decoder_${mode.name}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            mode.shortTag,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) ObsidianBlack else TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = GlassBorder)
        SettingsToggleRow(
            title = "Auto-Rotate Screen",
            subtitle = "Automatically switch between portrait and landscape when tilting your phone.",
            checked = preferences.autoRotateEnabled,
            onCheckedChange = onAutoRotateToggle
        )
        SettingsToggleRow(
            title = "Show Time (HH:MM:SS) & Battery (%)",
            subtitle = "Keep live clock and battery percentage visible including when screen is locked.",
            checked = preferences.showTimeBatteryOverlay,
            onCheckedChange = { show -> onUpdatePrefs { it.copy(showTimeBatteryOverlay = show) } }
        )
        if (preferences.showTimeBatteryOverlay) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusOverlayPosition.entries.forEach { pos ->
                    val selected = preferences.timeBatteryPosition == pos
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (selected) EmeraldPrimary else ObsidianCard,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onUpdatePrefs { it.copy(timeBatteryPosition = pos) } }
                            .testTag("tools_time_pos_${pos.name}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Clock & Battery: ${pos.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ObsidianBlack else TextPrimary
                            )
                        }
                    }
                }
            }
        }
        SettingsToggleRow(
            title = "Custom Screenshot Button",
            subtitle = "Show floating frame capture button on player edge.",
            checked = preferences.showScreenshotButton,
            onCheckedChange = onScreenshotToggle
        )

        HorizontalDivider(color = GlassBorder)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            QuickActionGridItem("Color Filter", Icons.Rounded.Filter, onClick = onOpenColorTuner)
                .let { ToolCircleButton(it) }
            QuickActionGridItem("Share", Icons.Rounded.Share, onClick = onShare)
                .let { ToolCircleButton(it) }
            QuickActionGridItem("Properties", Icons.Rounded.Info, onClick = onOpenProperties)
                .let { ToolCircleButton(it) }
        }
        }
    }
}

@Composable
private fun ToolCircleButton(item: QuickActionGridItem) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = item.onClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .border(1.dp, GlassBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(item.icon, contentDescription = item.label, tint = TextPrimary)
        }
        Text(item.label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun PropertiesDrawer(
    uiState: PlayerUiState,
    preferences: PlayerPreferences,
    onBack: () -> Unit
) {
    val media = uiState.currentMedia
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "Media & Decoder Properties", onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PropertyLine("Title", media?.title ?: "None")
            PropertyLine("Resolution", "${uiState.videoWidth} × ${uiState.videoHeight} (${media?.resolutionLabel ?: "HD"})")
            PropertyLine("Video Codec", uiState.videoCodecInfo)
            PropertyLine("Active Video Decoder", "${uiState.activeVideoDecoder} (${preferences.decoderMode.shortTag})")
            PropertyLine("Audio Format", uiState.audioTrackInfo)
            PropertyLine("Active Audio Decoder", "${uiState.activeAudioDecoder} (${preferences.audioDecoderMode.shortTag})")
            PropertyLine(
                "GPU Enhancer",
                "${uiState.enhancerConfig.preset.label} • AI ${(uiState.enhancerConfig.aiUpscale * 100).roundToInt()}% • MEMC ${(uiState.enhancerConfig.memcLevel * 100).roundToInt()}%"
            )
            PropertyLine("Duration", formatTime(uiState.durationMs))
            PropertyLine("URI", media?.uri ?: "-")
        }
    }
}

@Composable
private fun PropertyLine(label: String, value: String) {
    Surface(shape = RoundedCornerShape(12.dp), color = ObsidianCard, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = SpatialCyan)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
    }
}

@Composable
private fun TimerDrawer(
    remainingSec: Int?,
    onBack: () -> Unit,
    onSelectMinutes: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "Sleep Timer", onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (remainingSec != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldPrimary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, EmeraldPrimary)
                ) {
                    Text(
                        text = "Playback stops in ${remainingSec / 60}m ${remainingSec % 60}s",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldBright,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            val durations = listOf(0 to "Off", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min", 90 to "90 min")
            durations.forEach { (mins, label) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectMinutes(mins) }
                ) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(label, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AbRepeatDrawer(
    startMs: Long?,
    endMs: Long?,
    currentMs: Long,
    onBack: () -> Unit,
    onSetA: () -> Unit,
    onSetB: () -> Unit,
    onClear: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "AB Loop Repeat", onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        Text(
            text = "Current position: ${formatTime(currentMs)}",
            style = MaterialTheme.typography.labelLarge,
            color = SpatialCyan
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onSetA,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = ObsidianBlack)
            ) {
                Text(if (startMs != null) "A: ${formatTime(startMs)}" else "Set Point A")
            }
            Button(
                onClick = onSetB,
                enabled = startMs != null,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SpatialCyan, contentColor = ObsidianBlack)
            ) {
                Text(if (endMs != null) "B: ${formatTime(endMs)}" else "Set Point B")
            }
        }
        OutlinedButton(
            onClick = onClear,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("Clear AB Loop")
        }
        }
    }
}

@Composable
private fun BookmarksDrawer(
    bookmarks: List<BookmarkEntry>,
    onBack: () -> Unit,
    onAddBookmark: () -> Unit,
    onJump: (Long) -> Unit,
    onDelete: (Long) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        DrawerHeader(title = "Scene Bookmarks", onBack = onBack)
        Button(
            onClick = onAddBookmark,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = ObsidianBlack)
        ) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Bookmark Current Timestamp")
        }
        Spacer(Modifier.height(10.dp))
        if (bookmarks.isEmpty()) {
            Text("No bookmarks saved for this media yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(bookmarks, key = { it.id }) { bm ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onJump(bm.timestampMs) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text(formatTime(bm.timestampMs), style = MaterialTheme.typography.labelMedium, color = EmeraldBright)
                            }
                            IconButton(onClick = { onDelete(bm.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bookmark", tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = EmeraldPrimary
            )
        )
    }
}
