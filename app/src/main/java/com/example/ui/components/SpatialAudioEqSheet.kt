package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioSpectrumSnapshot
import com.example.audio.SpatialAudioState
import com.example.data.model.EqPreset
import com.example.data.model.EqPresetsCatalog
import com.example.data.model.ReverbRoomMode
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
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SpeakerNodeSpec(
    val code: String,
    val label: String,
    val angleDeg: Float
)

private val SPEAKER_RING_SPECS = listOf(
    SpeakerNodeSpec("FL", "Front Left", -45f),
    SpeakerNodeSpec("C", "Center", 0f),
    SpeakerNodeSpec("FR", "Front Right", 45f),
    SpeakerNodeSpec("SR", "Side Right", 90f),
    SpeakerNodeSpec("RR", "Rear Right", 135f),
    SpeakerNodeSpec("RL", "Rear Left", -135f),
    SpeakerNodeSpec("SL", "Side Left", -90f),
    SpeakerNodeSpec("SUB", "Atmos Sub", 180f)
)

@Composable
fun SpatialAudioEqStudioContent(
    audioState: SpatialAudioState,
    spectrum: AudioSpectrumSnapshot,
    presets: List<EqPreset>,
    onApplyPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onEqEnabledChange: (Boolean) -> Unit,
    onDolbyAtmosToggle: (Boolean) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onSpatialCoordinatesChange: (Float, Float, Float) -> Unit,
    onToggleSpeakerChannel: (Int) -> Unit,
    onResetSpeakers: () -> Unit,
    onReverbChange: (ReverbRoomMode) -> Unit,
    onResetFlat: () -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onVoiceClarityToggle: (Boolean) -> Unit = {},
    onOrbit8dToggle: (Boolean) -> Unit = {},
    onOrbit8dSpeedChange: (Float) -> Unit = {},
    liveAzimuthDeg: Float = audioState.spatialAzimuthDeg,
    onDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var customPresetName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var spatialViewMode by remember { mutableIntStateOf(0) } // 0 = 3D Speakers, 1 = Soundstage Radar
    var eqBandCount by remember { mutableIntStateOf(16) } // 8 or 16

    val categories = remember(presets) {
        listOf("All") + presets.map { it.category }.distinct()
    }
    val filteredPresets = remember(presets, selectedCategory) {
        if (selectedCategory == "All") presets else presets.filter { it.category == selectedCategory }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Dolby Atmos 3D Speakers Controls Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianElevated,
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(EmeraldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SurroundSound,
                                contentDescription = null,
                                tint = EmeraldPrimary
                            )
                        }
                        Column {
                            Text(
                                text = "8D Speaker Control",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = when {
                                    audioState.orbit8dEnabled -> "8D Auto-Orbit Active • ${liveAzimuthDeg.roundToInt()}°"
                                    audioState.hardwareStatus.isSpatializerEnabled -> "${audioState.hardwareStatus.immersiveLevelLabel} • 8D DSP"
                                    else -> "8D Spatial Engine • Tap or aim ring"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = SpatialCyan
                            )
                        }
                    }
                    Switch(
                        checked = audioState.dolbyAtmosEnabled,
                        onCheckedChange = onDolbyAtmosToggle,
                        modifier = Modifier.testTag("dolby_atmos_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBlack,
                            checkedTrackColor = EmeraldPrimary
                        )
                    )
                }

                // Clear Voice & Noise Guard toggle
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Clear Voice & Noise Guard",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Lifts speech clarity & suppresses rumble/hiss",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = audioState.voiceClarityEnabled,
                            onCheckedChange = onVoiceClarityToggle,
                            modifier = Modifier.testTag("voice_clarity_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBlack,
                                checkedTrackColor = SpatialCyan
                            )
                        )
                    }
                }

                // Switcher between 8D Speaker Ring & Soundstage Sphere
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf("8D Speaker Ring", "Soundstage Sphere")
                    modes.forEachIndexed { idx, label ->
                        val selected = spatialViewMode == idx
                        FilterChip(
                            selected = selected,
                            onClick = { spatialViewMode = idx },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SpatialCyan.copy(alpha = 0.22f),
                                selectedLabelColor = SpatialCyan,
                                containerColor = ObsidianCard,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                // 8D Auto-Orbit control card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, if (audioState.orbit8dEnabled) SpatialCyan.copy(alpha = 0.55f) else GlassBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "8D Auto-Orbit Rotation",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (audioState.orbit8dEnabled) {
                                        "360° surround circling at ${audioState.orbit8dSpeedDegPerSec.roundToInt()}°/sec"
                                    } else {
                                        "Continuously orbits audio around all 8 speakers"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (audioState.orbit8dEnabled) SpatialCyan else TextSecondary
                                )
                            }
                            Switch(
                                checked = audioState.orbit8dEnabled,
                                onCheckedChange = onOrbit8dToggle,
                                modifier = Modifier.testTag("orbit_8d_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = SpatialCyan
                                )
                            )
                        }
                        if (audioState.orbit8dEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Orbit Speed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                Slider(
                                    value = audioState.orbit8dSpeedDegPerSec,
                                    onValueChange = onOrbit8dSpeedChange,
                                    valueRange = 15f..150f,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("orbit_8d_speed_slider"),
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = SpatialCyan
                                    )
                                )
                            }
                        }
                    }
                }

                if (spatialViewMode == 0) {
                    Text(
                        text = "Tap any speaker On/Off (${audioState.speakerChannelsEnabled.count { it }}/8 active) or drag ring to aim 8D sound",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Speakers8DControlRing(
                        speakersEnabled = audioState.speakerChannelsEnabled,
                        spectrum = spectrum,
                        dolbyEnabled = audioState.dolbyAtmosEnabled,
                        liveAzimuthDeg = if (audioState.orbit8dEnabled) liveAzimuthDeg else audioState.spatialAzimuthDeg,
                        orbit8dEnabled = audioState.orbit8dEnabled,
                        onToggleSpeaker = onToggleSpeakerChannel,
                        onAimAzimuth = { deg ->
                            onSpatialCoordinatesChange(deg, audioState.spatialElevationDeg, audioState.spatialWidth)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(264.dp)
                            .testTag("speakers_8d_ring")
                    )
                } else {
                    // Interactive 3D Soundstage Radar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val effectiveAz = if (audioState.orbit8dEnabled) liveAzimuthDeg else audioState.spatialAzimuthDeg
                        SpatialSoundstageSphere(
                            azimuthDeg = effectiveAz,
                            elevationDeg = audioState.spatialElevationDeg,
                            spatialWidth = audioState.spatialWidth,
                            spectrum = spectrum,
                            enabled = audioState.dolbyAtmosEnabled,
                            onDragCoordinates = onSpatialCoordinatesChange,
                            modifier = Modifier.size(164.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TelemetryBadgeRow("8D Azimuth", "${effectiveAz.roundToInt()}°")
                            TelemetryBadgeRow("Elevation", "${audioState.spatialElevationDeg.roundToInt()}° Atmos")
                            TelemetryBadgeRow("Width", "${(audioState.spatialWidth * 100).roundToInt()}%")
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Drag the cyan orb to reposition the 8D soundstage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // RESET & DONE quick strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onResetSpeakers,
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("speakers_reset_button")
                    ) {
                        Text("RESET", color = TextPrimary)
                    }
                    if (onDone != null) {
                        Button(
                            onClick = onDone,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpatialCyan,
                                contentColor = ObsidianBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("studio_done_button")
                        ) {
                            Text("DONE", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Bass Boost & 3D Immersion sliders
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Sub-Bass Boost", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text("${audioState.bassBoost / 10}%", style = MaterialTheme.typography.labelMedium, color = EmeraldBright)
                    }
                    Slider(
                        value = audioState.bassBoost.toFloat(),
                        onValueChange = { onBassBoostChange(it.roundToInt()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = EmeraldPrimary)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("3D Soundstage Virtualizer", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text("${audioState.virtualizer3D / 10}%", style = MaterialTheme.typography.labelMedium, color = SpatialCyan)
                    }
                    Slider(
                        value = audioState.virtualizer3D.toFloat(),
                        onValueChange = { onVirtualizerChange(it.roundToInt()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = SpatialCyan)
                    )
                }

                // Room Reverb Selector
                Text("3D Acoustic Room", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ReverbRoomMode.entries) { mode ->
                        val selected = audioState.reverbMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onReverbChange(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldPrimary,
                                selectedLabelColor = ObsidianBlack,
                                containerColor = ObsidianCard,
                                labelColor = TextPrimary
                            )
                        )
                    }
                }
            }
        }

        // 24+ Audio Presets Carousel
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sound Profiles (${presets.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                TextButton(onClick = { showSaveDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save Curve")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SpatialCyan.copy(alpha = 0.22f),
                            selectedLabelColor = SpatialCyan,
                            containerColor = ObsidianSurface,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(filteredPresets, key = { it.id }) { preset ->
                    val isSelected = audioState.activePresetId == preset.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) EmeraldPrimary else ObsidianCard,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) EmeraldBright else GlassBorder
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onApplyPreset(preset) }
                            .testTag("eq_preset_${preset.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) ObsidianBlack else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = preset.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) ObsidianBlack.copy(alpha = 0.72f) else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // 8 / 16-Band Advanced Spline Equalizer Panel
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianElevated,
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = EmeraldPrimary)
                        Column {
                            Text(
                                text = "${eqBandCount}-Band Advanced Equalizer",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${audioState.activePresetName} • Gain (±15 dB)",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onResetFlat) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reset equalizer flat",
                                tint = TextSecondary
                            )
                        }
                        Switch(
                            checked = audioState.eqEnabled,
                            onCheckedChange = onEqEnabledChange,
                            modifier = Modifier.testTag("eq_master_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBlack,
                                checkedTrackColor = EmeraldPrimary
                            )
                        )
                    }
                }

                // Gain (dB) + 8 | 16 Band switcher strip matching screenshot 1
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Gain (dB) — Drag nodes directly",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianBlack,
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier.testTag("eq_band_mode_toggle")
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            listOf(8, 16).forEach { count ->
                                val active = eqBandCount == count
                                Surface(
                                    shape = RoundedCornerShape(13.dp),
                                    color = if (active) SpatialCyan else Color.Transparent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(13.dp))
                                        .clickable { eqBandCount = count }
                                ) {
                                    Text(
                                        text = "$count Band",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (active) ObsidianBlack else TextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Interactive Spline Curve EQ Graph with floating dB values & draggable nodes
                InteractiveEqSplineGraph(
                    bandsDb = audioState.bandsDb,
                    bandCount = eqBandCount,
                    spectrum = spectrum,
                    enabled = audioState.eqEnabled,
                    onBandNodeDrag = { visualIdx, db ->
                        if (eqBandCount == 16) {
                            onBandChange(visualIdx, db)
                        } else {
                            val b0 = visualIdx * 2
                            val b1 = visualIdx * 2 + 1
                            onBandChange(b0, db)
                            onBandChange(b1, db)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(178.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBlack)
                        .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                )

                Text(
                    text = "Frequency (Hz)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                // Scrollable vertical band faders synced with 8 or 16 band mode
                val displayIndices = remember(eqBandCount) {
                    if (eqBandCount == 16) (0 until 16).toList()
                    else (0 until 8).map { it * 2 }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    displayIndices.forEachIndexed { visualIdx, rawIdx ->
                        val freqLabel = EqPresetsCatalog.bandLabels.getOrElse(rawIdx) { "" }
                        val gain = if (eqBandCount == 16) {
                            audioState.bandsDb.getOrElse(rawIdx) { 0f }
                        } else {
                            ((audioState.bandsDb.getOrElse(rawIdx) { 0f } +
                                audioState.bandsDb.getOrElse(rawIdx + 1) { 0f }) * 0.5f)
                        }
                        VerticalEqBandFader(
                            label = freqLabel,
                            gainDb = gain,
                            enabled = audioState.eqEnabled,
                            onGainChange = { newDb ->
                                if (eqBandCount == 16) {
                                    onBandChange(rawIdx, newDb)
                                } else {
                                    onBandChange(visualIdx * 2, newDb)
                                    onBandChange(visualIdx * 2 + 1, newDb)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = ObsidianElevated,
            title = { Text("Save Custom 16-Band Preset", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = customPresetName,
                    onValueChange = { customPresetName = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    placeholder = { Text("e.g. Midnight Cinema 3D") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomPreset(customPresetName)
                        customPresetName = ""
                        showSaveDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = ObsidianBlack)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun Speakers8DControlRing(
    speakersEnabled: List<Boolean>,
    spectrum: AudioSpectrumSnapshot,
    dolbyEnabled: Boolean,
    liveAzimuthDeg: Float,
    orbit8dEnabled: Boolean,
    onToggleSpeaker: (Int) -> Unit,
    onAimAzimuth: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0E222B), ObsidianBlack)
                )
            )
            .border(1.dp, if (dolbyEnabled) SpatialCyan.copy(alpha = 0.42f) else GlassBorder, RoundedCornerShape(18.dp))
            .pointerInput(dolbyEnabled) {
                detectDragGestures { change, _ ->
                    if (!dolbyEnabled) return@detectDragGestures
                    change.consume()
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val dx = change.position.x - cx
                    val dy = change.position.y - cy
                    if (hypot(dx, dy) > 8f) {
                        val angleRad = atan2(dy, dx)
                        val deg = ((Math.toDegrees(angleRad.toDouble()).toFloat() + 90f + 540f) % 360f) - 180f
                        onAimAzimuth(deg)
                    }
                }
            }
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val cx = widthPx / 2f
        val cy = heightPx / 2f
        val ringR = min(cx, cy) * 0.68f
        val beamRad = Math.toRadians((liveAzimuthDeg - 90f).toDouble()).toFloat()
        val beamR = ringR * 0.72f
        val orbX = cx + cos(beamRad) * beamR
        val orbY = cy + sin(beamRad) * beamR

        // 8D ring tracks, dashed spatial beams, rotating 8D sound focal orb & concentric ripples
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            listOf(1.0f, 0.72f, 0.44f).forEachIndexed { ringIdx, scale ->
                drawCircle(
                    color = SpatialCyan.copy(alpha = if (ringIdx == 1 && orbit8dEnabled) 0.34f else 0.14f),
                    center = Offset(cx, cy),
                    radius = ringR * scale,
                    style = Stroke(width = if (ringIdx == 1 && orbit8dEnabled) 2.2f else 1.4f)
                )
            }

            SPEAKER_RING_SPECS.forEachIndexed { idx, spec ->
                val isOn = dolbyEnabled && speakersEnabled.getOrElse(idx) { true }
                val rad = Math.toRadians((spec.angleDeg - 90f).toDouble()).toFloat()
                val sx = cx + cos(rad) * ringR
                val sy = cy + sin(rad) * ringR
                val energy = spectrum.bands16.getOrElse((idx * 2) % 16) { 0f }
                val angleDiff = abs(((liveAzimuthDeg - spec.angleDeg + 540f) % 360f) - 180f)
                val proximityBoost = if (isOn && angleDiff < 55f) (1f - angleDiff / 55f) * 0.45f else 0f

                drawLine(
                    color = if (isOn) SpatialCyan.copy(alpha = (0.35f + energy * 0.4f + proximityBoost).coerceIn(0f, 1f))
                    else Color.White.copy(alpha = 0.08f),
                    start = Offset(cx, cy),
                    end = Offset(sx, sy),
                    strokeWidth = if (isOn) (2.2f + proximityBoost * 3f) else 1.2f,
                    pathEffect = dashEffect
                )
            }

            // Live 8D directional sound beam & orbiting node
            if (dolbyEnabled) {
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(EmeraldBright.copy(alpha = 0.9f), SpatialCyan.copy(alpha = 0.85f)),
                        start = Offset(cx, cy),
                        end = Offset(orbX, orbY)
                    ),
                    start = Offset(cx, cy),
                    end = Offset(orbX, orbY),
                    strokeWidth = 3.5f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(EmeraldBright.copy(alpha = 0.68f), Color.Transparent),
                        center = Offset(orbX, orbY),
                        radius = 28f
                    ),
                    center = Offset(orbX, orbY),
                    radius = 28f
                )
                drawCircle(color = EmeraldBright, center = Offset(orbX, orbY), radius = 9f)
                drawCircle(color = Color.White, center = Offset(orbX, orbY), radius = 4f)
            }

            // Central 8D glowing listener head pod
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (dolbyEnabled) SpatialCyan else Color.Gray).copy(alpha = 0.55f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = 44f
                ),
                center = Offset(cx, cy),
                radius = 44f
            )
            drawCircle(color = Color(0xFF283340), center = Offset(cx, cy), radius = 24f)
            drawCircle(
                color = if (dolbyEnabled) SpatialCyan else Color.Gray,
                center = Offset(cx, cy),
                radius = 22f,
                style = Stroke(width = 3.2f)
            )
            drawCircle(color = Color(0xFFEAF6FF), center = Offset(cx, cy - 3f), radius = 8f)
        }

        // 8 Interactive 8D Speaker Cones around the listener pod (52.dp touch targets)
        val nodeSizePx = with(density) { 52.dp.toPx() }
        SPEAKER_RING_SPECS.forEachIndexed { idx, spec ->
            val isOn = dolbyEnabled && speakersEnabled.getOrElse(idx) { true }
            val rad = Math.toRadians((spec.angleDeg - 90f).toDouble()).toFloat()
            val sx = cx + cos(rad) * ringR
            val sy = cy + sin(rad) * ringR
            val offsetX = (sx - nodeSizePx / 2f).roundToInt()
            val offsetY = (sy - nodeSizePx / 2f).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .size(52.dp)
                    .clip(CircleShape)
                    .clickable { onToggleSpeaker(idx) }
                    .semantics {
                        contentDescription = "${spec.label} speaker ${if (isOn) "On" else "Off"}"
                    }
                    .testTag("speaker_node_$idx"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(44.dp)) {
                    val r = size.minDimension / 2f
                    val center = Offset(r, r)
                    // Metallic outer speaker housing
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = if (isOn) listOf(Color(0xFFE5ECF2), Color(0xFF7B8998))
                            else listOf(Color(0xFF3A424B), Color(0xFF1F242A))
                        ),
                        center = center,
                        radius = r
                    )
                    // Concave speaker cone
                    drawCircle(
                        color = if (isOn) Color(0xFF111820) else Color(0xFF161A20),
                        center = center,
                        radius = r * 0.78f
                    )
                    // Active glowing rim
                    drawCircle(
                        color = if (isOn) EmeraldBright else Color.Gray.copy(alpha = 0.35f),
                        center = center,
                        radius = r * 0.78f,
                        style = Stroke(width = if (isOn) 2.5f else 1.2f)
                    )
                    // Inner dust cap
                    drawCircle(
                        color = if (isOn) SpatialCyan else Color(0xFF2D333B),
                        center = center,
                        radius = r * 0.28f
                    )
                }
                Text(
                    text = spec.code,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isOn) Color.White else TextSecondary,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun InteractiveEqSplineGraph(
    bandsDb: List<Float>,
    bandCount: Int,
    spectrum: AudioSpectrumSnapshot,
    enabled: Boolean,
    onBandNodeDrag: (visualIdx: Int, db: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val displayValues = remember(bandsDb, bandCount) {
        if (bandCount == 16) {
            List(16) { i -> bandsDb.getOrElse(i) { 0f } }
        } else {
            List(8) { i ->
                (bandsDb.getOrElse(i * 2) { 0f } + bandsDb.getOrElse(i * 2 + 1) { 0f }) * 0.5f
            }
        }
    }
    val displayLabels = remember(bandCount) {
        if (bandCount == 16) {
            EqPresetsCatalog.bandLabels
        } else {
            listOf("62", "125", "250", "630", "1.6K", "4K", "8K", "16K")
        }
    }

    Box(
        modifier = modifier.pointerInput(enabled, bandCount) {
            val hPad = 24f
            val topPad = 32f
            val botPad = 30f
            fun handleAt(x: Float, y: Float) {
                if (!enabled) return
                val usableW = (size.width - hPad * 2f).coerceAtLeast(1f)
                val stepX = usableW / (bandCount - 1).coerceAtLeast(1)
                val nearestIdx = ((x - hPad) / stepX).roundToInt().coerceIn(0, bandCount - 1)
                val usableH = (size.height - topPad - botPad).coerceAtLeast(1f)
                val frac = (1f - (y - topPad) / usableH).coerceIn(0f, 1f)
                val db = ((frac * 30f - 15f) * 10f).roundToInt() / 10f
                onBandNodeDrag(nearestIdx, db.coerceIn(-15f, 15f))
            }
            detectTapGestures { pos -> handleAt(pos.x, pos.y) }
        }.pointerInput(enabled, bandCount) {
            val hPad = 24f
            val topPad = 32f
            val botPad = 30f
            detectDragGestures { change, _ ->
                if (!enabled) return@detectDragGestures
                change.consume()
                val usableW = (size.width - hPad * 2f).coerceAtLeast(1f)
                val stepX = usableW / (bandCount - 1).coerceAtLeast(1)
                val nearestIdx = ((change.position.x - hPad) / stepX).roundToInt().coerceIn(0, bandCount - 1)
                val usableH = (size.height - topPad - botPad).coerceAtLeast(1f)
                val frac = (1f - (change.position.y - topPad) / usableH).coerceIn(0f, 1f)
                val db = ((frac * 30f - 15f) * 10f).roundToInt() / 10f
                onBandNodeDrag(nearestIdx, db.coerceIn(-15f, 15f))
            }
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val hPad = 24f
            val topPad = 32f
            val botPad = 30f
            val usableW = (size.width - hPad * 2f).coerceAtLeast(1f)
            val usableH = (size.height - topPad - botPad).coerceAtLeast(1f)
            val midY = topPad + usableH / 2f
            val stepX = usableW / (bandCount - 1).coerceAtLeast(1)

            // Zero dB center reference line
            drawLine(
                color = Color.White.copy(alpha = 0.16f),
                start = Offset(hPad, midY),
                end = Offset(size.width - hPad, midY),
                strokeWidth = 1.2f
            )

            // Vertical frequency lines & bottom frequency labels
            for (i in 0 until bandCount) {
                val x = hPad + i * stepX
                drawLine(
                    color = Color.White.copy(alpha = 0.10f),
                    start = Offset(x, topPad),
                    end = Offset(x, size.height - botPad),
                    strokeWidth = 1.1f
                )

                // Live FFT backdrop bars
                val specIdx = if (bandCount == 16) i else i * 2
                val energy = spectrum.bands16.getOrElse(specIdx) { 0f }
                val barH = energy * usableH * 0.72f
                drawLine(
                    color = SpatialCyan.copy(alpha = 0.18f),
                    start = Offset(x, size.height - botPad),
                    end = Offset(x, size.height - botPad - barH),
                    strokeWidth = (stepX * 0.35f).coerceIn(3f, 12f),
                    cap = StrokeCap.Round
                )

                if (bandCount == 8 || i % 2 == 0) {
                    val freqText = displayLabels.getOrElse(i) { "" }
                    val measured = textMeasurer.measure(
                        text = freqText,
                        style = TextStyle(color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(x - measured.size.width / 2f, size.height - botPad + 6f)
                    )
                }
            }

            val points = displayValues.mapIndexed { idx, db ->
                val x = hPad + idx * stepX
                val norm = (if (enabled) db else 0f) / 15f
                val y = (midY - norm * (usableH * 0.45f)).coerceIn(topPad, size.height - botPad)
                Offset(x, y)
            }

            if (points.isNotEmpty()) {
                val path = Path()
                val fillPath = Path()
                path.moveTo(points.first().x, points.first().y)
                fillPath.moveTo(points.first().x, size.height - botPad)
                fillPath.lineTo(points.first().x, points.first().y)

                for (i in 0 until points.size - 1) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val ctrlX = (p0.x + p1.x) / 2f
                    path.cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                    fillPath.cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                }
                fillPath.lineTo(points.last().x, size.height - botPad)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            (if (enabled) SpatialCyan else Color.Gray).copy(alpha = 0.34f),
                            EmeraldPrimary.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        startY = topPad,
                        endY = size.height - botPad
                    )
                )
                drawPath(
                    path = path,
                    color = if (enabled) Color(0xFF9DF3FF) else Color.Gray,
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )

                // Draggable white circular nodes + dB text above nodes
                points.forEachIndexed { idx, pt ->
                    drawCircle(
                        color = (if (enabled) SpatialCyan else Color.Gray).copy(alpha = 0.35f),
                        center = pt,
                        radius = 10f
                    )
                    drawCircle(
                        color = if (enabled) Color.White else Color.Gray,
                        center = pt,
                        radius = 5.5f
                    )

                    val showDbLabel = bandCount == 8 || idx % 2 == 0
                    if (showDbLabel) {
                        val dbVal = displayValues.getOrElse(idx) { 0f }
                        val dbStr = String.format(Locale.US, "%.1fdB", dbVal)
                        val measuredDb = textMeasurer.measure(
                            text = dbStr,
                            style = TextStyle(
                                color = if (enabled) Color(0xFFD8F6FF) else TextSecondary,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        drawText(
                            textLayoutResult = measuredDb,
                            topLeft = Offset(
                                (pt.x - measuredDb.size.width / 2f).coerceIn(4f, size.width - measuredDb.size.width - 4f),
                                (pt.y - measuredDb.size.height - 9f).coerceAtLeast(4f)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryBadgeRow(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianCard,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(value, style = MaterialTheme.typography.labelMedium, color = EmeraldBright)
        }
    }
}

@Composable
fun SpatialSoundstageSphere(
    azimuthDeg: Float,
    elevationDeg: Float,
    spatialWidth: Float,
    spectrum: AudioSpectrumSnapshot,
    enabled: Boolean,
    onDragCoordinates: (Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(ObsidianBlack)
            .border(1.dp, if (enabled) EmeraldPrimary.copy(alpha = 0.5f) else GlassBorder, CircleShape)
            .pointerInput(enabled) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxR = min(cx, cy) * 0.86f
                    val dx = change.position.x - cx
                    val dy = change.position.y - cy
                    val dist = hypot(dx, dy).coerceAtMost(maxR)
                    val angleRad = atan2(dy, dx)
                    val deg = ((Math.toDegrees(angleRad.toDouble()).toFloat() + 90f + 540f) % 360f) - 180f
                    val elev = ((1f - (dist / maxR)) * 90f).coerceIn(0f, 90f)
                    onDragCoordinates(deg, elev, (0.4f + (dist / maxR) * 0.6f).coerceIn(0.4f, 1f))
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = min(cx, cy) * 0.85f

            listOf(1.0f, 0.68f, 0.35f).forEach { scale ->
                drawCircle(
                    color = EmeraldPrimary.copy(alpha = 0.22f),
                    center = Offset(cx, cy),
                    radius = r * scale,
                    style = Stroke(width = 1.5f)
                )
            }
            drawLine(color = GlassBorder, start = Offset(cx - r, cy), end = Offset(cx + r, cy))
            drawLine(color = GlassBorder, start = Offset(cx, cy - r), end = Offset(cx, cy + r))

            // Atmos virtual speakers
            val speakers = listOf(-30f, 0f, 30f, -100f, 100f, -145f, 145f)
            speakers.forEachIndexed { idx, deg ->
                val rad = Math.toRadians((deg - 90f).toDouble()).toFloat()
                val energy = spectrum.bands16.getOrElse(idx * 2) { 0f }
                val sx = cx + cos(rad) * r * (0.6f + spatialWidth * 0.38f)
                val sy = cy + sin(rad) * r * (0.6f + spatialWidth * 0.38f)
                drawCircle(
                    color = if (enabled) EmeraldPrimary.copy(alpha = 0.55f + energy * 0.45f) else Color.Gray,
                    center = Offset(sx, sy),
                    radius = 4.5f + energy * 4f
                )
            }

            // Draggable focal sound orb
            val orbRad = Math.toRadians((azimuthDeg - 90f).toDouble()).toFloat()
            val orbDist = (1f - elevationDeg / 90f) * r * 0.86f
            val ox = cx + cos(orbRad) * orbDist
            val oy = cy + sin(orbRad) * orbDist
            drawLine(
                color = SpatialCyan.copy(alpha = 0.45f),
                start = Offset(cx, cy),
                end = Offset(ox, oy),
                strokeWidth = 2f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SpatialCyan.copy(alpha = 0.7f), Color.Transparent),
                    center = Offset(ox, oy),
                    radius = 22f
                ),
                center = Offset(ox, oy),
                radius = 22f
            )
            drawCircle(color = if (enabled) SpatialCyan else Color.Gray, center = Offset(ox, oy), radius = 8f)
            drawCircle(color = Color.White, center = Offset(cx, cy), radius = 5f)
        }
    }
}

@Composable
private fun VerticalEqBandFader(
    label: String,
    gainDb: Float,
    enabled: Boolean,
    onGainChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .width(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCard)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "${if (gainDb >= 0f) "+" else ""}${gainDb.roundToInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled && gainDb != 0f) EmeraldBright else TextSecondary,
            textAlign = TextAlign.Center
        )

        Box(
            modifier = Modifier
                .width(40.dp)
                .height(142.dp)
                .pointerInput(enabled) {
                    detectDragGestures { change, _ ->
                        if (!enabled) return@detectDragGestures
                        change.consume()
                        val frac = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                        val db = (frac * 30f - 15f).coerceIn(-15f, 15f)
                        onGainChange(db)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackX = size.width / 2f
                val topPad = 10f
                val botPad = size.height - 10f
                val midY = (topPad + botPad) / 2f
                val norm = (gainDb + 15f) / 30f
                val thumbY = botPad - norm * (botPad - topPad)

                // Track background
                drawLine(
                    color = Color.White.copy(alpha = 0.14f),
                    start = Offset(trackX, topPad),
                    end = Offset(trackX, botPad),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )

                // Active gain fill from 0dB line
                drawLine(
                    color = if (enabled) EmeraldPrimary else Color.Gray,
                    start = Offset(trackX, midY),
                    end = Offset(trackX, thumbY),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )

                // Thumb
                drawCircle(
                    color = if (enabled) Color.White else Color.Gray,
                    center = Offset(trackX, thumbY),
                    radius = 9f
                )
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
            color = TextSecondary,
            maxLines = 1
        )
    }
}
