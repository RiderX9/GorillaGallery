package com.gorilla.gallery.ui.screens.albums

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.Album
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.components.GlassAlertDialog
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.GlassDepth
import com.gorilla.gallery.ui.theme.LiquidGlassSurface
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop
import com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop
import com.gorilla.gallery.ui.theme.SpringSpecs
import com.gorilla.gallery.ui.theme.pressScale
import com.gorilla.gallery.ui.theme.rememberHaptic

@Composable
fun AlbumsScreen(
    app: AppViewModel,
    contentPadding: PaddingValues,
    onOpenAlbum: (Long) -> Unit,
    onOpenSecure: () -> Unit,
    onOpenPhotos: () -> Unit,
    onOpenVideos: () -> Unit,
    onOpenSelfies: () -> Unit,
    onOpenScreenshots: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenEdited: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenViewer: (List<MediaItem>, android.net.Uri, Rect?) -> Unit,
    vm: AlbumsViewModel = viewModel(factory = AlbumsViewModel.Factory),
) {
    val albums by vm.albums.collectAsStateWithLifecycle()
    val isLoading by vm.isLoading.collectAsStateWithLifecycle()
    val settings by app.settings.collectAsStateWithLifecycle()
    val photoCount by vm.photoCount.collectAsStateWithLifecycle()
    val videoCount by vm.videoCount.collectAsStateWithLifecycle()
    val selfieCount by vm.selfieCount.collectAsStateWithLifecycle()
    val screenshotCount by vm.screenshotCount.collectAsStateWithLifecycle()
    val favoriteCount by vm.favoriteCount.collectAsStateWithLifecycle()
    val editedCount by vm.editedCount.collectAsStateWithLifecycle()
    val trashItems by vm.trashItems.collectAsStateWithLifecycle()
    val appColors = LocalAppColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    var showCreateAlbum by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var hideSortPill by remember { mutableStateOf(false) }
    var sortAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var newAlbumAnchorCenter by remember { mutableStateOf<Offset?>(null) }
    val showAllAlbums by app.albumsExpanded.collectAsStateWithLifecycle()
    var selectedAlbumId by remember { mutableStateOf<Long?>(null) }
    var isMoveMode by remember { mutableStateOf(false) }
    var hideAlbum by remember { mutableStateOf<Album?>(null) }
    var deleteAlbum by remember { mutableStateOf<Album?>(null) }
    val showSecure = settings.secureFolderEnabled && settings.showSecureInAlbums
    val visibleAlbums = if (showAllAlbums) albums else albums.take(4)
    val selectedAlbum = remember(selectedAlbumId, visibleAlbums) {
        visibleAlbums.firstOrNull { it.bucketId == selectedAlbumId }
    }
    androidx.activity.compose.BackHandler(enabled = selectedAlbum != null) {
        if (isMoveMode) isMoveMode = false else selectedAlbumId = null
    }
    val hasHiddenAlbums = albums.size > 4
    val albumPreviewSizePx = remember(density, configuration.screenWidthDp, settings.highQualityThumbnails) {
        with(density) {
            val screenWidthPx = configuration.screenWidthDp.dp.roundToPx()
            val albumWidthPx = ((screenWidthPx - 32.dp.roundToPx() - 12.dp.roundToPx()) / 2).coerceAtLeast(1)
            val size = (albumWidthPx / 2).coerceAtLeast(1)
            if (settings.highQualityThumbnails) size * 2 else size
        }
    }

    var headerHeight by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val headerHeightDp = with(LocalDensity.current) { headerHeight.toDp() }
    val sortAnimProgress = remember { androidx.compose.animation.core.Animatable(1f) }
    var lastSortKey by remember { mutableStateOf(settings.albumSortMode to settings.albumSortAscending) }
    val currentSortKey = settings.albumSortMode to settings.albumSortAscending
    androidx.compose.runtime.LaunchedEffect(currentSortKey) {
        if (currentSortKey != lastSortKey) {
            lastSortKey = currentSortKey
            sortAnimProgress.snapTo(0f)
            sortAnimProgress.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.72f,
                    stiffness = 360f,
                ),
            )
        }
    }

    val albumsBackdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize().background(appColors.bgBase)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (settings.frostedTopHeader) {
                        Modifier
                            .graphicsLayer {}
                            .layerBackdrop(albumsBackdrop)
                            .background(appColors.bgBase)
                    } else {
                        Modifier
                    }
                )
        ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = headerHeightDp,
                end = 16.dp,
                bottom = contentPadding.calculateBottomPadding() + 32.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {

            item(span = { GridItemSpan(maxLineSpan) }, key = "myAlbumsHeader", contentType = "header") {
                SectionHeader(
                    title = stringResource(R.string.albums_header_my_albums),
                    action = if (hasHiddenAlbums) {
                        if (showAllAlbums) stringResource(R.string.action_see_less) else stringResource(R.string.action_see_all)
                    } else {
                        null
                    },
                    onAction = { app.setAlbumsExpanded(!showAllAlbums) },
                )
            }

            if (!isLoading) {
                items(visibleAlbums, key = { it.bucketId }, contentType = { "album" }) { album ->
                    AlbumCard(
                        album = album,
                        thumbnailSizePx = albumPreviewSizePx,
                        highQualityThumbnails = settings.highQualityThumbnails,
                        pinned = album.bucketId.toString() in settings.pinnedAlbumIds,
                        selected = selectedAlbum?.bucketId == album.bucketId,
                        dimmed = selectedAlbum != null && selectedAlbum.bucketId != album.bucketId,
                        onClick = {
                            if (selectedAlbum != null) {
                                if (selectedAlbum.bucketId == album.bucketId) {
                                    selectedAlbumId = null
                                    isMoveMode = false
                                } else {
                                    selectedAlbumId = album.bucketId
                                    isMoveMode = false
                                }
                            } else {
                                onOpenAlbum(album.bucketId)
                            }
                        },
                        onLongClick = {
                            selectedAlbumId = album.bucketId
                            isMoveMode = false
                        },
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = androidx.compose.animation.core.tween(220),
                                placementSpec = SpringSpecs.OffsetSpring,
                                fadeOutSpec = androidx.compose.animation.core.tween(180),
                            )
                            .graphicsLayer {
                                val p = sortAnimProgress.value
                                val offsetPx = (1f - p) * 24.dp.toPx()
                                val s = 0.94f + 0.06f * p
                                translationY = offsetPx
                                scaleX = s
                                scaleY = s
                            },
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "mediaTypesHeader", contentType = "header") {
                val sectionAlpha by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (selectedAlbum != null) 0.45f else 1f,
                    animationSpec = androidx.compose.animation.core.tween(240),
                    label = "mediaTypesHeaderAlpha",
                )
                SectionHeader(
                    title = stringResource(R.string.albums_header_media_types),
                    modifier = Modifier
                        .animateItem(placementSpec = SpringSpecs.OffsetSpring)
                        .graphicsLayer { alpha = sectionAlpha },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "mediaTypes", contentType = "section") {
                val sectionAlpha by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (selectedAlbum != null) 0.45f else 1f,
                    animationSpec = androidx.compose.animation.core.tween(240),
                    label = "mediaTypesSectionAlpha",
                )
                val clearSelection = { selectedAlbumId = null; isMoveMode = false }
                AlbumsListSection(
                    modifier = Modifier
                        .animateItem(placementSpec = SpringSpecs.OffsetSpring)
                        .graphicsLayer { alpha = sectionAlpha },
                ) {
                    AlbumListRow(
                        icon = Icons.Rounded.Photo,
                        iconColor = Color(0xFF00C7BE),
                        label = stringResource(R.string.album_photos),
                        count = photoCount,
                        onClick = { if (selectedAlbum != null) clearSelection() else onOpenPhotos() },
                    )
                    AlbumListRow(
                        icon = Icons.Rounded.PlayArrow,
                        iconColor = Color(0xFFA4E334),
                        label = stringResource(R.string.album_videos),
                        count = videoCount,
                        dividerBefore = true,
                        onClick = { if (selectedAlbum != null) clearSelection() else onOpenVideos() },
                    )
                    AlbumListRow(
                        icon = Icons.Rounded.Face,
                        iconColor = Color(0xFF0A84FF),
                        label = stringResource(R.string.album_selfies),
                        count = selfieCount,
                        dividerBefore = true,
                        onClick = { if (selectedAlbum != null) clearSelection() else onOpenSelfies() },
                    )
                    AlbumListRow(
                        icon = Icons.Rounded.Screenshot,
                        iconColor = Color(0xFF636366),
                        label = stringResource(R.string.album_screenshots),
                        count = screenshotCount,
                        dividerBefore = true,
                        onClick = { if (selectedAlbum != null) clearSelection() else onOpenScreenshots() },
                    )
                    AlbumListRow(
                        icon = Icons.Rounded.Favorite,
                        iconColor = Color(0xFFFF2D55),
                        label = stringResource(R.string.album_favorites),
                        count = favoriteCount,
                        dividerBefore = true,
                        onClick = { if (selectedAlbum != null) clearSelection() else onOpenFavorites() },
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "utilitiesHeader", contentType = "header") {
                val sectionAlpha by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (selectedAlbum != null) 0.45f else 1f,
                    animationSpec = androidx.compose.animation.core.tween(240),
                    label = "utilitiesHeaderAlpha",
                )
                SectionHeader(
                    title = stringResource(R.string.albums_header_utilities),
                    modifier = Modifier
                        .animateItem(placementSpec = SpringSpecs.OffsetSpring)
                        .graphicsLayer { alpha = sectionAlpha },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "utilities", contentType = "section") {
                val sectionAlpha by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (selectedAlbum != null) 0.45f else 1f,
                    animationSpec = androidx.compose.animation.core.tween(240),
                    label = "utilitiesSectionAlpha",
                )
                val clearSelection = { selectedAlbumId = null; isMoveMode = false }
                AlbumsListSection(
                    modifier = Modifier
                        .animateItem(placementSpec = SpringSpecs.OffsetSpring)
                        .graphicsLayer { alpha = sectionAlpha },
                ) {
                    AlbumListRow(
                        icon = Icons.Rounded.Edit,
                        iconColor = Color(0xFF30D158),
                        label = stringResource(R.string.album_edited),
                        count = editedCount,
                        onClick = { if (selectedAlbum != null) clearSelection() else onOpenEdited() },
                    )
                    if (showSecure) {
                        AlbumListRow(
                            icon = Icons.Rounded.Lock,
                            iconColor = Color(0xFF5E5CE6),
                            label = stringResource(R.string.album_secure_folder),
                            dividerBefore = true,
                            trailing = {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = stringResource(R.string.status_locked),
                                    tint = DesignTokens.TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = { if (selectedAlbum != null) clearSelection() else onOpenSecure() },
                        )
                    }
                    AlbumListRow(
                        icon = Icons.Rounded.Delete,
                        iconColor = Color(0xFFFF3B30),
                        label = stringResource(R.string.album_trash),
                        count = trashItems.size,
                        dividerBefore = true,
                        onClick = { if (selectedAlbum != null) clearSelection() else onOpenTrash() },
                    )
                }
            }
        }
        }



        if (showCreateAlbum) {
            NewAlbumDialog(
                onCreate = { name ->
                    if (app.container.albumRepository.createAlbum(name)) {
                        app.showSnackbar.tryEmit(context.getString(R.string.toast_album_created, name.trim()))
                    }
                    showCreateAlbum = false
                    hideSortPill = false
                },
                onDismiss = { showCreateAlbum = false; hideSortPill = false },
                anchorCenter = newAlbumAnchorCenter,
                anchorBounds = sortAnchorBounds,
                pillContent = {
                    AlbumsToolsPillContent(
                        onSortClick = {},
                        onAdd = {},
                        onAddPositioned = {},
                    )
                },
                onPillHiddenChange = { hideSortPill = it },
            )
        }

        val pinLabel = stringResource(R.string.action_pin)
        val unpinLabel = stringResource(R.string.action_unpin)
        val moveLabel = stringResource(R.string.dialog_secure_confirm)
        val hideLabel = stringResource(R.string.action_hide)
        val deleteLabel = stringResource(R.string.action_delete)
        val moveUpLabel = stringResource(R.string.action_move_up)
        val moveDownLabel = stringResource(R.string.action_move_down)
        val moveTitle = selectedAlbum?.let { stringResource(R.string.action_move_album, it.name) }

        com.gorilla.gallery.ui.components.BindSelectionDockEffect(
            selectionMode = selectedAlbum != null,
            selectedAlbum?.bucketId,
            isMoveMode,
            albums,
            settings.pinnedAlbumIds,
        ) {
            val album = selectedAlbum
            if (album == null) {
                com.gorilla.gallery.ui.components.SelectionDockData(onCancel = {})
            } else if (isMoveMode) {
                val idx = albums.indexOfFirst { it.bucketId == album.bucketId }
                val isPinned = album.bucketId.toString() in settings.pinnedAlbumIds
                val pinnedCount = albums.count { it.bucketId.toString() in settings.pinnedAlbumIds }
                val canMoveUp = if (isPinned) idx > 0 else idx > (if (pinnedCount >= 4) 4 else 0)
                val canMoveDown = if (isPinned) {
                    idx in 0 until visibleAlbums.lastIndex.coerceAtMost(3)
                } else {
                    idx in 0 until visibleAlbums.lastIndex
                }
                com.gorilla.gallery.ui.components.SelectionDockData(
                    titleOverride = moveTitle ?: album.name,
                    showBackIcon = true,
                    onCancel = { isMoveMode = false },
                    customTiles = listOf(
                        com.gorilla.gallery.ui.components.DockCustomTile(
                            icon = Icons.Rounded.ArrowUpward,
                            label = moveUpLabel,
                            enabled = canMoveUp,
                            onClick = { vm.moveAlbum(album, albums, -1) },
                        ),
                        com.gorilla.gallery.ui.components.DockCustomTile(
                            icon = Icons.Rounded.ArrowDownward,
                            label = moveDownLabel,
                            enabled = canMoveDown,
                            onClick = { vm.moveAlbum(album, albums, 1) },
                        ),
                    ),
                )
            } else {
                val isPinned = album.bucketId.toString() in settings.pinnedAlbumIds
                com.gorilla.gallery.ui.components.SelectionDockData(
                    titleOverride = album.name,
                    showBackIcon = false,
                    onCancel = {
                        selectedAlbumId = null
                        isMoveMode = false
                    },
                    customTiles = listOf(
                        com.gorilla.gallery.ui.components.DockCustomTile(
                            icon = androidx.compose.material.icons.Icons.Rounded.PushPin,
                            label = if (isPinned) unpinLabel else pinLabel,
                            isHighlighted = isPinned,
                            onClick = {
                                selectedAlbumId = null
                                if (!vm.togglePinAlbum(album, settings.pinnedAlbumIds)) {
                                    app.showSnackbar.tryEmit(context.getString(R.string.toast_pin_limit))
                                }
                            },
                        ),
                        com.gorilla.gallery.ui.components.DockCustomTile(
                            icon = Icons.Rounded.SwapVert,
                            label = moveLabel,
                            onClick = { isMoveMode = true },
                        ),
                        com.gorilla.gallery.ui.components.DockCustomTile(
                            icon = androidx.compose.material.icons.Icons.Rounded.VisibilityOff,
                            label = hideLabel,
                            onClick = { hideAlbum = album },
                        ),
                        com.gorilla.gallery.ui.components.DockCustomTile(
                            icon = Icons.Rounded.Delete,
                            label = deleteLabel,
                            isDestructive = true,
                            onClick = { deleteAlbum = album },
                        ),
                    ),
                )
            }
        }

        hideAlbum?.let { album ->
            val dockAnchor = com.gorilla.gallery.ui.components.LocalDockActionBounds.current.value
            GlassAlertDialog(
                onDismissRequest = { hideAlbum = null },
                title = stringResource(R.string.dialog_hide_album_title),
                text = stringResource(R.string.dialog_hide_album_message, album.name),
                confirmLabel = stringResource(R.string.action_hide),
                onConfirm = {
                    vm.hideAlbumEntry(album)
                    app.showSnackbar.tryEmit(context.getString(R.string.toast_album_hidden, album.name))
                    hideAlbum = null
                    selectedAlbumId = null
                },
                dismissLabel = stringResource(R.string.dialog_cancel),
                onDismiss = { hideAlbum = null },
                anchorBounds = dockAnchor,
            )
        }

        deleteAlbum?.let { album ->
            val dockAnchor = com.gorilla.gallery.ui.components.LocalDockActionBounds.current.value
            val normalizedTarget = album.relativePath.trim().trimEnd('/').lowercase()
            val albumItems = app.allMediaItems.value.filter { item ->
                item.bucketId == album.bucketId ||
                    (normalizedTarget.isNotEmpty() && item.relativePath.trim().trimEnd('/').lowercase() == normalizedTarget)
            }
            val deleteText = when {
                albumItems.isEmpty() -> stringResource(R.string.dialog_delete_album_empty_message, album.name)
                settings.moveToTrashByDefaultForDelete -> {
                    if (albumItems.size == 1) stringResource(R.string.dialog_delete_album_trash_one, album.name)
                    else stringResource(R.string.dialog_delete_album_trash_many, album.name, albumItems.size)
                }
                else -> {
                    if (albumItems.size == 1) stringResource(R.string.dialog_delete_album_permanent_one, album.name)
                    else stringResource(R.string.dialog_delete_album_permanent_many, album.name, albumItems.size)
                }
            }
            GlassAlertDialog(
                onDismissRequest = { deleteAlbum = null },
                title = stringResource(R.string.dialog_delete_album_title),
                text = deleteText,
                confirmLabel = stringResource(R.string.action_delete),
                onConfirm = {
                    if (albumItems.isEmpty()) {
                        vm.deleteAlbumEntry(album)
                        app.showSnackbar.tryEmit(context.getString(R.string.toast_album_deleted, album.name))
                    } else {
                        app.moveToTrash(albumItems) { deleted ->
                            if (deleted) {
                                vm.deleteAlbumEntry(album)
                            }
                        }
                    }
                    deleteAlbum = null
                    selectedAlbumId = null
                },
                dismissLabel = stringResource(R.string.dialog_cancel),
                onDismiss = { deleteAlbum = null },
                anchorBounds = dockAnchor,
            )
        }

        if (showSortDialog) {
            var pendingMode by remember { mutableStateOf(settings.albumSortMode) }
            var pendingAsc by remember { mutableStateOf(settings.albumSortAscending) }
            com.gorilla.gallery.ui.components.AlbumSortAndOrderDialog(
                sortMode = pendingMode,
                sortAscending = pendingAsc,
                onDismissRequest = { showSortDialog = false; hideSortPill = false },
                onSortModeChange = {
                    pendingMode = it
                    vm.setAlbumSortMode(it)
                },
                onSortAscendingChange = {
                    pendingAsc = it
                    vm.setAlbumSortAscending(it)
                },
                backdrop = if (settings.frostedTopHeader) albumsBackdrop else null,
                anchorBounds = sortAnchorBounds,
                pillContent = {
                    AlbumsToolsPillContent(
                        onSortClick = {},
                        onAdd = {},
                        onAddPositioned = {},
                    )
                },
                onPillHiddenChange = { hideSortPill = it },
            )
        }

        com.gorilla.gallery.ui.components.FrostedTopHeaderContainer(
            enabled = settings.frostedTopHeader,
            backdrop = albumsBackdrop,
            modifier = Modifier.onSizeChanged { headerHeight = it.height },
        ) {
            AlbumsTitle(
                onSortClick = { showSortDialog = true },
                isSortOpen = hideSortPill,
                onSortPositioned = { sortAnchorBounds = it },
                onAdd = { showCreateAlbum = true },
                onAddPositioned = { newAlbumAnchorCenter = it },
            )
        }
    }
}

@Composable
private fun NewAlbumDialog(
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
    anchorCenter: Offset? = null,
    anchorBounds: Rect? = null,
    pillContent: (@Composable () -> Unit)? = null,
    onPillHiddenChange: ((Boolean) -> Unit)? = null,
) {
    var name by remember { mutableStateOf("") }
    var pendingCreateName by remember { mutableStateOf<String?>(null) }
    val accent = LocalDynamicColors.current.accent
    val currentBackdrop = LocalLiquidGlassContentBackdrop.current ?: LocalLiquidGlassBackdrop.current
    val canCreate = name.isNotBlank()

    val handleDismiss = {
        val toCreate = pendingCreateName
        pendingCreateName = null
        if (toCreate != null) {
            onCreate(toCreate)
        } else {
            onDismiss()
        }
    }

    val innerContent: @Composable (() -> Unit) -> Unit = { dismiss ->
        Column(
            modifier = Modifier
                .width(300.dp)
                .padding(28.dp),
        ) {
            Text(
                text = stringResource(R.string.dialog_new_album_title),
                style = MaterialTheme.typography.titleMedium,
                color = DesignTokens.TextPrimary,
                modifier = Modifier.fillMaxWidth(),
            )

            Box(Modifier.height(18.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.dialog_album_name_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )

            Box(Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.gorilla.gallery.ui.components.DialogPillButton(
                    text = stringResource(R.string.dialog_cancel),
                    onClick = dismiss
                )
                Box(Modifier.width(8.dp))
                com.gorilla.gallery.ui.components.DialogPillButton(
                    text = stringResource(R.string.action_create),
                    enabled = canCreate,
                    onClick = {
                        pendingCreateName = name
                        dismiss()
                    },
                    isPrimary = true,
                    textColor = accent
                )
            }
        }
    }

    if (anchorBounds != null) {
        com.gorilla.gallery.ui.components.MorphingGlassDialog(
            anchorBounds = anchorBounds,
            onDismissRequest = handleDismiss,
            backdrop = currentBackdrop,
            surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f),
            pillContent = pillContent,
            onPillHiddenChange = onPillHiddenChange,
            content = innerContent,
        )
    } else if (anchorCenter != null) {
        com.gorilla.gallery.ui.components.GenieGlassDialog(
            anchorCenter = anchorCenter,
            onDismissRequest = handleDismiss,
        ) { genieModifier, dismiss ->
            LiquidGlassSurface(
                depth = GlassDepth.MID,
                shape = RoundedCornerShape(28.dp),
                backdrop = currentBackdrop,
                surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f),
                saturationOverride = 1.55f,
                tintAlphaOverride = 0.07f,
                modifier = Modifier
                    .then(genieModifier)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                innerContent(dismiss)
            }
        }
    } else {
        com.gorilla.gallery.ui.components.AnimatedGlassDialog(
            onDismissRequest = handleDismiss
        ) { scale ->
            LiquidGlassSurface(
                depth = GlassDepth.MID,
                shape = RoundedCornerShape(28.dp),
                backdrop = currentBackdrop,
                surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f),
                saturationOverride = 1.55f,
                tintAlphaOverride = 0.07f,
                modifier = Modifier
                    .scale(scale)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                innerContent(handleDismiss)
            }
        }
    }
}

@Composable
private fun AlbumsTitle(
    onSortClick: () -> Unit,
    isSortOpen: Boolean,
    onSortPositioned: (Rect) -> Unit,
    onAdd: () -> Unit,
    onAddPositioned: (Offset) -> Unit,
) {
    val appColors = LocalAppColors.current
    val accent = LocalDynamicColors.current.accent
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.nav_albums),
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = appColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        // Right Tools Capsule (mirrors PhotosMasthead)
        Row(
            modifier = Modifier
                .padding(bottom = 4.dp)
                .onGloballyPositioned { coords ->
                    onSortPositioned(coords.boundsInWindow())
                }
                .graphicsLayer { alpha = if (isSortOpen) 0f else 1f }
                .background(appColors.bgSurface.copy(alpha = 0.9f), RoundedCornerShape(25.dp))
                .border(1.dp, appColors.borderGlass, RoundedCornerShape(25.dp)),
        ) {
            AlbumsToolsPillContent(
                onSortClick = onSortClick,
                onAdd = onAdd,
                onAddPositioned = onAddPositioned,
            )
        }
    }
}

@Composable
private fun AlbumsToolsPillContent(
    onSortClick: () -> Unit,
    onAdd: () -> Unit,
    onAddPositioned: (Offset) -> Unit,
) {
    val appColors = LocalAppColors.current
    val accent = LocalDynamicColors.current.accent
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
                .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                .background(appColors.textPrimary.copy(alpha = 0.08f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSortClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(id = R.drawable.ic_sort_custom),
                contentDescription = stringResource(R.string.header_sort),
                tint = appColors.textPrimary.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp),
            )
        }

        // New Album Button
        Row(
            modifier = Modifier
                .onGloballyPositioned { coords ->
                    onAddPositioned(coords.boundsInWindow().center)
                }
                .pressScale(0.94f)
                .height(32.dp)
                .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp))
                .background(accent.copy(alpha = 0.15f))
                .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onAdd,
                )
                .padding(start = 9.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.dialog_new_album_title),
                tint = accent,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.action_new),
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.01.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = LocalAppColors.current.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        if (action != null) {
            Text(
                text = action,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = LocalDynamicColors.current.accent,
                maxLines = 1,
                modifier = if (onAction != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onAction,
                    )
                } else {
                    Modifier
                },
            )
        }
    }
}

@Composable
private fun AlbumsListSection(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LocalAppColors.current.bgSurface)
            .padding(horizontal = 16.dp),
        content = content,
    )
}

@Composable
private fun AlbumListRow(
    icon: ImageVector,
    iconColor: Color,
    label: String,
    count: Int? = null,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    dividerBefore: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val haptic = rememberHaptic()
    val clickable = if (onClick != null) {
        Modifier
            .pressScale(scale = 0.94f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { haptic(); onClick() },
            )
    } else {
        Modifier
    }

    Column(modifier.fillMaxWidth()) {
        if (dividerBefore) {
            Box(
                Modifier
                    .padding(start = 42.dp)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(LocalAppColors.current.textSecondary.copy(alpha = 0.18f))
            )
        }
        Row(
            clickable
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(iconColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
            Text(
                text = label,
                fontSize = 17.sp,
                color = LocalAppColors.current.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp).weight(1f),
            )
            if (trailing != null) {
                Box(Modifier.padding(end = 6.dp), contentAlignment = Alignment.Center) {
                    trailing()
                }
            } else if (count != null) {
                Text(
                    text = "$count",
                    fontSize = 17.sp,
                    color = LocalAppColors.current.textSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = LocalAppColors.current.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
