package com.github.soundpod.ui.screens.player.lyrics

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaMetadata
import com.github.core.ui.LocalAppearance
import com.github.soundpod.R
import com.github.soundpod.service.LyricsTranslationLanguage
import com.github.soundpod.service.LyricsTranslationManager
import com.github.soundpod.service.LyricsTranslationStatus
import com.github.soundpod.ui.appearance.LoadingAnimation
import com.github.soundpod.ui.components.EmptyState
import com.github.soundpod.ui.components.Overlay
import com.github.soundpod.utils.LyricsData
import com.github.soundpod.utils.lyricsSyncOffsetMsKey
import com.github.soundpod.utils.rememberPreference
import com.github.soundpod.viewmodels.LyricsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun LyricsOverlay(
    modifier: Modifier = Modifier,
    mediaId: String?,
    mediaMetadata: MediaMetadata?,
    currentPositionMs: Long,
    onSeekTo: (Long) -> Unit,
    viewModel: LyricsViewModel = viewModel()
) {
    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val (colorPalette) = LocalAppearance.current
    val lyricsData by viewModel.lyricsData.collectAsStateWithLifecycle()
    val rawLyrics by viewModel.rawLyrics.collectAsStateWithLifecycle()
    val currentTranslation by viewModel.currentTranslation.collectAsStateWithLifecycle()
    val selectedTranslationLanguage by viewModel.selectedTranslationLanguage.collectAsStateWithLifecycle()
    val showTranslation by viewModel.showTranslation.collectAsStateWithLifecycle()
    val translationStatus by viewModel.translationStatus.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    var lyricsOffsetMs by rememberPreference(lyricsSyncOffsetMsKey, 0f)
    var showLanguageDialog by remember { mutableStateOf(false) }

    LaunchedEffect(mediaId) {
        viewModel.loadLyrics(mediaId)
    }

    if (showLanguageDialog) {
        LyricsLanguageDialog(
            selectedLanguage = selectedTranslationLanguage,
            onSelectLanguage = { language ->
                viewModel.selectTranslationLanguage(language)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    Overlay(
        modifier = modifier,
        lazyListState = lazyListState,
        enableScrollbar = false,
        headerContent = {
            LyricsHeader(
                title = mediaMetadata?.title?.toString() ?: stringResource(R.string.lyrics),
                stateLabel = when {
                    isLoading -> stringResource(R.string.loading)
                    lyricsData is LyricsData.Synced -> stringResource(R.string.synced_lyrics_status)
                    lyricsData is LyricsData.Unsynced -> stringResource(R.string.unsynced_lyrics_status)
                    else -> stringResource(R.string.no_lyrics_status)
                },
                offsetMs = lyricsOffsetMs.toLong(),
                selectedTranslationLanguage = selectedTranslationLanguage,
                translationStatus = translationStatus,
                showTranslation = showTranslation,
                canTranslate = rawLyrics?.let { !it.fixed.isNullOrBlank() || !it.synced.isNullOrBlank() } == true,
                hasTranslation = currentTranslation != null,
                onDecreaseOffset = { lyricsOffsetMs = (lyricsOffsetMs - 500f).coerceAtLeast(-10_000f) },
                onIncreaseOffset = { lyricsOffsetMs = (lyricsOffsetMs + 500f).coerceAtMost(10_000f) },
                onResetSync = {
                    lyricsOffsetMs = 0f
                    coroutineScope.launch {
                        val currentLyrics = lyricsData as? LyricsData.Synced
                        val activeIndex = currentLyrics?.lines?.let {
                            viewModel.getActiveIndex(currentPositionMs, it, 0L)
                        } ?: -1
                        if (activeIndex >= 0) {
                            lazyListState.animateScrollToItem(activeIndex, 0)
                        }
                    }
                },
                onChooseLanguage = { showLanguageDialog = true },
                onTranslate = { viewModel.translateCurrentLyrics() },
                onToggleTranslation = { viewModel.toggleTranslation() },
                showSyncControls = lyricsData is LyricsData.Synced
            )
        }
    ) {
        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingAnimation(modifier = Modifier.size(50.dp))
            }
        } else {
            when (val currentLyrics = lyricsData) {
                is LyricsData.Synced -> {
                    var isSyncedMode by remember(mediaId, currentLyrics.lines) { mutableStateOf(true) }
                    var isAutoScrolling by remember(mediaId, currentLyrics.lines) { mutableStateOf(false) }

                    val activeIndex by remember(currentPositionMs, currentLyrics.lines, lyricsOffsetMs) {
                        derivedStateOf {
                            viewModel.getActiveIndex(
                                position = currentPositionMs,
                                lines = currentLyrics.lines,
                                offsetMs = lyricsOffsetMs.toLong()
                            )
                        }
                    }

                    val isScrolling by remember { derivedStateOf { lazyListState.isScrollInProgress } }
                    LaunchedEffect(isScrolling) {
                        if (isScrolling && !isAutoScrolling) {
                            isSyncedMode = false
                        }
                    }

                    LaunchedEffect(activeIndex, isSyncedMode) {
                        if (isSyncedMode && activeIndex >= 0) {
                            isAutoScrolling = true
                            try {
                                runCatching {
                                    lazyListState.animateScrollToItem(
                                        index = activeIndex,
                                        scrollOffset = 0
                                    )
                                }
                            } finally {
                                delay(120)
                                isAutoScrolling = false
                            }
                        }
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { isSyncedMode = true }
                                )
                            }
                    ) {
                        val halfHeightDp = maxHeight / 2

                        LazyColumn(
                            state = lazyListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = halfHeightDp),
                            verticalArrangement = Arrangement.spacedBy(32.dp)
                        ) {
                            itemsIndexed(
                                items = currentLyrics.lines,
                                key = { _, line -> "${mediaId}_${line.startMs}" }
                            ) { index, line ->
                                val distance = abs(index - activeIndex)
                                val isActive = index == activeIndex

                                val textColor by animateColorAsState(
                                    targetValue = if (isActive) colorPalette.text else colorPalette.textDisabled,
                                    animationSpec = tween(400),
                                    label = "color"
                                )

                                val scale by animateFloatAsState(
                                    targetValue = if (isActive && isSyncedMode) 1.1f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessLow
                                    ),
                                    label = "scale"
                                )

                                val blurRadius by animateFloatAsState(
                                    targetValue = when {
                                        !isSyncedMode -> 0f
                                        isActive -> 0f
                                        distance == 1 -> 1.5f
                                        distance == 2 -> 3f
                                        else -> 5f
                                    },
                                    animationSpec = tween(400),
                                    label = "blur"
                                )

                                val alpha by animateFloatAsState(
                                    targetValue = when {
                                        !isSyncedMode -> if (isActive) 1f else 0.5f
                                        isActive -> 1f
                                        distance == 1 -> 0.7f
                                        distance == 2 -> 0.4f
                                        else -> 0.1f
                                    },
                                    animationSpec = tween(400),
                                    label = "alpha"
                                )

                                Text(
                                    text = line.text,
                                    color = textColor,
                                    fontSize = 26.sp,
                                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                                    lineHeight = 36.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            transformOrigin = TransformOrigin.Center
                                        }
                                        .alpha(alpha)
                                        .blur(blurRadius.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            onSeekTo(line.startMs)
                                            isSyncedMode = true
                                        }
                                )
                            }
                        }
                    }
                }

                is LyricsData.Unsynced -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(24.dp)
                    ) {
                        item {
                            Text(
                                text = currentLyrics.text,
                                color = colorPalette.text,
                                fontSize = 18.sp,
                                lineHeight = 32.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                LyricsData.None -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyState(
                            icon = Icons.Outlined.Lyrics,
                            title = R.string.no_lyrics_found,
                            description = R.string.no_lyrics_description
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsHeader(
    title: String,
    stateLabel: String,
    offsetMs: Long,
    selectedTranslationLanguage: LyricsTranslationLanguage,
    translationStatus: LyricsTranslationStatus,
    showTranslation: Boolean,
    canTranslate: Boolean,
    hasTranslation: Boolean,
    onDecreaseOffset: () -> Unit,
    onIncreaseOffset: () -> Unit,
    onResetSync: () -> Unit,
    onChooseLanguage: () -> Unit,
    onTranslate: () -> Unit,
    onToggleTranslation: () -> Unit,
    showSyncControls: Boolean
) {
    val (colorPalette) = LocalAppearance.current

    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = colorPalette.text,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
        maxLines = 1
    )

    Text(
        text = buildString {
            append(stateLabel)
            if (showSyncControls) append(" · ${formatLyricsOffset(offsetMs)}")
            translationStatus.label()?.let { append(" · $it") }
        },
        style = MaterialTheme.typography.labelMedium,
        color = colorPalette.textDisabled,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showSyncControls) {
            IconButton(onClick = onDecreaseOffset) {
                Icon(
                    imageVector = Icons.Outlined.Remove,
                    contentDescription = stringResource(R.string.lyrics_offset_later),
                    tint = colorPalette.text
                )
            }
            IconButton(onClick = onResetSync) {
                Icon(
                    imageVector = Icons.Outlined.Sync,
                    contentDescription = stringResource(R.string.resync_lyrics),
                    tint = colorPalette.text
                )
            }
            IconButton(onClick = onIncreaseOffset) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.lyrics_offset_earlier),
                    tint = colorPalette.text
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        }

        TextButton(onClick = onChooseLanguage) {
            Text(text = selectedTranslationLanguage.label)
        }

        TextButton(
            enabled = canTranslate &&
                translationStatus !is LyricsTranslationStatus.DownloadingModel &&
                translationStatus !is LyricsTranslationStatus.Translating,
            onClick = onTranslate
        ) {
            Text(text = stringResource(R.string.translate_lyrics))
        }

        if (hasTranslation) {
            TextButton(onClick = onToggleTranslation) {
                Text(
                    text = if (showTranslation) {
                        stringResource(R.string.original_lyrics)
                    } else {
                        stringResource(R.string.translated_lyrics)
                    }
                )
            }
        }
    }
}

@Composable
private fun LyricsLanguageDialog(
    selectedLanguage: LyricsTranslationLanguage,
    onSelectLanguage: (LyricsTranslationLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.choose_translation_language)) },
        text = {
            Column {
                LyricsTranslationManager.supportedLanguages.forEach { language ->
                    TextButton(
                        onClick = { onSelectLanguage(language) },
                        enabled = language != selectedLanguage,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = language.label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun LyricsTranslationStatus.label(): String? {
    return when (this) {
        LyricsTranslationStatus.DownloadingModel -> stringResource(R.string.downloading_translation_language)
        LyricsTranslationStatus.Translating -> stringResource(R.string.translating_lyrics)
        LyricsTranslationStatus.Translated -> stringResource(R.string.translated_lyrics)
        is LyricsTranslationStatus.Error -> stringResource(R.string.translation_unavailable)
        LyricsTranslationStatus.Idle -> null
    }
}

private fun formatLyricsOffset(offsetMs: Long): String {
    if (offsetMs == 0L) return "0.0s"
    val sign = if (offsetMs > 0) "+" else "-"
    return "$sign${kotlin.math.abs(offsetMs) / 1000f}s"
}
