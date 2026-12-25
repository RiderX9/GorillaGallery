package com.gorilla.gallery.ui.screens.timeline

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import com.gorilla.gallery.R
import com.gorilla.gallery.ui.components.GlassAlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.components.EmptyState
import com.gorilla.gallery.ui.components.MediaGrid
import com.gorilla.gallery.ui.components.SelectionActionBar
import com.gorilla.gallery.ui.components.shareItems
import com.gorilla.gallery.ui.theme.SpringSpecs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.pressScale

@Composable
fun TimelineScreen(
    app: AppViewModel,
    contentPadding: PaddingValues,
    viewerOpen: Boolean,
    onOpenViewer: (List<MediaItem>, android.net.Uri, Rect?) -> Unit,
    vm: TimelineViewModel = viewModel(factory = TimelineViewModel.Factory),
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val settings by app.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val galleryApp = context.applicationContext as com.gorilla.gallery.GalleryApp
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    // Sections only exist in the Content state; everything below treats "no content" uniformly.
    val sections = (uiState as? TimelineUiState.Content)?.sections ?: emptyList()
    val flat = remember(sections) { sections.flatMap { it.items } }
    
    val itemAtGridIndex = remember(sections) {
        buildMap<Int, com.gorilla.gallery.data.model.MediaItem> {
            var lazyIndex = 1 // top title item
            sections.forEach { section ->
                val firstItem = section.items.firstOrNull()
                if (section.label.isNotEmpty()) {
                    if (firstItem != null) put(lazyIndex, firstItem)
                    lazyIndex += 1
                }
                section.items.forEach { item ->
                    put(lazyIndex, item)
                    lazyIndex += 1
                }
            }
        }
    }

    var isSelecting by remember { mutableStateOf(false) }
    val skipConfirm = com.gorilla.gallery.ui.theme.LocalAppSettings.current.skipConfirmationsAndToasts
    var showDeleteConfirm by remember { mutableStateOf<List<com.gorilla.gallery.data.model.MediaItem>?>(null) }
    var showSecureConfirm by remember { mutableStateOf<List<com.gorilla.gallery.data.model.MediaItem>?>(null) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    val selectionMode = isSelecting || selected.isNotEmpty()
    fun clear() { 
        selected = emptySet() 
        isSelecting = false 
    }
    val selectedItems = remember(selected, flat) { flat.filter { it.id in selected } }
    BackHandler(enabled = selectionMode) { clear() }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
        onResult = { uris ->
            app.importPhotos(uris)
        }
    )

    var showSortDialog by remember { mutableStateOf(false) }
    var hideSortPill by remember { mutableStateOf(false) }
    var sortAnchorBounds by remember { mutableStateOf<Rect?>(null) }

    val sortAscending by vm.sortAscending.collectAsStateWithLifecycle()
    val sortMode by vm.sortMode.collectAsStateWithLifecycle()
    var gridState by remember { mutableStateOf(androidx.compose.foundation.lazy.grid.LazyGridState()) }

    val windowBounds = remember(density, configuration.screenWidthDp, configuration.screenHeightDp) {
        with(density) {
            Rect(
                left = 0f,
                top = 0f,
                right = configuration.screenWidthDp.dp.toPx(),
                bottom = configuration.screenHeightDp.dp.toPx(),
            )
        }
    }
    val thumbnailSizePx = remember(density, configuration.screenWidthDp, configuration.screenHeightDp) {
        with(density) {
            val minDimensionDp = minOf(configuration.screenWidthDp, configuration.screenHeightDp)
            val screenWidthPx = minDimensionDp.dp.roundToPx()
            val spacingPx = (1.5.dp * 2).roundToPx()
            // Match MediaGrid's minColumns (2) so preloaded bitmaps hit the exact MediaCell cache key.
            ((screenWidthPx / 2) - spacingPx).coerceAtLeast(1)
        }
    }

    // Tab-row visibility is position-driven (scroll past the top → tabs, return to top → bottom
    // nav). The Photos pill sets forceShowBottomNav, which short-circuits the position check so the
    // bottom nav appears instantly even mid-fling — no waiting for scroll momentum to settle. It
    val focusedItem by app.focusedItem.collectAsStateWithLifecycle()
    val resetToTop by app.resetToTop.collectAsStateWithLifecycle()
    LaunchedEffect(resetToTop) {
        if (resetToTop) {
            gridState.animateScrollToItem(0)
            app.setResetToTop(false)
        }
    }

    LaunchedEffect(flat, thumbnailSizePx, settings.highQualityThumbnails) {
        var previousFirstVisible = -1
        snapshotFlow { gridState.firstVisibleItemIndex }
            .map { firstVisible ->
                val direction = when {
                    previousFirstVisible == -1 || firstVisible == previousFirstVisible -> 0
                    firstVisible > previousFirstVisible -> 1
                    else -> -1
                }
                previousFirstVisible = firstVisible
                firstVisible to direction
            }
            .distinctUntilChanged()
            .collect { (firstVisible, direction) ->
                if (flat.isEmpty()) return@collect
                val preloadIndices = when {
                    direction >= 0 -> (firstVisible + 6)..(firstVisible + 48)
                    else -> (firstVisible - 48)..(firstVisible - 6)
                }
                withContext(Dispatchers.IO) {
                    preloadIndices.forEach { index ->
                        val item = flat.getOrNull(index) ?: return@forEach
                        if (settings.highQualityThumbnails && !item.isSvg) return@forEach
                        app.container.thumbnailRepository.load(
                            uri = item.uri,
                            mediaId = item.id,
                            sizePx = thumbnailSizePx,
                            cacheVersion = item.dateModifiedSec,
                            highQuality = settings.highQualityThumbnails,
                            path = item.absolutePath,
                        )
                    }
                }
            }
    }

    val gridBackdrop = com.kyant.backdrop.backdrops.rememberLayerBackdrop()

    Box(
        Modifier
            .fillMaxSize()
            .background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)
    ) {
        if (uiState is TimelineUiState.Loading) {
            Box(
                Modifier
                    .fillMaxSize()
            )
        } else if (uiState is TimelineUiState.Empty) {
            Column(Modifier.fillMaxSize()) {
                PhotosMasthead(
                    itemCount = 0,
                    selectionMode = selectionMode,
                    onSelectToggle = {
                        if (selectionMode) {
                            clear()
                        } else {
                            isSelecting = true
                        }
                    },
                    onSortClick = { showSortDialog = true },
                    isSortOpen = hideSortPill,
                    onSortAnchorChange = { sortAnchorBounds = it },
                    onImportClick = {
                        importLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    }
                )
                EmptyState(
                    title = stringResource(R.string.timeline_no_photos_title),
                    subtitle = stringResource(R.string.timeline_no_photos_subtitle),
                    icon = Icons.Rounded.PhotoLibrary,
                )
            }
        } else {
            AnimatedVisibility(
                visible = uiState is TimelineUiState.Content,
                enter = fadeIn(animationSpec = com.gorilla.gallery.ui.theme.SpringSpecs.Standard)
            ) {
                var headerHeight by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
                val density = LocalDensity.current
                val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val headerHeightDp: androidx.compose.ui.unit.Dp = if (headerHeight > 0) with(density) { headerHeight.toDp() } else (statusBarTopDp + 68.dp)

                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.graphicsLayer {}.layerBackdrop(gridBackdrop).fillMaxSize().background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)) {
                        com.gorilla.gallery.ui.components.SortTransition(
                            sortState = Triple(sortMode, sortAscending, sections),
                            contentKey = { it.first to it.second }
                        ) { state ->
                            val gridPadding = PaddingValues(
                                top = headerHeightDp,
                                bottom = contentPadding.calculateBottomPadding()
                            )

                            MediaGrid(
                                sections = state.third,
                                columns = settings.gridColumns,
                                selectionMode = selectionMode,
                                selectedIds = selected,
                                onColumnsChange = { vm.setColumns(it) },
                                onClick = { item, bounds ->
                                    if (selectionMode) {
                                        selected = if (item.id in selected) selected - item.id else selected + item.id
                                    } else {
                                        onOpenViewer(flat, item.uri, bounds)
                                    }
                                },
                                onLongClick = { item -> selected = selected + item.id },
                                dragSelectionEnabled = true,
                                onDragSelectionChange = { selected = it },
                                contentPadding = gridPadding,
                                state = androidx.compose.foundation.lazy.grid.rememberLazyGridState().also { state ->
                                    androidx.compose.runtime.SideEffect {
                                        gridState = state
                                    }
                                },
                                headerContent = null,
                                viewerOpen = viewerOpen,
                                focusedItem = focusedItem,
                                highQualityThumbnails = settings.highQualityThumbnails,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    com.gorilla.gallery.ui.components.FrostedTopHeaderContainer(
                        enabled = settings.frostedTopHeader,
                        backdrop = gridBackdrop,
                        modifier = Modifier.onSizeChanged { headerHeight = it.height },
                    ) {
                        PhotosMasthead(
                            itemCount = flat.size,
                            selectionMode = selectionMode,
                            onSelectToggle = {
                                if (selectionMode) {
                                    clear()
                                } else {
                                    isSelecting = true
                                }
                            },
                            onSortClick = { showSortDialog = true },
                            isSortOpen = hideSortPill,
                            onSortAnchorChange = { sortAnchorBounds = it },
                            onImportClick = {
                                importLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                            }
                        )
                    }
                }
            }
        }



        var showMoveToAlbum by remember { mutableStateOf<List<com.gorilla.gallery.data.model.MediaItem>?>(null) }
        val setSelectionDock = com.gorilla.gallery.ui.components.LocalSelectionDockSetter.current
        androidx.compose.runtime.LaunchedEffect(selectionMode, selected, flat.size, setSelectionDock) {
            if (setSelectionDock != null) {
                if (selectionMode) {
                    setSelectionDock(
                        com.gorilla.gallery.ui.components.SelectionDockData(
                            count = selected.size,
                            allSelected = flat.isNotEmpty() && selected.size == flat.size,
                            allFavorited = selectedItems.isNotEmpty() && selectedItems.all { it.isFavorite },
                            onCancel = { clear() },
                            onSelectAll = {
                                if (selected.size == flat.size) {
                                    clear()
                                } else {
                                    selected = flat.map { it.id }.toSet()
                                }
                            },
                            onShare = { if (selectedItems.isNotEmpty()) shareItems(context, selectedItems) },
                            onMove = { if (selectedItems.isNotEmpty()) showMoveToAlbum = selectedItems },
                            onFavorite = { if (selectedItems.isNotEmpty()) { app.favoriteSelection(selectedItems); clear() } },
                            onSecure = { if (selectedItems.isNotEmpty()) { if (skipConfirm) { app.moveToSecure(selectedItems); clear() } else { showSecureConfirm = selectedItems } } },
                            onDelete = { if (selectedItems.isNotEmpty()) { if (skipConfirm) { app.moveToTrash(selectedItems); clear() } else { showDeleteConfirm = selectedItems } } },
                        )
                    )
                } else {
                    setSelectionDock(null)
                }
            }
        }
        androidx.compose.runtime.DisposableEffect(setSelectionDock) {
            onDispose { setSelectionDock?.invoke(null) }
        }

        AnimatedVisibility(
            visible = selectionMode && setSelectionDock == null,
            enter = slideInVertically(SpringSpecs.OffsetSpring) { it } + fadeIn(SpringSpecs.Standard),
            exit = slideOutVertically(SpringSpecs.OffsetSpring) { it } + fadeOut(SpringSpecs.Standard),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 82.dp),
        ) {
            SelectionActionBar(
                count = selected.size,
                allSelected = flat.isNotEmpty() && selected.size == flat.size,
                onSelectAll = {
                    if (selected.size == flat.size) {
                        clear()
                    } else {
                        selected = flat.map { it.id }.toSet()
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

        if (showSortDialog) {
            com.gorilla.gallery.ui.components.SortAndOrderDialog(
                sortMode = sortMode,
                sortAscending = sortAscending,
                onDismissRequest = { showSortDialog = false; hideSortPill = false },
                onSortModeChange = { vm.setSortMode(it) },
                onSortAscendingChange = { vm.setSortAscending(it) },
                backdrop = gridBackdrop,
                anchorBounds = sortAnchorBounds,
                pillContent = {
                    PhotosToolsPillContent(
                        onSortClick = {},
                        onImportClick = {},
                    )
                },
                onPillHiddenChange = { hideSortPill = it },
            )
        }
    }
}

@Composable
fun PhotosMasthead(
    itemCount: Int,
    selectionMode: Boolean,
    onSelectToggle: () -> Unit,
    onSortClick: () -> Unit,
    onImportClick: () -> Unit,
    isSortOpen: Boolean = false,
    onSortAnchorChange: ((Rect) -> Unit)? = null,
) {
    val accent = com.gorilla.gallery.ui.theme.LocalDynamicColors.current.accent
    val appColors = com.gorilla.gallery.ui.theme.LocalAppColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.material3.Text(
            text = stringResource(R.string.timeline_header_photos),
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = appColors.textPrimary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        
        // Right Tools Capsule
        Row(
            modifier = Modifier
                .padding(bottom = 4.dp)
                .onGloballyPositioned { coords ->
                    onSortAnchorChange?.invoke(coords.boundsInWindow())
                }
                .graphicsLayer { alpha = if (isSortOpen) 0f else 1f }
                .background(appColors.bgSurface.copy(alpha = 0.9f), androidx.compose.foundation.shape.RoundedCornerShape(25.dp))
                .border(1.dp, appColors.borderGlass, androidx.compose.foundation.shape.RoundedCornerShape(25.dp)),
        ) {
            PhotosToolsPillContent(
                onSortClick = onSortClick,
                onImportClick = onImportClick,
            )
        }
    }
}

@Composable
private fun PhotosToolsPillContent(
    onSortClick: () -> Unit,
    onImportClick: () -> Unit,
) {
    val appColors = com.gorilla.gallery.ui.theme.LocalAppColors.current
    val accent = com.gorilla.gallery.ui.theme.LocalDynamicColors.current.accent
    val importIcon = remember {
        androidx.compose.ui.graphics.vector.ImageVector.Builder(
            defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f
        ).apply {
            path(
                stroke = androidx.compose.ui.graphics.SolidColor(Color.Black),
                strokeLineWidth = 2.4f,
                strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            ) {
                moveTo(21f, 15f); lineTo(21f, 19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f); lineTo(5f, 21f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f); lineTo(3f, 15f)
                moveTo(17f, 8f); lineTo(12f, 3f); lineTo(7f, 8f)
                moveTo(12f, 3f); lineTo(12f, 15f)
            }
        }.build()
    }

    Row(
        modifier = Modifier.padding(2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Sort Icon
        Box(
            modifier = Modifier
                .pressScale(0.94f)
                .size(32.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                .background(appColors.textPrimary.copy(alpha = 0.08f))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onSortClick
                ),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(id = com.gorilla.gallery.R.drawable.ic_sort_custom),
                contentDescription = stringResource(R.string.header_sort),
                tint = appColors.textPrimary.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp)
            )
        }

        // Import Button
        Row(
            modifier = Modifier
                .pressScale(0.94f)
                .height(32.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp))
                .background(accent.copy(alpha = 0.15f))
                .border(1.dp, accent.copy(alpha = 0.32f), androidx.compose.foundation.shape.RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onImportClick
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            androidx.compose.material3.Icon(
                imageVector = importIcon,
                contentDescription = stringResource(R.string.action_import),
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            androidx.compose.material3.Text(
                text = stringResource(R.string.action_import),
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.01.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
