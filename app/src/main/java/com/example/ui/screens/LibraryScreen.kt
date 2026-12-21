package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.R
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaEntry
import com.example.data.model.MediaSourceType
import com.example.data.model.MediaType
import com.example.ui.PlayerViewModel
import com.example.ui.formatTime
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
import kotlin.math.roundToInt

private enum class LibraryFilter(val label: String) {
    ALL("All"),
    DEVICE("Device Storage"),
    VIDEO_4K("4K & Video"),
    AUDIO_3D("3D Audio"),
    CLOUD("Cloud Streams"),
    OFFLINE("Offline Ready"),
    FAVORITES("Favorites")
}

@UnstableApi
@Composable
fun LibraryScreen(
    viewModel: PlayerViewModel,
    onOpenPlayer: () -> Unit,
    onOpenSpatialStudio: () -> Unit,
    onPickVisualVideo: () -> Unit,
    onOpenLocalDocument: () -> Unit,
    onGrantStorageFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val library by viewModel.libraryFlow.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val spatialState by viewModel.spatialAudioState.collectAsStateWithLifecycle()
    val grantedFolders by viewModel.grantedFoldersFlow.collectAsStateWithLifecycle()
    val isScanningStorage by viewModel.isScanningStorageFlow.collectAsStateWithLifecycle()

    var selectedFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddStreamDialog by remember { mutableStateOf(false) }

    val deviceVideoCount = remember(library) {
        library.count { it.sourceType == MediaSourceType.LOCAL && it.mediaType == MediaType.VIDEO }
    }
    val deviceAudioCount = remember(library) {
        library.count { it.sourceType == MediaSourceType.LOCAL && it.mediaType == MediaType.AUDIO }
    }

    val filteredMedia = remember(library, selectedFilter, searchQuery) {
        library.filter { entry ->
            val matchesFilter = when (selectedFilter) {
                LibraryFilter.ALL -> true
                LibraryFilter.DEVICE -> entry.sourceType == MediaSourceType.LOCAL
                LibraryFilter.VIDEO_4K -> entry.mediaType == MediaType.VIDEO
                LibraryFilter.AUDIO_3D -> entry.mediaType == MediaType.AUDIO
                LibraryFilter.CLOUD -> entry.sourceType == MediaSourceType.CLOUD_STREAM
                LibraryFilter.OFFLINE -> entry.sourceType == MediaSourceType.LOCAL ||
                    entry.downloadStatus == DownloadStatus.COMPLETED
                LibraryFilter.FAVORITES -> entry.isFavorite
            }
            val matchesQuery = searchQuery.isBlank() ||
                entry.title.contains(searchQuery, ignoreCase = true) ||
                entry.artistOrChannel.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            val activeMedia = uiState.currentMedia
            if (activeMedia != null) {
                MiniPlayerDock(
                    media = activeMedia,
                    isPlaying = uiState.isPlaying,
                    positionMs = uiState.currentPositionMs,
                    durationMs = uiState.durationMs,
                    onClick = onOpenPlayer,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onOpenEq = onOpenSpatialStudio
                )
            }
        }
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
                .padding(innerPadding)
        ) {
            // Hero Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_aura_emblem_1797837308343),
                        contentDescription = "Aura3D Emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, EmeraldPrimary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.library_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "${spatialState.activePresetName} • ${if (spatialState.dolbyAtmosEnabled) "Atmos On" else "Stereo"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = EmeraldContainer,
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpenSpatialStudio)
                        .testTag("library_spatial_studio_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = null,
                            tint = EmeraldBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "3D EQ",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldBright
                        )
                    }
                }
            }

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search 4K movies, audio tracks, or cloud streams...", color = TextSecondary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("library_search_input")
            )

            Spacer(Modifier.height(12.dp))

            // Quick Import & Cloud Stream Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickSourceButton(
                    icon = Icons.Rounded.VideoLibrary,
                    label = stringResource(R.string.action_pick_video),
                    accent = EmeraldPrimary,
                    onClick = onPickVisualVideo,
                    modifier = Modifier.weight(1f).testTag("pick_video_button")
                )
                QuickSourceButton(
                    icon = Icons.Rounded.FolderOpen,
                    label = stringResource(R.string.action_open_file),
                    accent = SpatialCyan,
                    onClick = onOpenLocalDocument,
                    modifier = Modifier.weight(1f).testTag("open_media_button")
                )
                QuickSourceButton(
                    icon = Icons.Rounded.AddLink,
                    label = stringResource(R.string.action_add_stream),
                    accent = AtmosGold,
                    onClick = { showAddStreamDialog = true },
                    modifier = Modifier.weight(1f).testTag("add_stream_button")
                )
            }

            Spacer(Modifier.height(10.dp))

            // Device Storage Permission & Auto-Discovery Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianCard,
                border = BorderStroke(
                    1.dp,
                    if (grantedFolders.isNotEmpty()) EmeraldPrimary.copy(alpha = 0.45f) else SpatialCyan.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("device_storage_permission_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (grantedFolders.isNotEmpty()) EmeraldContainer else SpatialCyan.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isScanningStorage) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = EmeraldBright
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SdStorage,
                                contentDescription = null,
                                tint = if (grantedFolders.isNotEmpty()) EmeraldBright else SpatialCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (grantedFolders.isEmpty()) "Show Phone Videos & Audio"
                            else "Device Storage Linked (${grantedFolders.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (grantedFolders.isEmpty()) "Allow folder access to browse storage media here"
                            else "$deviceVideoCount videos • $deviceAudioCount audio tracks synced",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (grantedFolders.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.rescanDeviceStorage() },
                            modifier = Modifier.testTag("rescan_storage_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.action_rescan_storage),
                                tint = EmeraldBright
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (grantedFolders.isEmpty()) EmeraldPrimary else ObsidianElevated,
                        border = if (grantedFolders.isNotEmpty()) BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)) else null,
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onGrantStorageFolder)
                            .testTag("grant_storage_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (grantedFolders.isEmpty()) stringResource(R.string.action_grant_storage) else "+ Folder",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (grantedFolders.isEmpty()) ObsidianBlack else EmeraldBright
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilter.entries.forEach { filter ->
                    val selected = selectedFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary,
                            selectedLabelColor = ObsidianBlack,
                            containerColor = ObsidianElevated,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filteredMedia.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SurroundSound,
                            contentDescription = null,
                            tint = EmeraldPrimary.copy(alpha = 0.65f),
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = stringResource(R.string.empty_library_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.empty_library_tip),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val columns = if (maxWidth >= 680.dp) 2 else 1
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = if (uiState.currentMedia == null) 24.dp else 12.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredMedia, key = { it.id }) { entry ->
                            MediaLibraryCard(
                                entry = entry,
                                isPlayingThis = uiState.currentMedia?.id == entry.id,
                                onPlay = {
                                    viewModel.playMedia(entry)
                                    onOpenPlayer()
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(entry) },
                                onDownloadClick = {
                                    if (entry.downloadStatus == DownloadStatus.COMPLETED) {
                                        viewModel.removeOfflineDownload(entry)
                                    } else {
                                        viewModel.startOfflineDownload(entry)
                                    }
                                },
                                onDelete = { viewModel.removeMediaFromLibrary(entry) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddStreamDialog) {
        AddCloudStreamDialog(
            onDismiss = { showAddStreamDialog = false },
            onAdd = { title, url, type, res, atmos ->
                viewModel.addCloudStream(title, url, type, res, atmos, autoPlay = true)
                showAddStreamDialog = false
                onOpenPlayer()
            }
        )
    }
}

@Composable
private fun QuickSourceButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MediaLibraryCard(
    entry: MediaEntry,
    isPlayingThis: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownloadClick: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isPlayingThis) EmeraldContainer.copy(alpha = 0.65f) else ObsidianSurface,
        border = BorderStroke(
            1.dp,
            if (isPlayingThis) EmeraldPrimary else GlassBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay)
            .testTag("media_card_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Media Art / Badge Tile
                Box(
                    modifier = Modifier
                        .size(width = 74.dp, height = 58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                if (entry.mediaType == MediaType.VIDEO) {
                                    listOf(Color(0xFF0E2C22), Color(0xFF091624))
                                } else {
                                    listOf(Color(0xFF1F1235), Color(0xFF0B1F22))
                                }
                            )
                        )
                        .border(1.dp, GlassBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isPlayingThis -> Icons.Rounded.GraphicEq
                            entry.mediaType == MediaType.AUDIO -> Icons.Rounded.AudioFile
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = null,
                        tint = if (isPlayingThis) EmeraldBright else TextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                    if (entry.durationMs > 0L) {
                        Text(
                            text = formatTime(entry.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .background(Color(0xAA000000), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isPlayingThis) EmeraldBright else TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entry.artistOrChannel} • ${entry.audioCodecLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SpecChip(
                            text = entry.resolutionLabel,
                            color = if (entry.is4K) SpatialCyan else EmeraldPrimary
                        )
                        if (entry.isDolbyAtmos) {
                            SpecChip(text = "ATMOS", color = AtmosGold)
                        }
                        if (entry.sourceType == MediaSourceType.CLOUD_STREAM) {
                            Icon(
                                imageVector = if (entry.downloadStatus == DownloadStatus.COMPLETED) {
                                    Icons.Rounded.CloudDone
                                } else Icons.Rounded.CloudQueue,
                                contentDescription = "Cloud stream",
                                tint = if (entry.downloadStatus == DownloadStatus.COMPLETED) EmeraldBright else TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Action & Offline Download Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (entry.sourceType == MediaSourceType.CLOUD_STREAM) {
                    when (entry.downloadStatus) {
                        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                CircularProgressIndicator(
                                    progress = { entry.downloadProgress.coerceAtLeast(0.08f) },
                                    modifier = Modifier.size(20.dp),
                                    color = EmeraldBright,
                                    strokeWidth = 2.5.dp
                                )
                                Text(
                                    text = "Caching ${(entry.downloadProgress * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SpatialCyan
                                )
                            }
                        }
                        DownloadStatus.COMPLETED -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onDownloadClick)
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
                                Text("Offline Ready", style = MaterialTheme.typography.labelMedium, color = EmeraldBright)
                            }
                        }
                        else -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onDownloadClick)
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                                    .testTag("download_btn_${entry.id}")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, tint = SpatialCyan, modifier = Modifier.size(18.dp))
                                Text("Save Offline", style = MaterialTheme.typography.labelMedium, color = SpatialCyan)
                            }
                        }
                    }
                } else {
                    Text(
                        text = "On Device",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldBright
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (entry.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (entry.isFavorite) EmeraldPrimary else TextSecondary
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove media",
                            tint = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecChip(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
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
private fun MiniPlayerDock(
    media: MediaEntry,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenEq: () -> Unit
) {
    Surface(
        color = ObsidianElevated,
        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .clickable(onClick = onClick)
            .testTag("mini_player_dock")
    ) {
        Column {
            val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                color = EmeraldPrimary,
                trackColor = Color.White.copy(alpha = 0.12f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(EmeraldContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = EmeraldBright)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${media.resolutionLabel} • ${formatTime(positionMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBright
                    )
                }
                IconButton(onClick = onOpenEq) {
                    Icon(Icons.Rounded.Equalizer, contentDescription = "3D Equalizer", tint = SpatialCyan)
                }
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun AddCloudStreamDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, url: String, mediaType: MediaType, resolution: String, dolbyAtmos: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var isVideo by remember { mutableStateOf(true) }
    var resolution by remember { mutableStateOf("4K UHD") }
    var atmos by remember { mutableStateOf(true) }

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
                    placeholder = { Text("e.g. 4K Atmos Demo") }
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Stream URL (MP4 / HLS .m3u8 / DASH .mpd / MP3)") },
                    singleLine = true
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
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        onAdd(
                            title,
                            url,
                            if (isVideo) MediaType.VIDEO else MediaType.AUDIO,
                            if (isVideo) resolution else "Hi-Res Audio",
                            atmos
                        )
                    }
                },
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
