package com.github.soundpod.models

import androidx.compose.runtime.Immutable
import androidx.room.Embedded

@Immutable
data class SongWithOfflineDownload(
    @Embedded val song: Song,
    val contentLength: Long,
    val bytesDownloaded: Long,
    val downloadedAt: Long
)
