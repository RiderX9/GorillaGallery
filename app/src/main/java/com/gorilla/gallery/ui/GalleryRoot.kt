package com.gorilla.gallery.ui

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import android.Manifest
import android.os.Build
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavHostController
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.nav.Destination
import com.gorilla.gallery.ui.nav.GalleryNavHost
import com.gorilla.gallery.ui.nav.GlassNavigationBar
import com.gorilla.gallery.ui.screens.permission.PermissionGate
import com.gorilla.gallery.ui.screens.viewer.ViewerScreen
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.GalleryBackgroundHost
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop
import com.gorilla.gallery.ui.theme.rememberHaptic
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.Rect
import com.gorilla.gallery.ui.components.GlassIconPill

val LocalBottomBarScrollListener = androidx.compose.runtime.staticCompositionLocalOf<(Boolean) -> Unit> { {} }

private data class ViewerRequest(
    val openId: Long,
    val items: List<MediaItem>,
    val clickedUri: android.net.Uri,
    val currentUri: android.net.Uri = clickedUri,
    val sourceBounds: Rect? = null,
    val onCloseReturn: (() -> Unit)? = null,
)

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun GalleryRoot(
    app: AppViewModel,
    externalItem: MediaItem? = null,
    onExternalClose: (() -> Unit)? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val permissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            buildList {
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.POST_NOTIFICATIONS)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                }
            }
        } else {
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    val permissionState = rememberMultiplePermissionsState(permissions)
    // Treat any granted media permission (incl. partial "selected photos") as proceed — never POST_NOTIFICATIONS alone.
    val granted = permissionState.permissions.any {
        it.permission != Manifest.permission.POST_NOTIFICATIONS && it.status.isGranted
    }

    LaunchedEffect(granted) { app.onPermissionResult(granted) }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val activeRoute = backStack?.destination?.route
    val isEditorOpen = activeRoute?.startsWith("editor") == true || activeRoute?.startsWith("videoEditor") == true

    val scope = rememberCoroutineScope()
    var viewerRequest by remember { mutableStateOf<ViewerRequest?>(null) }
    var activeViewerRequest by remember { mutableStateOf<ViewerRequest?>(null) }
    var editorFallbackItem by remember { mutableStateOf<MediaItem?>(null) }
    var viewerReturnAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var nextViewerOpenId by remember { mutableStateOf(0L) }
    var viewerSwipeClosing by remember { mutableStateOf(false) }
    val liveMediaItems by app.container.mediaRepository.items.collectAsStateWithLifecycle(initialValue = emptyList())
    val secureUnlocked by app.secureUnlocked.collectAsState()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(viewerRequest) {
        if (viewerRequest != null) activeViewerRequest = viewerRequest
    }
    LaunchedEffect(liveMediaItems, app.lastSavedCopyUri) {
        val freshByUri = liveMediaItems.associateBy { it.uri }
        val savedUri = app.lastSavedCopyUri
        val savedCopyItem = savedUri?.let { uri ->
            val savedId = runCatching { android.content.ContentUris.parseId(uri) }.getOrNull()
            freshByUri[uri] ?: savedId?.let { id -> liveMediaItems.firstOrNull { it.id == id } }
        }
        fun ViewerRequest.withFreshItems(): ViewerRequest {
            val refreshed = items.map { item -> freshByUri[item.uri] ?: item }
            val isInternalViewer = refreshed.any { it.trashId != null || it.secureId != null }
            if (!isInternalViewer && savedCopyItem != null) {
                val existingIdx = refreshed.indexOfFirst { it.uri == savedCopyItem.uri }
                val withCopy = if (existingIdx >= 0) {
                    refreshed
                } else {
                    val origIdx = refreshed.indexOfFirst { it.uri == currentUri }
                    val insertAt = if (origIdx >= 0) origIdx else 0
                    refreshed.toMutableList().apply { add(insertAt, savedCopyItem) }
                }
                return copy(
                    items = withCopy,
                    currentUri = savedCopyItem.uri,
                    sourceBounds = null,
                )
            }
            return if (refreshed == items) this else copy(items = refreshed)
        }
        viewerRequest = viewerRequest?.withFreshItems()
        activeViewerRequest = activeViewerRequest?.withFreshItems()
        if (savedCopyItem != null) {
            app.lastSavedCopyUri = null
        }
    }
    // Opaque backdrop mounted only WHILE the viewer is open, so the enter animation doesn't reveal
    // the grid through the fading-in viewer. It's torn down the instant the viewer closes so the
    // grid is shown right away — holding it past the close was what caused the ~0.5s black screen.
    // The video "ghost" the hold used to mask is now killed at the source (VideoSurface clears its
    // surface on dispose), so the backdrop no longer needs to outlive the close.
    val viewerOverlayMounted = viewerRequest != null

    // Swipe-down dismiss progress (0f at rest → 1f fully dragged off) reported up from ViewerScreen.
    // The opaque backdrop fades by this amount so the grid shows THROUGH the drag instead of the
    // photo sliding down over black — the swipe-down-only black screen. Other close paths leave this
    // at 0 and are handled by the AnimatedVisibility exit fading over the grid.
    var viewerDismissProgress by remember { mutableFloatStateOf(0f) }
    var viewerDismissing by remember { mutableStateOf(false) }
    var viewerReturningFromEditor by remember { mutableStateOf(false) }
    var secureOpen by remember { mutableStateOf(false) }
    var trashOpen by remember { mutableStateOf(false) }
    var holdReturnBackdrop by remember { mutableStateOf(false) }
    var editorOpeningBackdrop by remember { mutableStateOf(false) }
    var viewerOpening by remember { mutableStateOf(false) }
    val viewerOpen = viewerRequest != null && !isEditorOpen

    fun closeSecureViewerIfOpen() {
        val hasSecuredViewer =
            viewerRequest?.items?.any { it.isSecured } == true ||
                activeViewerRequest?.items?.any { it.isSecured } == true
        if (hasSecuredViewer) {
            viewerRequest = null
            activeViewerRequest = null
            viewerReturnAction = null
            viewerDismissProgress = 0f
            viewerDismissing = false
            viewerSwipeClosing = false
            app.resetPalette()
        }
    }

    LaunchedEffect(secureUnlocked, isEditorOpen) {
        if (!secureUnlocked && !isEditorOpen) {
            closeSecureViewerIfOpen()
        }
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                val changingConfig = (context as? android.app.Activity)?.isChangingConfigurations == true
                if (!changingConfig) {
                    app.lockSecure()
                    closeSecureViewerIfOpen()
                    val currentRoute = navController.currentBackStackEntry?.destination?.route
                    val editorRouteActive =
                        currentRoute?.startsWith("editor") == true || currentRoute?.startsWith("videoEditor") == true
                    if (editorRouteActive && editorFallbackItem?.isSecured == true) {
                        editorFallbackItem = null
                        navController.popBackStack()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openViewer(items: List<MediaItem>, uri: android.net.Uri, sourceBounds: Rect? = null, onCloseReturn: (() -> Unit)? = null) {
        viewerReturningFromEditor = false
        nextViewerOpenId += 1
        val req = ViewerRequest(nextViewerOpenId, items, uri, sourceBounds = sourceBounds, onCloseReturn = onCloseReturn)
        
        // Update focused item synchronously before the grid recomposes with viewerOpen=true,
        // otherwise the stale focusedItem causes the previously opened grid cell to briefly flash invisible.
        items.firstOrNull { it.uri == uri }?.let { app.onPhotoFocused(it) }

        // Set the rendered request synchronously (not deferred via the LaunchedEffect below) so the
        // viewer's opaque content covers the grid on the very first frame. Otherwise the overlay
        // renders empty for one frame and the grid flashes through during the enter animation.
        activeViewerRequest = req
        viewerRequest = req
        viewerReturnAction = onCloseReturn
        viewerDismissProgress = if (sourceBounds != null) 1f else 0f
        viewerDismissing = false
        viewerSwipeClosing = false
        viewerOpening = true
    }
    val onOpenViewer: (List<MediaItem>, android.net.Uri, Rect?) -> Unit = { items, uri, sourceBounds ->
        openViewer(items, uri, sourceBounds)
    }

    LaunchedEffect(externalItem) {
        if (externalItem != null) {
            openViewer(listOf(externalItem), externalItem.uri, sourceBounds = null, onCloseReturn = onExternalClose)
        }
    }

    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        launch {
            app.mediaAdded.collect { count ->
                if (!app.settings.value.skipConfirmationsAndToasts) {
                    snackbarHost.showSnackbar(
                        if (count == 1) context.getString(com.gorilla.gallery.R.string.notification_added_single)
                        else context.getString(com.gorilla.gallery.R.string.notification_added_multi, count)
                    )
                }
            }
        }
        launch { 
            app.showSnackbar.collect { 
                if (!app.settings.value.skipConfirmationsAndToasts) {
                    snackbarHost.showSnackbar(it) 
                }
            } 
        }
    }

    val settings by app.settings.collectAsStateWithLifecycle()
    val appColors = LocalAppColors.current



    GalleryBackgroundHost {
        Box(Modifier.fillMaxSize().background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)) {
            if (!granted) {
                val context = androidx.compose.ui.platform.LocalContext.current
                PermissionGate(onRequest = { 
                    permissionState.launchMultiplePermissionRequest()
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R && !android.os.Environment.isExternalStorageManager()) {
                        try {
                            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, android.net.Uri.parse("package:${context.packageName}")))
                        } catch (e: Exception) {
                            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                        }
                    }
                })
            } else {
                MainShell(
                    app = app,
                    navController = navController,
                    viewerOpen = viewerOpen,
                    onOpenViewer = onOpenViewer,
                    editorFallbackItem = editorFallbackItem,
                    onEditorClosed = { editorFallbackItem = null; viewerReturningFromEditor = true },
                )
            }

            // Opaque backdrop shown from open until the close settles, BEHIND the animating viewer.
            // The enter is a ~0.5s fade+scale spring and the exit a quick fade; without this backdrop
            // the translucent viewer would reveal the grid through it during either animation.
            val showViewerBackdrop = ((viewerOverlayMounted || holdReturnBackdrop) && !isEditorOpen) || editorOpeningBackdrop
            if (showViewerBackdrop) {
                val viewerBackdropColor = if (appColors.isDark) {
                    Color.Black
                } else {
                    Color.Black.copy(alpha = 0.86f)
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = if (holdReturnBackdrop) {
                                1f
                            } else if (viewerOpening) {
                                ((1f - viewerDismissProgress) / 0.28f).coerceIn(0f, 1f)
                            } else {
                                (1f - (viewerDismissProgress / 0.28f)).coerceIn(0f, 1f)
                            }
                        }
                        .background(viewerBackdropColor)
                )
            }

            // Opening the editor (which sits opaque just beneath, entering with NO animation) flips
            // this `visible` false, so the viewer fades out QUICKLY (180ms) over it. That's fast
            // enough to read as the photo settling into edit mode — not the slow 0.5s shift we had
            // before, nor the abrupt jump from removing it instantly. The editor underneath is always
            // painted (same cached photo), so there's no gap and the grid never shows. Normal close
            // fades over the BgBase backdrop above instead.
            AnimatedVisibility(
                visible = viewerRequest != null,
                enter = if (viewerRequest?.sourceBounds != null) {
                    androidx.compose.animation.EnterTransition.None
                } else {
                    fadeIn(tween(durationMillis = settings.animationSpeed.durationMs, easing = FastOutSlowInEasing))
                },
                exit = if (viewerSwipeClosing) {
                    fadeOut(tween(durationMillis = 0, easing = FastOutLinearInEasing))
                } else {
                    fadeOut(tween(durationMillis = settings.animationSpeed.durationMs, easing = FastOutSlowInEasing)) +
                        scaleOut(targetScale = 0.94f, animationSpec = tween(durationMillis = settings.animationSpeed.durationMs, easing = FastOutSlowInEasing))
                }
            ) {
                activeViewerRequest?.let { req ->
                    androidx.compose.runtime.key(req.openId) {
                        fun closeViewer() {
                            val returnAction = viewerReturnAction ?: viewerRequest?.onCloseReturn
                            if (returnAction != null) {
                                holdReturnBackdrop = true
                            }
                            viewerRequest = null
                            viewerReturnAction = null
                            viewerDismissProgress = 0f
                            viewerDismissing = false
                            app.resetPalette()
                            returnAction?.invoke()
                            if (returnAction != null) {
                                scope.launch {
                                    delay(300)
                                    holdReturnBackdrop = false
                                }
                            }
                        }
                        fun removeViewerItem(removed: MediaItem) {
                            val currentReq = viewerRequest ?: return
                            val oldIndex = currentReq.items.indexOfFirst { it.uri == removed.uri }
                            if (oldIndex < 0) return
                            val remaining = currentReq.items.toMutableList().apply { removeAt(oldIndex) }
                            if (remaining.isEmpty()) {
                                viewerSwipeClosing = false
                                closeViewer()
                            } else {
                                val nextIndex = oldIndex.coerceAtMost(remaining.lastIndex)
                                val nextItem = remaining[nextIndex]
                                val updated = currentReq.copy(
                                    items = remaining,
                                    currentUri = nextItem.uri,
                                    sourceBounds = if (removed.uri == currentReq.clickedUri) null else currentReq.sourceBounds,
                                )
                                viewerRequest = updated
                                activeViewerRequest = updated
                                app.onPhotoFocused(nextItem)
                            }
                        }
                        val isFullyInvisible = app.isEditorReady && isEditorOpen
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (isFullyInvisible) 0f else 1f)
                                .offset(x = if (isFullyInvisible) 10000.dp else 0.dp)
                        ) {
                        ViewerScreen(
                            app = app,
                            initialItems = req.items,
                            selectedUri = req.currentUri,
                            sourceBounds = (context.applicationContext as com.gorilla.gallery.GalleryApp).itemBounds[req.currentUri] ?: req.sourceBounds,
                            onClose = {
                                viewerSwipeClosing = req.sourceBounds != null
                                closeViewer()
                            },
                            onSwipeDismiss = {
                                viewerSwipeClosing = true
                                closeViewer()
                            },
                            onItemRemoved = ::removeViewerItem,
                            onEdit = { item ->
                                val mediaUri = item.uri
                                editorFallbackItem = item
                                viewerRequest = viewerRequest?.copy(currentUri = mediaUri)
                                activeViewerRequest = activeViewerRequest?.copy(currentUri = mediaUri)
                                val route = if (item.isVideo) "videoEditor" else "editor"
                                navController.navigate("$route/${android.net.Uri.encode(mediaUri.toString())}")
                                // takePersistableUriPermission is a main-thread IPC that hitched the
                                // viewer photo at the moment of tapping Edit. The editor reads the
                                // photo via the still-valid session grant, so persist access in the
                                // background — it only matters for cross-session reads.
                                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                    try {
                                        context.contentResolver.takePersistableUriPermission(
                                            mediaUri,
                                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        )
                                    } catch (e: SecurityException) {
                                        // URI doesn't support persistable permissions — that's fine.
                                    }
                                }
                            },
                            onCurrentItemChanged = { item ->
                                if (viewerRequest?.currentUri != item.uri) {
                                    val updated = viewerRequest?.copy(currentUri = item.uri)
                                    viewerRequest = updated
                                    activeViewerRequest = updated
                                }
                            },
                            isEditorOpen = isEditorOpen,
                            onDismissProgress = { progress ->
                                viewerDismissProgress = progress
                                viewerDismissing = progress > 0.01f
                                if (progress <= 0.001f) viewerOpening = false
                            },
                            dismissRequested = viewerDismissing,
                            highQualityThumbnails = settings.highQualityThumbnails,
                            animationDurationMs = settings.animationSpeed.durationMs,
                            zoomDurationMs = settings.animationSpeed.zoomDurationMs,
                            skipEnterAnimation = viewerReturningFromEditor,
                        )
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 110.dp),
            )
        }
        }
    }

@Composable
private fun MainShell(
    app: AppViewModel,
    navController: NavHostController,
    viewerOpen: Boolean,
    onOpenViewer: (List<MediaItem>, android.net.Uri, Rect?) -> Unit,
    editorFallbackItem: MediaItem?,
    onEditorClosed: () -> Unit,
) {
    val contentBackdrop = rememberLayerBackdrop()
    val backStack by navController.currentBackStackEntryAsState()
    
    val current = remember(backStack) {
        var dest = Destination.fromRoute(backStack?.destination?.route)
        if (dest == Destination.Albums) {
            val prev = navController.previousBackStackEntry?.destination?.route
            if (prev?.startsWith(Destination.Search.route) == true) {
                dest = Destination.Search
            }
        }
        dest
    }
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val showNav = backStack?.destination?.route?.let { route ->
        !route.startsWith("editor") && !route.startsWith("videoEditor")
    } ?: true

    val appSettings = com.gorilla.gallery.ui.theme.LocalAppSettings.current
    val isFullBar = appSettings.bottomBarStyle == com.gorilla.gallery.data.settings.BottomBarStyle.FULL
    val autoHide = appSettings.autoHideBottomBar
    var isBottomBarAutoHidden by remember { mutableStateOf(false) }
    var activeSelectionDock by remember { mutableStateOf<com.gorilla.gallery.ui.components.SelectionDockData?>(null) }
    val dockActionBoundsState = remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val dockActionKeyState = remember { mutableStateOf<String?>(null) }
    val dockActionHiddenState = remember { mutableStateOf(false) }
    val dockActionBgState = remember { mutableStateOf<Color?>(null) }
    val dockActionPillContentState = remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val exposedHiddenKeyState = remember {
        androidx.compose.runtime.derivedStateOf {
            if (dockActionHiddenState.value) dockActionKeyState.value else null
        }
    }
    val currentRoute = backStack?.destination?.route
    LaunchedEffect(currentRoute, showNav) {
        activeSelectionDock = null
        dockActionBoundsState.value = null
        dockActionKeyState.value = null
        dockActionHiddenState.value = false
        dockActionBgState.value = null
        dockActionPillContentState.value = null
    }

    val dockMorphOverlayState = remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    var pendingUpdate by remember { mutableStateOf<com.gorilla.gallery.utils.GithubReleaseUpdate?>(null) }
    var dismissedUpdateVersion by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val result = com.gorilla.gallery.utils.checkLatestGithubUpdate()
        if (result is com.gorilla.gallery.utils.UpdateCheckResult.UpdateAvailable &&
            result.release.version != dismissedUpdateVersion
        ) {
            pendingUpdate = result.release
        }
    }

    CompositionLocalProvider(
        LocalLiquidGlassContentBackdrop provides contentBackdrop,
        LocalBottomBarScrollListener provides { isBottomBarAutoHidden = it },
        com.gorilla.gallery.ui.components.LocalSelectionDockSetter provides (
            if (showNav) { data -> activeSelectionDock = data } else null
        ),
        com.gorilla.gallery.ui.components.LocalDockActionBounds provides dockActionBoundsState,
        com.gorilla.gallery.ui.components.LocalDockActionBoundsSetter provides { dockActionBoundsState.value = it },
        com.gorilla.gallery.ui.components.LocalDockActionHiddenKey provides exposedHiddenKeyState,
        com.gorilla.gallery.ui.components.LocalDockActionActiveKeySetter provides { dockActionKeyState.value = it },
        com.gorilla.gallery.ui.components.LocalDockActionHiddenSetter provides { dockActionHiddenState.value = it },
        com.gorilla.gallery.ui.components.LocalDockActionBg provides dockActionBgState,
        com.gorilla.gallery.ui.components.LocalDockActionBgSetter provides { dockActionBgState.value = it },
        com.gorilla.gallery.ui.components.LocalDockActionPillContent provides dockActionPillContentState,
        com.gorilla.gallery.ui.components.LocalDockActionPillContentSetter provides { dockActionPillContentState.value = it },
        com.gorilla.gallery.ui.components.LocalDockMorphOverlaySetter provides { dockMorphOverlayState.value = it },
    ) {
        Box(Modifier.fillMaxSize()) {
            val startPadding by androidx.compose.animation.core.animateDpAsState(
                targetValue = if (isLandscape && showNav) 96.dp else 0.dp,
                label = "navStartPadding"
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {}
                    .layerBackdrop(contentBackdrop)
                    .background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)
            ) {
                Box(
                    Modifier
                        .padding(start = startPadding)
                        .fillMaxSize()
                ) {
                    GalleryNavHost(
                        navController = navController,
                        app = app,
                        viewerOpen = viewerOpen,
                        onOpenViewer = onOpenViewer,
                        editorFallbackItem = editorFallbackItem,
                        onEditorClosed = onEditorClosed,
                        contentPadding = PaddingValues(
                            bottom = if (isLandscape) 24.dp else 120.dp
                        ),
                    )
                }
            }

            // Glass nav — hidden on editor routes.
            AnimatedVisibility(
                visible = showNav,
                enter = fadeIn(spring(dampingRatio = 0.82f, stiffness = 380f)) +
                    scaleIn(initialScale = 0.98f, animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)),
                exit = if (backStack?.destination?.route?.let { it.startsWith("editor") || it.startsWith("videoEditor") } == true) {
                    androidx.compose.animation.ExitTransition.None
                } else {
                    fadeOut(spring(dampingRatio = 0.9f, stiffness = 420f)) +
                        scaleOut(targetScale = 0.98f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 420f))
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {},
            ) {
                if (isLandscape) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        androidx.compose.foundation.layout.BoxWithConstraints(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(start = 20.dp, top = 12.dp, bottom = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            com.gorilla.gallery.ui.nav.GlassNavigationRail(
                                current = current,
                                selectionDock = activeSelectionDock,
                                expandedMaxHeight = maxHeight,
                                onSelect = { dest ->
                                    if (dest.route != current.route) {
                                        if (current == Destination.Albums && dest != Destination.Albums) {
                                            app.collapseAlbums()
                                        }
                                        var shouldNavigate = true
                                        if (current == Destination.Search) {
                                            navController.popBackStack(Destination.Search.route, inclusive = true)
                                            val topRoute = navController.currentDestination?.route
                                            if (topRoute == dest.route) {
                                                shouldNavigate = false
                                            }
                                        } else if (dest == Destination.Albums) {
                                            if (navController.popBackStack(Destination.Albums.route, inclusive = false)) {
                                                shouldNavigate = false
                                            }
                                        }
                                        if (shouldNavigate) {
                                            val targetRoute = if (dest == Destination.Search) {
                                                "${Destination.Search.route}?autoFocus=true"
                                            } else {
                                                dest.route
                                            }
                                            navController.navigate(targetRoute) {
                                                if (dest != Destination.Search) {
                                                    popUpTo(Destination.Timeline.route) { saveState = true }
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    } else {
                                        if (dest == Destination.Albums) {
                                            navController.popBackStack(Destination.Albums.route, inclusive = false)
                                        } else if (dest == Destination.Search) {
                                            val topRoute = navController.currentDestination?.route
                                            if (topRoute?.startsWith(Destination.Search.route) != true) {
                                                navController.popBackStack(Destination.Search.route, inclusive = true)
                                                navController.navigate("${Destination.Search.route}?autoFocus=false") {
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                } else {
                    val bottomBarOffset by androidx.compose.animation.core.animateDpAsState(
                        targetValue = if (autoHide && isBottomBarAutoHidden && !isLandscape && activeSelectionDock == null) 140.dp else 0.dp,
                        animationSpec = androidx.compose.animation.core.spring(
                            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                        ),
                        label = "bottomBarOffset"
                    )

                    val onSelectDestination: (Destination) -> Unit = { dest ->
                        if (dest == Destination.Search) {
                            val isSearchSelected = current == Destination.Search
                            if (!isSearchSelected) {
                                if (current == Destination.Albums) {
                                    app.collapseAlbums()
                                }
                                navController.navigate("${Destination.Search.route}?autoFocus=true") {
                                    launchSingleTop = true
                                }
                            } else {
                                val topRoute = navController.currentDestination?.route
                                if (topRoute?.startsWith(Destination.Search.route) != true) {
                                    navController.popBackStack(Destination.Search.route, inclusive = true)
                                    navController.navigate("${Destination.Search.route}?autoFocus=false") {
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            }
                        } else if (dest.route != current.route) {
                            if (current == Destination.Albums && dest != Destination.Albums) {
                                app.collapseAlbums()
                            }

                            var shouldNavigate = true
                            
                            if (current == Destination.Search) {
                                navController.popBackStack(Destination.Search.route, inclusive = true)
                                val topRoute = navController.currentDestination?.route
                                if (topRoute == dest.route) {
                                    shouldNavigate = false
                                }
                            } else if (dest == Destination.Albums) {
                                if (navController.popBackStack(Destination.Albums.route, inclusive = false)) {
                                    shouldNavigate = false
                                }
                            }

                            if (shouldNavigate) {
                                navController.navigate(dest.route) {
                                    popUpTo(Destination.Timeline.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        } else {
                            if (dest == Destination.Albums) {
                                navController.popBackStack(Destination.Albums.route, inclusive = false)
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = bottomBarOffset)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(bottom = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isFullBar) {
                                // Full Bar (Centered, all 4 tabs: Photos / Albums / Settings / Search)
                                androidx.compose.foundation.layout.BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    GlassNavigationBar(
                                        current = current,
                                        destinations = listOf(
                                            Destination.Timeline,
                                            Destination.Albums,
                                            Destination.Settings,
                                            Destination.Search
                                        ),
                                        onSelect = onSelectDestination,
                                        selectionDock = activeSelectionDock,
                                        expandedWidth = maxWidth,
                                        expandAlignment = Alignment.BottomCenter,
                                    )
                                }
                            } else {
                                // Split Bar (Default: Bar on left, Search Pill on right)
                                androidx.compose.foundation.layout.BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp),
                                ) {
                                    val dockMaxWidth = maxWidth
                                    val availableBarWidth = (dockMaxWidth - 64.dp - 12.dp).coerceAtLeast(0.dp)
                                    val tabMinWidth = ((availableBarWidth - 8.dp) / 3).coerceIn(56.dp, 84.dp)
                                    val searchMorphAnim = remember {
                                        androidx.compose.animation.core.Animatable(if (activeSelectionDock != null) 1f else 0f)
                                    }
                                    LaunchedEffect(activeSelectionDock != null) {
                                        searchMorphAnim.animateTo(
                                            targetValue = if (activeSelectionDock != null) 1f else 0f,
                                            animationSpec = androidx.compose.animation.core.tween(
                                                durationMillis = 360,
                                                easing = androidx.compose.animation.core.FastOutSlowInEasing,
                                            ),
                                        )
                                    }
                                    val showSearchPill by remember {
                                        androidx.compose.runtime.derivedStateOf { searchMorphAnim.value < 0.99f }
                                    }

                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        // Main Nav Bar (Left -> expands rightwards to dockMaxWidth)
                                        GlassNavigationBar(
                                            current = current,
                                            destinations = Destination.bottomBar,
                                            onSelect = onSelectDestination,
                                            itemMinWidthOverride = tabMinWidth,
                                            selectionDock = activeSelectionDock,
                                            expandedWidth = dockMaxWidth,
                                            expandAlignment = Alignment.BottomStart,
                                            modifier = Modifier.align(Alignment.BottomStart),
                                        )

                                        // Search Pill (Right -> slides left, shrinks & fades out on GPU with zero recomposition)
                                        if (showSearchPill) {
                                            val isSearchSelected = current == Destination.Search
                                            val surfaceOpacity = com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassSurfaceOpacity.current
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .graphicsLayer {
                                                        val searchMorph = searchMorphAnim.value
                                                        translationX = -48.dp.toPx() * searchMorph
                                                        val s = 1f - 0.7f * searchMorph
                                                        scaleX = s
                                                        scaleY = s
                                                        alpha = (1f - searchMorph * 1.4f).coerceIn(0f, 1f)
                                                    },
                                            ) {
                                                TimelineCirclePill(
                                                    icon = Icons.Rounded.Search,
                                                    contentDescription = androidx.compose.ui.res.stringResource(com.gorilla.gallery.R.string.nav_search),
                                                    tint = if (isSearchSelected) LocalDynamicColors.current.accent.copy(alpha = 0.75f) else DesignTokens.TextSecondary,
                                                    surfaceAlphaOverride = surfaceOpacity,
                                                    size = 64.dp,
                                                    iconSize = 24.dp,
                                                    isSelected = isSearchSelected,
                                                    onClick = {
                                                        if (activeSelectionDock == null) {
                                                            onSelectDestination(Destination.Search)
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } // AnimatedVisibility

            pendingUpdate?.let { release ->
                val context = androidx.compose.ui.platform.LocalContext.current
                com.gorilla.gallery.ui.screens.settings.UpdateBottomSheet(
                    version = release.version,
                    downloadUrl = release.downloadUrl,
                    releaseNotes = release.releaseNotes,
                    expectedSizeBytes = release.sizeBytes,
                    onOpenFallbackUrl = { url ->
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                        )
                    },
                    onDismiss = {
                        dismissedUpdateVersion = release.version
                        pendingUpdate = null
                    },
                )
            }
            dockMorphOverlayState.value?.invoke()
        } // Box
    } // CompositionLocalProvider
} // MainShell


@Composable
private fun TimelineCirclePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = DesignTokens.TextPrimary,
    size: androidx.compose.ui.unit.Dp = 52.dp,
    iconSize: androidx.compose.ui.unit.Dp = 26.dp,
    isSelected: Boolean = false,
    surfaceAlphaOverride: Float? = null,
) {
    val haptic = rememberHaptic()
    GlassIconPill(
        icon = icon,
        contentDescription = contentDescription,
        onClick = { haptic(); onClick() },
        size = size,
        iconSize = iconSize,
        tint = tint,
        isSelected = isSelected,
        backdrop = LocalLiquidGlassContentBackdrop.current,
        surfaceAlphaOverride = surfaceAlphaOverride,
    )
}
