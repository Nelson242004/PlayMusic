package com.github.soundpod.service

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class OfflineCacheManager(context: Context) {
    val cache: SimpleCache = SimpleCache(
        context.filesDir.resolve("offline_audio").also { it.mkdirs() },
        NoOpCacheEvictor(),
        StandaloneDatabaseProvider(context)
    )

    fun release() {
        cache.release()
    }
}
