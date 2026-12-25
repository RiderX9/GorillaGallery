package com.gorilla.gallery.ui.screens.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gorilla.gallery.R
import com.gorilla.gallery.data.settings.DateGranularity
import com.gorilla.gallery.ui.components.MediaSection
import com.gorilla.gallery.ui.components.SortMode
import com.gorilla.gallery.ui.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The three mutually-exclusive states the Timeline can be in — never observed inconsistently. */
sealed interface TimelineUiState {
    data object Loading : TimelineUiState
    data class Content(val sections: List<MediaSection>) : TimelineUiState
    data object Empty : TimelineUiState
}

class TimelineViewModel(
    private val container: com.gorilla.gallery.AppContainer,
) : ViewModel() {
    private val mediaRepo = container.mediaRepository
    private val settingsRepo = container.settingsRepository

    // A SINGLE source of truth for the screen. Deriving "loading" and "sections" as two
    // independent flows let Compose observe an inconsistent pair for a frame (loading already
    // false, sections not yet recomputed) which flashed the empty state. Collapsing the whole
    // decision into one flow makes Loading / Content / Empty mutually exclusive and atomic.
    private val _sortAscending = kotlinx.coroutines.flow.MutableStateFlow(false)
    val sortAscending: StateFlow<Boolean> = _sortAscending
    
    private val _sortMode = kotlinx.coroutines.flow.MutableStateFlow(SortMode.DATE_TAKEN)
    val sortMode: StateFlow<SortMode> = _sortMode

    val uiState: StateFlow<TimelineUiState> =
        combine(
            mediaRepo.items,
            settingsRepo.settings.map { it.dateGranularity },
            mediaRepo.libraryEmpty,
            _sortAscending,
            _sortMode
        ) { args ->
            val items = args[0] as List<com.gorilla.gallery.data.model.MediaItem>
            val granularity = args[1] as DateGranularity
            val libraryEmpty = args[2] as Boolean?
            val ascending = args[3] as Boolean
            val mode = args[4] as SortMode
            
            when {
                items.isNotEmpty() -> {
                    val sorted = when (mode) {
                        SortMode.DATE_TAKEN -> items.sortedBy { it.dateTakenMs }
                        SortMode.DATE_MODIFIED -> items.sortedBy { it.dateModifiedSec }
                        SortMode.NAME -> items.sortedBy { it.displayName }
                        SortMode.FILE_SIZE -> items.sortedBy { it.sizeBytes }
                    }
                    val ordered = if (ascending) sorted else sorted.reversed()
                    
                    val sections = if (mode == SortMode.DATE_TAKEN || mode == SortMode.DATE_MODIFIED) {
                        com.gorilla.gallery.ui.screens.timeline.groupByDate(ordered, granularity, ascending, container.context, useDateModified = mode == SortMode.DATE_MODIFIED)
                    } else {
                        val headerLabel = if (granularity == com.gorilla.gallery.data.settings.DateGranularity.ALL) "" else when (mode) {
                            SortMode.NAME -> if (ascending) container.context.getString(R.string.sort_name_az) else container.context.getString(R.string.sort_name_za)
                            SortMode.FILE_SIZE -> {
                                val base = container.context.getString(R.string.sort_file_size)
                                if (ascending) "$base ↑" else "$base ↓"
                            }
                            else -> container.context.getString(mode.labelRes)
                        }
                        listOf(MediaSection(mode.name, headerLabel, ordered))
                    }
                    TimelineUiState.Content(sections)
                }
                libraryEmpty == true -> TimelineUiState.Empty
                else -> TimelineUiState.Loading
            }
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TimelineUiState.Loading)

    fun setGranularity(g: DateGranularity) = viewModelScope.launch { settingsRepo.setDateGranularity(g) }
    fun setColumns(c: Int) = viewModelScope.launch { settingsRepo.setGridColumns(c) }
    
    fun setSortAscending(ascending: Boolean) {
        _sortAscending.value = ascending
    }
    
    fun setSortMode(mode: SortMode) {
        _sortMode.value = mode
    }

    companion object {
        val Factory = viewModelFactory { container -> TimelineViewModel(container) }
    }
}
