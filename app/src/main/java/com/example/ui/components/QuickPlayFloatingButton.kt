package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaEntry
import com.example.data.model.MediaType
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.SpatialCyan
import kotlin.math.roundToInt

/**
 * Compact, freely draggable Quick Play floating icon button so users can jump back
 * into their active video/audio stream from anywhere in the library/settings without
 * blocking underlying cards or controls.
 */
@Composable
fun QuickPlayFloatingButton(
    entry: MediaEntry,
    isPlaying: Boolean,
    initialXFraction: Float = 1f,
    initialYFraction: Float = 1f,
    onPositionChanged: (Float, Float) -> Unit = { _, _ -> },
    onQuickPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVideo = entry.mediaType == MediaType.VIDEO
    val accent = if (isVideo) EmeraldPrimary else SpatialCyan
    val brightAccent = if (isVideo) EmeraldBright else Color(0xFF70F3FF)

    // Normalized coordinates (0f..1f within safe viewport) persisted in DataStore
    // so dragged position survives navigation, configuration changes, and app restarts.
    var xFraction by rememberSaveable { mutableFloatStateOf(initialXFraction.coerceIn(0f, 1f)) }
    var yFraction by rememberSaveable { mutableFloatStateOf(initialYFraction.coerceIn(0f, 1f)) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(initialXFraction, initialYFraction) {
        if (!isDragging) {
            xFraction = initialXFraction.coerceIn(0f, 1f)
            yFraction = initialYFraction.coerceIn(0f, 1f)
        }
    }

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.1f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "quick_play_drag_scale"
    )

    val pulseTransition = rememberInfiniteTransition(label = "quick_play_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "quick_play_pulse_alpha"
    )

    val buttonSize = 56.dp
    val edgeMargin = 16.dp
    val density = LocalDensity.current
    val quickPlayCd = stringResource(R.string.cd_quick_play, entry.title)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val buttonSizePx = with(density) { buttonSize.toPx() }
        val marginPx = with(density) { edgeMargin.toPx() }
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }

        val availableW = (maxWidthPx - buttonSizePx - marginPx * 2f).coerceAtLeast(0f)
        val availableH = (maxHeightPx - buttonSizePx - marginPx * 2f).coerceAtLeast(0f)

        val offsetX = (marginPx + xFraction.coerceIn(0f, 1f) * availableW).roundToInt()
        val offsetY = (marginPx + yFraction.coerceIn(0f, 1f) * availableH).roundToInt()

        val borderAlpha = when {
            isDragging -> 1f
            isPlaying -> pulseAlpha
            else -> 0.72f
        }

        Surface(
            shape = CircleShape,
            color = ObsidianElevated.copy(alpha = 0.94f),
            border = BorderStroke(
                width = if (isDragging) 2.dp else 1.5.dp,
                color = accent.copy(alpha = borderAlpha)
            ),
            shadowElevation = if (isDragging) 14.dp else 8.dp,
            modifier = Modifier
                .offset { IntOffset(offsetX, offsetY) }
                .size(buttonSize)
                .graphicsLayer {
                    scaleX = dragScale
                    scaleY = dragScale
                }
                .shadow(
                    elevation = if (isDragging) 14.dp else 8.dp,
                    shape = CircleShape,
                    ambientColor = accent,
                    spotColor = accent
                )
                .clip(CircleShape)
                .pointerInput(availableW, availableH) {
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = {
                            isDragging = false
                            onPositionChanged(xFraction, yFraction)
                        },
                        onDragCancel = {
                            isDragging = false
                            onPositionChanged(xFraction, yFraction)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (availableW > 0f) {
                                xFraction = ((xFraction * availableW + dragAmount.x) / availableW)
                                    .coerceIn(0f, 1f)
                            }
                            if (availableH > 0f) {
                                yFraction = ((yFraction * availableH + dragAmount.y) / availableH)
                                    .coerceIn(0f, 1f)
                            }
                        }
                    )
                }
                .clickable(onClick = onQuickPlay)
                .semantics {
                    contentDescription = quickPlayCd
                    role = Role.Button
                }
                .testTag("quick_play_button")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = if (isPlaying) 0.30f else 0.18f),
                                ObsidianBlack.copy(alpha = 0.85f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = brightAccent,
                    modifier = Modifier.size(28.dp)
                )

                // Subtle active playback indicator dot inside the orb
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 10.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) accent else accent.copy(alpha = 0.45f))
                )
            }
        }
    }
}
