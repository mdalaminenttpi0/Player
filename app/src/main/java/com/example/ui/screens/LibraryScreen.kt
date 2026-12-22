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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SpatialCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class MediaFolderBucket(
    val id: String,
    val title: String,
    val entries: List<MediaEntry>,
    val icon: ImageVector,
    val accent: Color,
    val isPermissionAction: Boolean = false
)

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

    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }

    val folderBuckets = remember(library, grantedFolders) {
        val buckets = mutableListOf<MediaFolderBucket>()

        val localEntries = library.filter { it.sourceType == MediaSourceType.LOCAL }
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
                    accent = EmeraldPrimary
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
                    isPermissionAction = true
                )
            )
        }

        val cloudEntries = library.filter { it.sourceType == MediaSourceType.CLOUD_STREAM }
        if (cloudEntries.isNotEmpty()) {
            buckets.add(
                MediaFolderBucket(
                    id = "cloud_streams",
                    title = "Cloud Streams",
                    entries = cloudEntries,
                    icon = Icons.Rounded.CloudQueue,
                    accent = AtmosGold
                )
            )
        }

        buckets
    }

    val activeFolder = remember(folderBuckets, selectedFolderId) {
        selectedFolderId?.let { id -> folderBuckets.firstOrNull { it.id == id } }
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
                // ROOT SCREEN: ONLY FOLDERS
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val columns = if (maxWidth >= 680.dp) 2 else 1
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("folders_grid")
                    ) {
                        items(folderBuckets, key = { it.id }) { folder ->
                            FolderCard(
                                folder = folder,
                                isScanning = folder.isPermissionAction && isScanningStorage,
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
            } else if (activeFolder.entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.empty_library_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary
                    )
                }
            } else {
                // INSIDE SELECTED FOLDER: VIDEO & AUDIO ITEMS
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
                                    viewModel.playMedia(entry)
                                    onOpenPlayer()
                                },
                                onDelete = { viewModel.removeMediaFromLibrary(entry) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderCard(
    folder: MediaFolderBucket,
    isScanning: Boolean,
    onClick: () -> Unit
) {
    val videoCount = remember(folder.entries) { folder.entries.count { it.mediaType == MediaType.VIDEO } }
    val audioCount = remember(folder.entries) { folder.entries.count { it.mediaType == MediaType.AUDIO } }
    val subtitle = when {
        folder.id == "action_grant_storage" -> "Grant permission to show all video & audio folders"
        folder.id == "action_add_folder" -> "Add another storage folder"
        else -> buildList {
            if (videoCount > 0) add("$videoCount videos")
            if (audioCount > 0) add("$audioCount audio")
            if (isEmpty()) add("0 files")
        }.joinToString(" • ")
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("folder_card_${folder.id}")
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
