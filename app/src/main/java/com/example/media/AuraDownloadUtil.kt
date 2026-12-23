package com.example.media

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class DownloadProgressInfo(
    val status: DownloadStatus,
    val progress: Float,
    val downloadedBytes: Long
)

@UnstableApi
object AuraDownloadUtil {

    const val DOWNLOAD_NOTIFICATION_CHANNEL_ID = "aura3d_offline_downloads"

    private var databaseProvider: DatabaseProvider? = null
    private var downloadCache: Cache? = null
    private var downloadManager: DownloadManager? = null
    private var downloadNotificationHelper: DownloadNotificationHelper? = null
    private var upstreamFactory: DataSource.Factory? = null
    private var cacheDataSourceFactory: DataSource.Factory? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _downloadsMap = MutableStateFlow<Map<String, DownloadProgressInfo>>(emptyMap())
    val downloadsMap: StateFlow<Map<String, DownloadProgressInfo>> = _downloadsMap.asStateFlow()

    @Synchronized
    fun getDatabaseProvider(context: Context): DatabaseProvider {
        if (databaseProvider == null) {
            databaseProvider = StandaloneDatabaseProvider(context.applicationContext)
        }
        return databaseProvider!!
    }

    @Synchronized
    fun getDownloadCache(context: Context): Cache {
        if (downloadCache == null) {
            val downloadContentDir = File(context.applicationContext.filesDir, "aura3d_offline_media")
            if (!downloadContentDir.exists()) downloadContentDir.mkdirs()
            downloadCache = SimpleCache(
                downloadContentDir,
                NoOpCacheEvictor(),
                getDatabaseProvider(context)
            )
        }
        return downloadCache!!
    }

    @Synchronized
    fun getUpstreamDataSourceFactory(context: Context): DataSource.Factory {
        if (upstreamFactory == null) {
            val client = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
            val httpFactory = OkHttpDataSource.Factory(client)
                .setUserAgent(
                    "Mozilla/5.0 (Linux; Android ${Build.VERSION.RELEASE}; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                )
            upstreamFactory = DefaultDataSource.Factory(context.applicationContext, httpFactory)
        }
        return upstreamFactory!!
    }

    @Synchronized
    fun getCacheDataSourceFactory(context: Context): DataSource.Factory {
        if (cacheDataSourceFactory == null) {
            cacheDataSourceFactory = CacheDataSource.Factory()
                .setCache(getDownloadCache(context))
                .setUpstreamDataSourceFactory(getUpstreamDataSourceFactory(context))
                .setCacheWriteDataSinkFactory(null)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        }
        return cacheDataSourceFactory!!
    }

    /**
     * Routes remote HTTP(S) streams through [CacheDataSource] (to serve offline cached
     * downloads transparently) while routing local `content://`, `file://`, and
     * `android.resource://` URIs directly to [DefaultDataSource] with zero cache overhead.
     */
    fun getPlaybackDataSourceFactory(context: Context): DataSource.Factory {
        val localFactory = getUpstreamDataSourceFactory(context)
        val cachedHttpFactory = getCacheDataSourceFactory(context)
        return DataSource.Factory {
            SchemeRoutingDataSource(
                localDataSource = localFactory.createDataSource(),
                remoteDataSource = cachedHttpFactory.createDataSource()
            )
        }
    }

    private class SchemeRoutingDataSource(
        private val localDataSource: DataSource,
        private val remoteDataSource: DataSource
    ) : DataSource {
        private var activeDataSource: DataSource? = null

        override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
            localDataSource.addTransferListener(transferListener)
            remoteDataSource.addTransferListener(transferListener)
        }

        override fun open(dataSpec: androidx.media3.datasource.DataSpec): Long {
            val scheme = dataSpec.uri.scheme?.lowercase()
            val chosen = if (scheme == "http" || scheme == "https") remoteDataSource else localDataSource
            activeDataSource = chosen
            return chosen.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return activeDataSource?.read(buffer, offset, length)
                ?: androidx.media3.common.C.RESULT_END_OF_INPUT
        }

        override fun getUri(): Uri? = activeDataSource?.uri

        override fun getResponseHeaders(): Map<String, List<String>> =
            activeDataSource?.responseHeaders ?: emptyMap()

        override fun close() {
            val active = activeDataSource
            activeDataSource = null
            active?.close()
        }
    }

    @Synchronized
    fun getDownloadNotificationHelper(context: Context): DownloadNotificationHelper {
        if (downloadNotificationHelper == null) {
            downloadNotificationHelper = DownloadNotificationHelper(
                context.applicationContext,
                DOWNLOAD_NOTIFICATION_CHANNEL_ID
            )
        }
        return downloadNotificationHelper!!
    }

    @Synchronized
    fun getDownloadManager(context: Context): DownloadManager {
        if (downloadManager == null) {
            val appCtx = context.applicationContext
            val dm = DownloadManager(
                appCtx,
                getDatabaseProvider(appCtx),
                getDownloadCache(appCtx),
                getUpstreamDataSourceFactory(appCtx),
                Executors.newFixedThreadPool(4)
            )
            dm.maxParallelDownloads = 3
            dm.addListener(object : DownloadManager.Listener {
                override fun onDownloadChanged(
                    downloadManager: DownloadManager,
                    download: Download,
                    finalException: Exception?
                ) {
                    refreshSnapshotAsync(downloadManager)
                }

                override fun onDownloadRemoved(
                    downloadManager: DownloadManager,
                    download: Download
                ) {
                    refreshSnapshotAsync(downloadManager)
                }
            })
            downloadManager = dm
            refreshSnapshotAsync(dm)
            startProgressPolling(dm)
        }
        return downloadManager!!
    }

    private fun startProgressPolling(dm: DownloadManager) {
        scope.launch {
            while (true) {
                val hasActive = runCatching { dm.currentDownloads.isNotEmpty() }.getOrDefault(false)
                if (hasActive) {
                    refreshSnapshotAsync(dm)
                }
                delay(650L)
            }
        }
    }

    fun refreshSnapshotAsync(dm: DownloadManager) {
        scope.launch {
            val map = withContext(Dispatchers.IO) {
                buildSnapshotMap(dm)
            }
            _downloadsMap.value = map
        }
    }

    private fun buildSnapshotMap(dm: DownloadManager): Map<String, DownloadProgressInfo> {
        val map = mutableMapOf<String, DownloadProgressInfo>()
        try {
            val cursor = dm.downloadIndex.getDownloads()
            cursor.use {
                while (it.moveToNext()) {
                    val dl = it.download
                    val status = when (dl.state) {
                        Download.STATE_COMPLETED -> DownloadStatus.COMPLETED
                        Download.STATE_DOWNLOADING -> DownloadStatus.DOWNLOADING
                        Download.STATE_QUEUED, Download.STATE_RESTARTING -> DownloadStatus.QUEUED
                        Download.STATE_FAILED -> DownloadStatus.FAILED
                        else -> DownloadStatus.NONE
                    }
                    val pct = if (dl.percentDownloaded >= 0f) {
                        (dl.percentDownloaded / 100f).coerceIn(0f, 1f)
                    } else if (status == DownloadStatus.COMPLETED) 1f else 0f
                    map[dl.request.id] = DownloadProgressInfo(
                        status = status,
                        progress = pct,
                        downloadedBytes = dl.bytesDownloaded
                    )
                }
            }
        } catch (_: Throwable) {
        }
        return map
    }

    fun startOfflineDownload(context: Context, entry: MediaEntry) {
        getDownloadManager(context)
        val request = DownloadRequest.Builder(entry.id, Uri.parse(entry.uri))
            .setMimeType(entry.mimeType)
            .setData(entry.title.toByteArray())
            .build()
        DownloadService.sendAddDownload(
            context.applicationContext,
            AuraDownloadService::class.java,
            request,
            false
        )
    }

    fun removeOfflineDownload(context: Context, mediaId: String) {
        getDownloadManager(context)
        DownloadService.sendRemoveDownload(
            context.applicationContext,
            AuraDownloadService::class.java,
            mediaId,
            false
        )
    }
}
