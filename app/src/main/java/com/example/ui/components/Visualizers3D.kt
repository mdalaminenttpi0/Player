package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.audio.AudioSpectrumSnapshot
import com.example.data.model.VisualizerTheme
import com.example.ui.theme.AtmosGold
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.SpatialCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun Visualizer3DStage(
    theme: VisualizerTheme,
    spectrum: AudioSpectrumSnapshot,
    isPlaying: Boolean,
    azimuthDeg: Float,
    elevationDeg: Float,
    spatialWidth: Float,
    dolbyAtmosEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "visualizer_3d_anim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val vinylSpin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinyl_spin"
    )

    val activeLevel = if (isPlaying) 1f else 0.22f

    Canvas(modifier = modifier.fillMaxSize()) {
        when (theme) {
            VisualizerTheme.ORBITAL_3D -> drawOrbitalSphere3D(
                spectrum = spectrum,
                phase = phase,
                activeLevel = activeLevel,
                azimuthDeg = azimuthDeg,
                elevationDeg = elevationDeg,
                dolbyAtmosEnabled = dolbyAtmosEnabled
            )
            VisualizerTheme.CYBER_BARS_3D -> drawCyberBars3D(
                spectrum = spectrum,
                phase = phase,
                activeLevel = activeLevel
            )
            VisualizerTheme.EMERALD_AURORA -> drawEmeraldAurora3D(
                spectrum = spectrum,
                phase = phase,
                activeLevel = activeLevel
            )
            VisualizerTheme.VINYL_TURNTABLE_3D -> drawVinylTurntable3D(
                spectrum = spectrum,
                spinAngle = if (isPlaying) vinylSpin else 0f,
                isPlaying = isPlaying,
                activeLevel = activeLevel,
                dolbyAtmosEnabled = dolbyAtmosEnabled
            )
            VisualizerTheme.ATMOS_SOUNDFIELD -> drawAtmosSoundfield3D(
                spectrum = spectrum,
                phase = phase,
                azimuthDeg = azimuthDeg,
                elevationDeg = elevationDeg,
                spatialWidth = spatialWidth,
                activeLevel = activeLevel
            )
            VisualizerTheme.COSMIC_PULSE -> drawCosmicPulse3D(
                spectrum = spectrum,
                phase = phase,
                activeLevel = activeLevel
            )
        }
    }
}

private fun DrawScope.drawOrbitalSphere3D(
    spectrum: AudioSpectrumSnapshot,
    phase: Float,
    activeLevel: Float,
    azimuthDeg: Float,
    elevationDeg: Float,
    dolbyAtmosEnabled: Boolean
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val baseR = min(size.width, size.height) * 0.30f
    val bassBoost = spectrum.bassEnergy * activeLevel

    // Deep ambient halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                EmeraldPrimary.copy(alpha = 0.24f + bassBoost * 0.22f),
                SpatialCyan.copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = baseR * 1.9f
        ),
        center = Offset(cx, cy),
        radius = baseR * 1.9f
    )

    val yaw = phase + Math.toRadians(azimuthDeg.toDouble()).toFloat() * 0.5f
    val pitch = 0.38f + Math.toRadians(elevationDeg.toDouble()).toFloat() * 0.35f

    // Project 3D meridian and latitude rings
    val rings = 6
    for (r in 0 until rings) {
        val latAngle = (r.toFloat() / rings) * PI.toFloat() - (PI.toFloat() / 2f)
        val bandEnergy = spectrum.bands16.getOrElse(r * 2) { 0f } * activeLevel
        val ringR = baseR * (1f + bandEnergy * 0.25f) * cos(latAngle)
        val ringY = sin(latAngle) * baseR * (1f + bandEnergy * 0.20f)

        val path = Path()
        val steps = 36
        for (s in 0..steps) {
            val lon = (s.toFloat() / steps) * 2f * PI.toFloat() + yaw
            val x3 = ringR * cos(lon)
            val z3 = ringR * sin(lon)
            val yRot = ringY * cos(pitch) - z3 * sin(pitch)
            val zRot = ringY * sin(pitch) + z3 * cos(pitch)
            val perspective = 1f / (1f - (zRot / (baseR * 4.5f)))
            val px = cx + x3 * perspective
            val py = cy + yRot * perspective
            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
            path = path,
            color = if (r % 2 == 0) EmeraldPrimary.copy(alpha = 0.55f) else SpatialCyan.copy(alpha = 0.45f),
            style = Stroke(width = 2.2f)
        )
    }

    // 32 radial 3D spectrum spikes orbiting the sphere
    val bands = spectrum.bands32
    val spikeCount = 32
    for (i in 0 until spikeCount) {
        val angle = (i.toFloat() / spikeCount) * 2f * PI.toFloat() + phase * 0.6f
        val energy = (bands.getOrElse(i) { 0f } * activeLevel).coerceIn(0.05f, 1f)
        val rInner = baseR * 1.06f
        val rOuter = baseR * (1.14f + energy * 0.62f)

        val x1 = cx + cos(angle) * rInner
        val y1 = cy + sin(angle) * rInner * 0.88f
        val x2 = cx + cos(angle) * rOuter
        val y2 = cy + sin(angle) * rOuter * 0.88f

        val barColor = if (i % 3 == 0) SpatialCyan else if (i % 2 == 0) EmeraldBright else EmeraldPrimary
        drawLine(
            color = barColor.copy(alpha = 0.35f + energy * 0.65f),
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = 5.5f,
            cap = StrokeCap.Round
        )
    }

    // Dolby Atmos overhead height ring
    if (dolbyAtmosEnabled) {
        drawOval(
            color = AtmosGold.copy(alpha = 0.38f + spectrum.trebleEnergy * 0.35f),
            topLeft = Offset(cx - baseR * 1.35f, cy - baseR * 0.42f),
            size = Size(baseR * 2.7f, baseR * 0.84f),
            style = Stroke(width = 2.5f)
        )
    }
}

private fun DrawScope.drawCyberBars3D(
    spectrum: AudioSpectrumSnapshot,
    phase: Float,
    activeLevel: Float
) {
    val bands = spectrum.bands16
    val count = 16
    val marginX = size.width * 0.08f
    val usableW = size.width - marginX * 2f
    val slotW = usableW / count
    val barW = slotW * 0.62f
    val depthDx = barW * 0.32f
    val depthDy = barW * 0.22f
    val baseY = size.height * 0.78f
    val maxH = size.height * 0.52f

    // Perspective floor grid
    for (g in 0..4) {
        val gy = baseY + g * (size.height * 0.045f)
        drawLine(
            color = EmeraldPrimary.copy(alpha = 0.16f - g * 0.03f),
            start = Offset(marginX * 0.5f, gy),
            end = Offset(size.width - marginX * 0.5f, gy),
            strokeWidth = 1.5f
        )
    }

    for (i in 0 until count) {
        val idleWave = 0.10f + 0.05f * sin(phase * 2f + i * 0.5f)
        val mag = (bands.getOrElse(i) { 0f } * activeLevel).coerceAtLeast(idleWave)
        val h = (mag * maxH).coerceAtLeast(10f)
        val x = marginX + i * slotW + (slotW - barW) * 0.5f
        val topY = baseY - h

        val frontColor = if (i < 5) EmeraldPrimary else if (i < 11) EmeraldBright else SpatialCyan
        // Front face
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(frontColor, frontColor.copy(alpha = 0.35f)),
                startY = topY,
                endY = baseY
            ),
            topLeft = Offset(x, topY),
            size = Size(barW, h)
        )

        // 3D Top cap polygon
        val topCap = Path().apply {
            moveTo(x, topY)
            lineTo(x + depthDx, topY - depthDy)
            lineTo(x + barW + depthDx, topY - depthDy)
            lineTo(x + barW, topY)
            close()
        }
        drawPath(topCap, color = Color.White.copy(alpha = 0.75f))

        // 3D Right side face
        val sideFace = Path().apply {
            moveTo(x + barW, topY)
            lineTo(x + barW + depthDx, topY - depthDy)
            lineTo(x + barW + depthDx, baseY - depthDy)
            lineTo(x + barW, baseY)
            close()
        }
        drawPath(sideFace, color = frontColor.copy(alpha = 0.45f))

        // Floor mirror reflection
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(frontColor.copy(alpha = 0.25f), Color.Transparent),
                startY = baseY + 4f,
                endY = baseY + h * 0.26f + 4f
            ),
            topLeft = Offset(x, baseY + 4f),
            size = Size(barW, h * 0.26f)
        )
    }
}

private fun DrawScope.drawEmeraldAurora3D(
    spectrum: AudioSpectrumSnapshot,
    phase: Float,
    activeLevel: Float
) {
    val cy = size.height * 0.52f
    val ampBase = size.height * 0.24f
    val wavePoints = spectrum.waveform
    val layers = 4

    for (layer in 0 until layers) {
        val path = Path()
        val depthScale = 1f - layer * 0.16f
        val yOffset = (layer - 1.5f) * 18f
        val steps = 48
        for (i in 0 until steps) {
            val x = (i.toFloat() / (steps - 1)) * size.width
            val sample = wavePoints.getOrElse(i) { 0f } * activeLevel
            val harmonic = sin(phase * (1.2f + layer * 0.4f) + i * 0.28f) * (0.14f + spectrum.bassEnergy * 0.35f)
            val y = cy + yOffset + (sample * 0.85f + harmonic) * ampBase * depthScale
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val color = when (layer) {
            0 -> EmeraldBright
            1 -> SpatialCyan
            2 -> EmeraldPrimary
            else -> NeonViolet
        }
        drawPath(
            path = path,
            color = color.copy(alpha = 0.72f - layer * 0.12f),
            style = Stroke(width = 7f - layer * 1.2f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawVinylTurntable3D(
    spectrum: AudioSpectrumSnapshot,
    spinAngle: Float,
    isPlaying: Boolean,
    activeLevel: Float,
    dolbyAtmosEnabled: Boolean
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val discR = min(size.width, size.height) * 0.34f
    val bass = spectrum.bassEnergy * activeLevel

    // Outer ambient studio glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                EmeraldPrimary.copy(alpha = 0.22f + bass * 0.22f),
                SpatialCyan.copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = discR * 1.65f
        ),
        center = Offset(cx, cy),
        radius = discR * 1.65f
    )

    // 32-band circular spectrum halo around the vinyl platter
    val bands = spectrum.bands32
    for (i in 0 until 32) {
        val angle = (i.toFloat() / 32f) * 2f * PI.toFloat() - (PI.toFloat() / 2f)
        val energy = (bands.getOrElse(i) { 0f } * activeLevel).coerceAtLeast(0.05f)
        val r1 = discR * 1.07f
        val r2 = discR * (1.11f + energy * 0.28f)
        drawLine(
            color = if (i % 2 == 0) EmeraldPrimary.copy(alpha = 0.45f + energy * 0.55f)
            else SpatialCyan.copy(alpha = 0.35f + energy * 0.55f),
            start = Offset(cx + cos(angle) * r1, cy + sin(angle) * r1),
            end = Offset(cx + cos(angle) * r2, cy + sin(angle) * r2),
            strokeWidth = 4.5f,
            cap = StrokeCap.Round
        )
    }

    // Rotating vinyl disc with anisotropic specular reflection
    rotate(degrees = spinAngle, pivot = Offset(cx, cy)) {
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color(0xFF1E242B),
                    Color(0xFF3E4752),
                    Color(0xFF1A1F26),
                    Color(0xFF47515E),
                    Color(0xFF1E242B)
                ),
                center = Offset(cx, cy)
            ),
            center = Offset(cx, cy),
            radius = discR
        )

        // Concentric micro-grooves
        for (g in 1..9) {
            val gr = discR * (0.44f + g * 0.055f)
            drawCircle(
                color = Color.White.copy(alpha = if (g % 3 == 0) 0.14f else 0.06f),
                center = Offset(cx, cy),
                radius = gr,
                style = Stroke(width = 1.2f)
            )
        }

        // Center studio label & spindle
        drawCircle(
            color = ObsidianCard,
            center = Offset(cx, cy),
            radius = discR * 0.34f
        )
        drawCircle(
            color = if (dolbyAtmosEnabled) EmeraldPrimary else Color.Gray,
            center = Offset(cx, cy),
            radius = discR * 0.33f,
            style = Stroke(width = 3f)
        )
        drawCircle(
            color = Color(0xFF0A0D10),
            center = Offset(cx, cy),
            radius = discR * 0.08f
        )
    }

    // Center glowing emerald prism ring
    drawCircle(
        color = EmeraldBright.copy(alpha = 0.55f + bass * 0.4f),
        center = Offset(cx, cy),
        radius = discR * 0.14f,
        style = Stroke(width = 3f)
    )

    // Pivoting Tonearm (top-right pivot matching screenshot aesthetic)
    val pivot = Offset(cx + discR * 0.92f, cy - discR * 0.88f)
    drawCircle(color = Color(0xFF707B88), center = pivot, radius = discR * 0.13f)
    drawCircle(color = Color(0xFF282F38), center = pivot, radius = discR * 0.06f)

    val armAngleDeg = if (isPlaying) 24f else 6f
    rotate(degrees = armAngleDeg, pivot = pivot) {
        val elbow = Offset(pivot.x - discR * 0.04f, pivot.y + discR * 0.72f)
        val head = Offset(elbow.x - discR * 0.24f, elbow.y + discR * 0.26f)
        drawLine(
            color = Color(0xFFB8C2CE),
            start = pivot,
            end = elbow,
            strokeWidth = 7f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFD0D8E2),
            start = elbow,
            end = head,
            strokeWidth = 6f,
            cap = StrokeCap.Round
        )
        drawRoundRect(
            color = EmeraldPrimary,
            topLeft = Offset(head.x - 10f, head.y - 6f),
            size = Size(20f, 14f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}

private fun DrawScope.drawAtmosSoundfield3D(
    spectrum: AudioSpectrumSnapshot,
    phase: Float,
    azimuthDeg: Float,
    elevationDeg: Float,
    spatialWidth: Float,
    activeLevel: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = min(size.width, size.height) * 0.36f

    // Concentric room soundstage rings
    listOf(1.0f, 0.72f, 0.44f).forEachIndexed { idx, scale ->
        drawCircle(
            color = EmeraldPrimary.copy(alpha = 0.26f - idx * 0.05f),
            center = Offset(cx, cy),
            radius = radius * scale,
            style = Stroke(width = 1.8f)
        )
    }

    // 7.1.4 Dolby Atmos Virtual Speaker Nodes
    val speakerAngles = listOf(
        -30f to 0.95f, 0f to 0.95f, 30f to 0.95f,
        -95f to 0.92f, 95f to 0.92f,
        -140f to 0.95f, 140f to 0.95f,
        -45f to 0.54f, 45f to 0.54f // Overhead Atmos height channels
    )
    speakerAngles.forEachIndexed { idx, (deg, ringFactor) ->
        val rad = Math.toRadians((deg - 90f).toDouble()).toFloat()
        val energy = spectrum.bands16.getOrElse((idx * 2) % 16) { 0f } * activeLevel
        val sx = cx + cos(rad) * radius * ringFactor * (0.65f + spatialWidth * 0.35f)
        val sy = cy + sin(rad) * radius * ringFactor * (0.65f + spatialWidth * 0.35f)
        val isOverhead = idx >= 7

        drawLine(
            color = (if (isOverhead) AtmosGold else SpatialCyan).copy(alpha = 0.18f + energy * 0.45f),
            start = Offset(cx, cy),
            end = Offset(sx, sy),
            strokeWidth = 2.5f
        )
        drawCircle(
            color = if (isOverhead) AtmosGold else EmeraldBright,
            center = Offset(sx, sy),
            radius = 8f + energy * 10f
        )
    }

    // Focal 3D Sound Source orb controlled by Azimuth & Elevation
    val focusRad = Math.toRadians((azimuthDeg - 90f).toDouble()).toFloat()
    val elevDist = (1f - (elevationDeg / 90f) * 0.72f) * radius * 0.86f
    val fx = cx + cos(focusRad) * elevDist
    val fy = cy + sin(focusRad) * elevDist

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(SpatialCyan.copy(alpha = 0.75f), Color.Transparent),
            center = Offset(fx, fy),
            radius = 36f + sin(phase) * 6f
        ),
        center = Offset(fx, fy),
        radius = 36f + sin(phase) * 6f
    )
    drawCircle(color = Color.White, center = Offset(fx, fy), radius = 9f)
}

private fun DrawScope.drawCosmicPulse3D(
    spectrum: AudioSpectrumSnapshot,
    phase: Float,
    activeLevel: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = min(size.width, size.height) * 0.44f
    val bass = spectrum.bassEnergy * activeLevel
    val treble = spectrum.trebleEnergy * activeLevel

    // Shockwave rings
    for (ring in 0..4) {
        val t = ((phase / (2f * PI.toFloat())) + ring * 0.2f) % 1f
        val r = maxR * t * (0.85f + bass * 0.35f)
        drawCircle(
            color = (if (ring % 2 == 0) EmeraldPrimary else SpatialCyan).copy(alpha = (1f - t) * 0.55f),
            center = Offset(cx, cy),
            radius = r,
            style = Stroke(width = 3.5f * (1f - t) + 1f)
        )
    }

    // 36 projected star particles
    for (i in 0 until 36) {
        val angle = i * 0.618033f * 2f * PI.toFloat() + phase * 0.3f
        val depth = ((i * 0.17f + phase * 0.25f) % 1f)
        val dist = depth * maxR * (0.9f + treble * 0.3f)
        val px = cx + cos(angle) * dist
        val py = cy + sin(angle) * dist
        val dotR = 2f + depth * 6f + spectrum.bands16[i % 16] * 5f * activeLevel
        drawCircle(
            color = when (i % 3) {
                0 -> EmeraldBright
                1 -> SpatialCyan
                else -> AtmosGold
            }.copy(alpha = 0.35f + depth * 0.65f),
            center = Offset(px, py),
            radius = dotR
        )
    }
}
