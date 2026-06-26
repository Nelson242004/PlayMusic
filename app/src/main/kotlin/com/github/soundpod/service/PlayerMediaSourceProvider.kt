package com.github.soundpod.service

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import com.github.soundpod.db
import com.github.soundpod.query
import com.github.soundpod.utils.isLocalMediaId
import com.github.soundpod.utils.isOnlineDownloadCached
import com.github.soundpod.utils.pauseSongCacheKey
import com.github.soundpod.utils.preferences
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.VideoStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

@UnstableApi
class PlayerMediaSourceProvider(
    private val context: Context,
    private val cacheManager: PlayerCacheManager,
    private val offlineCacheManager: OfflineCacheManager
) {
    private val urlCache = ConcurrentHashMap<String, Pair<Uri, Long>>()
    private val resolutionLocks = ConcurrentHashMap<String, ReentrantLock>()
    
    companion object {
        // Increase cache time to 4 hours since YouTube URLs usually last that long
        private const val CACHE_EXPIRATION_MS = 4 * 3600000L 
        private const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    }

    fun createMediaSourceFactory(): MediaSource.Factory {
        return DefaultMediaSourceFactory(createDataSourceFactory(), DefaultExtractorsFactory())
            .setLoadErrorHandlingPolicy(YouTube403ErrorPolicy(urlCache))
    }

    private fun createCacheDataSource(): DataSource.Factory {
        val upstreamFactory = androidx.media3.datasource.DefaultDataSource.Factory(
            context,
            DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(16000)
                .setReadTimeoutMs(8000)
                .setAllowCrossProtocolRedirects(true)
                .setUserAgent(DEFAULT_USER_AGENT)
        )

        val streamingCacheFactory = DataSource.Factory {
            val pauseSongCache = context.preferences.getBoolean(pauseSongCacheKey, false)

            val cacheFactory = CacheDataSource.Factory()
                .setCache(cacheManager.cache)
                .setUpstreamDataSourceFactory(upstreamFactory)

            if (pauseSongCache) {
                cacheFactory.setCacheWriteDataSinkFactory(null)
            } else {
                cacheFactory.setCacheWriteDataSinkFactory(CacheDataSink.Factory().setCache(cacheManager.cache))
            }
            cacheFactory.createDataSource()
        }

        return DataSource.Factory {
            CacheDataSource.Factory()
                .setCache(offlineCacheManager.cache)
                .setCacheWriteDataSinkFactory(null)
                .setUpstreamDataSourceFactory(streamingCacheFactory)
                .createDataSource()
        }
    }

    private fun createDataSourceFactory(): DataSource.Factory {
        return ResolvingDataSource.Factory(createCacheDataSource()) { dataSpec ->
            val videoId = dataSpec.key ?: throw java.io.IOException("A key must be set")
            val format = db.formatOnce(videoId)
            val offlineDownload = db.offlineDownloadOnce(videoId)

            if (videoId.isLocalMediaId() ||
                isOnlineDownloadCached(offlineCacheManager.cache, videoId, offlineDownload?.contentLength) ||
                isOnlineDownloadCached(cacheManager.cache, videoId, format)
            ) {
                dataSpec
            } else {
                val uri = resolveUrl(videoId)
                dataSpec.withUri(uri)
            }
        }
    }

    fun resolveUrl(videoId: String, preferHighQuality: Boolean = true): Uri {
        val cacheKey = "$videoId:${if (preferHighQuality) "high" else "standard"}"
        val lock = resolutionLocks.getOrPut(videoId) { ReentrantLock() }
        
        lock.withLock {
            val cachedEntry = urlCache[cacheKey]
            val currentTime = System.currentTimeMillis()

            if (cachedEntry != null && (currentTime - cachedEntry.second) < CACHE_EXPIRATION_MS) {
                return cachedEntry.first
            }

            val urlResult = runCatching {
                val streamExtractor = ServiceList.YouTube.getStreamExtractor("https://music.youtube.com/watch?v=$videoId")
                streamExtractor.fetchPage()

                val audioStreams = streamExtractor.audioStreams
                val videoStreams = streamExtractor.videoStreams

                val bestAudio = if (preferHighQuality) {
                    audioStreams.maxByOrNull { it.averageBitrate }
                } else {
                    audioStreams.filter { it.averageBitrate > 0 }.minByOrNull { it.averageBitrate }
                        ?: audioStreams.firstOrNull()
                }
                    ?: videoStreams.maxByOrNull { it.bitrate }
                    ?: audioStreams.firstOrNull()
                    ?: videoStreams.firstOrNull()
                    ?: throw Exception("No playable streams found by NewPipe for videoId: $videoId")

                val song = com.github.soundpod.models.Song(
                    id = videoId,
                    title = streamExtractor.name,
                    artistsText = com.github.innertube.Innertube.Info.cleanName(streamExtractor.uploaderName),
                    durationText = null,
                    thumbnailUrl = streamExtractor.thumbnails.firstOrNull()?.url
                )

                query {
                    db.insert(song)
                    val existingFormat = db.formatOnce(videoId)
                    db.insert(
                        com.github.soundpod.models.Format(
                            songId = videoId,
                            itag = when (bestAudio) {
                                is AudioStream -> bestAudio.formatId
                                is VideoStream -> bestAudio.formatId
                                else -> -1
                            },
                            mimeType = bestAudio.format?.mimeType,
                            bitrate = when (bestAudio) {
                                is AudioStream -> bestAudio.averageBitrate.toLong()
                                is VideoStream -> bestAudio.bitrate.toLong()
                                else -> -1L
                            },
                            loudnessDb = existingFormat?.loudnessDb,
                            contentLength = existingFormat?.contentLength,
                            lastModified = existingFormat?.lastModified
                        )
                    )
                }

                bestAudio.content
            }

            val rawUrl = urlResult.getOrThrow()
            val newUri = rawUrl.toUri()
            urlCache[cacheKey] = Pair(newUri, System.currentTimeMillis())
            
            // Clean up the lock map to prevent leaks
            resolutionLocks.remove(videoId)
            
            return newUri
        }
    }

    fun invalidateResolvedUrl(videoId: String?) {
        if (videoId == null) {
            urlCache.clear()
            return
        }
        urlCache.keys.filter { it == videoId || it.startsWith("$videoId:") }.forEach(urlCache::remove)
    }
}
@UnstableApi
private class YouTube403ErrorPolicy(
    private val urlCache: ConcurrentHashMap<String, Pair<Uri, Long>>
) : DefaultLoadErrorHandlingPolicy() {

    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val exception = loadErrorInfo.exception

        if (exception is HttpDataSource.InvalidResponseCodeException &&
            exception.responseCode in STALE_STREAM_RESPONSE_CODES
        ) {
            val videoId = loadErrorInfo.loadEventInfo.dataSpec.key
            Log.w(
                "PlayMusic-Playback",
                "Hit HTTP ${exception.responseCode} for $videoId. Evicting URL cache and retrying..."
            )
            
            if (videoId != null) {
                urlCache.keys.filter { it == videoId || it.startsWith("$videoId:") }.forEach(urlCache::remove)
            } else {
                urlCache.clear()
            }
            return 1000L
        }

        return super.getRetryDelayMsFor(loadErrorInfo)
    }

    private companion object {
        val STALE_STREAM_RESPONSE_CODES = setOf(401, 403, 404, 410, 416)
    }
}
