package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AtmosGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.SpatialCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StorageAccessDialog(
    onDismiss: () -> Unit,
    onPickFolder: () -> Unit,
    onPickFilesFromStorage: () -> Unit,
    onPickGalleryVideos: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("storage_access_dialog"),
        containerColor = ObsidianElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SdStorage,
                contentDescription = null,
                tint = EmeraldPrimary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.storage_dialog_title),
                color = TextPrimary,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.storage_dialog_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                StorageOptionCard(
                    icon = Icons.Rounded.FolderOpen,
                    title = stringResource(R.string.storage_option_pick_files_title),
                    subtitle = stringResource(R.string.storage_option_pick_files_subtitle),
                    accent = EmeraldPrimary,
                    testTag = "storage_dialog_pick_files_button",
                    onClick = {
                        onDismiss()
                        onPickFilesFromStorage()
                    }
                )

                StorageOptionCard(
                    icon = Icons.Rounded.CreateNewFolder,
                    title = stringResource(R.string.storage_option_link_folder_title),
                    subtitle = stringResource(R.string.storage_option_link_folder_subtitle),
                    accent = SpatialCyan,
                    testTag = "storage_dialog_pick_folder_button",
                    onClick = {
                        onDismiss()
                        onPickFolder()
                    }
                )

                StorageOptionCard(
                    icon = Icons.Rounded.VideoLibrary,
                    title = stringResource(R.string.storage_option_gallery_title),
                    subtitle = stringResource(R.string.storage_option_gallery_subtitle),
                    accent = AtmosGold,
                    testTag = "storage_dialog_photo_picker_button",
                    onClick = {
                        onDismiss()
                        onPickGalleryVideos()
                    }
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("storage_dialog_close_button")
            ) {
                Text(stringResource(R.string.action_close), color = TextSecondary)
            }
        }
    )
}

@Composable
private fun StorageOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f).takeIf { accent != AtmosGold } ?: GlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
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
