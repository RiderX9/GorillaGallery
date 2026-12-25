package com.gorilla.gallery.ui.screens.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gorilla.gallery.AppContainer
import com.gorilla.gallery.data.model.Album
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.data.settings.AlbumSortMode
import com.gorilla.gallery.ui.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AlbumsViewModel(private val container: AppContainer) : ViewModel() {
    val albums: StateFlow<List<Album>> =
        combine(
            container.albumRepository.albums,
            container.settingsRepository.settings,
            container.albumRepository.hasCustomOrder,
        ) { rawAlbums, settings, hasCustomOrder ->
            val pinnedIds = settings.pinnedAlbumIds
            val unpinned = rawAlbums.filterNot { it.bucketId.toString() in pinnedIds }
            val sortedUnpinned = if (hasCustomOrder) {
                unpinned
            } else {
                when (settings.albumSortMode) {
                    AlbumSortMode.DEFAULT -> {
                        if (settings.albumSortAscending) unpinned.reversed() else unpinned
                    }
                    AlbumSortMode.NAME -> {
                        val base = unpinned.sortedBy { it.name.lowercase() }
                        if (settings.albumSortAscending) base else base.reversed()
                    }
                    AlbumSortMode.DATE_MODIFIED -> {
                        val base = unpinned.sortedBy { it.latestDateModifiedSec }
                        if (settings.albumSortAscending) base else base.reversed()
                    }
                    AlbumSortMode.FILE_SIZE -> {
                        val base = unpinned.sortedBy { it.totalSizeBytes }
                        if (settings.albumSortAscending) base else base.reversed()
                    }
                }
            }
            if (pinnedIds.isEmpty()) {
                sortedUnpinned
            } else {
                val totalCount = rawAlbums.size
                val topLimit = totalCount.coerceAtMost(4)
                val result = arrayOfNulls<Album>(totalCount)
                val overflowPinned = mutableListOf<Album>()
                rawAlbums.forEachIndexed { rawIdx, album ->
                    if (album.bucketId.toString() in pinnedIds) {
                        if (rawIdx < topLimit && result[rawIdx] == null) {
                            result[rawIdx] = album
                        } else {
                            overflowPinned += album
                        }
                    }
                }
                for (album in overflowPinned) {
                    val freeIdx = (topLimit - 1 downTo 0).firstOrNull { result[it] == null }
                        ?: result.indexOfFirst { it == null }
                    if (freeIdx != -1) result[freeIdx] = album
                }
                val unpinnedIter = sortedUnpinned.iterator()
                for (i in result.indices) {
                    if (result[i] == null && unpinnedIter.hasNext()) {
                        result[i] = unpinnedIter.next()
                    }
                }
                result.filterNotNull()
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Same Loading contract as the Timeline: stay in Loading until the library has items or the
    // scan has confirmed the device is genuinely empty (libraryEmpty == true), so albums never
    // flash an empty grid while freshly-scanned rows are still propagating from Room.
    val isLoading: StateFlow<Boolean> =
        combine(
            container.mediaRepository.items,
            container.mediaRepository.libraryEmpty,
        ) { items, libraryEmpty -> items.isEmpty() && libraryEmpty != true }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val photoCount: StateFlow<Int> =
        container.mediaRepository.items
            .map { items -> items.count { !it.isVideo } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val videoCount: StateFlow<Int> =
        container.mediaRepository.items
            .map { items -> items.count { it.isVideo } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val screenshotCount: StateFlow<Int> =
        container.mediaRepository.items
            .map { items -> items.count { it.isScreenshot } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val selfieCount: StateFlow<Int> =
        combine(
            container.mediaRepository.items,
            container.faceIndexRepository.selfiePaths,
        ) { items, selfiePaths ->
            items.count { !it.isVideo && it.uri.toString() in selfiePaths }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val favoriteCount: StateFlow<Int> =
        container.mediaRepository.items
            .map { items -> items.count { it.isFavorite } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val editedCount: StateFlow<Int> =
        container.mediaRepository.items
            .map { items -> items.count { it.isEdited } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val trashItems: StateFlow<List<MediaItem>> =
        container.trashRepository.items
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setAlbumSortMode(mode: AlbumSortMode) {
        container.albumRepository.clearAlbumOrder()
        viewModelScope.launch { container.settingsRepository.setAlbumSortMode(mode) }
    }

    fun setAlbumSortAscending(asc: Boolean) {
        container.albumRepository.clearAlbumOrder()
        viewModelScope.launch { container.settingsRepository.setAlbumSortAscending(asc) }
    }

    fun togglePinAlbum(album: Album, currentPinned: Set<String>): Boolean {
        val key = album.bucketId.toString()
        val liveIds = albums.value.mapTo(HashSet()) { it.bucketId.toString() }
        val activePinned = currentPinned.filterTo(LinkedHashSet()) { it in liveIds }
        val next = if (key in activePinned) {
            activePinned - key
        } else {
            if (activePinned.size >= 4) return false
            activePinned + key
        }
        viewModelScope.launch { container.settingsRepository.setPinnedAlbumIds(next) }
        return true
    }

    fun moveAlbum(album: Album, visibleAlbums: List<Album>, direction: Int): Boolean =
        container.albumRepository.moveAlbum(album.bucketId, visibleAlbums, direction)

    fun hideAlbumEntry(album: Album) {
        container.albumRepository.hideAlbumEntry(album)
        unpinAlbum(album)
    }

    fun deleteAlbumEntry(album: Album) {
        container.albumRepository.deleteAlbumEntry(album)
        unpinAlbum(album)
        if (album.relativePath.isNotBlank()) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                kotlinx.coroutines.delay(500)
                runCatching {
                    val dir = java.io.File("/storage/emulated/0/${album.relativePath.trim().trimEnd('/')}")
                    if (dir.isDirectory && dir.list()?.isEmpty() == true) {
                        dir.delete()
                    }
                }
            }
        }
    }

    private fun unpinAlbum(album: Album) {
        val key = album.bucketId.toString()
        viewModelScope.launch {
            val currentPinned = container.settingsRepository.settings.first().pinnedAlbumIds
            if (key in currentPinned) {
                container.settingsRepository.setPinnedAlbumIds(currentPinned - key)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { container -> AlbumsViewModel(container) }
    }
}
