package com.github.soundpod.service

import androidx.core.net.toUri
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import com.github.innertube.Innertube
import com.github.innertube.requests.player
import com.github.soundpod.MainApplication
import com.github.soundpod.db
import com.github.soundpod.enums.OfflineDownloadQuality
import com.github.soundpod.models.Format
import com.github.soundpod.models.OfflineDownload
import com.github.soundpod.utils.getEnum
import com.github.soundpod.utils.isLocalMediaId
import com.github.soundpod.utils.isOnlineDownloadCached
import com.github.soundpod.utils.offlineDownloadQualityKey
import com.github.soundpod.utils.preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

sealed interface OfflineDownloadStatus {
    data class Downloading(val progress: Float?) : OfflineDownloadStatus
    data object Downloaded : OfflineDownloadStatus
    data object Error : OfflineDownloadStatus
}

@UnstableApi
class OfflineDownloadManager(
    private val cacheManager: PlayerCacheManager,
    private val offlineCacheManager: OfflineCacheManager,
    private val mediaSourceProvider: PlayerMediaSourceProvider,
    private val coroutineScope: CoroutineScope
) {
    private val mutableStates = MutableStateFlow<Map<String, OfflineDownloadStatus>>(emptyMap())
    private val downloadJobs = ConcurrentHashMap<String, Job>()
    val states: StateFlow<Map<String, OfflineDownloadStatus>> = mutableStates.asStateFlow()

    private companion object {
        const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        const val TAG = "OfflineDownload"
    }

    fun download(mediaItem: MediaItem) {
        val songId = mediaItem.mediaId
        if (songId.isLocalMediaId()) {
            mutableStates.update { it + (songId to OfflineDownloadStatus.Downloaded) }
            return
        }
        if (downloadJobs[songId]?.isActive == true) return

        mutableStates.update { it + (songId to OfflineDownloadStatus.Downloading(progress = null)) }

        downloadJobs[songId] = coroutineScope.launch {
            runCatching {
                val alreadyDownloaded = db.offlineDownloadOnce(songId)?.let { offlineDownload ->
                    isOnlineDownloadCached(offlineCacheManager.cache, songId, offlineDownload.contentLength) ||
                            isOnlineDownloadCached(cacheManager.cache, songId, offlineDownload.contentLength)
                } == true

                if (alreadyDownloaded) {
                    return@runCatching false
                }

                val downloadQuality = MainApplication.appContext.preferences.getEnum(
                    offlineDownloadQualityKey,
                    OfflineDownloadQuality.Standard
                )
                val uri = mediaSourceProvider.resolveUrl(
                    videoId = songId,
                    preferHighQuality = downloadQuality == OfflineDownloadQuality.High
                )
                val initialContentLength = resolveContentLength(songId, uri.toString())

                val dataSpec = DataSpec.Builder()
                    .setUri(uri)
                    .setKey(songId)
                    .setPosition(0)
                    .setLength(initialContentLength ?: C.LENGTH_UNSET.toLong())
                    .build()

                val upstreamDataSource = DefaultHttpDataSource.Factory()
                    .setAllowCrossProtocolRedirects(true)
                    .setUserAgent(DEFAULT_USER_AGENT)
                    .createDataSource()

                val cacheDataSource = CacheDataSource.Factory()
                    .setCache(offlineCacheManager.cache)
                    .setUpstreamDataSourceFactory { upstreamDataSource }
                    .createDataSource()

                var lastRequestLength = initialContentLength ?: C.LENGTH_UNSET.toLong()
                var lastBytesCached = 0L

                CacheWriter(cacheDataSource, dataSpec, null) { requestLength, bytesCached, _ ->
                    lastRequestLength = requestLength
                    lastBytesCached = bytesCached
                    val progress = if (requestLength > 0) {
                        (bytesCached.toFloat() / requestLength.toFloat()).coerceIn(0F, 1F)
                    } else {
                        null
                    }
                    mutableStates.update { it + (songId to OfflineDownloadStatus.Downloading(progress)) }
                }.cache()

                val finalContentLength = initialContentLength
                    ?: lastRequestLength.takeIf { it > 0 }
                    ?: lastBytesCached.takeIf { it > 0 }
                    ?: throw IllegalStateException("Missing downloaded length for offline download: $songId")

                if (!offlineCacheManager.cache.isCached(songId, 0, finalContentLength)) {
                    throw IllegalStateException("Incomplete offline cache for $songId")
                }

                db.insert(mediaItem)
                db.upsert(
                    OfflineDownload(
                        songId = songId,
                        contentLength = finalContentLength,
                        bytesDownloaded = finalContentLength,
                        downloadedAt = System.currentTimeMillis()
                    )
                )
                val existingFormat = db.formatOnce(songId)
                db.insert(
                    existingFormat?.copy(contentLength = finalContentLength)
                        ?: Format(
                            songId = songId,
                            contentLength = finalContentLength
                        )
                )
                true
            }.onSuccess {
                mutableStates.update { it + (songId to OfflineDownloadStatus.Downloaded) }
            }.onFailure { error ->
                Log.w(TAG, "Download failed songId=$songId cause=${error.message}", error)
                offlineCacheManager.cache.removeResource(songId)
                mutableStates.update { it + (songId to OfflineDownloadStatus.Error) }
            }.also {
                downloadJobs.remove(songId)
            }
        }
    }

    fun remove(songId: String) {
        downloadJobs.remove(songId)?.cancel()
        offlineCacheManager.cache.removeResource(songId)
        com.github.soundpod.query {
            db.removeOffline(listOf(songId))
        }
        mutableStates.update { it - songId }
    }

    fun remove(songIds: Collection<String>) {
        songIds.forEach { downloadJobs.remove(it)?.cancel() }
        songIds.forEach { offlineCacheManager.cache.removeResource(it) }
        com.github.soundpod.query {
            db.removeOffline(songIds.toList())
        }
        mutableStates.update { states -> states - songIds.toSet() }
    }

    private suspend fun resolveContentLength(songId: String, url: String): Long? {
        readHttpContentLength(url)?.let { return it }

        return Innertube.player(songId)
            ?.getOrNull()
            ?.streamingData
            ?.highestQualityFormat
            ?.contentLength
            ?.takeIf { it > 0 }
    }

    private fun readHttpContentLength(url: String): Long? {
        val dataSource = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent(DEFAULT_USER_AGENT)
            .createDataSource()

        return try {
            dataSource.open(
                DataSpec.Builder()
                    .setUri(url.toUri())
                    .setPosition(0)
                    .setLength(C.LENGTH_UNSET.toLong())
                    .build()
            ).takeIf { it > 0 }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { dataSource.close() }
        }
    }
}
