package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.R
import com.example.data.model.AspectRatioMode
import com.example.data.model.DecoderMode
import com.example.data.model.MediaSourceType
import com.example.data.model.MediaType
import com.example.data.model.ReverbRoomMode
import com.example.data.model.StatusOverlayPosition
import com.example.data.model.SubtitleColorPreset
import com.example.data.model.VisualEnhancerPreset
import com.example.data.model.VisualizerTheme
import kotlin.math.roundToInt
import com.example.ui.PlayerViewModel
import com.example.ui.components.StorageAccessDialog
import com.example.ui.theme.AtmosGold
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SpatialCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@UnstableApi
@Composable
fun SettingsScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    onOpenSpatialStudio: () -> Unit,
    onOpenPlayer: () -> Unit,
    onPickVisualVideo: () -> Unit,
    onOpenLocalDocument: () -> Unit,
    onGrantStorageFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preferences by viewModel.preferencesFlow.collectAsStateWithLifecycle()
    val spatialState by viewModel.spatialAudioState.collectAsStateWithLifecycle()
    val grantedFolders by viewModel.grantedFoldersFlow.collectAsStateWithLifecycle()
    val isScanningStorage by viewModel.isScanningStorageFlow.collectAsStateWithLifecycle()
    val library by viewModel.libraryFlow.collectAsStateWithLifecycle()

    var showAddStreamDialog by remember { mutableStateOf(false) }
    var showStorageAccessDialog by remember { mutableStateOf(false) }

    val deviceVideoCount = remember(library) {
        library.count { it.sourceType == MediaSourceType.LOCAL && it.mediaType == MediaType.VIDEO }
    }
    val deviceAudioCount = remember(library) {
        library.count { it.sourceType == MediaSourceType.LOCAL && it.mediaType == MediaType.AUDIO }
    }

    BackHandler(onBack = onBack)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF091410), ObsidianBlack, ObsidianBlack)
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(innerPadding)
        ) {
            // Settings Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Audio, Display, Rotation, Storage & Player Controls",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. 3D SOUND & 16-BAND EQUALIZER
                SettingsSectionCard(
                    icon = Icons.Rounded.SurroundSound,
                    title = "3D Sound & Equalizer",
                    accent = EmeraldPrimary
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenSpatialStudio)
                            .testTag("settings_open_3d_studio")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Equalizer,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "3D Speakers & 16-Band EQ Studio",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${spatialState.activePresetName} • ${spatialState.speakerChannelsEnabled.count { it }}/8 Speakers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = EmeraldBright
                            )
                        }
                    }

                    SettingsSwitchRow(
                        title = "Dolby Atmos 3D",
                        subtitle = "Enable 3D spatial soundstage & multi-speaker dome",
                        checked = spatialState.dolbyAtmosEnabled,
                        onCheckedChange = { viewModel.spatialAudioEngine.setDolbyAtmosEnabled(it) },
                        testTag = "settings_dolby_atmos_switch"
                    )

                    SettingsSwitchRow(
                        title = "Clear Voice & Noise Guard",
                        subtitle = "Boosts speech clarity and suppresses rumble/hiss",
                        checked = spatialState.voiceClarityEnabled,
                        onCheckedChange = { viewModel.spatialAudioEngine.setVoiceClarityEnabled(it) },
                        testTag = "settings_voice_clarity_switch"
                    )

                    Text("3D Acoustic Room", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReverbRoomMode.entries.forEach { mode ->
                            val selected = spatialState.reverbMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.spatialAudioEngine.setReverbMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldPrimary,
                                    selectedLabelColor = ObsidianBlack,
                                    containerColor = ObsidianCard,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                // 2. DEVICE STORAGE & MEDIA SOURCES
                SettingsSectionCard(
                    icon = Icons.Rounded.SdStorage,
                    title = "Storage & Media Sources",
                    accent = SpatialCyan
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianCard,
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(SpatialCyan.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isScanningStorage) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = SpatialCyan
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.SdStorage,
                                        contentDescription = null,
                                        tint = SpatialCyan,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (grantedFolders.isEmpty()) "No Device Folders Linked"
                                    else "${grantedFolders.size} Storage Folder(s) Linked",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                val linkedFolderSummary = remember(grantedFolders) {
                                    grantedFolders.mapNotNull { raw ->
                                        android.net.Uri.decode(raw)
                                            .substringAfterLast(':')
                                            .substringAfterLast('/')
                                            .trim()
                                            .takeIf { it.isNotEmpty() }
                                    }.distinct().joinToString(", ")
                                }
                                Text(
                                    text = if (grantedFolders.isEmpty()) {
                                        "Link Movies/Music folders or pick files from Main Storage & Download"
                                    } else {
                                        val prefix = if (linkedFolderSummary.isNotEmpty()) "$linkedFolderSummary • " else ""
                                        "$prefix$deviceVideoCount videos • $deviceAudioCount audio files"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (grantedFolders.isNotEmpty()) {
                                IconButton(
                                    onClick = { viewModel.rescanDeviceStorage() },
                                    modifier = Modifier.testTag("settings_rescan_storage_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.action_rescan_storage),
                                        tint = EmeraldBright
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showStorageAccessDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = ObsidianBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_grant_storage_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (grantedFolders.isEmpty()) "Grant Folder" else "Add Folder")
                        }
                        OutlinedButton(
                            onClick = onPickVisualVideo,
                            border = BorderStroke(1.dp, SpatialCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_pick_video_button")
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = SpatialCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Video", color = SpatialCyan)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenLocalDocument,
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_open_file_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open File", color = TextPrimary)
                        }
                        OutlinedButton(
                            onClick = { showAddStreamDialog = true },
                            border = BorderStroke(1.dp, AtmosGold.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_add_stream_button")
                        ) {
                            Icon(Icons.Rounded.AddLink, contentDescription = null, tint = AtmosGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cloud URL", color = AtmosGold)
                        }
                    }
                }

                // 3. DISPLAY, ROTATION & GESTURES
                SettingsSectionCard(
                    icon = Icons.Rounded.ScreenRotation,
                    title = "Display, Rotation & Gestures",
                    accent = AtmosGold
                ) {
                    SettingsSwitchRow(
                        title = "Auto-Rotate Screen",
                        subtitle = "Automatically switch portrait/landscape with phone orientation (locks when Screen Lock is on)",
                        checked = preferences.autoRotateEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.updatePreferences { it.copy(autoRotateEnabled = enabled) }
                        },
                        testTag = "settings_auto_rotate_switch"
                    )
                    SettingsSwitchRow(
                        title = "Show Time (HH:MM:SS) & Battery (%)",
                        subtitle = "Display live time & battery on player screen and when locked",
                        checked = preferences.showTimeBatteryOverlay,
                        onCheckedChange = { show ->
                            viewModel.updatePreferences { it.copy(showTimeBatteryOverlay = show) }
                        },
                        testTag = "settings_time_battery_switch"
                    )
                    if (preferences.showTimeBatteryOverlay) {
                        Text("Time & Battery Position", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatusOverlayPosition.entries.forEach { pos ->
                                val selected = preferences.timeBatteryPosition == pos
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) EmeraldPrimary else ObsidianCard,
                                    border = BorderStroke(1.dp, if (selected) EmeraldBright else GlassBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            viewModel.updatePreferences { it.copy(timeBatteryPosition = pos) }
                                        }
                                        .testTag("settings_time_pos_${pos.name}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = pos.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) ObsidianBlack else TextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    SettingsSwitchRow(
                        title = "Show Screenshot Button",
                        subtitle = "Display quick frame capture button on player side",
                        checked = preferences.showScreenshotButton,
                        onCheckedChange = { show ->
                            viewModel.updatePreferences { it.copy(showScreenshotButton = show) }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Long-Press 4x Speed Boost",
                        subtitle = "Hold screen to fast-forward at ${preferences.longPressSpeedMultiplier.toInt()}x",
                        checked = preferences.longPressSpeedUp,
                        onCheckedChange = { enabled ->
                            viewModel.updatePreferences { it.copy(longPressSpeedUp = enabled) }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Gesture Haptic Vibration",
                        subtitle = "Vibrate gently on long-press boost",
                        checked = preferences.longPressVibration,
                        onCheckedChange = { vib ->
                            viewModel.updatePreferences { it.copy(longPressVibration = vib) }
                        }
                    )

                    HorizontalDivider(color = GlassBorder)
                    Text("Visual Enhancer", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VisualEnhancerPreset.entries.forEach { preset ->
                            val selected = preferences.activeVisualPreset == preset
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setVisualEnhancerPreset(preset, forcePersist = true) },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SpatialCyan,
                                    selectedLabelColor = ObsidianBlack,
                                    containerColor = ObsidianCard,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }

                    Text("3D Audio Visualizer Theme", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VisualizerTheme.entries.forEach { theme ->
                            val selected = preferences.activeVisualizerTheme == theme
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setVisualizerTheme(theme) },
                                label = { Text(theme.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldPrimary,
                                    selectedLabelColor = ObsidianBlack,
                                    containerColor = ObsidianCard,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                // 3B. SUBTITLE COLOR & SIZE
                SettingsSectionCard(
                    icon = Icons.Rounded.ClosedCaption,
                    title = "Subtitle Appearance",
                    accent = SpatialCyan
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Subtitle Font Size", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Text(
                            text = "${preferences.subtitleFontSizeSp.roundToInt()} sp",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldBright
                        )
                    }
                    Slider(
                        value = preferences.subtitleFontSizeSp,
                        onValueChange = { sz ->
                            viewModel.updatePreferences { it.copy(subtitleFontSizeSp = sz.coerceIn(12f, 40f)) }
                        },
                        valueRange = 12f..40f,
                        modifier = Modifier.testTag("settings_subtitle_size_slider"),
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = EmeraldPrimary)
                    )

                    Text("Subtitle Text Color", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SubtitleColorPreset.entries.forEach { preset ->
                            val selected = preferences.subtitleColor == preset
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
                                        viewModel.updatePreferences { it.copy(subtitleColor = preset) }
                                    }
                                    .testTag("settings_subtitle_color_${preset.name}")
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
                        }
                    }

                    SettingsSwitchRow(
                        title = "Subtitle Dark Backdrop",
                        subtitle = "Improve readability over bright scenes",
                        checked = preferences.subtitleBackgroundEnabled,
                        onCheckedChange = { bg ->
                            viewModel.updatePreferences { it.copy(subtitleBackgroundEnabled = bg) }
                        }
                    )
                }

                // 4. PLAYBACK & DECODER DEFAULTS
                SettingsSectionCard(
                    icon = Icons.Rounded.HighQuality,
                    title = "Playback & Decoder",
                    accent = EmeraldBright
                ) {
                    Text("Video Decoder", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DecoderMode.entries.forEach { mode ->
                            val selected = preferences.decoderMode == mode
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) EmeraldPrimary else ObsidianCard,
                                border = BorderStroke(1.dp, if (selected) EmeraldBright else GlassBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.setDecoders(mode, preferences.audioDecoderMode)
                                    }
                                    .testTag("settings_video_decoder_${mode.name}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = mode.shortTag,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ObsidianBlack else TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = mode.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) ObsidianBlack.copy(alpha = 0.8f) else TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Text("Audio Decoder", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DecoderMode.entries.forEach { mode ->
                            val selected = preferences.audioDecoderMode == mode
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) SpatialCyan else ObsidianCard,
                                border = BorderStroke(1.dp, if (selected) SpatialCyan else GlassBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.setDecoders(preferences.decoderMode, mode)
                                    }
                                    .testTag("settings_audio_decoder_${mode.name}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = mode.shortTag,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ObsidianBlack else TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (mode == DecoderMode.SOFTWARE) "Multi-Audio SW" else mode.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) ObsidianBlack.copy(alpha = 0.8f) else TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Text("Default Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AspectRatioMode.entries.forEach { ratio ->
                            val selected = preferences.defaultRatio == ratio
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    viewModel.updatePreferences { it.copy(defaultRatio = ratio) }
                                },
                                label = { Text(ratio.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldPrimary,
                                    selectedLabelColor = ObsidianBlack,
                                    containerColor = ObsidianCard,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }

                    SettingsSwitchRow(
                        title = "Remember Aspect Ratio",
                        subtitle = "Keep last chosen video zoom/ratio across files",
                        checked = preferences.rememberRatio,
                        onCheckedChange = { r ->
                            viewModel.updatePreferences { it.copy(rememberRatio = r) }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Tap Ratio Button Switches Directly",
                        subtitle = "Single tap cycles ratio without opening drawer",
                        checked = preferences.tapRatioDirectSwitch,
                        onCheckedChange = { d ->
                            viewModel.updatePreferences { it.copy(tapRatioDirectSwitch = d) }
                        }
                    )
                    SettingsSwitchRow(
                        title = "Remember Playback Speed",
                        subtitle = "Apply last playback speed automatically",
                        checked = preferences.rememberSpeed,
                        onCheckedChange = { s ->
                            viewModel.updatePreferences { it.copy(rememberSpeed = s) }
                        }
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showAddStreamDialog) {
        SettingsAddCloudStreamDialog(
            onDismiss = { showAddStreamDialog = false },
            onAdd = { title, url, type, res, atmos ->
                viewModel.addCloudStream(title, url, type, res, atmos, autoPlay = true)
                showAddStreamDialog = false
                onOpenPlayer()
            }
        )
    }

    if (showStorageAccessDialog) {
        StorageAccessDialog(
            onDismiss = { showStorageAccessDialog = false },
            onPickFolder = onGrantStorageFolder,
            onPickFilesFromStorage = onOpenLocalDocument,
            onPickGalleryVideos = onPickVisualVideo
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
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
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = EmeraldPrimary
            )
        )
    }
}

@Composable
private fun SettingsAddCloudStreamDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, url: String, mediaType: MediaType, resolution: String, dolbyAtmos: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var isVideo by remember { mutableStateOf(true) }
    var resolution by remember { mutableStateOf("4K UHD") }
    var atmos by remember { mutableStateOf(true) }
    var showUrlError by remember { mutableStateOf(false) }

    val trimmedUrl = url.trim()
    val isValidUrl = (trimmedUrl.startsWith("http://", ignoreCase = true) ||
        trimmedUrl.startsWith("https://", ignoreCase = true)) &&
        trimmedUrl.substringAfter("://").isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        title = { Text("Add Cloud Stream URL", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Stream Title") },
                    singleLine = true,
                    placeholder = { Text("e.g. 4K Atmos Demo") },
                    modifier = Modifier.testTag("cloud_stream_title_input")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        if (showUrlError) showUrlError = false
                    },
                    label = { Text("Stream URL (MP4 / HLS / DASH / MP3)") },
                    singleLine = true,
                    isError = showUrlError && !isValidUrl,
                    supportingText = if (showUrlError && !isValidUrl) {
                        { Text("Enter a valid http:// or https:// media URL") }
                    } else null,
                    modifier = Modifier.testTag("cloud_stream_url_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = isVideo,
                        onClick = { isVideo = true },
                        label = { Text("Video") }
                    )
                    FilterChip(
                        selected = !isVideo,
                        onClick = { isVideo = false },
                        label = { Text("Audio") }
                    )
                }
                if (isVideo) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("4K UHD", "1440p QHD", "1080p HD").forEach { res ->
                            FilterChip(
                                selected = resolution == res,
                                onClick = { resolution = res },
                                label = { Text(res) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dolby Atmos Spatial Tag", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Switch(
                        checked = atmos,
                        onCheckedChange = { atmos = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBlack,
                            checkedTrackColor = EmeraldPrimary
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValidUrl) {
                        onAdd(
                            title.trim(),
                            trimmedUrl,
                            if (isVideo) MediaType.VIDEO else MediaType.AUDIO,
                            if (isVideo) resolution else "Hi-Res Audio",
                            atmos
                        )
                    } else {
                        showUrlError = true
                    }
                },
                modifier = Modifier.testTag("cloud_stream_confirm_button"),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = ObsidianBlack)
            ) {
                Text("Stream Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
