package com.gorilla.gallery.ui.screens.securefolder

import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding

import androidx.compose.runtime.getValue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.res.stringResource
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.components.EmptyState
import com.gorilla.gallery.ui.components.MediaGrid
import com.gorilla.gallery.ui.components.MediaSection
import com.gorilla.gallery.ui.components.SortMode
import com.gorilla.gallery.ui.theme.pressScale
import androidx.compose.ui.layout.onGloballyPositioned
import com.gorilla.gallery.ui.components.AlbumHeader
import androidx.compose.ui.graphics.graphicsLayer
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size

/** Full-screen Secure Folder overlay: a gate until unlocked, then a private grid. */
@Composable
fun SecureFolderScreen(
    app: AppViewModel,
    onClose: () -> Unit,
    viewerOpen: Boolean = false,
    shouldLockOnDispose: () -> Boolean = { true },
    onOpenViewer: (List<MediaItem>, android.net.Uri, Rect?) -> Unit,
    vm: SecureFolderViewModel = viewModel(factory = SecureFolderViewModel.Factory),
) {
    val unlocked by app.secureUnlocked.collectAsState()
    val items by vm.items.collectAsStateWithLifecycle()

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
    var showMoveOutConfirm by remember { mutableStateOf<List<MediaItem>?>(null) }

    androidx.compose.runtime.LaunchedEffect(unlocked) {
        if (!unlocked) {
            clearSelection()
            showDeleteConfirm = null
            showMoveOutConfirm = null
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.DisposableEffect(unlocked, context) {
        val window = (context as? android.app.Activity)?.window
        if (unlocked && window != null) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    val filterAll = stringResource(R.string.filter_all_media)
    val filterPhotos = stringResource(R.string.album_photos)
    val filterVideos = stringResource(R.string.album_videos)

    var selectedFilter by remember { mutableStateOf(filterAll) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(SortMode.DATE_TAKEN) }
    var sortAscending by remember { mutableStateOf(false) }

    val filteredItems = remember(items, selectedFilter, searchQuery, sortMode, sortAscending, filterAll, filterPhotos, filterVideos) {
        val filtered = if (selectedFilter == filterAll) items else items.filter {
            when (selectedFilter) {
                filterPhotos -> !it.isVideo
                filterVideos -> it.isVideo
                else -> true
            }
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

    androidx.activity.compose.BackHandler(enabled = !viewerOpen, onBack = onClose)
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            if (shouldLockOnDispose()) {
                app.lockSecure()
            }
        }
    }
    
    Box(Modifier.fillMaxSize().background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)) {
        if (!unlocked) {
            Box(Modifier.fillMaxSize()) {
                SecureGateScreen(app)
            }
        } else {
            var headerHeightPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            val topPadding = with(androidx.compose.ui.platform.LocalDensity.current) { headerHeightPx.toDp() }
            val gridBackdrop = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
            
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {}
                            .layerBackdrop(gridBackdrop)
                            .background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase),
                    ) {
                        EmptyState(
                            title = stringResource(R.string.secure_folder_empty_title),
                            subtitle = stringResource(R.string.secure_folder_empty_subtitle),
                            icon = Icons.Rounded.Lock,
                        )
                    }
                    BackHeader(onClose, count = 0, onLock = { app.lockSecure() }, sortMode = sortMode, onSortModeChange = { sortMode = it }, sortAscending = sortAscending, onSortAscendingChange = { sortAscending = it }, selectedFilter = selectedFilter, onFilterSelected = { selectedFilter = it }, searchQuery = searchQuery, onSearchQueryChange = { searchQuery = it }, backdrop = gridBackdrop, modifier = Modifier.align(Alignment.TopCenter).onGloballyPositioned { headerHeightPx = it.size.height })
                }
            } else {
                Box(Modifier.graphicsLayer {}.layerBackdrop(gridBackdrop).background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)) {
                    com.gorilla.gallery.ui.components.SortTransition(
                        sortState = Pair(sortMode, sortAscending),
                        contentKey = { it }
                    ) { state ->
                        val (currentSortMode, currentSortAscending) = state
                        val currentItems = remember(items, selectedFilter, searchQuery, currentSortMode, currentSortAscending, filterAll, filterPhotos, filterVideos) {
                            val filtered = if (selectedFilter == filterAll) items else items.filter {
                                when (selectedFilter) {
                                    filterPhotos -> !it.isVideo
                                    filterVideos -> it.isVideo
                                    else -> true
                                }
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
                                    SortMode.FILE_SIZE -> if (currentSortAscending) "${stringResource(R.string.sort_file_size)} ↑" else "${stringResource(R.string.sort_file_size)} ↓"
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
                
                BackHeader(onClose, count = filteredItems.size, onLock = { app.lockSecure() }, sortMode = sortMode, onSortModeChange = { sortMode = it }, sortAscending = sortAscending, onSortAscendingChange = { sortAscending = it }, selectedFilter = selectedFilter, onFilterSelected = { selectedFilter = it }, searchQuery = searchQuery, onSearchQueryChange = { searchQuery = it }, backdrop = gridBackdrop, modifier = Modifier.align(Alignment.TopCenter).onGloballyPositioned { headerHeightPx = it.size.height })
                
                val moveOutLabel = stringResource(R.string.action_move_out)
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
                                if (settings.skipConfirmationsAndToasts) {
                                    selectedItems.forEach { app.moveOutOfSecure(it) }
                                    clearSelection()
                                } else {
                                    showMoveOutConfirm = selectedItems
                                }
                            }
                        },
                        restoreLabel = moveOutLabel,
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
                                if (settings.skipConfirmationsAndToasts) {
                                    selectedItems.forEach { app.moveOutOfSecure(it) }
                                    clearSelection()
                                } else {
                                    showMoveOutConfirm = selectedItems
                                }
                            }
                        },
                        restoreLabel = stringResource(R.string.action_move_out),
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
        }
    }

    androidx.activity.compose.BackHandler(enabled = !viewerOpen && selectionMode) { clearSelection() }

    if (unlocked) {
    showDeleteConfirm?.let { itemsToDelete ->
        val dockAnchor = com.gorilla.gallery.ui.components.LocalDockActionBounds.current.value
        com.gorilla.gallery.ui.components.GlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = null },
            title = if (itemsToDelete.size == 1) stringResource(R.string.dialog_delete_title_single) else stringResource(R.string.dialog_delete_title_multi, itemsToDelete.size),
            text = if (itemsToDelete.size == 1) stringResource(R.string.dialog_secure_delete_single) else stringResource(R.string.dialog_secure_delete_multi, itemsToDelete.size),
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

    showMoveOutConfirm?.let { itemsToMoveOut ->
        val dockAnchor = com.gorilla.gallery.ui.components.LocalDockActionBounds.current.value
        com.gorilla.gallery.ui.components.GlassAlertDialog(
            onDismissRequest = { showMoveOutConfirm = null },
            title = stringResource(R.string.dialog_unsecure_title),
            text = if (itemsToMoveOut.size == 1) stringResource(R.string.dialog_unsecure_prompt_single) else stringResource(R.string.dialog_unsecure_prompt_multi, itemsToMoveOut.size),
            confirmLabel = stringResource(R.string.action_move_out),
            onConfirm = {
                showMoveOutConfirm = null
                itemsToMoveOut.forEach { app.moveOutOfSecure(it) }
                clearSelection()
            },
            dismissLabel = stringResource(R.string.dialog_cancel),
            onDismiss = { showMoveOutConfirm = null },
            anchorBounds = dockAnchor,
        )
    }
    }
}

@Composable
private fun BackHeader(
    onClose: () -> Unit,
    count: Int,
    onLock: () -> Unit,
    sortMode: SortMode,
    onSortModeChange: (SortMode) -> Unit,
    sortAscending: Boolean,
    onSortAscendingChange: (Boolean) -> Unit,
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    backdrop: com.kyant.backdrop.backdrops.LayerBackdrop,
    modifier: Modifier = Modifier
) {
    val filterAll = stringResource(R.string.filter_all_media)
    val filterPhotos = stringResource(R.string.album_photos)
    val filterVideos = stringResource(R.string.album_videos)
    com.gorilla.gallery.ui.components.AlbumHeader(
        title = stringResource(R.string.album_secure_folder),
        eyebrow = "",
        countText = if (count == 1) stringResource(R.string.album_item_count, 1) else stringResource(R.string.album_items_count, count),
        onBack = onClose,
        headerActions = {
            val accentColor = com.gorilla.gallery.ui.theme.LocalDynamicColors.current.accent
            Row(
                modifier = Modifier
                    .pressScale(0.94f)
                    .height(36.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp))
                    .background(accentColor.copy(alpha = 0.15f))
                    .border(1.dp, accentColor.copy(alpha = 0.32f), androidx.compose.foundation.shape.RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp))
                    .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onLock() }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = stringResource(R.string.action_lock),
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                androidx.compose.material3.Text(
                    text = stringResource(R.string.action_lock),
                    color = accentColor,
                    fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    letterSpacing = 0.01.sp
                )
            }
        },
        filters = if (count == 0 && selectedFilter == filterAll && searchQuery.isBlank()) emptyList() else listOf(filterAll, filterPhotos, filterVideos),
        selectedFilter = selectedFilter,
        onFilterSelected = onFilterSelected,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        sortMode = sortMode,
        onSortModeChange = onSortModeChange,
        sortAscending = sortAscending,
        onSortAscendingChange = onSortAscendingChange,
        showMoreMenu = false,
        backdrop = backdrop,
        modifier = modifier
    )
}
