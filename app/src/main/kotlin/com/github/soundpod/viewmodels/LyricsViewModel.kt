package com.github.soundpod.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.soundpod.db
import com.github.soundpod.models.Lyrics
import com.github.soundpod.models.LyricsTranslation
import com.github.soundpod.service.LyricsTranslationLanguage
import com.github.soundpod.service.LyricsTranslationManager
import com.github.soundpod.service.LyricsTranslationStatus
import com.github.soundpod.utils.LyricLine
import com.github.soundpod.utils.LyricsData
import com.github.soundpod.utils.LyricsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LyricsViewModel : ViewModel() {
    private val _lyricsData = MutableStateFlow<LyricsData>(LyricsData.None)
    val lyricsData: StateFlow<LyricsData> = _lyricsData.asStateFlow()

    private val _rawLyrics = MutableStateFlow<Lyrics?>(null)
    val rawLyrics: StateFlow<Lyrics?> = _rawLyrics.asStateFlow()

    private val _currentTranslation = MutableStateFlow<LyricsTranslation?>(null)
    val currentTranslation: StateFlow<LyricsTranslation?> = _currentTranslation.asStateFlow()

    private val _selectedTranslationLanguage = MutableStateFlow(LyricsTranslationManager.supportedLanguages.first())
    val selectedTranslationLanguage: StateFlow<LyricsTranslationLanguage> = _selectedTranslationLanguage.asStateFlow()

    private val _showTranslation = MutableStateFlow(false)
    val showTranslation: StateFlow<Boolean> = _showTranslation.asStateFlow()

    private val _translationStatus = MutableStateFlow<LyricsTranslationStatus>(LyricsTranslationStatus.Idle)
    val translationStatus: StateFlow<LyricsTranslationStatus> = _translationStatus.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var lyricsJob: Job? = null
    private var currentMediaId: String? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    fun loadLyrics(mediaId: String?) {
        if (mediaId == null) {
            lyricsJob?.cancel()
            currentMediaId = null
            _rawLyrics.value = null
            _currentTranslation.value = null
            _lyricsData.value = LyricsData.None
            _isLoading.value = false
            return
        }

        if (currentMediaId == mediaId && lyricsJob?.isActive == true) return

        lyricsJob?.cancel()
        currentMediaId = mediaId
        lyricsJob = viewModelScope.launch {
            _isLoading.value = true
            _translationStatus.value = LyricsTranslationStatus.Idle

            _selectedTranslationLanguage
                .flatMapLatest { language ->
                    combine(
                        db.lyrics(mediaId),
                        db.lyricsTranslation(mediaId, language.code)
                    ) { lyrics, translation ->
                        lyrics to translation
                    }
                }
                .collectLatest { (rawLyrics, translation) ->
                    _rawLyrics.value = rawLyrics
                    _currentTranslation.value = translation
                    updateLyricsData()
                    _isLoading.value = false
                }
        }
    }

    fun selectTranslationLanguage(language: LyricsTranslationLanguage) {
        _selectedTranslationLanguage.value = language
        _showTranslation.value = false
        _translationStatus.value = LyricsTranslationStatus.Idle
    }

    fun toggleTranslation() {
        if (!_showTranslation.value && _currentTranslation.value == null) return
        _showTranslation.value = !_showTranslation.value
        updateLyricsData()
    }

    fun translateCurrentLyrics() {
        val mediaId = currentMediaId ?: return
        val lyrics = _rawLyrics.value ?: return
        val targetLanguage = _selectedTranslationLanguage.value
        val cachedTranslation = _currentTranslation.value

        if (cachedTranslation != null) {
            _showTranslation.value = true
            _translationStatus.value = LyricsTranslationStatus.Translated
            updateLyricsData()
            return
        }

        viewModelScope.launch {
            runCatching {
                val translation = LyricsTranslationManager.translate(
                    songId = mediaId,
                    lyrics = lyrics,
                    targetLanguage = targetLanguage,
                    onStatusChange = { status -> _translationStatus.value = status }
                )
                withContext(Dispatchers.IO) {
                    db.upsert(translation)
                }
                _currentTranslation.value = translation
            }.onSuccess {
                _showTranslation.value = true
                _translationStatus.value = LyricsTranslationStatus.Translated
                updateLyricsData()
            }.onFailure { error ->
                _translationStatus.value = LyricsTranslationStatus.Error(error.message)
            }
        }
    }

    private fun updateLyricsData() {
        val rawLyrics = _rawLyrics.value
        val translation = _currentTranslation.value

        viewModelScope.launch {
            val parsedData = withContext(Dispatchers.Default) {
                if (_showTranslation.value && translation != null) {
                    LyricsParser.parse(
                        syncedLyrics = translation.syncedTranslated,
                        fixedLyrics = translation.fixedTranslated
                    )
                } else {
                    LyricsParser.parse(
                        syncedLyrics = rawLyrics?.synced,
                        fixedLyrics = rawLyrics?.fixed
                    )
                }
            }
            _lyricsData.value = parsedData
        }
    }

    fun getActiveIndex(position: Long, lines: List<LyricLine>, offsetMs: Long = 0L): Int {
        if (lines.isEmpty()) return -1

        val lookaheadPosition = position + offsetMs + 600

        val index = lines.binarySearch { it.startMs.compareTo(lookaheadPosition) }

        return if (index >= 0) index else (-(index + 2)).coerceAtLeast(0)
    }
}
