package com.github.soundpod.viewmodels.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.soundpod.appContext
import com.github.soundpod.db
import com.github.soundpod.enums.SongSortBy
import com.github.soundpod.enums.SortOrder
import com.github.soundpod.models.Song
import com.github.soundpod.query
import com.github.soundpod.utils.asMediaItem
import com.github.soundpod.utils.queryMediaStoreSongsResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class HomeSongsViewModel : ViewModel() {
    var items: List<Song> by mutableStateOf(emptyList())
        private set
    private var dbJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val mediaStoreResult = appContext.queryMediaStoreSongsResult()
            if (mediaStoreResult.songs.isNotEmpty() || mediaStoreResult.excludedSongIds.isNotEmpty()) {
                query {
                    if (mediaStoreResult.excludedSongIds.isNotEmpty()) {
                        db.deleteSongs(mediaStoreResult.excludedSongIds)
                    }
                    mediaStoreResult.songs.forEach { db.insert(it.asMediaItem) }
                }
            }
        }
    }

    fun loadSongs(
        sortBy: SongSortBy,
        sortOrder: SortOrder
    ) {
        dbJob?.cancel()

        dbJob = viewModelScope.launch {
            db.localSongs(sortBy, sortOrder)
                .collect { sortedSongs ->
                    items = sortedSongs
                }
        }
    }
}
