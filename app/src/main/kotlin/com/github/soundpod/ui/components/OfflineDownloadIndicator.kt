package com.github.soundpod.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import com.github.soundpod.LocalPlayerServiceBinder
import com.github.soundpod.R
import com.github.soundpod.db
import com.github.soundpod.service.OfflineDownloadStatus
import com.github.soundpod.utils.isLocalMediaId
import com.github.soundpod.utils.isOnlineDownloadCached

@Composable
fun OfflineDownloadIndicator(
    mediaId: String,
    modifier: Modifier = Modifier
) {
    val binder = LocalPlayerServiceBinder.current ?: return
    val states by binder.offlineDownloadStates.collectAsState()
    val status = states[mediaId]

    val offlineDownload by remember(mediaId) {
        db.offlineDownload(mediaId)
    }.collectAsState(initial = null, context = Dispatchers.IO)
    val cachedOfflineDownload = offlineDownload?.let {
        isOnlineDownloadCached(binder.offlineCache, mediaId, it.contentLength) ||
                isOnlineDownloadCached(binder.cache, mediaId, it.contentLength)
    } == true

    val isDownloaded = mediaId.isLocalMediaId() ||
            status == OfflineDownloadStatus.Downloaded ||
            cachedOfflineDownload
    val isMissingOfflineDownload = offlineDownload != null && !cachedOfflineDownload && status !is OfflineDownloadStatus.Downloading

    val progress = (status as? OfflineDownloadStatus.Downloading)?.progress

    when {
        status is OfflineDownloadStatus.Downloading -> {
            IndicatorSurface(
                modifier = modifier,
                contentDescription = stringResource(id = R.string.downloading)
            ) {
                if (progress != null) {
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        isDownloaded -> {
            IndicatorSurface(
                modifier = modifier,
                contentDescription = stringResource(id = R.string.downloaded)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        status == OfflineDownloadStatus.Error || isMissingOfflineDownload -> {
            IndicatorSurface(
                modifier = modifier,
                contentDescription = stringResource(id = R.string.download_failed)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun IndicatorSurface(
    modifier: Modifier,
    contentDescription: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.64F))
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
