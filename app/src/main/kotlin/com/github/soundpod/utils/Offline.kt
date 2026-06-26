package com.github.soundpod.utils

import androidx.media3.datasource.cache.Cache
import com.github.soundpod.models.Format

fun String.isLocalMediaId(): Boolean {
    return startsWith("content://") || startsWith("file://")
}

fun isOnlineDownloadCached(
    cache: Cache,
    songId: String,
    contentLength: Long?
): Boolean {
    val length = contentLength?.takeIf { it > 0 } ?: return false
    if (songId.isLocalMediaId()) return false
    return cache.isCached(songId, 0, length)
}

fun isOnlineDownloadCached(
    cache: Cache,
    songId: String,
    format: Format?
): Boolean {
    return isOnlineDownloadCached(cache, songId, format?.contentLength)
}
