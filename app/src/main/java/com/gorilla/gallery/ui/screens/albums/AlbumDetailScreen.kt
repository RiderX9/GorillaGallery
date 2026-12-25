package com.gorilla.gallery.ui.screens.albums

import androidx.compose.runtime.setValue
import androidx.compose.foundation.background

import androidx.compose.runtime.getValue

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import com.gorilla.gallery.ui.components.GlassAlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.gorilla.gallery.R
import com.gorilla.gallery.ui.theme.SpringSpecs
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.components.MediaGrid
import com.gorilla.gallery.ui.components.MediaSection
import com.gorilla.gallery.ui.components.SelectionActionBar
import com.gorilla.gallery.ui.components.SortMode
import com.gorilla.gallery.ui.components.shareItems

fun groupByGranularity(
    items: List<MediaItem>,
    granularity: com.gorilla.gallery.data.settings.DateGranularity,
    ascending: Boolean = false,
    context: android.content.Context? = null,
    useDateModified: Boolean = false,
): List<MediaSection> = com.gorilla.gallery.ui.screens.timeline.groupByDate(
    items = items,
    granularity = granularity,
    ascending = ascending,
    context = context,
    useDateModified = useDateModified,
)

@Composable
fun AlbumDetailScreen(
    app: AppViewModel,
    bucketId: Long,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    viewerOpen: Boolean = false,
    onOpenViewer: (List<MediaItem>, android.net.Uri, Rect?) -> Unit,
) {
    val albumRepo = app.container.albumRepository
    val itemsFlow = remember(bucketId) { albumRepo.itemsInAlbum(bucketId) }
    val nameFlow = remember(bucketId) { albumRepo.albumName(bucketId) }
    val items by itemsFlow.collectAsStateWithLifecycle(emptyList())
    val name by nameFlow.collectAsStateWithLifecycle(stringResource(R.string.nav_albums))
    val settings by app.settings.collectAsStateWithLifecycle()
    val focusedItem by app.focusedItem.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val allMediaLabel = stringResource(R.string.filter_all_media)
    val photosLabel = stringResource(R.string.album_photos)
    val videosLabel = stringResource(R.string.album_videos)

    var selectedFilter by remember { mutableStateOf(allMediaLabel) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(SortMode.DATE_TAKEN) }
    var sortAscending by remember { mutableStateOf(false) }

    val searchedItems = remember(items, selectedFilter, searchQuery, photosLabel, videosLabel) {
        val filteredByFilter = when (selectedFilter) {
            photosLabel -> items.filter { !it.isVideo }
            videosLabel -> items.filter { it.isVideo }
            else -> items
        }
        if (searchQuery.isBlank()) {
            filteredByFilter
        } else {
            filteredByFilter.filter { it.displayName.contains(searchQuery, ignoreCase = true) }
        }
    }

    val filteredItems = remember(searchedItems, sortMode, sortAscending) {
        val sorted = when (sortMode) {
            SortMode.DATE_TAKEN -> searchedItems.sortedBy { it.dateTakenMs }
            SortMode.DATE_MODIFIED -> searchedItems.sortedBy { it.dateModifiedSec }
            SortMode.NAME -> searchedItems.sortedBy { it.displayName }
            SortMode.FILE_SIZE -> searchedItems.sortedBy { it.sizeBytes }
        }
        if (sortAscending) sorted else sorted.reversed()
    }

    var selected by remember { mutableStateOf(setOf<Long>()) }
    var isSelecting by remember { mutableStateOf(false) }
    val skipConfirm = com.gorilla.gallery.ui.theme.LocalAppSettings.current.skipConfirmationsAndToasts
    var showDeleteConfirm by remember { mutableStateOf<List<com.gorilla.gallery.data.model.MediaItem>?>(null) }
    var showSecureConfirm by remember { mutableStateOf<List<com.gorilla.gallery.data.model.MediaItem>?>(null) }
    val selectionMode = isSelecting || selected.isNotEmpty()
    fun clear() { selected = emptySet(); isSelecting = false }
    val selectedItems = remember(selected, filteredItems) { filteredItems.filter { it.id in selected } }
    androidx.compose.runtime.LaunchedEffect(filteredItems) {
        if (selected.isNotEmpty()) {
            val visibleIds = filteredItems.mapTo(HashSet()) { it.id }
            if (selected.any { it !in visibleIds }) {
                selected = selected.filterTo(LinkedHashSet()) { it in visibleIds }
            }
        }
    }
    BackHandler(enabled = selectionMode) { clear() }
    
    var headerHeightPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val topPadding = with(androidx.compose.ui.platform.LocalDensity.current) { headerHeightPx.toDp() }

    val gridBackdrop = com.kyant.backdrop.backdrops.rememberLayerBackdrop()

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.graphicsLayer {}.layerBackdrop(gridBackdrop).background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)) {
            com.gorilla.gallery.ui.components.SortTransition(
                sortState = Pair(sortMode, sortAscending),
                contentKey = { it }
            ) { state ->
                val (currentSortMode, currentSortAscending) = state
                val currentItems = remember(searchedItems, currentSortMode, currentSortAscending) {
                    val sorted = when (currentSortMode) {
                        SortMode.DATE_TAKEN -> searchedItems.sortedBy { it.dateTakenMs }
                        SortMode.DATE_MODIFIED -> searchedItems.sortedBy { it.dateModifiedSec }
                        SortMode.NAME -> searchedItems.sortedBy { it.displayName }
                        SortMode.FILE_SIZE -> searchedItems.sortedBy { it.sizeBytes }
                    }
                    if (currentSortAscending) sorted else sorted.reversed()
                }
                val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                val gridPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding() + topPadding,
                    bottom = contentPadding.calculateBottomPadding()
                )

                MediaGrid(
                    state = gridState,
                    viewerOpen = viewerOpen,
                    focusedItem = focusedItem,
                    sections = if (currentItems.isEmpty()) emptyList() else {
                        if (currentSortMode == SortMode.DATE_TAKEN || currentSortMode == SortMode.DATE_MODIFIED) {
                            groupByGranularity(
                                items = currentItems,
                                granularity = settings.dateGranularity,
                                ascending = currentSortAscending,
                                context = context,
                                useDateModified = currentSortMode == SortMode.DATE_MODIFIED,
                            )
                        } else {
                            val headerLabel = if (settings.dateGranularity == com.gorilla.gallery.data.settings.DateGranularity.ALL) "" else when (currentSortMode) {
                                SortMode.NAME -> if (currentSortAscending) stringResource(R.string.sort_name_az) else stringResource(R.string.sort_name_za)
                                SortMode.FILE_SIZE -> {
                                    val base = stringResource(R.string.sort_file_size)
                                    if (currentSortAscending) "$base ↑" else "$base ↓"
                                }
                                else -> stringResource(currentSortMode.labelRes)
                            }
                            listOf(MediaSection(currentSortMode.name, headerLabel, currentItems))
                        }
                    },
                columns = settings.gridColumns,
                selectionMode = selectionMode,
                selectedIds = selected,
                highQualityThumbnails = settings.highQualityThumbnails,
                onColumnsChange = { app.setGridColumns(it) },
                onClick = { item, bounds ->
                    if (selectionMode) selected = if (item.id in selected) selected - item.id else selected + item.id
                    else onOpenViewer(currentItems, item.uri, bounds)
                },
                onLongClick = { item -> selected = selected + item.id },
                dragSelectionEnabled = true,
                onDragSelectionChange = { selected = it },
                contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding() + topPadding,
                    bottom = contentPadding.calculateBottomPadding()
                ),
                headerContent = null,
                maxColumns = 6
                )
            }
        }

        com.gorilla.gallery.ui.components.AlbumHeader(
            title = name,
            eyebrow = stringResource(R.string.favorites_local_album),
            countText = if (filteredItems.size == 1) stringResource(R.string.album_item_count, 1) else stringResource(R.string.album_items_count, filteredItems.size),
            onBack = onBack,
            onSelectToggle = {
                if (selectionMode) clear() else isSelecting = true
            },
            isSelectionMode = selectionMode,
            filters = listOf(allMediaLabel, photosLabel, videosLabel),
            selectedFilter = selectedFilter,
            onFilterSelected = { selectedFilter = it },
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            onSelectAll = if (filteredItems.isEmpty()) null else { { selected = filteredItems.map { it.id }.toSet(); isSelecting = true } },
            onRenameAlbum = { newName ->
                app.container.albumRepository.renameAlbum(bucketId, newName)
                app.showSnackbar.tryEmit(context.getString(R.string.toast_album_renamed, newName))
            },
            onShareAlbum = if (filteredItems.isEmpty()) null else { { com.gorilla.gallery.ui.components.shareItems(context, filteredItems) } },
            onExportAlbum = if (filteredItems.isEmpty()) null else { { com.gorilla.gallery.ui.components.exportAsZip(context, filteredItems, name) } },
            sortMode = sortMode,
            onSortModeChange = { sortMode = it },
            sortAscending = sortAscending,
            onSortAscendingChange = { sortAscending = it },
            backdrop = gridBackdrop,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { headerHeightPx = it.height }
        )

        var showMoveToAlbum by remember { mutableStateOf<List<com.gorilla.gallery.data.model.MediaItem>?>(null) }
        val hasSelectionDock = com.gorilla.gallery.ui.components.BindSelectionDockEffect(
            selectionMode = selectionMode,
            selected,
            filteredItems.size,
        ) {
            com.gorilla.gallery.ui.components.SelectionDockData(
                count = selected.size,
                allSelected = filteredItems.isNotEmpty() && selected.size == filteredItems.size,
                allFavorited = selectedItems.isNotEmpty() && selectedItems.all { it.isFavorite },
                onCancel = { clear() },
                onSelectAll = {
                    if (selected.size == filteredItems.size) {
                        clear()
                    } else {
                        selected = filteredItems.map { it.id }.toSet()
                    }
                },
                onFavorite = { if (selectedItems.isNotEmpty()) { app.favoriteSelection(selectedItems); clear() } },
                onShare = { if (selectedItems.isNotEmpty()) shareItems(context, selectedItems) },
                onMove = { if (selectedItems.isNotEmpty()) showMoveToAlbum = selectedItems },
                onSecure = { if (selectedItems.isNotEmpty()) { if (skipConfirm) { app.moveToSecure(selectedItems); clear() } else { showSecureConfirm = selectedItems } } },
                onDelete = { if (selectedItems.isNotEmpty()) { if (skipConfirm) { app.moveToTrash(selectedItems); clear() } else { showDeleteConfirm = selectedItems } } },
            )
        }

        AnimatedVisibility(
            visible = selectionMode && !hasSelectionDock,
            enter = slideInVertically(SpringSpecs.OffsetSpring) { it } + fadeIn(SpringSpecs.Standard),
            exit = slideOutVertically(SpringSpecs.OffsetSpring) { it } + fadeOut(SpringSpecs.Standard),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 82.dp),
        ) {
            SelectionActionBar(
                count = selected.size,
                allSelected = filteredItems.isNotEmpty() && selected.size == filteredItems.size,
                onSelectAll = {
                    if (selected.size == filteredItems.size) {
                        clear()
                    } else {
                        selected = filteredItems.map { it.id }.toSet()
                    }
                },
                onFavorite = { if (selectedItems.isNotEmpty()) { app.favoriteSelection(selectedItems); clear() } },
                onShare = { if (selectedItems.isNotEmpty()) shareItems(context, selectedItems) },
                onSecure = { if (selectedItems.isNotEmpty()) { if (skipConfirm) { app.moveToSecure(selectedItems); clear() } else { showSecureConfirm = selectedItems } } },
                onDelete = { if (selectedItems.isNotEmpty()) { if (skipConfirm) { app.moveToTrash(selectedItems); clear() } else { showDeleteConfirm = selectedItems } } },
                backdrop = gridBackdrop,
            )
        }
        showDeleteConfirm?.let { itemsToDelete ->
            val moveToTrash = com.gorilla.gallery.ui.theme.LocalAppSettings.current.moveToTrashByDefaultForDelete
            val dockAnchor = com.gorilla.gallery.ui.components.LocalDockActionBounds.current.value
            GlassAlertDialog(
                onDismissRequest = { showDeleteConfirm = null },
                title = if (itemsToDelete.size == 1) stringResource(R.string.dialog_delete_title_single) else stringResource(R.string.dialog_delete_title_multi, itemsToDelete.size),
                text = if (moveToTrash) stringResource(R.string.dialog_delete_trash_prompt) else stringResource(R.string.dialog_delete_permanent_prompt),
                confirmLabel = stringResource(R.string.dialog_delete_confirm),
                onConfirm = {
                    showDeleteConfirm = null
                    app.moveToTrash(itemsToDelete)
                    clear()
                },
                dismissLabel = stringResource(R.string.dialog_cancel),
                onDismiss = { showDeleteConfirm = null },
                anchorBounds = dockAnchor,
            )
        }

        showSecureConfirm?.let { itemsToSecure ->
            val dockAnchor = com.gorilla.gallery.ui.components.LocalDockActionBounds.current.value
            GlassAlertDialog(
                onDismissRequest = { showSecureConfirm = null },
                title = stringResource(R.string.dialog_secure_title),
                text = if (itemsToSecure.size == 1) stringResource(R.string.dialog_secure_prompt_single) else stringResource(R.string.dialog_secure_prompt_multi, itemsToSecure.size),
                confirmLabel = stringResource(R.string.dialog_secure_confirm),
                onConfirm = {
                    showSecureConfirm = null
                    app.moveToSecure(itemsToSecure)
                    clear()
                },
                dismissLabel = stringResource(R.string.dialog_cancel),
                onDismiss = { showSecureConfirm = null },
                anchorBounds = dockAnchor,
            )
        }

        showMoveToAlbum?.let { itemsToMove ->
            val dockAnchor = com.gorilla.gallery.ui.components.LocalDockActionBounds.current.value
            val allAlbums by app.container.albumRepository.albums.collectAsStateWithLifecycle(initialValue = emptyList())
            val commonPath = itemsToMove.map { it.relativePath.trim('/').lowercase() }.distinct().singleOrNull()
                ?.let { itemsToMove.firstOrNull()?.relativePath }
            com.gorilla.gallery.ui.components.MoveToAlbumMorphDialog(
                albums = allAlbums,
                itemCount = itemsToMove.size,
                anchorBounds = dockAnchor,
                currentRelativePath = commonPath,
                onCreateAlbum = { name ->
                    if (app.container.albumRepository.createAlbum(name)) {
                        com.gorilla.gallery.ui.components.CompactAlbumOption(
                            name = name,
                            relativePath = "Pictures/$name/",
                            count = 0,
                        )
                    } else {
                        null
                    }
                },
                onConfirm = { targetPath ->
                    showMoveToAlbum = null
                    app.moveToAlbum(itemsToMove, targetPath)
                    clear()
                },
                onDismiss = { showMoveToAlbum = null },
            )
        }
    }
}
