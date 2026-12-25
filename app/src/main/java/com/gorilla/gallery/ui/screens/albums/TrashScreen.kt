package com.gorilla.gallery.ui.screens.albums

import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding

import androidx.compose.runtime.getValue

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.RestoreFromTrash
import com.gorilla.gallery.ui.components.GlassAlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.kyant.backdrop.backdrops.layerBackdrop
import com.gorilla.gallery.ui.theme.pressScale
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.components.EmptyState
import com.gorilla.gallery.ui.components.MediaGrid
import com.gorilla.gallery.ui.components.MediaSection
import com.gorilla.gallery.ui.components.SortMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Full-screen Trash overlay: restore individual items or empty everything. */
@Composable
fun TrashScreen(
    app: AppViewModel,
    items: List<MediaItem>,
    onBack: () -> Unit,
    viewerOpen: Boolean = false,
    onOpenViewer: (List<MediaItem>, android.net.Uri, Rect?) -> Unit,
) {
    var confirmEmpty by remember { mutableStateOf(false) }
    var emptyAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var emptyPillContent by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    var hideEmptyPill by remember { mutableStateOf(false) }
    
    val settings by app.settings.collectAsStateWithLifecycle()
    val focusedItem by app.focusedItem.collectAsStateWithLifecycle()

    var isSelecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    val selectionMode = isSelecting || selected.isNotEmpty()
    fun toggleSelection(item: MediaItem) {
        val next = selected.toMutableSet()
        if (!next.remove(item.id)) next.add(item.id)
        selected = next
        if (selected.isEmpty()) isSelecting = false
    }
    fun clearSelection() { selected = emptySet(); isSelecting = false }
    val selectedItems = remember(selected, items) { items.filter { it.id in selected } }
    var showDeleteConfirm by remember { mutableStateOf<List<MediaItem>?>(null) }

    val allMediaLabel = stringResource(R.string.filter_all_media)
    val photosLabel = stringResource(R.string.album_photos)
    val videosLabel = stringResource(R.string.album_videos)

    var selectedFilter by remember { mutableStateOf(allMediaLabel) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(SortMode.DATE_TAKEN) }
    var sortAscending by remember { mutableStateOf(false) }

    val filteredItems = remember(items, selectedFilter, searchQuery, sortMode, sortAscending, photosLabel, videosLabel) {
        val filtered = when (selectedFilter) {
            photosLabel -> items.filter { !it.isVideo }
            videosLabel -> items.filter { it.isVideo }
            else -> items
        }
        val searched = if (searchQuery.isBlank()) filtered else filtered.filter {
            it.displayName.contains(searchQuery, ignoreCase = true)
        }
        val sorted = when (sortMode) {
            SortMode.DATE_TAKEN -> searched.sortedBy { it.dateTakenMs }
            SortMode.DATE_MODIFIED -> searched.sortedBy { it.dateModifiedSec }
            SortMode.NAME -> searched.sortedBy { it.displayName }
            SortMode.FILE_SIZE -> searched.sortedBy { it.sizeBytes }
        }
        if (sortAscending) sorted else sorted.reversed()
    }
    androidx.compose.runtime.LaunchedEffect(filteredItems) {
        if (selected.isNotEmpty()) {
            val visibleIds = filteredItems.mapTo(HashSet()) { it.id }
            if (selected.any { it !in visibleIds }) {
                selected = selected.filterTo(LinkedHashSet()) { it in visibleIds }
            }
        }
    }
    
    var headerHeightPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val topPadding = with(androidx.compose.ui.platform.LocalDensity.current) { headerHeightPx.toDp() }
    val gridBackdrop = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.activity.compose.BackHandler(enabled = !viewerOpen, onBack = onBack)
    Box(Modifier.fillMaxSize().background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)) {
        Box(Modifier.graphicsLayer {}.layerBackdrop(gridBackdrop).background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)) {
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize()) {
                    EmptyState(
                        title = stringResource(R.string.trash_empty_title),
                        subtitle = stringResource(R.string.trash_empty_subtitle),
                        icon = Icons.Rounded.DeleteForever,
                    )
                }
            } else {
                com.gorilla.gallery.ui.components.SortTransition(
                    sortState = Pair(sortMode, sortAscending),
                    contentKey = { it }
                ) { state ->
                    val (currentSortMode, currentSortAscending) = state
                    val currentItems = remember(items, selectedFilter, searchQuery, currentSortMode, currentSortAscending, photosLabel, videosLabel) {
                        val filtered = when (selectedFilter) {
                            photosLabel -> items.filter { !it.isVideo }
                            videosLabel -> items.filter { it.isVideo }
                            else -> items
                        }
                        val searched = if (searchQuery.isBlank()) filtered else filtered.filter {
                            it.displayName.contains(searchQuery, ignoreCase = true)
                        }
                        val sorted = when (currentSortMode) {
                            SortMode.DATE_TAKEN -> searched.sortedBy { it.dateTakenMs }
                            SortMode.DATE_MODIFIED -> searched.sortedBy { it.dateModifiedSec }
                            SortMode.NAME -> searched.sortedBy { it.displayName }
                            SortMode.FILE_SIZE -> searched.sortedBy { it.sizeBytes }
                        }
                        if (currentSortAscending) sorted else sorted.reversed()
                    }
                    MediaGrid(
                    viewerOpen = viewerOpen,
                    focusedItem = focusedItem,
                        sections = if (currentItems.isEmpty()) emptyList() else if (currentSortMode == SortMode.DATE_TAKEN || currentSortMode == SortMode.DATE_MODIFIED) com.gorilla.gallery.ui.screens.timeline.groupByDate(currentItems, settings.dateGranularity, currentSortAscending, context, useDateModified = currentSortMode == SortMode.DATE_MODIFIED) else {
                            val headerLabel = if (settings.dateGranularity == com.gorilla.gallery.data.settings.DateGranularity.ALL) "" else when (currentSortMode) {
                                SortMode.NAME -> if (currentSortAscending) stringResource(R.string.sort_name_az) else stringResource(R.string.sort_name_za)
                                SortMode.FILE_SIZE -> {
                                    val base = stringResource(R.string.sort_file_size)
                                    if (currentSortAscending) "$base ↑" else "$base ↓"
                                }
                                else -> stringResource(currentSortMode.labelRes)
                            }
                            listOf(MediaSection(currentSortMode.name, headerLabel, currentItems))
                        },
                        columns = settings.gridColumns,
                        selectionMode = selectionMode,
                        selectedIds = selected,
                        highQualityThumbnails = settings.highQualityThumbnails,
                        onColumnsChange = { app.setGridColumns(it) },
                        maxColumns = 6,
                        onClick = { item, bounds ->
                            if (selectionMode) {
                                toggleSelection(item)
                            } else {
                                onOpenViewer(currentItems, item.uri, bounds)
                            }
                        },
                        onLongClick = { item ->
                            if (!selectionMode) {
                                isSelecting = true
                                toggleSelection(item)
                            }
                        },
                        dragSelectionEnabled = true,
                        onDragSelectionChange = { selected = it },
                        contentPadding = PaddingValues(top = topPadding, bottom = 120.dp),
                        headerContent = null
                    )
                }
            }
        }
            
        Header(
            onBack = onBack, 
            canEmpty = items.isNotEmpty(), 
            onEmpty = { 
                if (settings.skipConfirmationsAndToasts) app.emptyTrash()
                else confirmEmpty = true 
            }, 
            count = filteredItems.size, 
            filters = listOf(allMediaLabel, photosLabel, videosLabel),
            selectedFilter = selectedFilter, 
            onFilterSelected = { selectedFilter = it },
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            sortMode = sortMode,
            onSortModeChange = { sortMode = it },
            sortAscending = sortAscending,
            onSortAscendingChange = { sortAscending = it },
            hideEmptyPill = hideEmptyPill,
            onEmptyBoundsChanged = { emptyAnchorBounds = it },
            onEmptyPillContent = { emptyPillContent = it },
            backdrop = gridBackdrop,
            modifier = Modifier.align(Alignment.TopCenter).onGloballyPositioned { headerHeightPx = it.size.height }
        )
        
        val hasSelectionDock = com.gorilla.gallery.ui.components.BindSelectionDockEffect(
            selectionMode = selectionMode,
            selected,
            filteredItems.size,
        ) {
            com.gorilla.gallery.ui.components.SelectionDockData(
                count = selected.size,
                allSelected = filteredItems.isNotEmpty() && selected.size == filteredItems.size,
                onCancel = { clearSelection() },
                onSelectAll = {
                    if (selected.size == filteredItems.size) {
                        clearSelection()
                    } else {
                        selected = filteredItems.map { it.id }.toSet()
                    }
                },
                onShare = {
                    if (selectedItems.isNotEmpty()) com.gorilla.gallery.ui.components.shareItems(context, selectedItems)
                },
                onRestore = {
                    if (selectedItems.isNotEmpty()) {
                        selectedItems.forEach { it.trashId?.let { id -> app.restoreFromTrash(id) } }
                        clearSelection()
                    }
                },
                onDelete = {
                    if (selectedItems.isNotEmpty()) {
                        if (settings.skipConfirmationsAndToasts) {
                            app.deleteInternalItems(selectedItems)
                            clearSelection()
                        } else {
                            showDeleteConfirm = selectedItems
                        }
                    }
                },
            )
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = selectionMode && !hasSelectionDock,
            enter = androidx.compose.animation.slideInVertically(com.gorilla.gallery.ui.theme.SpringSpecs.OffsetSpring) { it } + androidx.compose.animation.fadeIn(com.gorilla.gallery.ui.theme.SpringSpecs.Standard),
            exit = androidx.compose.animation.slideOutVertically(com.gorilla.gallery.ui.theme.SpringSpecs.OffsetSpring) { it } + androidx.compose.animation.fadeOut(com.gorilla.gallery.ui.theme.SpringSpecs.Standard),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 82.dp),
        ) {
            com.gorilla.gallery.ui.components.InternalSelectionActionBar(
                count = selected.size,
                allSelected = filteredItems.isNotEmpty() && selected.size == filteredItems.size,
                onSelectAll = {
                    if (selected.size == filteredItems.size) {
                        clearSelection()
                    } else {
                        selected = filteredItems.map { it.id }.toSet()
                    }
                },
                onShare = {
                    if (selectedItems.isNotEmpty()) com.gorilla.gallery.ui.components.shareItems(context, selectedItems)
                },
                onRestore = {
                    if (selectedItems.isNotEmpty()) {
                        selectedItems.forEach { it.trashId?.let { id -> app.restoreFromTrash(id) } }
                        clearSelection()
                    }
                },
                onDelete = {
                    if (selectedItems.isNotEmpty()) {
                        if (settings.skipConfirmationsAndToasts) {
                            app.deleteInternalItems(selectedItems)
                            clearSelection()
                        } else {
                            showDeleteConfirm = selectedItems
                        }
                    }
                },
                backdrop = gridBackdrop,
            )
        }
    }

    androidx.activity.compose.BackHandler(enabled = !viewerOpen && selectionMode) { clearSelection() }
    if (confirmEmpty) {
        GlassAlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = stringResource(R.string.dialog_empty_trash_title),
            text = if (items.size == 1) {
                stringResource(R.string.dialog_empty_trash_message_one)
            } else {
                stringResource(R.string.dialog_empty_trash_message, items.size)
            },
            confirmLabel = stringResource(R.string.dialog_empty_trash_confirm),
            onConfirm = { app.emptyTrash(); confirmEmpty = false },
            dismissLabel = stringResource(R.string.dialog_cancel),
            onDismiss = { confirmEmpty = false },
            anchorBounds = emptyAnchorBounds,
            startCornerDp = 21f,
            pillContent = emptyPillContent,
            onPillHiddenChange = { hideEmptyPill = it },
        )
    }

    showDeleteConfirm?.let { itemsToDelete ->
        val dockAnchor = com.gorilla.gallery.ui.components.LocalDockActionBounds.current.value
        GlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = null },
            title = if (itemsToDelete.size == 1) stringResource(R.string.dialog_delete_title_single) else stringResource(R.string.dialog_delete_title_multi, itemsToDelete.size),
            text = stringResource(R.string.dialog_delete_permanent_prompt),
            confirmLabel = stringResource(R.string.dialog_delete_confirm),
            onConfirm = {
                showDeleteConfirm = null
                app.deleteInternalItems(itemsToDelete)
                clearSelection()
            },
            dismissLabel = stringResource(R.string.dialog_cancel),
            onDismiss = { showDeleteConfirm = null },
            anchorBounds = dockAnchor,
        )
    }

}

@Composable
private fun Header(
    onBack: () -> Unit,
    canEmpty: Boolean,
    onEmpty: () -> Unit,
    count: Int,
    filters: List<String>,
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sortMode: SortMode,
    onSortModeChange: (SortMode) -> Unit,
    sortAscending: Boolean,
    onSortAscendingChange: (Boolean) -> Unit,
    hideEmptyPill: Boolean = false,
    onEmptyBoundsChanged: (Rect) -> Unit = {},
    onEmptyPillContent: ((@Composable () -> Unit) -> Unit)? = null,
    backdrop: com.kyant.backdrop.backdrops.LayerBackdrop,
    modifier: Modifier = Modifier
) {
    val emptyLabel = stringResource(R.string.action_empty_trash)
    com.gorilla.gallery.ui.components.AlbumHeader(
        title = stringResource(R.string.trash_title),
        eyebrow = "",
        countText = if (count == 1) stringResource(R.string.album_item_count, 1) else stringResource(R.string.album_items_count, count),
        onBack = onBack,
        onSelectToggle = null,
        isSelectionMode = false,
        hideRightPillExternal = hideEmptyPill,
        onRightPillBoundsChanged = onEmptyBoundsChanged,
        onRightPillContent = onEmptyPillContent,
        headerActions = {
            val accentColor = com.gorilla.gallery.ui.theme.LocalDynamicColors.current.accent
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .pressScale(0.94f)
                    .height(36.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp))
                    .background(accentColor.copy(alpha = 0.15f))
                    .border(1.dp, accentColor.copy(alpha = 0.32f), androidx.compose.foundation.shape.RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp))
                    .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { if (canEmpty) onEmpty() }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Rounded.DeleteForever,
                    contentDescription = emptyLabel,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                androidx.compose.material3.Text(
                    text = emptyLabel,
                    color = accentColor,
                    fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    letterSpacing = 0.01.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        },
        filters = filters,
        selectedFilter = selectedFilter,
        onFilterSelected = onFilterSelected,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        sortMode = sortMode,
        onSortModeChange = onSortModeChange,
        sortAscending = sortAscending,
        onSortAscendingChange = onSortAscendingChange,
        onSelectAll = null,
        onRenameAlbum = null,
        onShareAlbum = null,
        onExportAlbum = null,
        backdrop = backdrop,
        modifier = modifier,
        showMoreMenu = false
    )
}
