package com.example.ui.screens

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.OrientationEventListener
import android.view.PixelCopy
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.example.R
import com.example.audio.AudioSpectrumSnapshot
import com.example.audio.SpatialAudioState
import com.example.data.model.AspectRatioMode
import com.example.data.model.DecoderMode
import com.example.data.model.MediaType
import com.example.data.model.PlayerPreferences
import com.example.data.model.StatusOverlayPosition
import com.example.data.model.VisualEnhancerPreset
import com.example.data.model.VisualizerTheme
import com.example.ui.PlayerDrawerRoute
import com.example.ui.PlayerUiState
import com.example.ui.PlayerViewModel
import com.example.ui.components.PlayerOverlayDrawerHost
import com.example.ui.components.Visualizer3DStage
import com.example.ui.formatTime
import com.example.video.AuraRuntimeVideoEffect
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
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureHudType {
    NONE,
    BRIGHTNESS,
    VOLUME,
    SEEK,
    ZOOM,
    DOUBLE_TAP_BACK,
    DOUBLE_TAP_FORWARD
}

@UnstableApi
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    onNavigateBack: () -> Unit,
    onOpenSubtitlePicker: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenAudioOutputPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferencesFlow.collectAsStateWithLifecycle()
    val spectrum by viewModel.spectrumFlow.collectAsStateWithLifecycle()
    val spatialState by viewModel.spatialAudioState.collectAsStateWithLifecycle()
    val live8dAzimuth by viewModel.live8dAzimuthFlow.collectAsStateWithLifecycle()
    val queue by viewModel.libraryFlow.collectAsStateWithLifecycle()
    val eqPresets by viewModel.eqPresetsFlow.collectAsStateWithLifecycle()
    val player by viewModel.playerFlow.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current

    // Apply window brightness cleanly
    LaunchedEffect(uiState.brightnessPercent) {
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = (uiState.brightnessPercent / 100f).coerceIn(0.02f, 1.0f)
            win.attributes = lp
        }
    }

    // Keep screen awake during video playback
    DisposableEffect(uiState.isPlaying, uiState.isAudioOnlyMode) {
        if (uiState.isPlaying && !uiState.isAudioOnlyMode) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Request highest display refresh rate when MEMC motion smoothing is active
    DisposableEffect(uiState.enhancerConfig.hasMemc, activity) {
        val win = activity?.window
        if (win != null && uiState.enhancerConfig.hasMemc) {
            val lp = win.attributes
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val display = runCatching { view.display }.getOrNull()
                    ?: context.getSystemService(DisplayManager::class.java)
                        ?.getDisplay(Display.DEFAULT_DISPLAY)
                val modes = runCatching { display?.supportedModes }.getOrNull()
                val activeMode = runCatching { display?.mode }.getOrNull()
                val bestMode = modes
                    ?.filter { activeMode == null || (it.physicalWidth == activeMode.physicalWidth && it.physicalHeight == activeMode.physicalHeight) }
                    ?.maxByOrNull { it.refreshRate }
                    ?: modes?.maxByOrNull { it.refreshRate }
                if (bestMode != null) {
                    lp.preferredDisplayModeId = bestMode.modeId
                    lp.preferredRefreshRate = bestMode.refreshRate
                    win.attributes = lp
                }
            } else {
                lp.preferredRefreshRate = 120f
                win.attributes = lp
            }
        }
        onDispose {
            if (win != null) {
                val lp = win.attributes
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    lp.preferredDisplayModeId = 0
                }
                lp.preferredRefreshRate = 0f
                win.attributes = lp
            }
        }
    }

    var activeHud by remember { mutableStateOf(GestureHudType.NONE) }
    var isZoomGestureActive by remember { mutableStateOf(false) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var controlsInteractionTick by remember { mutableIntStateOf(0) }
    var showZoomResetPill by remember(uiState.currentMedia?.id) { mutableStateOf(false) }
    var seekPreviewMs by remember { mutableLongStateOf(0L) }
    var hudText by remember { mutableStateOf("") }
    var pinchScale by remember(uiState.currentMedia?.id) {
        mutableFloatStateOf(1f)
    }
    var panOffset by remember(uiState.currentMedia?.id) {
        mutableStateOf(Offset.Zero)
    }

    // Bump controls idle timer whenever user finishes with any tool drawer
    var prevDrawer by remember { mutableStateOf(uiState.activeDrawer) }
    LaunchedEffect(uiState.activeDrawer) {
        if (prevDrawer != PlayerDrawerRoute.NONE && uiState.activeDrawer == PlayerDrawerRoute.NONE) {
            controlsInteractionTick++
        }
        prevDrawer = uiState.activeDrawer
    }

    // Auto-hide HUD controls & all tools after inactivity
    LaunchedEffect(
        uiState.isControlsVisible,
        uiState.isPlaying,
        uiState.activeDrawer,
        uiState.isAudioOnlyMode,
        controlsInteractionTick,
        isZoomGestureActive
    ) {
        if (uiState.isControlsVisible &&
            uiState.activeDrawer == PlayerDrawerRoute.NONE &&
            !uiState.isAudioOnlyMode &&
            !isZoomGestureActive &&
            (uiState.isPlaying || uiState.isControlsLocked)
        ) {
            delay(3000L)
            viewModel.setControlsVisible(false)
        }
    }

    // Auto-hide zoom reset pill after zoom inactivity even when paused
    LaunchedEffect(pinchScale, isZoomGestureActive, hudInteractionTick) {
        if (abs(pinchScale - 1f) > 0.02f) {
            showZoomResetPill = true
            if (!isZoomGestureActive) {
                delay(2500L)
                showZoomResetPill = false
            }
        } else {
            showZoomResetPill = false
        }
    }

    // Transient HUD status message
    LaunchedEffect(uiState.statusMessage) {
        if (uiState.statusMessage != null) {
            delay(2500L)
            viewModel.clearStatusMessage()
        }
    }

    BackHandler {
        when {
            uiState.activeDrawer != PlayerDrawerRoute.NONE -> viewModel.closeDrawer()
            uiState.isControlsLocked -> viewModel.setControlsLocked(false)
            else -> {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                onNavigateBack()
            }
        }
    }

    var manualOrientationHold by remember { mutableStateOf(false) }
    var targetManualLandscape by remember { mutableStateOf(false) }

    // Smart Auto-Rotate + Screen Lock orientation freeze:
    // Locking screen controls also locks current orientation; unlocking restores auto-rotate.
    LaunchedEffect(
        preferences.autoRotateEnabled,
        manualOrientationHold,
        uiState.isAudioOnlyMode,
        uiState.isControlsLocked
    ) {
        if (activity != null && !uiState.isAudioOnlyMode) {
            when {
                uiState.isControlsLocked -> {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
                }
                preferences.autoRotateEnabled && !manualOrientationHold -> {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                }
                !preferences.autoRotateEnabled && !manualOrientationHold -> {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
        }
    }

    DisposableEffect(
        activity,
        preferences.autoRotateEnabled,
        manualOrientationHold,
        targetManualLandscape,
        uiState.isControlsLocked
    ) {
        val listener = if (activity != null &&
            !uiState.isControlsLocked &&
            preferences.autoRotateEnabled &&
            manualOrientationHold
        ) {
            object : OrientationEventListener(activity) {
                override fun onOrientationChanged(orientation: Int) {
                    if (orientation == ORIENTATION_UNKNOWN) return
                    val sensorIsLandscape = (orientation in 60..120) || (orientation in 240..300)
                    val sensorIsPortrait = (orientation in 0..30) || (orientation in 330..359) || (orientation in 150..210)
                    if ((targetManualLandscape && sensorIsLandscape) || (!targetManualLandscape && sensorIsPortrait)) {
                        manualOrientationHold = false
                    }
                }
            }.apply { if (canDetectOrientation()) enable() }
        } else null

        onDispose {
            listener?.disable()
        }
    }

    DisposableEffect(activity) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Auto-hide gesture & zoom scale HUD after interaction finishes
    LaunchedEffect(activeHud, hudInteractionTick, isZoomGestureActive) {
        if (!isZoomGestureActive && (
                activeHud == GestureHudType.DOUBLE_TAP_BACK ||
                    activeHud == GestureHudType.DOUBLE_TAP_FORWARD ||
                    activeHud == GestureHudType.ZOOM ||
                    activeHud == GestureHudType.BRIGHTNESS ||
                    activeHud == GestureHudType.VOLUME
                )
        ) {
            val delayMs = if (activeHud == GestureHudType.ZOOM) 1100L else 750L
            delay(delayMs)
            activeHud = GestureHudType.NONE
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val isLandscape = maxWidth > maxHeight

        if (uiState.isAudioOnlyMode) {
            AudioTurntableVisualizerView(
                uiState = uiState,
                activeTheme = preferences.activeVisualizerTheme,
                spectrum = spectrum,
                spatialState = spatialState,
                onBack = {
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    onNavigateBack()
                },
                onBackToVideo = { viewModel.setAudioOnlyMode(false) },
                onOpenTimer = { viewModel.openDrawer(PlayerDrawerRoute.TIMER) },
                onOpenQueue = { viewModel.openDrawer(PlayerDrawerRoute.QUEUE) },
                onOpenEq = { viewModel.openDrawer(PlayerDrawerRoute.EQUALIZER_3D) },
                onSelectVisualizerTheme = { viewModel.setVisualizerTheme(it) },
                onSeekTo = { viewModel.seekTo(it) },
                onToggleMute = { viewModel.toggleMute() },
                onPrevious = { viewModel.previousTrack() },
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onNext = { viewModel.nextTrack() },
                onOpenSpeed = { viewModel.openDrawer(PlayerDrawerRoute.SPEED) }
            )
        } else {
            // VIDEO SURFACE + COLOR GRADING + GESTURE ARENA
            VideoPlaybackSurfaceLayer(
                player = player,
                uiState = uiState,
                visualPreset = preferences.activeVisualPreset,
                longPressVibration = preferences.longPressVibration,
                pinchScale = pinchScale,
                panOffset = panOffset,
                onPinchTransform = { newScale, newPan ->
                    pinchScale = newScale
                    panOffset = newPan
                    isZoomGestureActive = true
                    activeHud = GestureHudType.ZOOM
                    hudText = "${(newScale * 100f).roundToInt()}%"
                    hudInteractionTick++
                    controlsInteractionTick++
                },
                onPanDrag = { newPan ->
                    panOffset = newPan
                    controlsInteractionTick++
                },
                onPinchEnd = {
                    isZoomGestureActive = false
                    hudInteractionTick++
                    controlsInteractionTick++
                },
                onSingleTap = {
                    controlsInteractionTick++
                    viewModel.handleVideoSurfaceTap()
                },
                onDoubleTapLeft = {
                    if (!uiState.isControlsLocked) {
                        viewModel.seekBy(-10_000L)
                        activeHud = GestureHudType.DOUBLE_TAP_BACK
                        hudText = "-10s"
                        hudInteractionTick++
                        controlsInteractionTick++
                    }
                },
                onDoubleTapRight = {
                    if (!uiState.isControlsLocked) {
                        viewModel.seekBy(10_000L)
                        activeHud = GestureHudType.DOUBLE_TAP_FORWARD
                        hudText = "+10s"
                        hudInteractionTick++
                        controlsInteractionTick++
                    }
                },
                onDoubleTapCenter = {
                    if (!uiState.isControlsLocked) {
                        controlsInteractionTick++
                        viewModel.togglePlayPause()
                    }
                },
                onLongPressStart = {
                    if (!uiState.isControlsLocked && preferences.longPressSpeedUp) {
                        if (preferences.longPressVibration) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        viewModel.startLongPressBoost()
                    }
                },
                onLongPressEnd = { viewModel.endLongPressBoost() },
                onBrightnessDrag = { deltaPct ->
                    if (!uiState.isControlsLocked) {
                        val next = (uiState.brightnessPercent + deltaPct).coerceIn(1, 100)
                        viewModel.setBrightnessPercent(next)
                        activeHud = GestureHudType.BRIGHTNESS
                        hudText = "$next%"
                        hudInteractionTick++
                    }
                },
                onVolumeDrag = { deltaPct ->
                    if (!uiState.isControlsLocked) {
                        val next = (uiState.volumeBoostPercent + deltaPct).coerceIn(0, 250)
                        viewModel.setVolumeBoostPercent(next)
                        activeHud = GestureHudType.VOLUME
                        hudText = "$next%"
                        hudInteractionTick++
                    }
                },
                onHorizontalSeekStart = {
                    if (!uiState.isControlsLocked) {
                        seekPreviewMs = uiState.currentPositionMs
                        activeHud = GestureHudType.SEEK
                    }
                },
                onHorizontalSeekDelta = { deltaMs ->
                    if (!uiState.isControlsLocked) {
                        seekPreviewMs = (seekPreviewMs + deltaMs).coerceIn(0L, uiState.durationMs.coerceAtLeast(1L))
                        hudText = formatTime(seekPreviewMs)
                    }
                },
                onHorizontalSeekEnd = {
                    if (!uiState.isControlsLocked && activeHud == GestureHudType.SEEK) {
                        viewModel.seekTo(seekPreviewMs)
                    }
                    activeHud = GestureHudType.NONE
                    controlsInteractionTick++
                },
                onVerticalDragEnd = {
                    hudInteractionTick++
                    controlsInteractionTick++
                }
            )

            // HUD CONTROLS OVERLAY
            VideoControlsOverlay(
                uiState = uiState,
                preferences = preferences,
                pinchScale = pinchScale,
                showZoomResetPill = showZoomResetPill,
                onResetZoom = {
                    pinchScale = 1f
                    panOffset = Offset.Zero
                    isZoomGestureActive = false
                    showZoomResetPill = false
                    activeHud = GestureHudType.ZOOM
                    hudText = "100%"
                    hudInteractionTick++
                    controlsInteractionTick++
                },
                onBack = {
                    manualOrientationHold = false
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    onNavigateBack()
                },
                onCast = {
                    controlsInteractionTick++
                    onOpenAudioOutputPicker()
                },
                onOpenVisualEnhancer = {
                    controlsInteractionTick++
                    viewModel.openDrawer(PlayerDrawerRoute.VISUAL_ENHANCER)
                },
                onOpenAudioTrack = {
                    controlsInteractionTick++
                    viewModel.openDrawer(PlayerDrawerRoute.AUDIO_TRACK)
                },
                onOpenSubtitles = {
                    controlsInteractionTick++
                    viewModel.openDrawer(PlayerDrawerRoute.SUBTITLE)
                },
                onOpenQueue = {
                    controlsInteractionTick++
                    viewModel.openDrawer(PlayerDrawerRoute.QUEUE)
                },
                onOpenMore = {
                    controlsInteractionTick++
                    viewModel.openDrawer(PlayerDrawerRoute.MORE_OPTIONS)
                },
                onToggleRotation = {
                    controlsInteractionTick++
                    activity?.let { act ->
                        val nextLandscape = !isLandscape
                        targetManualLandscape = nextLandscape
                        manualOrientationHold = true
                        act.requestedOrientation = if (nextLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        }
                        viewModel.showToast(if (nextLandscape) "Landscape" else "Portrait")
                    }
                },
                onToggleMute = {
                    controlsInteractionTick++
                    viewModel.toggleMute()
                },
                onSwitchToAudioMode = {
                    controlsInteractionTick++
                    viewModel.setAudioOnlyMode(true)
                },
                onOpenSpeed = {
                    controlsInteractionTick++
                    viewModel.openDrawer(PlayerDrawerRoute.SPEED)
                },
                onOpenTools = {
                    controlsInteractionTick++
                    viewModel.openDrawer(PlayerDrawerRoute.TOOLS_BRIGHTNESS_VOLUME)
                },
                onOpenEq = {
                    controlsInteractionTick++
                    viewModel.openDrawer(PlayerDrawerRoute.EQUALIZER_3D)
                },
                onCaptureFrame = {
                    controlsInteractionTick++
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                        val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        try {
                            PixelCopy.request(
                                activity.window,
                                bmp,
                                { result ->
                                    if (result == PixelCopy.SUCCESS) {
                                        viewModel.saveVideoFrameBitmap(bmp)
                                    } else {
                                        viewModel.showToast("Frame capture unavailable")
                                    }
                                },
                                Handler(Looper.getMainLooper())
                            )
                        } catch (_: Exception) {
                            viewModel.showToast("Frame capture unavailable")
                        }
                    } else {
                        viewModel.showToast("Frame capture requires Android 8+")
                    }
                },
                onSeekTo = {
                    controlsInteractionTick++
                    viewModel.seekTo(it)
                },
                onToggleLock = {
                    controlsInteractionTick++
                    viewModel.setControlsLocked(!uiState.isControlsLocked)
                },
                onSeekBy = {
                    controlsInteractionTick++
                    viewModel.seekBy(it)
                },
                onPrevious = {
                    controlsInteractionTick++
                    viewModel.previousTrack()
                },
                onTogglePlayPause = {
                    controlsInteractionTick++
                    viewModel.togglePlayPause()
                },
                onNext = {
                    controlsInteractionTick++
                    viewModel.nextTrack()
                },
                onAspectRatioClick = {
                    controlsInteractionTick++
                    if (preferences.tapRatioDirectSwitch) viewModel.cycleAspectRatio()
                    else viewModel.openDrawer(PlayerDrawerRoute.RATIO)
                },
                onAspectRatioLongClick = {
                    controlsInteractionTick++
                    viewModel.openDrawer(PlayerDrawerRoute.RATIO)
                }
            )

            // CUSTOMIZABLE LIVE SUBTITLES OVERLAY
            if (uiState.subtitlesEnabled && uiState.currentCues.isNotEmpty()) {
                val bottomPadding = when {
                    uiState.isControlsVisible && !uiState.isControlsLocked -> 124.dp
                    preferences.showTimeBatteryOverlay && preferences.timeBatteryPosition == StatusOverlayPosition.BOTTOM -> 62.dp
                    else -> 28.dp
                }
                LiveSubtitleOverlay(
                    cues = uiState.currentCues,
                    fontSizeSp = preferences.subtitleFontSizeSp,
                    textColor = Color(preferences.subtitleColor.argb),
                    showBackground = preferences.subtitleBackgroundEnabled,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = bottomPadding)
                )
            }

            // LIVE TIME (HH:MM:SS) & BATTERY (%) OVERLAY (Top or Bottom per user choice, including on Screen Lock)
            if (preferences.showTimeBatteryOverlay) {
                val isTop = preferences.timeBatteryPosition == StatusOverlayPosition.TOP
                val controlsPaddingTop = if (isTop && uiState.isControlsVisible && !uiState.isControlsLocked) 104.dp else 10.dp
                val controlsPaddingBottom = if (!isTop && uiState.isControlsVisible && !uiState.isControlsLocked) 114.dp else 12.dp
                TimeBatteryStatusOverlay(
                    modifier = Modifier
                        .align(if (isTop) Alignment.TopCenter else Alignment.BottomCenter)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = controlsPaddingTop, bottom = controlsPaddingBottom)
                )
            }
        }

        // Gesture / Long-press / Buffering HUD Pills
        CenterGestureHudLayer(
            activeHud = activeHud,
            hudText = hudText,
            isBuffering = uiState.isBuffering,
            isLongPressBoosting = uiState.isLongPressBoosting,
            boostSpeed = uiState.playbackSpeed,
            statusMessage = uiState.statusMessage,
            playbackErrorMessage = uiState.playbackErrorMessage,
            onRetryPlayback = { viewModel.retryPlayback() },
            onNextTrack = { viewModel.nextTrack() },
            modifier = Modifier.align(Alignment.Center)
        )

        // Side Panel (Landscape) or Bottom Sheet Panel (Portrait) for all drawers
        if (isLandscape) {
            AnimatedVisibility(
                visible = uiState.activeDrawer != PlayerDrawerRoute.NONE,
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(370.dp)
            ) {
                PlayerOverlayDrawerHost(
                    route = uiState.activeDrawer,
                    uiState = uiState,
                    preferences = preferences,
                    queue = queue,
                    spatialAudioState = spatialState,
                    spectrum = spectrum,
                    eqPresets = eqPresets,
                    onClose = { viewModel.closeDrawer() },
                    onNavigateDrawer = { viewModel.openDrawer(it) },
                    onPlayMedia = { viewModel.playMedia(it) },
                    onMoveQueueItem = { f, t -> viewModel.moveQueueItem(f, t) },
                    onRemoveFromQueue = { viewModel.removeMediaFromLibrary(it) },
                    onRepeatModeChange = { viewModel.setRepeatMode(it) },
                    onSelectAudioTrack = { viewModel.selectAudioTrack(it) },
                    onSelectSubtitleTrack = { viewModel.selectSubtitleTrack(it) },
                    onToggleSubtitles = { viewModel.setSubtitlesEnabled(it) },
                    onOpenSubtitleFile = onOpenSubtitlePicker,
                    onToggleBackgroundAudio = { viewModel.setAudioOnlyMode(!uiState.isAudioOnlyMode) },
                    onEnterPip = {
                        viewModel.closeDrawer()
                        onEnterPip()
                    },
                    onOpenAudioOutputPicker = onOpenAudioOutputPicker,
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onSetAbA = { viewModel.setAbPointA() },
                    onSetAbB = { viewModel.setAbPointB() },
                    onClearAb = { viewModel.clearAbRepeat() },
                    onStartSleepTimer = { viewModel.startSleepTimer(it) },
                    onSpeedChange = { viewModel.setSpeed(it) },
                    onUpdatePrefs = { viewModel.updatePreferences(it) },
                    onAspectRatioChange = { viewModel.setAspectRatio(it) },
                    onVisualPresetChange = { viewModel.setVisualEnhancerPreset(it) },
                    onCustomColorTuning = { c, s, b -> viewModel.setCustomColorTuning(c, s, b) },
                    onEnhancerFeaturesChange = { ai, sh, nr, hdr, memc, c, s, b ->
                        viewModel.updateEnhancerFeatures(ai, sh, nr, hdr, memc, c, s, b)
                    },
                    onToggleSplitCompare = { viewModel.toggleSplitCompare() },
                    onDecoderModesChange = { videoMode, audioMode ->
                        viewModel.setDecoders(videoMode, audioMode)
                    },
                    onBrightnessChange = { viewModel.setBrightnessPercent(it) },
                    onVolumeBoostChange = { viewModel.setVolumeBoostPercent(it) },
                    onShareCurrent = {
                        uiState.currentMedia?.let { media ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, media.title)
                                putExtra(Intent.EXTRA_TEXT, "${media.title}\n${media.uri}")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Media"))
                        }
                    },
                    onApplyEqPreset = { viewModel.applyEqPreset(it) },
                    onEqBandChange = { idx, db -> viewModel.spatialAudioEngine.updateBand(idx, db) },
                    onEqEnabledChange = { viewModel.spatialAudioEngine.setEqEnabled(it) },
                    onDolbyAtmosToggle = { viewModel.spatialAudioEngine.setDolbyAtmosEnabled(it) },
                    onVoiceClarityToggle = { viewModel.spatialAudioEngine.setVoiceClarityEnabled(it) },
                    onBassBoostChange = { viewModel.spatialAudioEngine.setBassBoost(it) },
                    onVirtualizerChange = { viewModel.spatialAudioEngine.setVirtualizer3D(it) },
                    onSpatialCoordinatesChange = { az, el, w -> viewModel.spatialAudioEngine.setSpatialCoordinates(az, el, w) },
                    onToggleSpeakerChannel = { idx -> viewModel.spatialAudioEngine.toggleSpeakerChannel(idx) },
                    onResetSpeakers = { viewModel.spatialAudioEngine.resetSpeakers() },
                    onReverbChange = { viewModel.spatialAudioEngine.setReverbMode(it) },
                    onResetEqFlat = { viewModel.spatialAudioEngine.resetFlat() },
                    onSaveCustomEqPreset = { viewModel.saveCurrentAsCustomEqPreset(it) },
                    onOrbit8dToggle = { viewModel.spatialAudioEngine.setOrbit8dEnabled(it) },
                    onOrbit8dSpeedChange = { viewModel.spatialAudioEngine.setOrbit8dSpeed(it) },
                    live8dAzimuthDeg = live8dAzimuth
                )
            }
        } else {
            AnimatedVisibility(
                visible = uiState.activeDrawer != PlayerDrawerRoute.NONE,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.64f)
                    .navigationBarsPadding()
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = Color(0xF00B1016),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    PlayerOverlayDrawerHost(
                        route = uiState.activeDrawer,
                        uiState = uiState,
                        preferences = preferences,
                        queue = queue,
                        spatialAudioState = spatialState,
                        spectrum = spectrum,
                        eqPresets = eqPresets,
                        onClose = { viewModel.closeDrawer() },
                        onNavigateDrawer = { viewModel.openDrawer(it) },
                        onPlayMedia = { viewModel.playMedia(it) },
                        onMoveQueueItem = { f, t -> viewModel.moveQueueItem(f, t) },
                        onRemoveFromQueue = { viewModel.removeMediaFromLibrary(it) },
                        onRepeatModeChange = { viewModel.setRepeatMode(it) },
                        onSelectAudioTrack = { viewModel.selectAudioTrack(it) },
                        onSelectSubtitleTrack = { viewModel.selectSubtitleTrack(it) },
                        onToggleSubtitles = { viewModel.setSubtitlesEnabled(it) },
                        onOpenSubtitleFile = onOpenSubtitlePicker,
                        onToggleBackgroundAudio = { viewModel.setAudioOnlyMode(!uiState.isAudioOnlyMode) },
                        onEnterPip = {
                            viewModel.closeDrawer()
                            onEnterPip()
                        },
                        onOpenAudioOutputPicker = onOpenAudioOutputPicker,
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onSetAbA = { viewModel.setAbPointA() },
                        onSetAbB = { viewModel.setAbPointB() },
                        onClearAb = { viewModel.clearAbRepeat() },
                        onStartSleepTimer = { viewModel.startSleepTimer(it) },
                        onSpeedChange = { viewModel.setSpeed(it) },
                        onUpdatePrefs = { viewModel.updatePreferences(it) },
                        onAspectRatioChange = { viewModel.setAspectRatio(it) },
                        onVisualPresetChange = { viewModel.setVisualEnhancerPreset(it) },
                        onCustomColorTuning = { c, s, b -> viewModel.setCustomColorTuning(c, s, b) },
                        onEnhancerFeaturesChange = { ai, sh, nr, hdr, memc, c, s, b ->
                            viewModel.updateEnhancerFeatures(ai, sh, nr, hdr, memc, c, s, b)
                        },
                        onToggleSplitCompare = { viewModel.toggleSplitCompare() },
                        onDecoderModesChange = { videoMode, audioMode ->
                            viewModel.setDecoders(videoMode, audioMode)
                        },
                        onBrightnessChange = { viewModel.setBrightnessPercent(it) },
                        onVolumeBoostChange = { viewModel.setVolumeBoostPercent(it) },
                        onShareCurrent = {
                            uiState.currentMedia?.let { media ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, media.title)
                                    putExtra(Intent.EXTRA_TEXT, "${media.title}\n${media.uri}")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Media"))
                            }
                        },
                        onApplyEqPreset = { viewModel.applyEqPreset(it) },
                        onEqBandChange = { idx, db -> viewModel.spatialAudioEngine.updateBand(idx, db) },
                        onEqEnabledChange = { viewModel.spatialAudioEngine.setEqEnabled(it) },
                        onDolbyAtmosToggle = { viewModel.spatialAudioEngine.setDolbyAtmosEnabled(it) },
                        onVoiceClarityToggle = { viewModel.spatialAudioEngine.setVoiceClarityEnabled(it) },
                        onBassBoostChange = { viewModel.spatialAudioEngine.setBassBoost(it) },
                        onVirtualizerChange = { viewModel.spatialAudioEngine.setVirtualizer3D(it) },
                        onSpatialCoordinatesChange = { az, el, w -> viewModel.spatialAudioEngine.setSpatialCoordinates(az, el, w) },
                        onToggleSpeakerChannel = { idx -> viewModel.spatialAudioEngine.toggleSpeakerChannel(idx) },
                        onResetSpeakers = { viewModel.spatialAudioEngine.resetSpeakers() },
                        onReverbChange = { viewModel.spatialAudioEngine.setReverbMode(it) },
                        onResetEqFlat = { viewModel.spatialAudioEngine.resetFlat() },
                        onSaveCustomEqPreset = { viewModel.saveCurrentAsCustomEqPreset(it) },
                        onOrbit8dToggle = { viewModel.spatialAudioEngine.setOrbit8dEnabled(it) },
                        onOrbit8dSpeedChange = { viewModel.spatialAudioEngine.setOrbit8dSpeed(it) },
                        live8dAzimuthDeg = live8dAzimuth
                    )
                }
            }
        }
    }
}

@UnstableApi
@Composable
private fun VideoPlaybackSurfaceLayer(
    player: Player?,
    uiState: PlayerUiState,
    visualPreset: VisualEnhancerPreset,
    longPressVibration: Boolean,
    pinchScale: Float,
    panOffset: Offset,
    onPinchTransform: (Float, Offset) -> Unit,
    onPanDrag: (Offset) -> Unit,
    onPinchEnd: () -> Unit,
    onSingleTap: () -> Unit,
    onDoubleTapLeft: () -> Unit,
    onDoubleTapRight: () -> Unit,
    onDoubleTapCenter: () -> Unit,
    onLongPressStart: () -> Unit,
    onLongPressEnd: () -> Unit,
    onBrightnessDrag: (Int) -> Unit,
    onVolumeDrag: (Int) -> Unit,
    onHorizontalSeekStart: () -> Unit,
    onHorizontalSeekDelta: (Long) -> Unit,
    onHorizontalSeekEnd: () -> Unit,
    onVerticalDragEnd: () -> Unit
) {
    val videoRatio = if (uiState.videoWidth > 0 && uiState.videoHeight > 0) {
        uiState.videoWidth.toFloat() / uiState.videoHeight.toFloat()
    } else 16f / 9f

    var surfaceWidthPx by remember { mutableIntStateOf(0) }

    var latestScale by remember { mutableFloatStateOf(pinchScale) }
    var latestPan by remember { mutableStateOf(panOffset) }
    latestScale = pinchScale
    latestPan = panOffset

    val currentOnSingleTap by rememberUpdatedState(onSingleTap)
    val currentOnDoubleTapLeft by rememberUpdatedState(onDoubleTapLeft)
    val currentOnDoubleTapRight by rememberUpdatedState(onDoubleTapRight)
    val currentOnDoubleTapCenter by rememberUpdatedState(onDoubleTapCenter)
    val currentOnLongPressStart by rememberUpdatedState(onLongPressStart)
    val currentOnLongPressEnd by rememberUpdatedState(onLongPressEnd)
    val currentOnPinchTransform by rememberUpdatedState(onPinchTransform)
    val currentOnPanDrag by rememberUpdatedState(onPanDrag)
    val currentOnPinchEnd by rememberUpdatedState(onPinchEnd)
    val currentOnBrightnessDrag by rememberUpdatedState(onBrightnessDrag)
    val currentOnVolumeDrag by rememberUpdatedState(onVolumeDrag)
    val currentOnHorizontalSeekStart by rememberUpdatedState(onHorizontalSeekStart)
    val currentOnHorizontalSeekDelta by rememberUpdatedState(onHorizontalSeekDelta)
    val currentOnHorizontalSeekEnd by rememberUpdatedState(onHorizontalSeekEnd)
    val currentOnVerticalDragEnd by rememberUpdatedState(onVerticalDragEnd)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        val enhancerConfig = uiState.enhancerConfig
        val splitPixelX = if (uiState.splitCompareEnabled && surfaceWidthPx > 0) {
            surfaceWidthPx * 0.5f
        } else 0f

        val isUltraHighRes = maxOf(uiState.videoWidth, uiState.videoHeight) > 4096
        val useHardwareOverlaySurface = isUltraHighRes &&
            !enhancerConfig.hasSpatialEnhancement &&
            !uiState.splitCompareEnabled &&
            abs(pinchScale - 1f) < 0.02f

        val baseSurfaceModifier = when (uiState.activeAspectRatio) {
            AspectRatioMode.FIT, AspectRatioMode.ORIGINAL -> Modifier.aspectRatio(videoRatio)
            AspectRatioMode.FILL, AspectRatioMode.STRETCH -> Modifier.fillMaxSize()
            else -> Modifier.aspectRatio(uiState.activeAspectRatio.ratioValue ?: videoRatio)
        }
            .onSizeChanged { surfaceWidthPx = it.width }

        val surfaceModifier = if (useHardwareOverlaySurface) {
            baseSurfaceModifier
        } else {
            baseSurfaceModifier.graphicsLayer {
                scaleX = pinchScale
                scaleY = pinchScale
                translationX = panOffset.x
                translationY = panOffset.y
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    renderEffect = AuraRuntimeVideoEffect.createComposeRenderEffect(
                        config = enhancerConfig,
                        splitCompareRatio = splitPixelX
                    )
                }
            }
        }

        if (player != null) {
            key(player, useHardwareOverlaySurface) {
                PlayerSurface(
                    player = player,
                    surfaceType = if (useHardwareOverlaySurface) SURFACE_TYPE_SURFACE_VIEW else SURFACE_TYPE_TEXTURE_VIEW,
                    modifier = surfaceModifier
                )
            }
        }

        // Transparent gesture overlay sitting ABOVE PlayerSurface so TextureView never swallows taps/pinches
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("video_gesture_surface")
                .pointerInput(uiState.isControlsLocked, longPressVibration) {
                    detectTapGestures(
                        onTap = { currentOnSingleTap() },
                        onDoubleTap = { offset ->
                            val third = size.width / 3f
                            when {
                                offset.x < third -> currentOnDoubleTapLeft()
                                offset.x > third * 2f -> currentOnDoubleTapRight()
                                else -> currentOnDoubleTapCenter()
                            }
                        },
                        onLongPress = { currentOnLongPressStart() },
                        onPress = {
                            tryAwaitRelease()
                            currentOnLongPressEnd()
                        }
                    )
                }
                .pointerInput(uiState.isControlsLocked) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        if (uiState.isControlsLocked) return@awaitEachGesture

                        var isTransform = false
                        var isHorizontalDrag: Boolean? = null
                        var zoomDragMode = 0 // 0=undecided, 1=pan, 2=brightness/volume
                        var dragSlopPassed = false
                        var accumDelta = Offset.Zero
                        var dragAccumY = 0f

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                if (!isTransform) {
                                    isTransform = true
                                    if (isHorizontalDrag == true) {
                                        currentOnHorizontalSeekEnd()
                                    } else if (isHorizontalDrag == false) {
                                        currentOnVerticalDragEnd()
                                    }
                                    isHorizontalDrag = null
                                    zoomDragMode = 0
                                }
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val nextScale = (latestScale * zoomChange).coerceIn(0.25f, 8.0f)
                                val nextPan = if (nextScale <= 1.02f) {
                                    Offset.Zero
                                } else {
                                    val maxX = (size.width * (nextScale - 1f)) * 0.5f
                                    val maxY = (size.height * (nextScale - 1f)) * 0.5f
                                    Offset(
                                        x = (latestPan.x + panChange.x).coerceIn(-maxX, maxX),
                                        y = (latestPan.y + panChange.y).coerceIn(-maxY, maxY)
                                    )
                                }
                                latestScale = nextScale
                                latestPan = nextPan
                                currentOnPinchTransform(nextScale, nextPan)
                                event.changes.forEach { it.consume() }
                            } else if (!isTransform) {
                                val change = pressed.first()
                                val delta = change.position - change.previousPosition
                                accumDelta += delta

                                if (!dragSlopPassed) {
                                    if (abs(accumDelta.x) > 12f || abs(accumDelta.y) > 12f) {
                                        dragSlopPassed = true
                                    }
                                }

                                if (dragSlopPassed) {
                                    change.consume()
                                    if (latestScale > 1.02f) {
                                        if (zoomDragMode == 0) {
                                            val isSideVerticalZone =
                                                firstDown.position.x < size.width * 0.36f ||
                                                    firstDown.position.x > size.width * 0.64f
                                            if (isSideVerticalZone && abs(accumDelta.y) > abs(accumDelta.x) + 4f) {
                                                zoomDragMode = 2
                                                isHorizontalDrag = false
                                            } else {
                                                zoomDragMode = 1
                                            }
                                        }
                                        if (zoomDragMode == 2) {
                                            dragAccumY += -delta.y
                                            val stepThreshold = (size.height / 75f).coerceAtLeast(4f)
                                            if (abs(dragAccumY) >= stepThreshold) {
                                                val steps = (dragAccumY / stepThreshold).toInt()
                                                dragAccumY -= steps * stepThreshold
                                                if (firstDown.position.x < size.width / 2f) {
                                                    currentOnBrightnessDrag(steps)
                                                } else {
                                                    currentOnVolumeDrag(steps * 2)
                                                }
                                            }
                                        } else {
                                            val maxX = (size.width * (latestScale - 1f)) * 0.5f
                                            val maxY = (size.height * (latestScale - 1f)) * 0.5f
                                            val nextPan = Offset(
                                                x = (latestPan.x + delta.x).coerceIn(-maxX, maxX),
                                                y = (latestPan.y + delta.y).coerceIn(-maxY, maxY)
                                            )
                                            latestPan = nextPan
                                            currentOnPanDrag(nextPan)
                                        }
                                    } else {
                                        if (isHorizontalDrag == null) {
                                            if (abs(accumDelta.x) > abs(accumDelta.y) + 4f) {
                                                isHorizontalDrag = true
                                                currentOnHorizontalSeekStart()
                                            } else if (abs(accumDelta.y) > abs(accumDelta.x) + 4f) {
                                                isHorizontalDrag = false
                                            }
                                        }
                                        if (isHorizontalDrag == true) {
                                            val deltaMs = (delta.x * 160f).toLong()
                                            currentOnHorizontalSeekDelta(deltaMs)
                                        } else if (isHorizontalDrag == false) {
                                            dragAccumY += -delta.y
                                            val stepThreshold = (size.height / 75f).coerceAtLeast(4f)
                                            if (abs(dragAccumY) >= stepThreshold) {
                                                val steps = (dragAccumY / stepThreshold).toInt()
                                                dragAccumY -= steps * stepThreshold
                                                if (firstDown.position.x < size.width / 2f) {
                                                    currentOnBrightnessDrag(steps)
                                                } else {
                                                    currentOnVolumeDrag(steps * 2)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isTransform) {
                            currentOnPinchEnd()
                        } else if (isHorizontalDrag == true) {
                            currentOnHorizontalSeekEnd()
                        } else if (isHorizontalDrag == false) {
                            currentOnVerticalDragEnd()
                        }
                    }
                }
        )

        // Before / After visual split divider overlay when Split Compare is enabled
        if (uiState.splitCompareEnabled && enhancerConfig.isAnyActive) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(EmeraldBright.copy(alpha = 0.85f))
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 56.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xAA0A0E13),
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Text(
                            text = "ORIGINAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xAA081A14),
                        border = BorderStroke(1.dp, EmeraldPrimary)
                    ) {
                        Text(
                            text = "AI ENHANCED",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoControlsOverlay(
    uiState: PlayerUiState,
    preferences: PlayerPreferences,
    pinchScale: Float,
    showZoomResetPill: Boolean,
    onResetZoom: () -> Unit,
    onBack: () -> Unit,
    onCast: () -> Unit,
    onOpenVisualEnhancer: () -> Unit,
    onOpenAudioTrack: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMore: () -> Unit,
    onToggleRotation: () -> Unit,
    onToggleMute: () -> Unit,
    onSwitchToAudioMode: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenEq: () -> Unit,
    onCaptureFrame: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleLock: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onAspectRatioClick: () -> Unit,
    onAspectRatioLongClick: () -> Unit
) {
    AnimatedVisibility(
        visible = uiState.isControlsVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.testTag("video_controls_overlay")
    ) {
        if (uiState.isControlsLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(20.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xB310151C),
                    border = BorderStroke(1.dp, EmeraldPrimary),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .size(52.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleLock)
                        .testTag("player_unlock_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.cd_unlock_controls),
                            tint = EmeraldPrimary
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xB3000000),
                                Color.Transparent,
                                Color.Transparent,
                                Color(0xCC000000)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                // TOP BAR + QUICK FLOATING PILLS
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_button")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = TextPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.currentMedia?.title ?: "Aura3D Player",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (uiState.currentMedia?.is4K == true || uiState.videoHeight >= 2160) {
                                    MiniBadge("4K UHD", SpatialCyan)
                                }
                                if (uiState.currentMedia?.isDolbyAtmos == true) {
                                    MiniBadge("DOLBY ATMOS", EmeraldPrimary)
                                }
                                if (uiState.abRepeatStartMs != null) {
                                    MiniBadge(
                                        if (uiState.abRepeatEndMs != null) "A-B LOOP" else "A SET",
                                        AtmosGold
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onOpenVisualEnhancer,
                            modifier = Modifier.testTag("player_enhancer_button")
                        ) {
                            Icon(
                                Icons.Rounded.HighQuality,
                                contentDescription = stringResource(R.string.cd_visual_enhancer),
                                tint = if (uiState.enhancerConfig.isAnyActive || uiState.enhancerConfig.preset != VisualEnhancerPreset.ORIGINAL) EmeraldPrimary else TextPrimary
                            )
                        }
                        IconButton(
                            onClick = onOpenAudioTrack,
                            modifier = Modifier.testTag("player_audio_track_button")
                        ) {
                            Icon(
                                Icons.Rounded.Audiotrack,
                                contentDescription = stringResource(R.string.cd_audio_tracks),
                                tint = if (uiState.audioTracks.size > 1 || preferences.audioDecoderMode == DecoderMode.SOFTWARE) EmeraldPrimary else TextPrimary
                            )
                        }
                        IconButton(
                            onClick = onOpenSubtitles,
                            modifier = Modifier.testTag("player_subtitles_button")
                        ) {
                            Icon(Icons.Rounded.ClosedCaption, contentDescription = stringResource(R.string.cd_subtitles), tint = TextPrimary)
                        }
                        IconButton(onClick = onOpenMore, modifier = Modifier.testTag("player_more_button")) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.cd_more_options), tint = TextPrimary)
                        }
                    }

                    // Quick Floating Pills row (Rotate, Mute, Headphones/3D Audio, Speed, EQ, Queue, Cast, Tools >)
                    Row(
                        modifier = Modifier
                            .padding(start = 8.dp, top = 4.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QuickCircleIconPill(Icons.Rounded.ScreenRotation, "Rotate", onClick = onToggleRotation)
                        QuickCircleIconPill(
                            if (uiState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            "Mute",
                            highlighted = uiState.isMuted,
                            onClick = onToggleMute
                        )
                        QuickCircleIconPill(
                            Icons.Rounded.Headphones,
                            stringResource(R.string.cd_audio_mode),
                            onClick = onSwitchToAudioMode,
                            modifier = Modifier.testTag("player_audio_mode_pill")
                        )
                        QuickCircleIconPill(
                            Icons.Rounded.Equalizer,
                            "3D Sound & 16-Band EQ",
                            highlighted = true,
                            onClick = onOpenEq
                        )
                        QuickCircleTextPill(
                            text = "${if (uiState.playbackSpeed % 1f == 0f) uiState.playbackSpeed.toInt() else uiState.playbackSpeed}X",
                            onClick = onOpenSpeed,
                            modifier = Modifier.testTag("player_speed_pill")
                        )
                        QuickCircleIconPill(
                            Icons.AutoMirrored.Rounded.QueueMusic,
                            stringResource(R.string.cd_queue),
                            onClick = onOpenQueue,
                            modifier = Modifier.testTag("player_queue_pill")
                        )
                        QuickCircleIconPill(
                            Icons.Rounded.Cast,
                            stringResource(R.string.cd_cast),
                            onClick = onCast
                        )
                        QuickCircleIconPill(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            "Display & Boost Tools",
                            onClick = onOpenTools,
                            modifier = Modifier.testTag("player_tools_pill")
                        )
                        AnimatedVisibility(
                            visible = showZoomResetPill && abs(pinchScale - 1f) > 0.02f,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            QuickCircleTextPill(
                                text = "${(pinchScale * 100f).roundToInt()}%",
                                onClick = onResetZoom,
                                modifier = Modifier.testTag("zoom_reset_pill")
                            )
                        }
                    }
                }

                // Right-edge Screenshot capture pill
                if (preferences.showScreenshotButton) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0x8810151C),
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onCaptureFrame)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = stringResource(R.string.cd_screenshot),
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // BOTTOM SCRUBBER & TRANSPORT BAR
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = formatTime(uiState.currentPositionMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                        Slider(
                            value = uiState.currentPositionMs.toFloat().coerceAtLeast(0f),
                            onValueChange = { onSeekTo(it.toLong()) },
                            valueRange = 0f..uiState.durationMs.coerceAtLeast(1L).toFloat(),
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = EmeraldPrimary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                            )
                        )
                        Text(
                            text = formatTime(uiState.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onToggleLock,
                            modifier = Modifier.testTag("player_lock_button")
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = stringResource(R.string.cd_lock_controls), tint = TextPrimary)
                        }
                        IconButton(onClick = { onSeekBy(-10_000L) }) {
                            Icon(Icons.Rounded.Replay10, contentDescription = stringResource(R.string.cd_seek_back), tint = TextPrimary)
                        }
                        IconButton(onClick = onPrevious) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.cd_previous_track), tint = TextPrimary)
                        }

                        // Large Circular Play/Pause matching screenshot
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(2.dp, Color.White),
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onTogglePlayPause)
                                .testTag("player_play_pause_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        IconButton(onClick = onNext) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.cd_next_track), tint = TextPrimary)
                        }
                        IconButton(onClick = { onSeekBy(10_000L) }) {
                            Icon(Icons.Rounded.Forward10, contentDescription = stringResource(R.string.cd_seek_forward), tint = TextPrimary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenSpeed)
                                    .padding(horizontal = 8.dp, vertical = 12.dp)
                            ) {
                                Text("Speed", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .combinedClickableWrapper(
                                        onClick = onAspectRatioClick,
                                        onLongClick = onAspectRatioLongClick
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = stringResource(R.string.cd_aspect_ratio),
                                    tint = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioTurntableVisualizerView(
    uiState: PlayerUiState,
    activeTheme: VisualizerTheme,
    spectrum: AudioSpectrumSnapshot,
    spatialState: SpatialAudioState,
    onBack: () -> Unit,
    onBackToVideo: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEq: () -> Unit,
    onSelectVisualizerTheme: (VisualizerTheme) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenSpeed: () -> Unit
) {
    val media = uiState.currentMedia
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBlack, Color(0xFF07110E), ObsidianBlack)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar matching audio turntable screenshot
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("audio_mode_back_button")) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.cd_back), tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media?.title ?: "Aura3D Spatial Audio",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${spatialState.activePresetName} • ${if (spatialState.dolbyAtmosEnabled) "Dolby Atmos 3D" else "Stereo"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SpatialCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onOpenTimer) {
                Icon(
                    Icons.Rounded.Timer,
                    contentDescription = "Sleep Timer",
                    tint = if (uiState.sleepTimerRemainingSec != null) EmeraldPrimary else TextPrimary
                )
            }
            IconButton(onClick = onOpenQueue) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = stringResource(R.string.cd_queue), tint = TextPrimary)
            }
        }

        // Custom Visualizer Theme Selector Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VisualizerTheme.entries.forEach { theme ->
                val selected = theme == activeTheme
                FilterChip(
                    selected = selected,
                    onClick = { onSelectVisualizerTheme(theme) },
                    label = { Text(theme.label) },
                    modifier = Modifier.testTag("visualizer_theme_${theme.name}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldPrimary,
                        selectedLabelColor = ObsidianBlack,
                        containerColor = ObsidianElevated,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        // Main 3D Visualizer / Vinyl Turntable Stage
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Visualizer3DStage(
                theme = activeTheme,
                spectrum = spectrum,
                isPlaying = uiState.isPlaying,
                azimuthDeg = spatialState.spatialAzimuthDeg,
                elevationDeg = spatialState.spatialElevationDeg,
                spatialWidth = spatialState.spatialWidth,
                dolbyAtmosEnabled = spatialState.dolbyAtmosEnabled,
                modifier = Modifier.fillMaxSize()
            )
        }

        Text(
            text = "Enjoy uninterrupted 3D spatial audio while switching apps or when your screen is locked.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )

        // Action pills inspired by screenshot ("3D Sound & 16-Band EQ" + "Back to Video" / "Save Offline")
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Button(
                onClick = onOpenEq,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = ObsidianBlack),
                modifier = Modifier.heightIn(min = 48.dp).testTag("open_3d_eq_button")
            ) {
                Icon(Icons.Rounded.SurroundSound, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("3D Sound & EQ")
            }

            if (media?.mediaType == MediaType.VIDEO) {
                OutlinedButton(
                    onClick = onBackToVideo,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, EmeraldPrimary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldPrimary),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("back_to_video_button")
                ) {
                    Text("Back to Video")
                }
            }
        }

        // Bottom Scrubber & Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(formatTime(uiState.currentPositionMs), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
            Slider(
                value = uiState.currentPositionMs.toFloat().coerceAtLeast(0f),
                onValueChange = { onSeekTo(it.toLong()) },
                valueRange = 0f..uiState.durationMs.coerceAtLeast(1L).toFloat(),
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = EmeraldPrimary,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                )
            )
            Text(formatTime(uiState.durationMs), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onToggleMute) {
                Icon(
                    if (uiState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Mute",
                    tint = TextPrimary
                )
            }
            IconButton(onClick = onPrevious) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.cd_previous_track), tint = TextPrimary)
            }
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(2.dp, Color.White),
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onTogglePlayPause)
                    .testTag("audio_play_pause_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.cd_next_track), tint = TextPrimary)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenSpeed)
                    .padding(horizontal = 10.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "${String.format("%.1f", uiState.playbackSpeed)}X",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun CenterGestureHudLayer(
    activeHud: GestureHudType,
    hudText: String,
    isBuffering: Boolean,
    isLongPressBoosting: Boolean,
    boostSpeed: Float,
    statusMessage: String?,
    playbackErrorMessage: String?,
    onRetryPlayback: () -> Unit,
    onNextTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isLongPressBoosting) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xCC0A1118))
                    .border(1.dp, EmeraldPrimary, RoundedCornerShape(24.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.FastForward, contentDescription = null, tint = EmeraldBright)
                    Text(
                        text = "${boostSpeed.toInt()}x Speed Boost",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldBright
                    )
                }
            }
        }

        var lastVisibleHud by remember { mutableStateOf(GestureHudType.ZOOM) }
        var lastVisibleHudText by remember { mutableStateOf("") }
        if (activeHud != GestureHudType.NONE) {
            lastVisibleHud = activeHud
            lastVisibleHudText = hudText
        }

        AnimatedVisibility(
            visible = activeHud != GestureHudType.NONE,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val pillTag = if (lastVisibleHud == GestureHudType.ZOOM) "zoom_scale_hud" else "gesture_hud_pill"
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xCC0B1016))
                    .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                    .testTag(pillTag)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val icon = when (lastVisibleHud) {
                        GestureHudType.BRIGHTNESS -> Icons.Rounded.BrightnessHigh
                        GestureHudType.VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
                        GestureHudType.ZOOM -> Icons.Rounded.ZoomIn
                        GestureHudType.DOUBLE_TAP_BACK -> Icons.Rounded.Replay10
                        GestureHudType.DOUBLE_TAP_FORWARD -> Icons.Rounded.Forward10
                        else -> Icons.Rounded.FastForward
                    }
                    Icon(icon, contentDescription = null, tint = EmeraldBright)
                    Text(
                        text = lastVisibleHudText,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
            }
        }

        if (isBuffering) {
            CircularProgressIndicator(
                color = EmeraldPrimary,
                modifier = Modifier.size(44.dp),
                strokeWidth = 3.dp
            )
        }

        if (playbackErrorMessage != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xEE111820),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 360.dp)
                    .testTag("playback_error_card")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = playbackErrorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onRetryPlayback,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = Color(0xFF04140E)
                            ),
                            modifier = Modifier.testTag("playback_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                        OutlinedButton(
                            onClick = onNextTrack,
                            border = BorderStroke(1.dp, GlassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                            modifier = Modifier.testTag("playback_error_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Next")
                        }
                    }
                }
            }
        }

        if (statusMessage != null && playbackErrorMessage == null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xDD101820))
                    .border(1.dp, EmeraldPrimary.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickCircleIconPill(
    icon: ImageVector,
    description: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = if (highlighted) EmeraldPrimary.copy(alpha = 0.24f) else Color(0x8810151C),
        border = BorderStroke(1.dp, if (highlighted) EmeraldPrimary else GlassBorder),
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = if (highlighted) EmeraldBright else TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun LiveSubtitleOverlay(
    cues: List<String>,
    fontSizeSp: Float,
    textColor: Color,
    showBackground: Boolean,
    modifier: Modifier = Modifier
) {
    val combinedText = cues.joinToString("\n")
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (showBackground) Color(0xAA000000) else Color.Transparent,
        modifier = modifier.testTag("live_subtitle_overlay")
    ) {
        Text(
            text = combinedText,
            color = textColor,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.3f).sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge.copy(
                shadow = Shadow(
                    color = Color.Black,
                    offset = Offset(1.5f, 1.5f),
                    blurRadius = 4f
                )
            ),
            modifier = Modifier.padding(
                horizontal = if (showBackground) 14.dp else 4.dp,
                vertical = if (showBackground) 6.dp else 2.dp
            )
        )
    }
}

@Composable
private fun TimeBatteryStatusOverlay(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var timeText by remember { mutableStateOf("") }
    var batteryPct by remember { mutableStateOf<Int?>(null) }
    var isCharging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        while (true) {
            timeText = formatter.format(Date())
            delay(1000L)
        }
    }

    DisposableEffect(context) {
        fun updateFromIntent(intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) {
                batteryPct = ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
            }
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        }

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = runCatching { context.registerReceiver(null, filter) }.getOrNull()
        updateFromIntent(sticky)
        if (batteryPct == null) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val prop = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (prop != null && prop in 0..100) {
                batteryPct = prop
            }
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                updateFromIntent(intent)
            }
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x990B1016))
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .testTag("time_battery_overlay")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = "Current time",
                tint = SpatialCyan,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = timeText.ifEmpty { "--:--:--" },
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Icon(
                imageVector = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                contentDescription = "Battery percentage",
                tint = if (isCharging) EmeraldBright else AtmosGold,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = batteryPct?.let { "$it%" } ?: "--%",
                style = MaterialTheme.typography.labelMedium,
                color = if (isCharging) EmeraldBright else TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun QuickCircleTextPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = Color(0x8810151C),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MiniBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.20f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun Modifier.combinedClickableWrapper(
    onClick: () -> Unit,
    onLongClick: () -> Unit
): Modifier {
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnLongClick by rememberUpdatedState(onLongClick)
    return this.pointerInput(Unit) {
        detectTapGestures(
            onTap = { latestOnClick() },
            onLongPress = { latestOnLongClick() }
        )
    }
}
