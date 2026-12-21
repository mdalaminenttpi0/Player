package com.example.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.util.UnstableApi
import com.example.data.local.AuraDatabase
import com.example.data.local.BookmarkEntity
import com.example.data.local.CustomEqPresetEntity
import com.example.data.local.MediaEntity
import com.example.data.model.BookmarkEntry
import com.example.data.model.DownloadStatus
import com.example.data.model.EqPreset
import com.example.data.model.EqPresetsCatalog
import com.example.data.model.MediaEntry
import com.example.data.model.MediaSourceType
import com.example.data.model.MediaType
import com.example.data.model.SampleCloudCatalog
import com.example.media.AuraDownloadUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

@UnstableApi
class MediaRepository(
    private val context: Context,
    private val database: AuraDatabase
) {
    private val mediaDao = database.mediaDao()
    private val bookmarkDao = database.bookmarkDao()
    private val eqPresetDao = database.eqPresetDao()

    val mediaLibraryFlow: Flow<List<MediaEntry>> = combine(
        mediaDao.observeAllMedia(),
        AuraDownloadUtil.downloadsMap
    ) { entities, downloads ->
        entities.map { entity ->
            val dl = downloads[entity.id]
            entity.toDomain(
                downloadStatus = dl?.status ?: DownloadStatus.NONE,
                downloadProgress = dl?.progress ?: 0f,
                downloadedBytes = dl?.downloadedBytes ?: 0L
            )
        }
    }

    val allEqPresetsFlow: Flow<List<EqPreset>> = eqPresetDao.observeCustomPresets().map { custom ->
        EqPresetsCatalog.builtInPresets + custom.map { it.toDomain() }
    }

    fun observeBookmarks(mediaId: String): Flow<List<BookmarkEntry>> =
        bookmarkDao.observeBookmarksForMedia(mediaId).map { list -> list.map { it.toDomain() } }

    suspend fun ensureSeeded() {
        withContext(Dispatchers.IO) {
            if (mediaDao.getMediaCount() == 0) {
                mediaDao.upsertAll(SampleCloudCatalog.defaultStreams.map { MediaEntity.fromDomain(it) })
            }
            AuraDownloadUtil.getDownloadManager(context)
        }
    }

    suspend fun addLocalUri(uri: Uri, forcedMediaType: MediaType? = null): MediaEntry =
        withContext(Dispatchers.IO) {
            val displayName = resolveDisplayName(uri)
            val mime = context.contentResolver.getType(uri)
            var durationMs = 0L
            var width = 0
            var height = 0
            var hasVideo = forcedMediaType == MediaType.VIDEO

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
                val videoFlag = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
                if (forcedMediaType == null) {
                    hasVideo = videoFlag == "yes" || (width > 0 && height > 0) ||
                        (mime?.startsWith("video/") == true)
                }
            } catch (_: Exception) {
                if (forcedMediaType == null) {
                    hasVideo = mime?.startsWith("video/") == true
                }
            } finally {
                try { retriever.release() } catch (_: Exception) {}
            }

            val is4K = maxOf(width, height) >= 2160
            val resLabel = when {
                !hasVideo -> "Hi-Res Audio"
                maxOf(width, height) >= 3840 -> "4K UHD"
                maxOf(width, height) >= 2560 -> "1440p QHD"
                maxOf(width, height) >= 1920 -> "1080p HD"
                height > 0 -> "${height}p"
                else -> "Local Video"
            }

            val mediaType = forcedMediaType ?: if (hasVideo) MediaType.VIDEO else MediaType.AUDIO
            val entry = MediaEntry(
                id = "local_${UUID.randomUUID()}",
                title = displayName,
                uri = uri.toString(),
                mediaType = mediaType,
                sourceType = MediaSourceType.LOCAL,
                mimeType = mime,
                durationMs = durationMs,
                resolutionLabel = resLabel,
                audioCodecLabel = if (hasVideo) "Spatial Multi-Track" else "Lossless / Stereo",
                isDolbyAtmos = true,
                is4K = is4K,
                artistOrChannel = "Device Storage",
                queueOrder = -1,
                addedAt = System.currentTimeMillis()
            )
            mediaDao.upsertMedia(MediaEntity.fromDomain(entry))
            entry
        }

    suspend fun addCloudStream(
        title: String,
        url: String,
        mediaType: MediaType,
        resolutionLabel: String,
        isDolbyAtmos: Boolean
    ): MediaEntry = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        val mime = when {
            cleanUrl.contains(".m3u8", ignoreCase = true) -> "application/x-mpegURL"
            cleanUrl.contains(".mpd", ignoreCase = true) -> "application/dash+xml"
            mediaType == MediaType.AUDIO -> "audio/mpeg"
            else -> "video/mp4"
        }
        val entry = MediaEntry(
            id = "cloud_${UUID.randomUUID()}",
            title = title.ifBlank { cleanUrl.substringAfterLast('/').ifBlank { "Cloud Stream" } },
            uri = cleanUrl,
            mediaType = mediaType,
            sourceType = MediaSourceType.CLOUD_STREAM,
            mimeType = mime,
            resolutionLabel = resolutionLabel,
            audioCodecLabel = if (isDolbyAtmos) "Dolby Atmos Spatial" else "Cloud Stream",
            isDolbyAtmos = isDolbyAtmos,
            is4K = resolutionLabel.contains("4K", ignoreCase = true),
            artistOrChannel = "Custom Cloud Stream",
            queueOrder = -1,
            addedAt = System.currentTimeMillis()
        )
        mediaDao.upsertMedia(MediaEntity.fromDomain(entry))
        entry
    }

    suspend fun toggleFavorite(id: String, current: Boolean) {
        mediaDao.setFavorite(id, !current)
    }

    suspend fun updateResumePosition(id: String, positionMs: Long) {
        mediaDao.updatePosition(id, positionMs)
    }

    suspend fun attachSubtitle(id: String, subtitleUri: String?) {
        mediaDao.updateSubtitleUri(id, subtitleUri)
    }

    suspend fun reorderQueue(orderedIds: List<String>) {
        orderedIds.forEachIndexed { index, id ->
            mediaDao.updateQueueOrder(id, index)
        }
    }

    suspend fun deleteMedia(id: String) {
        AuraDownloadUtil.removeOfflineDownload(context, id)
        mediaDao.deleteById(id)
    }

    suspend fun addBookmark(mediaId: String, timestampMs: Long, label: String) {
        bookmarkDao.insertBookmark(
            BookmarkEntity(
                mediaId = mediaId,
                timestampMs = timestampMs,
                label = label
            )
        )
    }

    suspend fun deleteBookmark(bookmarkId: Long) {
        bookmarkDao.deleteBookmark(bookmarkId)
    }

    suspend fun saveCustomEqPreset(preset: EqPreset) {
        eqPresetDao.upsertPreset(CustomEqPresetEntity.fromDomain(preset))
    }

    suspend fun deleteCustomEqPreset(presetId: String) {
        eqPresetDao.deletePreset(presetId)
    }

    fun startDownload(entry: MediaEntry) {
        AuraDownloadUtil.startOfflineDownload(context, entry)
    }

    fun removeDownload(entryId: String) {
        AuraDownloadUtil.removeOfflineDownload(context, entryId)
    }

    private fun resolveDisplayName(uri: Uri): String {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        } catch (_: Exception) {}
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Local Media"
    }
}
