package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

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
    onReverbChange: (ReverbRoomMode) -> Unit,
    onResetFlat: () -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var customPresetName by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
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
        // Header + Dolby Atmos Spatial Status Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianElevated,
            border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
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
                                text = "Dolby Atmos & 3D Sound Image",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = audioState.hardwareStatus.immersiveLevelLabel +
                                    if (audioState.hardwareStatus.isSpatializerEnabled) " • HW Active" else " • DSP Engine",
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

                // Interactive 3D Soundstage Radar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpatialSoundstageSphere(
                        azimuthDeg = audioState.spatialAzimuthDeg,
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
                        TelemetryBadgeRow("Azimuth", "${audioState.spatialAzimuthDeg.roundToInt()}°")
                        TelemetryBadgeRow("Elevation", "${audioState.spatialElevationDeg.roundToInt()}° Atmos")
                        TelemetryBadgeRow("Width", "${(audioState.spatialWidth * 100).roundToInt()}%")
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Drag the cyan orb to reposition the 3D soundstage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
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
                        border = androidx.compose.foundation.BorderStroke(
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

        // 16-Band Equalizer Panel
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianElevated,
            border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = EmeraldPrimary)
                        Column {
                            Text(
                                text = "16-Band Studio Equalizer",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "${audioState.activePresetName} • ±15 dB",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldBright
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

                // Live Frequency Response Spline + FFT Backdrop
                EqSplinePreviewCanvas(
                    bandsDb = audioState.bandsDb,
                    spectrum = spectrum,
                    enabled = audioState.eqEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBlack)
                        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                )

                // Scrollable 16-band vertical faders
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EqPresetsCatalog.bandLabels.forEachIndexed { idx, freqLabel ->
                        val gain = audioState.bandsDb.getOrElse(idx) { 0f }
                        VerticalEqBandFader(
                            label = freqLabel,
                            gainDb = gain,
                            enabled = audioState.eqEnabled,
                            onGainChange = { onBandChange(idx, it) }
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
private fun EqSplinePreviewCanvas(
    bandsDb: List<Float>,
    spectrum: AudioSpectrumSnapshot,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
        val midY = size.height / 2f
        // Zero dB center line
        drawLine(
            color = Color.White.copy(alpha = 0.14f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.2f
        )

        val count = 16
        val stepX = size.width / (count - 1).coerceAtLeast(1)

        // Real-time FFT backdrop bars
        for (i in 0 until count) {
            val energy = spectrum.bands16.getOrElse(i) { 0f }
            val barH = energy * size.height * 0.85f
            val bx = i * stepX
            drawLine(
                color = SpatialCyan.copy(alpha = 0.22f),
                start = Offset(bx, size.height),
                end = Offset(bx, size.height - barH),
                strokeWidth = (stepX * 0.45f).coerceAtLeast(4f),
                cap = StrokeCap.Round
            )
        }

        // Smooth spline curve for 16 EQ bands
        val path = Path()
        val fillPath = Path()
        val points = bandsDb.mapIndexed { idx, db ->
            val x = idx * stepX
            val norm = (if (enabled) db else 0f) / 15f
            val y = (midY - norm * (size.height * 0.44f)).coerceIn(4f, size.height - 4f)
            Offset(x, y)
        }

        if (points.isNotEmpty()) {
            path.moveTo(points.first().x, points.first().y)
            fillPath.moveTo(points.first().x, size.height)
            fillPath.lineTo(points.first().x, points.first().y)
            for (i in 0 until points.size - 1) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val ctrlX = (p0.x + p1.x) / 2f
                path.cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                fillPath.cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
            }
            fillPath.lineTo(points.last().x, size.height)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        (if (enabled) EmeraldPrimary else Color.Gray).copy(alpha = 0.28f),
                        Color.Transparent
                    )
                )
            )
            drawPath(
                path = path,
                color = if (enabled) EmeraldBright else Color.Gray,
                style = Stroke(width = 3.2f, cap = StrokeCap.Round)
            )
            points.forEach { pt ->
                drawCircle(
                    color = if (enabled) Color.White else Color.Gray,
                    center = pt,
                    radius = 3.2f
                )
            }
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
