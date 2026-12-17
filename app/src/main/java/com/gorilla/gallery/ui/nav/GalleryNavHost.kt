package com.gorilla.gallery.ui.nav

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.gorilla.gallery.ui.theme.DesignTokens
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.screens.albums.AlbumDetailScreen
import com.gorilla.gallery.ui.screens.albums.AlbumsScreen
import com.gorilla.gallery.ui.screens.albums.MediaTypeScreen
import com.gorilla.gallery.ui.screens.albums.groupByGranularity
import com.gorilla.gallery.ui.screens.favorites.FavoritesScreen
import com.gorilla.gallery.ui.screens.search.SearchScreen
import com.gorilla.gallery.ui.screens.settings.SettingsScreen
import com.gorilla.gallery.ui.screens.timeline.TimelineScreen
import com.gorilla.gallery.ui.screens.editor.EditorScreen
import com.gorilla.gallery.ui.screens.videoeditor.VideoEditorScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.onGloballyPositioned
import com.gorilla.gallery.ui.components.MediaGrid
import com.gorilla.gallery.ui.components.MediaSection
import com.gorilla.gallery.ui.components.SelectionActionBar
import com.gorilla.gallery.ui.components.SortMode
import com.gorilla.gallery.ui.components.shareItems
import com.gorilla.gallery.ui.theme.SpringSpecs
import androidx.compose.material.icons.rounded.Add
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gorilla.gallery.R

@Composable
fun GalleryNavHost(
    navController: NavHostController,
    app: AppViewModel,
    viewerOpen: Boolean,
    onOpenViewer: (List<MediaItem>, android.net.Uri, Rect?) -> Unit,
    editorFallbackItem: MediaItem?,
    onEditorClosed: () -> Unit,
    contentPadding: PaddingValues,
) {
    NavHost(
        navController = navController,
        startDestination = Destination.Timeline.route,
        enterTransition = {
            tabEnterTransition(
                initialRoute = initialState.destination.route,
                targetRoute = targetState.destination.route,
            )
        },
        exitTransition = {
            // Hard cut (no fade) when opening the editor. Otherwise the outgoing grid screen plays
            // its ~0.5s fadeOut ACROSS the entering editor — that lingering grid-over-photo blend is
            // the "editor glitches the photo for half a second". With the editor route's
            // EnterTransition.None this makes opening the editor an instant, flash-free swap.
            tabExitTransition(
                initialRoute = initialState.destination.route,
                targetRoute = targetState.destination.route,
            )
        },
        popEnterTransition = {
            tabEnterTransition(
                initialRoute = initialState.destination.route,
                targetRoute = targetState.destination.route,
            )
        },
        popExitTransition = {
            tabExitTransition(
                initialRoute = initialState.destination.route,
                targetRoute = targetState.destination.route,
            )
        },
    ) {
        composable(Destination.Timeline.route) {
            TimelineScreen(app, contentPadding, viewerOpen, onOpenViewer)
        }
        composable(Destination.Albums.route) {
            AlbumsScreen(
                app = app,
                contentPadding = contentPadding,
                onOpenAlbum = { bucketId -> navController.navigate(Routes.albumDetail(bucketId)) },
                onOpenSecure = { navController.navigate(Routes.SecureFolder) },
                onOpenPhotos = {
                    app.collapseAlbums()
                    navController.navigate(Routes.Photos)
                },
                onOpenVideos = {
                    app.collapseAlbums()
                    navController.navigate(Routes.Videos)
                },
                onOpenSelfies = {
                    app.collapseAlbums()
                    navController.navigate(Routes.Selfies)
                },
                onOpenScreenshots = {
                    app.collapseAlbums()
                    navController.navigate(Routes.Screenshots)
                },
                onOpenFavorites = {
                    app.collapseAlbums()
                    navController.navigate(Routes.Favorites) {
                        launchSingleTop = true
                    }
                },
                onOpenEdited = {
                    app.collapseAlbums()
                    navController.navigate(Routes.Edited)
                },
                onOpenTrash = {
                    app.collapseAlbums()
                    navController.navigate(Routes.Trash)
                },
                onOpenViewer = onOpenViewer,
            )
        }
        composable(Routes.Trash) {
            val trashItems by app.container.trashRepository.items.collectAsStateWithLifecycle(initialValue = emptyList<com.gorilla.gallery.data.model.MediaItem>())
            com.gorilla.gallery.ui.screens.albums.TrashScreen(
                app = app,
                viewerOpen = viewerOpen,
                items = trashItems,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
            )
        }
        composable(Routes.SecureFolder) {
            com.gorilla.gallery.ui.screens.securefolder.SecureFolderScreen(
                app = app,
                viewerOpen = viewerOpen,
                shouldLockOnDispose = {
                    val route = navController.currentDestination?.route
                    route?.startsWith("editor") != true && route?.startsWith("videoEditor") != true
                },
                onClose = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
            )
        }
        composable(Routes.Favorites) {
            FavoritesScreen(
                app = app,
                viewerOpen = viewerOpen,
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer
            )
        }
        composable(
            route = "${Destination.Search.route}?autoFocus={autoFocus}",
            arguments = listOf(navArgument("autoFocus") {
                type = NavType.BoolType
                defaultValue = false
            }),
        ) { backStackEntry ->
            val autoFocus = backStackEntry.arguments?.getBoolean("autoFocus") ?: false
            SearchScreen(
                app = app,
                viewerOpen = viewerOpen,
                contentPadding = contentPadding,
                onOpenViewer = onOpenViewer,
                autoFocus = autoFocus,
                onOpenVideos = { navController.navigate(Routes.Videos) },
                onOpenFavorites = { navController.navigate(Routes.Favorites) { launchSingleTop = true } },
                onOpenRaw = { navController.navigate(Routes.Raw) },
                onOpenDocuments = { navController.navigate(Routes.Documents) },
                onOpenNature = { navController.navigate(Routes.Nature) },
                onOpenPets = { navController.navigate(Routes.Pets) },
                onOpenPersonDetail = { clusterId -> navController.navigate("${Routes.PersonDetail}/$clusterId") },
                onOpenSeeAllPeople = { navController.navigate("${Routes.PersonDetail}/-2") },
            )
        }
        composable(Destination.Settings.route) {
            SettingsScreen(app, contentPadding)
        }
        composable(Routes.Photos) {
            MediaTypeScreen(
                app = app,
                viewerOpen = viewerOpen,
                title = stringResource(R.string.album_photos),
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
                predicate = { !it.isVideo },
            )
        }
        composable(Routes.Selfies) {
            val selfiePaths by app.container.faceIndexRepository.selfiePaths.collectAsStateWithLifecycle()
            MediaTypeScreen(
                app = app,
                viewerOpen = viewerOpen,
                title = stringResource(R.string.album_selfies),
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
                predicate = { !it.isVideo && it.uri.toString() in selfiePaths },
            )
        }
        composable(Routes.Screenshots) {
            MediaTypeScreen(
                app = app,
                viewerOpen = viewerOpen,
                title = stringResource(R.string.album_screenshots),
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
                predicate = { it.isScreenshot },
            )
        }
        composable(Routes.Edited) {
            MediaTypeScreen(
                app = app,
                viewerOpen = viewerOpen,
                title = stringResource(R.string.album_edited),
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
                predicate = { it.isEdited },
            )
        }
        composable(
            route = "${Routes.AlbumDetail}/{bucketId}",
            arguments = listOf(navArgument("bucketId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val bucketId = backStackEntry.arguments?.getLong("bucketId") ?: -1L
            AlbumDetailScreen(
                app = app,
                viewerOpen = viewerOpen,
                bucketId = bucketId,
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
            )
        }
        composable(Routes.Videos) {
            MediaTypeScreen(
                app = app,
                viewerOpen = viewerOpen,
                title = stringResource(R.string.album_videos),
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
                predicate = { it.isVideo },
            )
        }
        composable(Routes.Raw) {
            MediaTypeScreen(
                app = app,
                viewerOpen = viewerOpen,
                title = stringResource(R.string.cat_raw_shots),
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
                predicate = { !it.isVideo && (it.mimeType.contains("raw", ignoreCase = true) || it.mimeType.contains("dng", ignoreCase = true)) },
            )
        }
        composable(Routes.Nature) {
            var allowedUris by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet()) }
            var isLoaded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                allowedUris = app.container.imageLabelRepository.searchImagePaths("nature") + app.container.imageLabelRepository.searchImagePaths("plant") + app.container.imageLabelRepository.searchImagePaths("flower") + app.container.imageLabelRepository.searchImagePaths("forest")
                isLoaded = true
            }
            val currentUris = allowedUris
            val currentLoaded = isLoaded
            val predicate = androidx.compose.runtime.remember(currentUris, currentLoaded) {
                { it: com.gorilla.gallery.data.model.MediaItem -> currentLoaded && it.uri.toString() in currentUris }
            }
            MediaTypeScreen(
                app = app,
                viewerOpen = viewerOpen,
                title = stringResource(R.string.subject_nature_title),
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
                predicate = predicate
            )
        }
        composable(Routes.Pets) {
            var allowedUris by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet()) }
            var isLoaded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                allowedUris = app.container.imageLabelRepository.searchImagePaths("pet") + app.container.imageLabelRepository.searchImagePaths("dog") + app.container.imageLabelRepository.searchImagePaths("cat") + app.container.imageLabelRepository.searchImagePaths("animal")
                isLoaded = true
            }
            val currentUris = allowedUris
            val currentLoaded = isLoaded
            val predicate = androidx.compose.runtime.remember(currentUris, currentLoaded) {
                { it: com.gorilla.gallery.data.model.MediaItem -> currentLoaded && it.uri.toString() in currentUris }
            }
            MediaTypeScreen(
                app = app,
                viewerOpen = viewerOpen,
                title = stringResource(R.string.subject_pets_title),
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
                predicate = predicate
            )
        }

        composable(Routes.Documents) {
            var allowedUris by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet()) }
            var isLoaded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                val priorityDocs = listOf(
                    "identity document", "id card", "passport", "license", "receipt", "invoice"
                )
                val priorityDocUris = buildSet {
                    for (tag in priorityDocs) {
                        addAll(app.container.imageLabelRepository.searchImagePaths(tag))
                    }
                }

                val baseTags = listOf(
                    "document", "receipt", "paper", "handwriting", "invoice",
                    "form", "passport", "identity document", "id card", "license"
                )
                val baseUris = buildSet {
                    for (tag in baseTags) {
                        addAll(app.container.imageLabelRepository.searchImagePaths(tag))
                    }
                    addAll(app.container.textIndexRepository.getPathsWithMinimumTextLength(50))
                }

                val excludedTags = listOf(
                    // Screens & digital interfaces
                    "screenshot", "screen shot", "web page", "website", "software", "user interface",
                    "operating system", "electronics", "screen", "display", "tv", "television",
                    "monitor", "computer", "laptop", "mobile phone", "smartphone",
                    
                    // Nature, plants & animals
                    "nature", "plant", "flower", "tree", "landscape", "outdoor", "mountain",
                    "water", "ocean", "beach", "sky", "forest", "grass", "petal", "leaf",
                    "pet", "dog", "cat", "animal",
                    
                    // Food & drink
                    "food", "drink", "dish", "cuisine", "meal",
                    
                    // Vehicles & transit
                    "vehicle", "car", "motor vehicle", "automobile", "truck", "bus", "motorcycle",
                    "bicycle", "airplane", "aircraft", "train", "boat",
                    
                    // Art, posters, illustrations & memes
                    "poster", "art", "artwork", "illustration", "drawing", "painting", "sketch",
                    "cartoon", "animation", "anime", "manga", "comic", "comic book",
                    "fictional character", "clip art", "graphic design", "graphics",
                    
                    // Signs, billboards & architecture
                    "billboard", "signage", "sign", "banner", "advertising", "traffic sign",
                    "street sign", "building", "architecture", "facade", "house", "skyscraper",
                    "street", "road", "city", "urban area", "town",
                    
                    // Books, media & packaging
                    "book", "book cover", "novel", "magazine", "publication", "album cover",
                    "board game", "games", "box", "cardboard", "packaging and labeling", "carton",
                    
                    // Toys & games
                    "toy", "toys", "play", "doll", "action figure", "stuffed toy", "plush", "lego", "figurine",
                    
                    // Furniture, interior & household
                    "furniture", "table", "desk", "chair", "couch", "bed", "room",
                    "interior design", "shelf", "shelving", "floor", "flooring", "wall", "wood",
                    
                    // Additional tech & hardware
                    "gadget", "electronic device", "multimedia", "computer keyboard", "keyboard",
                    "mouse", "hardware"
                )

                val excludedUris = buildSet {
                    for (tag in excludedTags) {
                        addAll(app.container.imageLabelRepository.searchImagePaths(tag))
                    }
                }

                allowedUris = (baseUris - excludedUris) + priorityDocUris
                isLoaded = true
            }
            val currentUris = allowedUris
            val currentLoaded = isLoaded
            val predicate = androidx.compose.runtime.remember(currentUris, currentLoaded) {
                { it: com.gorilla.gallery.data.model.MediaItem -> currentLoaded && !it.isScreenshot && it.uri.toString() in currentUris }
            }
            MediaTypeScreen(
                app = app,
                viewerOpen = viewerOpen,
                title = stringResource(R.string.cat_documents),
                contentPadding = contentPadding,
                onBack = { navController.popBackStack() },
                onOpenViewer = onOpenViewer,
                predicate = predicate
            )
        }
        composable(
            route = "${Routes.PersonDetail}/{clusterId}",
            arguments = listOf(navArgument("clusterId") { type = NavType.IntType }),
        ) { backStackEntry ->
            val clusterId = backStackEntry.arguments?.getInt("clusterId") ?: -1
            val isAll = clusterId == -2
            val defaultAllLabel = stringResource(R.string.subject_pets_title)
            val defaultPersonLabel = stringResource(R.string.person_eyebrow)
            var resolvedName by remember { mutableStateOf(if (isAll) defaultAllLabel else defaultPersonLabel) }
            var resolvedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
            var refreshTrigger by remember { mutableIntStateOf(0) }

            LaunchedEffect(clusterId, refreshTrigger) {
                resolvedPaths = withContext(Dispatchers.IO) {
                    if (isAll) {
                        val cats = app.container.peopleRepository.getCategories()
                        cats.flatMapTo(mutableSetOf()) { it.imagePaths }
                    } else {
                        val category = app.container.peopleRepository.getCategories()
                            .firstOrNull { it.clusterId == clusterId }
                        if (category != null) {
                            resolvedName = category.label
                            category.imagePaths
                        } else {
                            emptySet()
                        }
                    }
                }
            }

            val allItems by app.container.mediaRepository.items.collectAsStateWithLifecycle(emptyList())
            val filteredItems = remember(allItems, resolvedPaths) {
                if (resolvedPaths.isEmpty()) emptyList()
                else allItems.filter { it.uri.toString() in resolvedPaths && !it.isScreenshot }
            }
            val settings by app.settings.collectAsStateWithLifecycle()
            val allMediaLabel = stringResource(R.string.filter_all_media)
            val photosLabel = stringResource(R.string.album_photos)
            val videosLabel = stringResource(R.string.album_videos)
            
            var selectedFilter by remember { mutableStateOf(allMediaLabel) }
            var searchQuery by remember { mutableStateOf("") }
            var sortMode by remember { mutableStateOf(SortMode.DATE_TAKEN) }
            var sortAscending by remember { mutableStateOf(false) }

            val baseFilteredItems = remember(filteredItems, selectedFilter, searchQuery, photosLabel, videosLabel) {
                val filteredByFilter = when (selectedFilter) {
                    photosLabel -> filteredItems.filter { !it.isVideo }
                    videosLabel -> filteredItems.filter { it.isVideo }
                    else -> filteredItems
                }
                if (searchQuery.isBlank()) {
                    filteredByFilter
                } else {
                    filteredByFilter.filter { it.displayName.contains(searchQuery, ignoreCase = true) }
                }
            }
            
            // finalFilteredItems is still needed for AlbumHeader count and selectAll
            val finalFilteredItems = remember(baseFilteredItems, sortMode, sortAscending) {
                val sorted = when (sortMode) {
                    SortMode.DATE_TAKEN -> baseFilteredItems.sortedBy { it.dateTakenMs }
                    SortMode.DATE_MODIFIED -> baseFilteredItems.sortedBy { it.dateModifiedSec }
                    SortMode.NAME -> baseFilteredItems.sortedBy { it.displayName }
                    SortMode.FILE_SIZE -> baseFilteredItems.sortedBy { it.sizeBytes }
                }
                if (sortAscending) sorted else sorted.reversed()
            }

            var selected by remember { mutableStateOf(setOf<Long>()) }
            var isSelecting by remember { mutableStateOf(false) }
            val selectionMode = isSelecting || selected.isNotEmpty()
            fun clear() { selected = emptySet(); isSelecting = false }
            val selectedItems = remember(selected, finalFilteredItems) { finalFilteredItems.filter { it.id in selected } }
            
            val coroutineScope = rememberCoroutineScope()
            var gridColumns by remember { mutableStateOf(settings.gridColumns) }
            
            androidx.compose.runtime.DisposableEffect(Unit) {
                onDispose { selected = emptySet() }
            }
            androidx.activity.compose.BackHandler(enabled = selectionMode) { clear() }
            
            var headerHeightPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            val topPadding = with(androidx.compose.ui.platform.LocalDensity.current) { headerHeightPx.toDp() }
            
            val gridBackdrop = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
            val context = androidx.compose.ui.platform.LocalContext.current

            val photoPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50),
            ) { uris ->
                if (uris.isNotEmpty() && clusterId >= 0) {
                    val paths = uris.map { it.toString() }
                    app.container.peopleRepository.addPhotosToPerson(clusterId, paths)
                    refreshTrigger++
                }
            }

            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.Box(Modifier.layerBackdrop(gridBackdrop)) {
                    com.gorilla.gallery.ui.components.SortTransition(
                        sortState = Pair(sortMode, sortAscending),
                        contentKey = { it }
                    ) { state ->
                        val (currentSortMode, currentSortAscending) = state
                        val currentItems = remember(baseFilteredItems, currentSortMode, currentSortAscending) {
                            val sorted = when (currentSortMode) {
                                SortMode.DATE_TAKEN -> baseFilteredItems.sortedBy { it.dateTakenMs }
                                SortMode.DATE_MODIFIED -> baseFilteredItems.sortedBy { it.dateModifiedSec }
                                SortMode.NAME -> baseFilteredItems.sortedBy { it.displayName }
                                SortMode.FILE_SIZE -> baseFilteredItems.sortedBy { it.sizeBytes }
                            }
                            if (currentSortAscending) sorted else sorted.reversed()
                        }
                        
                        MediaGrid(
                            sections = if (currentItems.isEmpty()) emptyList() else {
                                if (currentSortMode == SortMode.DATE_TAKEN || currentSortMode == SortMode.DATE_MODIFIED) {
                                    groupByGranularity(currentItems, settings.dateGranularity)
                                } else {
                                    listOf(MediaSection(key = "", label = "", items = currentItems))
                                }
                            },
                            columns = gridColumns,
                            selectionMode = selectionMode,
                            selectedIds = selected,
                            highQualityThumbnails = settings.highQualityThumbnails,
                            onColumnsChange = { gridColumns = it },
                            onClick = { item, bounds ->
                                if (selectionMode) {
                                    selected = if (item.id in selected) selected - item.id else selected + item.id
                                } else {
                                    onOpenViewer(currentItems, item.uri, bounds)
                                }
                            },
                            onLongClick = { item -> selected = selected + item.id },
                            dragSelectionEnabled = true,
                            onDragSelectionChange = { selected = it },
                            contentPadding = PaddingValues(
                                top = contentPadding.calculateTopPadding() + topPadding,
                                bottom = contentPadding.calculateBottomPadding()
                            ),
                            headerContent = null,
                        )
                    }
                }

                com.gorilla.gallery.ui.components.AlbumHeader(
                    title = resolvedName,
                    eyebrow = if (isAll) stringResource(R.string.album_collection_eyebrow) else defaultPersonLabel,
                    countText = if (finalFilteredItems.size == 1) stringResource(R.string.album_item_count, 1) else stringResource(R.string.album_items_count, finalFilteredItems.size),
                    onBack = { navController.popBackStack() },
                    onSelectToggle = {
                        if (selectionMode) clear() else isSelecting = true
                    },
                    customActionText = if (isAll || selectionMode) null else stringResource(R.string.action_import),
                    onCustomAction = if (isAll || selectionMode) null else {
                        { photoPickerLauncher.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    },
                    isSelectionMode = selectionMode,
                    filters = emptyList(),
                    selectedFilter = selectedFilter,
                    onFilterSelected = { selectedFilter = it },
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    sortMode = sortMode,
                    onSortModeChange = { sortMode = it },
                    sortAscending = sortAscending,
                    onSortAscendingChange = { sortAscending = it },
                    onSelectAll = if (finalFilteredItems.isEmpty()) null else { { selected = finalFilteredItems.map { it.id }.toSet(); isSelecting = true } },
                    onRenameAlbum = if (isAll) null else { newName ->
                        coroutineScope.launch {
                            app.container.peopleRepository.renamePerson(clusterId, newName)
                            resolvedName = newName
                            refreshTrigger++
                            app.showSnackbar.tryEmit(context.getString(R.string.toast_album_renamed, newName))
                        }
                    },
                    onShareAlbum = if (finalFilteredItems.isEmpty()) null else { { com.gorilla.gallery.ui.components.shareItems(context, finalFilteredItems) } },
                    onExportAlbum = if (finalFilteredItems.isEmpty()) null else { { com.gorilla.gallery.ui.components.exportAsZip(context, finalFilteredItems, resolvedName) } },
                    backdrop = gridBackdrop,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .onGloballyPositioned { headerHeightPx = it.size.height }
                )
                val skipConfirm = settings.skipConfirmationsAndToasts
                var showDeleteConfirm by remember { mutableStateOf<List<com.gorilla.gallery.data.model.MediaItem>?>(null) }
                var showSecureConfirm by remember { mutableStateOf<List<com.gorilla.gallery.data.model.MediaItem>?>(null) }

                val hasSelectionDock = com.gorilla.gallery.ui.components.BindSelectionDockEffect(
                    selectionMode = selectionMode,
                    selected,
                    finalFilteredItems.size,
                ) {
                    com.gorilla.gallery.ui.components.SelectionDockData(
                        count = selected.size,
                        allSelected = finalFilteredItems.isNotEmpty() && selected.size == finalFilteredItems.size,
                        allFavorited = selectedItems.isNotEmpty() && selectedItems.all { it.isFavorite },
                        onCancel = { clear() },
                        onSelectAll = {
                            if (selected.size == finalFilteredItems.size) {
                                clear()
                            } else {
                                selected = finalFilteredItems.map { it.id }.toSet()
                            }
                        },
                        onFavorite = { if (selectedItems.isNotEmpty()) { app.favoriteSelection(selectedItems); clear() } },
                        onShare = { if (selectedItems.isNotEmpty()) shareItems(context, selectedItems) },
                        onSecure = { if (selectedItems.isNotEmpty()) { if (skipConfirm) { app.moveToSecure(selectedItems); clear() } else { showSecureConfirm = selectedItems } } },
                        onDelete = { if (selectedItems.isNotEmpty()) { if (skipConfirm) { app.moveToTrash(selectedItems); clear() } else { showDeleteConfirm = selectedItems } } },
                    )
                }
                AnimatedVisibility(
                    visible = selectionMode && !hasSelectionDock,
                    enter = slideInVertically(SpringSpecs.OffsetSpring) { it } + fadeIn(SpringSpecs.Standard),
                    exit = slideOutVertically(SpringSpecs.OffsetSpring) { it } + fadeOut(SpringSpecs.Standard),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 82.dp),
                ) {
                    SelectionActionBar(
                        count = selected.size,
                        allSelected = finalFilteredItems.isNotEmpty() && selected.size == finalFilteredItems.size,
                        onSelectAll = {
                            if (selected.size == finalFilteredItems.size) {
                                clear()
                            } else {
                                selected = finalFilteredItems.map { it.id }.toSet()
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
                    com.gorilla.gallery.ui.components.GlassAlertDialog(
                        onDismissRequest = { showDeleteConfirm = null },
                        title = if (itemsToDelete.size == 1) stringResource(R.string.dialog_delete_title_single) else stringResource(R.string.dialog_delete_title_multi, itemsToDelete.size),
                        text = if (settings.moveToTrashByDefaultForDelete) stringResource(R.string.dialog_delete_trash_prompt) else stringResource(R.string.dialog_delete_permanent_prompt),
                        confirmLabel = stringResource(R.string.dialog_delete_confirm),
                        onConfirm = {
                            showDeleteConfirm = null
                            app.moveToTrash(itemsToDelete)
                            clear()
                        },
                        dismissLabel = stringResource(R.string.dialog_cancel),
                        onDismiss = { showDeleteConfirm = null }
                    )
                }

                showSecureConfirm?.let { itemsToSecure ->
                    com.gorilla.gallery.ui.components.GlassAlertDialog(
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
                        onDismiss = { showSecureConfirm = null }
                    )
                }
            }
        }
        composable(
            route = "editor/{uri}",
            arguments = listOf(navArgument("uri") { type = NavType.StringType }),
            // Enter instantly opaque instead of crossfading. The editor is pushed on top, so a fade
            // would blend it with the grid screen below for the whole ~0.5s spring — that blend is
            // the "editor glitch". Appearing at full opacity covers the grid immediately; the
            // outgoing grid fades out behind the opaque editor, unseen. Pop still fades (global).
            enterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
        ) { backStackEntry ->
            val uriString = backStackEntry.arguments?.getString("uri") ?: ""
            val decodedUri = remember(uriString) { android.net.Uri.parse(android.net.Uri.decode(uriString)) }
            val items by app.container.mediaRepository.items.collectAsStateWithLifecycle(initialValue = emptyList())
            val mediaItem = remember(items, decodedUri) {
                items.firstOrNull { it.uri == decodedUri }
            } ?: editorFallbackItem?.takeIf { it.uri == decodedUri }
            // Opaque base fills the route from its first frame so the grid behind is covered even
            // before the media list emits and mediaItem resolves — otherwise the editor route is
            // empty for a frame and the grid flashes through during the enter animation.
            Box(Modifier.fillMaxSize().background(DesignTokens.BgBase)) {
                mediaItem?.let { item ->
                    EditorScreen(
                        app = app,
                        item = item,
                        onClose = {
                            onEditorClosed()
                            val route = navController.currentBackStackEntry?.destination?.route
                            if (route?.startsWith("editor") == true || route?.startsWith("videoEditor") == true) {
                                navController.popBackStack()
                            }
                        }
                    )
                }
            }
        }
        composable(
            route = "videoEditor/{uri}",
            arguments = listOf(navArgument("uri") { type = NavType.StringType }),
            enterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
        ) { backStackEntry ->
            val uriString = backStackEntry.arguments?.getString("uri") ?: ""
            val decodedUri = remember(uriString) { android.net.Uri.parse(android.net.Uri.decode(uriString)) }
            val items by app.container.mediaRepository.items.collectAsStateWithLifecycle(initialValue = emptyList())
            val mediaItem = remember(items, decodedUri) {
                items.firstOrNull { it.uri == decodedUri }
            } ?: editorFallbackItem?.takeIf { it.uri == decodedUri }
            Box(Modifier.fillMaxSize().background(DesignTokens.BgBase)) {
                mediaItem?.takeIf { it.isVideo }?.let { item ->
                    VideoEditorScreen(
                        app = app,
                        item = item,
                        onClose = {
                            onEditorClosed()
                            val route = navController.currentBackStackEntry?.destination?.route
                            if (route?.startsWith("editor") == true || route?.startsWith("videoEditor") == true) {
                                navController.popBackStack()
                            }
                        },
            )
                }
            }
        }
    }
}

private fun tabEnterTransition(initialRoute: String?, targetRoute: String?): EnterTransition {
    val targetIsEditor = isEditorRoute(targetRoute)
    val initialIsEditor = isEditorRoute(initialRoute)
    if (targetIsEditor || initialIsEditor) return EnterTransition.None

    val initialDepth = routeDepth(initialRoute)
    val targetDepth = routeDepth(targetRoute)

    if (initialDepth < targetDepth) {
        return slideInHorizontally(animationSpec = tween(320, easing = FastOutSlowInEasing)) { it } + fadeIn(animationSpec = tween(320))
    } else if (initialDepth > targetDepth) {
        return slideInHorizontally(animationSpec = tween(320, easing = FastOutSlowInEasing)) { -it / 3 } + fadeIn(animationSpec = tween(320))
    }

    val initialIndex = bottomTabIndex(initialRoute)
    val targetIndex = bottomTabIndex(targetRoute)

    return if (initialIndex != null && targetIndex != null && initialIndex != targetIndex) {
        val forward = targetIndex > initialIndex
        if (forward) {
            slideInHorizontally(animationSpec = tween(320, easing = FastOutSlowInEasing)) { it } + fadeIn(animationSpec = tween(320))
        } else {
            slideInHorizontally(animationSpec = tween(320, easing = FastOutSlowInEasing)) { -it / 3 } + fadeIn(animationSpec = tween(320))
        }
    } else {
        fadeIn(animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing))
    }
}

private fun tabExitTransition(initialRoute: String?, targetRoute: String?): ExitTransition {
    val targetIsEditor = isEditorRoute(targetRoute)
    if (targetIsEditor) return ExitTransition.None

    val initialDepth = routeDepth(initialRoute)
    val targetDepth = routeDepth(targetRoute)

    if (initialDepth < targetDepth) {
        return slideOutHorizontally(animationSpec = tween(260)) { -it / 3 } + fadeOut(animationSpec = tween(260))
    } else if (initialDepth > targetDepth) {
        return slideOutHorizontally(animationSpec = tween(260)) { it } + fadeOut(animationSpec = tween(260))
    }

    val initialIndex = bottomTabIndex(initialRoute)
    val targetIndex = bottomTabIndex(targetRoute)

    return if (initialIndex != null && targetIndex != null && initialIndex != targetIndex) {
        val forward = targetIndex > initialIndex
        if (forward) {
            slideOutHorizontally(animationSpec = tween(260)) { -it / 3 } + fadeOut(animationSpec = tween(260))
        } else {
            slideOutHorizontally(animationSpec = tween(260)) { it } + fadeOut(animationSpec = tween(260))
        }
    } else {
        fadeOut(animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing))
    }
}

private fun bottomTabIndex(route: String?): Int? {
    val orderedTabs = listOf(Destination.Timeline, Destination.Albums, Destination.Settings, Destination.Search)
    return orderedTabs.indexOfFirst { destination -> route?.startsWith(destination.route) == true }
        .takeIf { it >= 0 }
}

private fun isEditorRoute(route: String?): Boolean =
    route?.startsWith("editor") == true || route?.startsWith("videoEditor") == true

private fun routeDepth(route: String?): Int {
    if (route == null) return 0
    val topLevel = Destination.entries.any { route.startsWith(it.route) }
    if (topLevel) return 0
    if (isEditorRoute(route)) return 0
    return 1
}
