package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.Settings
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.MediaType
import com.example.media.AuraPlaybackService
import com.example.ui.PlayerViewModel
import com.example.ui.components.QuickPlayFloatingButton
import com.example.ui.components.SpatialAudioEqStudioContent
import com.example.ui.screens.LaunchIntroScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.Aura3DTheme
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable

@Serializable
object RouteSplash

@Serializable
object RouteLibrary

@Serializable
object RouteSettings

@Serializable
object RoutePlayer

@Serializable
object RouteSpatialStudio

@UnstableApi
class MainActivity : ComponentActivity() {

    private val openPlayerRequests = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleNavigationIntent(intent)

        setContent {
            Aura3DTheme {
                val playerViewModel: PlayerViewModel = viewModel()
                val navController = rememberNavController()
                val openPlayerTick by openPlayerRequests.collectAsStateWithLifecycle()

                // Zero-permission Photo Picker for selecting one or multiple videos
                val videoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
                ) { uris ->
                    if (uris.isNotEmpty()) {
                        uris.forEach { uri ->
                            runCatching {
                                contentResolver.takePersistableUriPermission(
                                    uri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                                )
                            }
                        }
                        playerViewModel.addMultipleLocalMedia(uris)
                        if (uris.size == 1) {
                            navController.navigate(RoutePlayer) {
                                launchSingleTop = true
                            }
                        }
                    }
                }

                // Storage Access Framework folder permission for scanning device videos & audio
                val storageFolderLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { treeUri ->
                    treeUri?.let {
                        try {
                            contentResolver.takePersistableUriPermission(
                                it,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        } catch (_: SecurityException) {
                        }
                        playerViewModel.grantStorageFolder(it)
                    }
                }

                // Storage Access Framework multi-file picker (works in Main Storage root & Download)
                val openMultipleMediaLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenMultipleDocuments()
                ) { uris ->
                    if (uris.isNotEmpty()) {
                        uris.forEach { uri ->
                            runCatching {
                                contentResolver.takePersistableUriPermission(
                                    uri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                                )
                            }
                        }
                        playerViewModel.addMultipleLocalMedia(uris)
                        if (uris.size == 1) {
                            navController.navigate(RoutePlayer) {
                                launchSingleTop = true
                            }
                        }
                    }
                }

                // Storage Access Framework OpenDocument for MKV/MP4/FLAC/MP3/WAV/etc.
                val openMediaLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    uri?.let {
                        try {
                            contentResolver.takePersistableUriPermission(
                                it,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        } catch (_: SecurityException) {
                        }
                        playerViewModel.addLocalMedia(it, autoPlay = true)
                        navController.navigate(RoutePlayer) {
                            launchSingleTop = true
                        }
                    }
                }

                // External subtitle file picker (.srt / .vtt / .ass)
                val subtitlePickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    uri?.let {
                        try {
                            contentResolver.takePersistableUriPermission(
                                it,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        } catch (_: SecurityException) {
                        }
                        playerViewModel.attachExternalSubtitle(it)
                    }
                }

                // Graceful Android 13+ notification permission for download/media notifications
                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { }

                LaunchedEffect(openPlayerTick) {
                    if (openPlayerTick > 0 &&
                        navController.currentDestination?.hasRoute<RouteSplash>() != true &&
                        navController.currentDestination?.hasRoute<RoutePlayer>() != true
                    ) {
                        navController.navigate(RoutePlayer) { launchSingleTop = true }
                    }
                }

                val uiState by playerViewModel.uiState.collectAsStateWithLifecycle()
                val preferences by playerViewModel.preferencesFlow.collectAsStateWithLifecycle()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination
                val showQuickPlay = uiState.currentMedia != null &&
                    currentDestination?.hasRoute<RouteSplash>() != true &&
                    currentDestination?.hasRoute<RoutePlayer>() != true

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = RouteSplash,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<RouteSplash> {
                            LaunchIntroScreen(
                                onFinished = {
                                    if (navController.currentDestination?.hasRoute<RouteSplash>() == true) {
                                        navController.navigate(RouteLibrary) {
                                            popUpTo<RouteSplash> { inclusive = true }
                                            launchSingleTop = true
                                        }
                                        if (openPlayerRequests.value > 0) {
                                            navController.navigate(RoutePlayer) { launchSingleTop = true }
                                        }
                                    }
                                }
                            )
                        }

                        composable<RouteLibrary> {
                            LaunchedEffect(Unit) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            }
                            val allFilesMimeFilter = arrayOf("*/*")
                            LibraryScreen(
                                viewModel = playerViewModel,
                                onOpenPlayer = {
                                    navController.navigate(RoutePlayer) { launchSingleTop = true }
                                },
                                onOpenSettings = {
                                    navController.navigate(RouteSettings) { launchSingleTop = true }
                                },
                                onGrantStorageFolder = { mediaType ->
                                    launchStorageFolderPicker(mediaType) { uri ->
                                        storageFolderLauncher.launch(uri)
                                    }
                                },
                                onPickFilesFromStorage = {
                                    openMultipleMediaLauncher.launch(allFilesMimeFilter)
                                },
                                onPickVisualVideo = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            )
                        }

                        composable<RouteSettings> {
                            val allFilesMimeFilter = arrayOf("*/*")
                            SettingsScreen(
                                viewModel = playerViewModel,
                                onBack = { navController.popBackStack() },
                                onOpenSpatialStudio = {
                                    navController.navigate(RouteSpatialStudio) { launchSingleTop = true }
                                },
                                onOpenPlayer = {
                                    navController.navigate(RoutePlayer) { launchSingleTop = true }
                                },
                                onPickVisualVideo = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onOpenLocalDocument = {
                                    openMultipleMediaLauncher.launch(allFilesMimeFilter)
                                },
                                onGrantStorageFolder = {
                                    launchStorageFolderPicker(null) { uri ->
                                        storageFolderLauncher.launch(uri)
                                    }
                                }
                            )
                        }

                        composable<RoutePlayer> {
                            PlayerScreen(
                                viewModel = playerViewModel,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenSubtitlePicker = {
                                    subtitlePickerLauncher.launch(arrayOf("text/*", "application/x-subrip", "*/*"))
                                },
                                onEnterPip = { enterPipIfSupported(playerViewModel) },
                                onOpenAudioOutputPicker = { openSystemAudioOutputPanel() }
                            )
                        }

                        composable<RouteSpatialStudio> {
                            SpatialStudioFullScreen(
                                viewModel = playerViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    if (showQuickPlay) {
                        uiState.currentMedia?.let { activeMedia ->
                            QuickPlayFloatingButton(
                                entry = activeMedia,
                                isPlaying = uiState.isPlaying,
                                initialXFraction = preferences.quickPlayXFraction,
                                initialYFraction = preferences.quickPlayYFraction,
                                onPositionChanged = { x, y ->
                                    playerViewModel.saveQuickPlayPosition(x, y)
                                },
                                onQuickPlay = {
                                    if (!uiState.isPlaying) {
                                        playerViewModel.togglePlayPause()
                                    }
                                    navController.navigate(RoutePlayer) { launchSingleTop = true }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    private fun handleNavigationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(AuraPlaybackService.EXTRA_OPEN_PLAYER, false) == true) {
            openPlayerRequests.value += 1
        }
    }

    private fun enterPipIfSupported(viewModel: PlayerViewModel) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val state = viewModel.uiState.value
            val w = state.videoWidth.coerceAtLeast(16)
            val h = state.videoHeight.coerceAtLeast(9)
            val aspectRatio = Rational(w, h)
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(aspectRatio)
                .build()
            enterPictureInPictureMode(params)
        } else {
            viewModel.showToast("Picture-in-Picture requires Android 8+")
        }
    }

    private fun launchStorageFolderPicker(
        preferredType: MediaType? = null,
        launch: (Uri?) -> Unit
    ) {
        val initialUri = initialStorageUri(preferredType)
        try {
            launch(initialUri)
        } catch (_: Exception) {
            launch(null)
        }
    }

    private fun initialStorageUri(preferredType: MediaType? = null): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val docId = when (preferredType) {
            MediaType.AUDIO -> "primary:Music"
            else -> "primary:Movies"
        }
        return runCatching {
            DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents",
                docId
            )
        }.getOrNull()
    }

    private fun openSystemAudioOutputPanel() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_VOLUME)
        } else {
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }
}

@UnstableApi
@Composable
private fun SpatialStudioFullScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit
) {
    val spatialState by viewModel.spatialAudioState.collectAsStateWithLifecycle()
    val live8dAzimuth by viewModel.live8dAzimuthFlow.collectAsStateWithLifecycle()
    val spectrum by viewModel.spectrumFlow.collectAsStateWithLifecycle()
    val eqPresets by viewModel.eqPresetsFlow.collectAsStateWithLifecycle()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ObsidianBlack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Text(
                    text = "8D Speaker Control & 16-Band EQ",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }

            SpatialAudioEqStudioContent(
                audioState = spatialState,
                spectrum = spectrum,
                presets = eqPresets,
                onApplyPreset = { viewModel.applyEqPreset(it) },
                onBandChange = { idx, db -> viewModel.spatialAudioEngine.updateBand(idx, db) },
                onEqEnabledChange = { viewModel.spatialAudioEngine.setEqEnabled(it) },
                onDolbyAtmosToggle = { viewModel.spatialAudioEngine.setDolbyAtmosEnabled(it) },
                onVoiceClarityToggle = { viewModel.spatialAudioEngine.setVoiceClarityEnabled(it) },
                onBassBoostChange = { viewModel.spatialAudioEngine.setBassBoost(it) },
                onVirtualizerChange = { viewModel.spatialAudioEngine.setVirtualizer3D(it) },
                onSpatialCoordinatesChange = { az, el, w -> viewModel.spatialAudioEngine.setSpatialCoordinates(az, el, w) },
                onToggleSpeakerChannel = { idx -> viewModel.spatialAudioEngine.toggleSpeakerChannel(idx) },
                onResetSpeakers = { viewModel.spatialAudioEngine.resetSpeakers() },
                onReverbChange = { viewModel.spatialAudioEngine.setReverbMode(it) },
                onResetFlat = { viewModel.spatialAudioEngine.resetFlat() },
                onSaveCustomPreset = { viewModel.saveCurrentAsCustomEqPreset(it) },
                onOrbit8dToggle = { viewModel.spatialAudioEngine.setOrbit8dEnabled(it) },
                onOrbit8dSpeedChange = { viewModel.spatialAudioEngine.setOrbit8dSpeed(it) },
                liveAzimuthDeg = live8dAzimuth,
                onDone = onBack,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
