package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import kotlinx.coroutines.launch

private data class MediaFolderBucket(
    val id: String,
    val title: String,
    val entries: List<MediaEntry>,
    val icon: ImageVector,
    val accent: Color,
    val pageType: MediaType,
    val isPermissionAction: Boolean = false
)

private fun buildBucketsForType(
    library: List<MediaEntry>,
    grantedFolders: Set<String>,
    mediaType: MediaType
): List<MediaFolderBucket> {
    val buckets = mutableListOf<MediaFolderBucket>()
    val filtered = library.filter { it.mediaType == mediaType }

    val localEntries = filtered.filter { it.sourceType == MediaSourceType.LOCAL }
    val groupedLocal = localEntries.groupBy { entry ->
        entry.artistOrChannel.ifBlank { "Phone Storage" }
    }
    groupedLocal.keys.sorted().forEach { folderName ->
        val itemsInFolder = groupedLocal[folderName].orEmpty()
        buckets.add(
            MediaFolderBucket(
                id = "local_$folderName",
                title = folderName,
                entries = itemsInFolder,
                icon = Icons.Rounded.Folder,
                accent = if (mediaType == MediaType.VIDEO) EmeraldPrimary else SpatialCyan,
                pageType = mediaType
            )
        )
    }

    if (grantedFolders.isEmpty()) {
        buckets.add(
            MediaFolderBucket(
                id = "action_grant_storage",
                title = "Device Storage",
                entries = emptyList(),
                icon = Icons.Rounded.CreateNewFolder,
                accent = SpatialCyan,
                pageType = mediaType,
                isPermissionAction = true
            )
        )
    } else {
        buckets.add(
            MediaFolderBucket(
                id = "action_add_folder",
                title = "Add Folder",
                entries = emptyList(),
                icon = Icons.Rounded.CreateNewFolder,
                accent = SpatialCyan,
                pageType = mediaType,
                isPermissionAction = true
            )
        )
    }

    val cloudEntries = filtered.filter { it.sourceType == MediaSourceType.CLOUD_STREAM }
    if (cloudEntries.isNotEmpty()) {
        buckets.add(
            MediaFolderBucket(
                id = "cloud_streams",
                title = "Cloud Streams",
                entries = cloudEntries,
                icon = Icons.Rounded.CloudQueue,
                accent = AtmosGold,
                pageType = mediaType
            )
        )
    }

    return buckets
}

@UnstableApi
@Composable
fun LibraryScreen(
    viewModel: PlayerViewModel,
    onOpenPlayer: () -> Unit,
    onOpenSettings: () -> Unit,
    onGrantStorageFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val library by viewModel.libraryFlow.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val grantedFolders by viewModel.grantedFoldersFlow.collectAsStateWithLifecycle()
    val isScanningStorage by viewModel.isScanningStorageFlow.collectAsStateWithLifecycle()

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastPage by rememberSaveable { mutableStateOf(pagerState.currentPage) }

    val videoBuckets = remember(library, grantedFolders) {
        buildBucketsForType(library, grantedFolders, MediaType.VIDEO)
    }
    val audioBuckets = remember(library, grantedFolders) {
        buildBucketsForType(library, grantedFolders, MediaType.AUDIO)
    }

    val currentPageType = if (pagerState.currentPage == 0) MediaType.VIDEO else MediaType.AUDIO
    val currentBuckets = if (currentPageType == MediaType.VIDEO) videoBuckets else audioBuckets

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != lastPage) {
            lastPage = pagerState.currentPage
            selectedFolderId = null
        }
    }

    val activeFolder = remember(currentBuckets, selectedFolderId) {
        selectedFolderId?.let { id -> currentBuckets.firstOrNull { it.id == id } }
    }

    BackHandler(enabled = selectedFolderId != null) {
        selectedFolderId = null
    }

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
            // Minimal Main Header: Title / Back + Settings Icon ONLY
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (activeFolder == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_aura_emblem_1797837308343),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, EmeraldPrimary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        )
                        Text(
                            text = stringResource(R.string.library_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isScanningStorage) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(18.dp)
                                    .testTag("library_scanning_indicator"),
                                strokeWidth = 2.dp,
                                color = SpatialCyan
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = { selectedFolderId = null },
                            modifier = Modifier.testTag("folder_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = TextPrimary
                            )
                        }
                        Text(
                            text = activeFolder.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("library_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = TextPrimary
                    )
                }
            }

            if (activeFolder == null) {
                // Separate Video & Audio Page Switcher
                VideoAudioPageSwitcher(
                    selectedPage = pagerState.currentPage,
                    videoCount = library.count { it.mediaType == MediaType.VIDEO },
                    audioCount = library.count { it.mediaType == MediaType.AUDIO },
                    onSelectPage = { page ->
                        selectedFolderId = null
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(page)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f)
                ) { pageIndex ->
                    val pageBuckets = if (pageIndex == 0) videoBuckets else audioBuckets
                    val isActivePage = pageIndex == pagerState.currentPage
                    val gridTag = if (isActivePage) "folders_grid" else "folders_grid_bg_$pageIndex"

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val columns = if (maxWidth >= 680.dp) 2 else 1
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(gridTag)
                        ) {
                            items(pageBuckets, key = { "${pageIndex}_${it.id}" }) { folder ->
                                FolderCard(
                                    folder = folder,
                                    isScanning = folder.isPermissionAction && isScanningStorage,
                                    testTag = if (isActivePage) {
                                        "folder_card_${folder.id}"
                                    } else {
                                        "folder_card_bg_${pageIndex}_${folder.id}"
                                    },
                                    onClick = {
                                        if (folder.isPermissionAction) {
                                            onGrantStorageFolder()
                                        } else {
                                            selectedFolderId = folder.id
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            } else if (activeFolder.entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (currentPageType == MediaType.VIDEO) {
                            stringResource(R.string.empty_video_page)
                        } else {
                            stringResource(R.string.empty_audio_page)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary
                    )
                }
            } else {
                // INSIDE SELECTED FOLDER: VIDEO-ONLY OR AUDIO-ONLY ITEMS DEPENDING ON ACTIVE PAGE
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val columns = if (maxWidth >= 680.dp) 2 else 1
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(activeFolder.entries, key = { it.id }) { entry ->
                            FolderMediaItemCard(
                                entry = entry,
                                isPlayingThis = uiState.currentMedia?.id == entry.id,
                                onPlay = {
                                    viewModel.playMedia(
                                        entry = entry,
                                        forceAudioMode = entry.mediaType == MediaType.AUDIO
                                    )
                                    onOpenPlayer()
                                },
                                onDelete = { viewModel.removeMediaFromLibrary(entry) }
                            )
                        }
                    }
                }
            }

            uiState.currentMedia?.let { activeMedia ->
                QuickPlayBar(
                    entry = activeMedia,
                    isPlaying = uiState.isPlaying,
                    positionMs = uiState.currentPositionMs,
                    durationMs = uiState.durationMs,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onQuickPlay = {
                        if (!uiState.isPlaying) {
                            viewModel.togglePlayPause()
                        }
                        onOpenPlayer()
                    },
                    onOpenPlayer = onOpenPlayer
                )
            }
        }
    }
}

@Composable
private fun QuickPlayBar(
    entry: MediaEntry,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onTogglePlayPause: () -> Unit,
    onQuickPlay: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val isVideo = entry.mediaType == MediaType.VIDEO
    val accent = if (isVideo) EmeraldPrimary else SpatialCyan
    val effectiveDuration = if (durationMs > 0L) durationMs else entry.durationMs
    val subtitleText = buildString {
        append(if (isPlaying) "Playing" else "Paused")
        if (effectiveDuration > 0L) {
            append(" • ${formatTime(positionMs)} / ${formatTime(effectiveDuration)}")
        } else if (positionMs > 0L) {
            append(" • ${formatTime(positionMs)}")
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenPlayer)
            .testTag("quick_play_bar")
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
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Audiotrack,
                    contentDescription = entry.title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPlaying) accent else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.testTag("quick_play_toggle_button")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = TextPrimary
                )
            }

            Button(
                onClick = onQuickPlay,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = ObsidianBlack
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_play_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Quick Play",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun VideoAudioPageSwitcher(
    selectedPage: Int,
    videoCount: Int,
    audioCount: Int,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PageTabPill(
                label = "${stringResource(R.string.page_video)} ($videoCount)",
                icon = Icons.Rounded.Videocam,
                selected = selectedPage == 0,
                accent = EmeraldPrimary,
                onClick = { onSelectPage(0) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("library_page_video")
            )
            PageTabPill(
                label = "${stringResource(R.string.page_audio)} ($audioCount)",
                icon = Icons.Rounded.Audiotrack,
                selected = selectedPage == 1,
                accent = SpatialCyan,
                onClick = { onSelectPage(1) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("library_page_audio")
            )
        }
    }
}

@Composable
private fun PageTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.7f)) else null,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FolderCard(
    folder: MediaFolderBucket,
    isScanning: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val count = folder.entries.size
    val subtitle = when {
        folder.id == "action_grant_storage" -> if (folder.pageType == MediaType.VIDEO) {
            "Grant permission to show all device video folders"
        } else {
            "Grant permission to show all device audio folders"
        }
        folder.id == "action_add_folder" -> "Add another storage folder"
        folder.pageType == MediaType.VIDEO -> if (count == 1) "1 video" else "$count videos"
        else -> if (count == 1) "1 audio" else "$count audio tracks"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(folder.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = folder.accent
                    )
                } else {
                    Icon(
                        imageVector = folder.icon,
                        contentDescription = folder.title,
                        tint = folder.accent,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = folder.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = TextSecondary
            )
        }
    }
}

@Composable
private fun FolderMediaItemCard(
    entry: MediaEntry,
    isPlayingThis: Boolean,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isPlayingThis) EmeraldContainer.copy(alpha = 0.65f) else ObsidianSurface,
        border = BorderStroke(1.dp, if (isPlayingThis) EmeraldPrimary else GlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
            .testTag("media_card_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 50.dp)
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
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPlayingThis) EmeraldBright else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val typeLabel = if (entry.mediaType == MediaType.VIDEO) "VIDEO" else "AUDIO"
                val typeAccent = if (entry.mediaType == MediaType.VIDEO) EmeraldBright else SpatialCyan
                val info = buildList {
                    add(entry.resolutionLabel)
                    if (entry.durationMs > 0L) add(formatTime(entry.durationMs))
                }.joinToString(" • ")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = typeAccent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = typeAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = info,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
