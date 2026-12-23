package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.BookmarkEntry
import com.example.data.model.DownloadStatus
import com.example.data.model.EqPreset
import com.example.data.model.MediaEntry
import com.example.data.model.MediaSourceType
import com.example.data.model.MediaType
import com.example.data.model.ReverbRoomMode
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "media_items")
data class MediaEntity(
    @PrimaryKey val id: String,
    val title: String,
    val uri: String,
    val mediaType: String,
    val sourceType: String,
    val mimeType: String? = null,
    val durationMs: Long = 0L,
    val resolutionLabel: String = "HD",
    val audioCodecLabel: String = "Stereo AAC",
    val isDolbyAtmos: Boolean = false,
    val is4K: Boolean = false,
    val thumbnailUri: String? = null,
    val subtitleUri: String? = null,
    val artistOrChannel: String = "Aura3D Library",
    val isFavorite: Boolean = false,
    val lastPositionMs: Long = 0L,
    val queueOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(
        downloadStatus: DownloadStatus = DownloadStatus.NONE,
        downloadProgress: Float = 0f,
        downloadedBytes: Long = 0L
    ): MediaEntry = MediaEntry(
        id = id,
        title = title,
        uri = uri,
        mediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.VIDEO),
        sourceType = runCatching { MediaSourceType.valueOf(sourceType) }.getOrDefault(MediaSourceType.LOCAL),
        mimeType = mimeType,
        durationMs = durationMs,
        resolutionLabel = resolutionLabel,
        audioCodecLabel = audioCodecLabel,
        isDolbyAtmos = isDolbyAtmos,
        is4K = is4K,
        thumbnailUri = thumbnailUri,
        subtitleUri = subtitleUri,
        artistOrChannel = artistOrChannel,
        isFavorite = isFavorite,
        lastPositionMs = lastPositionMs,
        queueOrder = queueOrder,
        addedAt = addedAt,
        downloadStatus = downloadStatus,
        downloadProgress = downloadProgress,
        downloadedBytes = downloadedBytes
    )

    companion object {
        fun fromDomain(entry: MediaEntry): MediaEntity = MediaEntity(
            id = entry.id,
            title = entry.title,
            uri = entry.uri,
            mediaType = entry.mediaType.name,
            sourceType = entry.sourceType.name,
            mimeType = entry.mimeType,
            durationMs = entry.durationMs,
            resolutionLabel = entry.resolutionLabel,
            audioCodecLabel = entry.audioCodecLabel,
            isDolbyAtmos = entry.isDolbyAtmos,
            is4K = entry.is4K,
            thumbnailUri = entry.thumbnailUri,
            subtitleUri = entry.subtitleUri,
            artistOrChannel = entry.artistOrChannel,
            isFavorite = entry.isFavorite,
            lastPositionMs = entry.lastPositionMs,
            queueOrder = entry.queueOrder,
            addedAt = entry.addedAt
        )
    }
}

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaId: String,
    val timestampMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): BookmarkEntry = BookmarkEntry(
        id = id,
        mediaId = mediaId,
        timestampMs = timestampMs,
        label = label,
        createdAt = createdAt
    )
}

@Entity(tableName = "custom_eq_presets")
data class CustomEqPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bandsJson: String,
    val bassBoost: Int,
    val virtualizer3D: Int,
    val spatialWidth: Float,
    val spatialAzimuthDeg: Float,
    val spatialElevationDeg: Float,
    val reverbMode: String,
    val loudnessGainMb: Int,
    val dolbyAtmosEnabled: Boolean
) {
    fun toDomain(): EqPreset {
        val bands = runCatching { Json.decodeFromString<List<Float>>(bandsJson) }
            .getOrDefault(List(16) { 0f })
        return EqPreset(
            id = id,
            name = name,
            category = "Custom",
            bandsDb = bands,
            bassBoost = bassBoost,
            virtualizer3D = virtualizer3D,
            spatialWidth = spatialWidth,
            spatialAzimuthDeg = spatialAzimuthDeg,
            spatialElevationDeg = spatialElevationDeg,
            reverbMode = runCatching { ReverbRoomMode.valueOf(reverbMode) }.getOrDefault(ReverbRoomMode.NONE),
            loudnessGainMb = loudnessGainMb,
            dolbyAtmosEnabled = dolbyAtmosEnabled,
            isBuiltIn = false
        )
    }

    companion object {
        fun fromDomain(preset: EqPreset): CustomEqPresetEntity = CustomEqPresetEntity(
            id = preset.id,
            name = preset.name,
            bandsJson = Json.encodeToString(preset.bandsDb),
            bassBoost = preset.bassBoost,
            virtualizer3D = preset.virtualizer3D,
            spatialWidth = preset.spatialWidth,
            spatialAzimuthDeg = preset.spatialAzimuthDeg,
            spatialElevationDeg = preset.spatialElevationDeg,
            reverbMode = preset.reverbMode.name,
            loudnessGainMb = preset.loudnessGainMb,
            dolbyAtmosEnabled = preset.dolbyAtmosEnabled
        )
    }
}

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items ORDER BY queueOrder ASC, addedAt DESC")
    fun observeAllMedia(): Flow<List<MediaEntity>>

    @Query("SELECT COUNT(*) FROM media_items")
    suspend fun getMediaCount(): Int

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): MediaEntity?

    @Query("SELECT * FROM media_items WHERE uri = :uri LIMIT 1")
    suspend fun findByUri(uri: String): MediaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMedia(entity: MediaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<MediaEntity>)

    @Query("UPDATE media_items SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE media_items SET lastPositionMs = :positionMs WHERE id = :id")
    suspend fun updatePosition(id: String, positionMs: Long)

    @Query("UPDATE media_items SET subtitleUri = :subtitleUri WHERE id = :id")
    suspend fun updateSubtitleUri(id: String, subtitleUri: String?)

    @Query("UPDATE media_items SET queueOrder = :order WHERE id = :id")
    suspend fun updateQueueOrder(id: String, order: Int)

    @Query("SELECT * FROM media_items WHERE sourceType = 'LOCAL' AND durationMs = 0 LIMIT :limit")
    suspend fun findUnenrichedLocalMedia(limit: Int = 500): List<MediaEntity>

    @Query("UPDATE media_items SET durationMs = :durationMs, resolutionLabel = :resolutionLabel, is4K = :is4K WHERE id = :id")
    suspend fun updateMediaMetadata(id: String, durationMs: Long, resolutionLabel: String, is4K: Boolean)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE mediaId = :mediaId ORDER BY timestampMs ASC")
    fun observeBookmarksForMedia(mediaId: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)
}

@Dao
interface EqPresetDao {
    @Query("SELECT * FROM custom_eq_presets ORDER BY name ASC")
    fun observeCustomPresets(): Flow<List<CustomEqPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreset(preset: CustomEqPresetEntity)

    @Query("DELETE FROM custom_eq_presets WHERE id = :id")
    suspend fun deletePreset(id: String)
}

@Database(
    entities = [MediaEntity::class, BookmarkEntity::class, CustomEqPresetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun eqPresetDao(): EqPresetDao

    companion object {
        @Volatile
        private var INSTANCE: AuraDatabase? = null

        fun getInstance(context: Context): AuraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AuraDatabase::class.java,
                    "aura3d_database.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
