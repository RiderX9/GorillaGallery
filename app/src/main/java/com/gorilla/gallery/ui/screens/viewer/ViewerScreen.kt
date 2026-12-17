package com.gorilla.gallery.ui.screens.viewer

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.activity.ComponentActivity
import com.gorilla.gallery.data.repo.TrashPrep
import com.gorilla.gallery.ui.components.GlassAlertDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable
import me.saket.telephoto.zoomable.ZoomSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.Image
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import androidx.compose.ui.res.stringResource
import com.gorilla.gallery.R
import com.gorilla.gallery.GalleryApp
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.components.shareItems
import com.gorilla.gallery.ui.theme.CapsuleShape
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop
import com.gorilla.gallery.ui.theme.kernelSuGlassBackdrop
import com.gorilla.gallery.ui.theme.pressScale
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.os.SystemClock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Full-screen viewer overlay: a HorizontalPager with per-page pinch-zoom (1–5x),
 * double-tap 2x, single-tap UI toggle, drag-down-to-dismiss, swipe-up info, and a
 * reactive background driven by the current photo's palette.
 */
@Composable
fun ViewerScreen(
    app: AppViewModel,
    initialItems: List<MediaItem>,
    selectedUri: android.net.Uri,
    sourceBounds: Rect? = null,
    onClose: () -> Unit,
    onSwipeDismiss: () -> Unit,
    onItemRemoved: (MediaItem) -> Unit = { onClose() },
    onEdit: (MediaItem) -> Unit,
    onCurrentItemChanged: (MediaItem) -> Unit = {},
    isEditorOpen: Boolean = false,
    onDismissProgress: (Float) -> Unit = {},
    dismissRequested: Boolean = false,
    highQualityThumbnails: Boolean = false,
    animationDurationMs: Int = 250,
    zoomDurationMs: Int = 350,
    skipEnterAnimation: Boolean = false,
) {
    var items by remember(initialItems) { mutableStateOf(initialItems) }
    LaunchedEffect(items.isEmpty()) {
        if (items.isEmpty()) onClose()
    }
    if (items.isEmpty()) return
    val startIndex = remember(items) {
        items.indexOfFirst { it.uri == selectedUri }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, items.lastIndex)) { items.size }
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val screenHeightPx = with(density) {
        configuration.screenHeightDp.dp.toPx()
    }
    val screenWidthPx = with(density) {
        configuration.screenWidthDp.dp.toPx()
    }

    var uiVisible by remember { mutableStateOf(true) }
    var pageScale by remember { mutableFloatStateOf(1f) }
    val coroutineScope = rememberCoroutineScope()
    var dragY by remember { mutableFloatStateOf(0f) }
    var dragX by remember { mutableFloatStateOf(0f) }
    val dragReset = remember { Animatable(0f) }
    val dragXReset = remember { Animatable(0f) }
    val minimizeProgress = remember { Animatable(if (sourceBounds != null && !skipEnterAnimation) 1f else 0f) }
    var enableAdjacentPreload by remember { mutableStateOf(skipEnterAnimation || sourceBounds == null) }
    
    LaunchedEffect(Unit) {
        if (minimizeProgress.value > 0f) {
            minimizeProgress.animateTo(0f, tween(durationMillis = animationDurationMs, easing = FastOutSlowInEasing))
        }
        enableAdjacentPreload = true
    }
    
    val handoffProgress = remember { Animatable(0f) }
    var showInfo by remember { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    var showEditMetadata by remember { mutableStateOf(false) }
    var showWallpaperConfirm by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSecureConfirm by remember { mutableStateOf(false) }
    
    var inPip by remember { mutableStateOf(false) }
    val activity = LocalContext.current as? androidx.activity.ComponentActivity
    DisposableEffect(activity) {
        val listener = androidx.core.util.Consumer<androidx.core.app.PictureInPictureModeChangedInfo> { info ->
            inPip = info.isInPictureInPictureMode
        }
        activity?.addOnPictureInPictureModeChangedListener(listener)
        onDispose {
            activity?.removeOnPictureInPictureModeChangedListener(listener)
        }
    }

    val folders by app.deviceFolders.collectAsStateWithLifecycle()
    val favOverride = remember { mutableStateMapOf<Long, Boolean>() }
    var showDeleteConfirm by remember { mutableStateOf<MediaItem?>(null) }
    var showTrashDeleteConfirm by remember { mutableStateOf<MediaItem?>(null) }
    var showMoveOutConfirm by remember { mutableStateOf<MediaItem?>(null) }
    var activeTrashPrep by remember { mutableStateOf<TrashPrep?>(null) }
    var closeInProgress by remember { mutableStateOf(false) }
    var fullResDecodePaused by remember { mutableStateOf(false) }
    var activeVideoBackdrop by remember { mutableStateOf<com.kyant.backdrop.Backdrop?>(null) }
    val appColors = LocalAppColors.current

    var isEnteringEdit by remember { mutableStateOf(false) }
    var editorReturnSettle by remember { mutableStateOf(!isEditorOpen) }
    LaunchedEffect(isEditorOpen) {
        if (!isEditorOpen) {
            isEnteringEdit = false
            app.editorVideoFrame = null
            app.editorPhotoBitmap = null
            kotlinx.coroutines.delay(80)
            editorReturnSettle = true
        } else {
            editorReturnSettle = false
        }
    }

    fun dismissToGrid() {
        if (closeInProgress || isEnteringEdit) return
        closeInProgress = true
        coroutineScope.launch {
            dragReset.stop()
            if (!editorReturnSettle) {
                kotlinx.coroutines.delay(50)
            }
            val curUri = items.getOrNull(pagerState.currentPage)?.uri
            val fallback = if (curUri == selectedUri) sourceBounds else null
            val targetSource = (context.applicationContext as? com.gorilla.gallery.GalleryApp)?.itemBounds?.get(curUri) ?: fallback
            if (targetSource != null) {
                handoffProgress.snapTo(0f)
                minimizeProgress.animateTo(
                    1f,
                    tween(durationMillis = animationDurationMs, easing = FastOutSlowInEasing)
                )
            }
            onSwipeDismiss()
        }
    }

    val restoreLightBars = !LocalAppColors.current.isDark
    DisposableEffect(uiVisible, context, restoreLightBars) {
        val window = (context as? ComponentActivity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (window != null && controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            if (uiVisible) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            controller?.apply {
                isAppearanceLightStatusBars = restoreLightBars
                isAppearanceLightNavigationBars = restoreLightBars
                show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }



    val skipConfirmationsAndToasts = com.gorilla.gallery.ui.theme.LocalAppSettings.current.skipConfirmationsAndToasts
    val moveToTrashByDefaultForDelete = com.gorilla.gallery.ui.theme.LocalAppSettings.current.moveToTrashByDefaultForDelete

    val animateAndRemoveItem: (MediaItem) -> Unit = { item ->
        val idx = items.indexOfFirst { it.uri == item.uri }
        if (idx < 0 || items.size <= 1) {
            onItemRemoved(item)
        } else {
            val targetPage = if (idx < items.lastIndex) idx + 1 else idx - 1
            val finalIndex = if (idx < items.lastIndex) idx else idx - 1
            coroutineScope.launch {
                pagerState.animateScrollToPage(
                    page = targetPage,
                    animationSpec = tween(
                        durationMillis = animationDurationMs.coerceAtLeast(250),
                        easing = FastOutSlowInEasing
                    )
                )
                onItemRemoved(item)
                pagerState.scrollToPage(finalIndex)
            }
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val prep = activeTrashPrep
        if (prep != null) {
            coroutineScope.launch {
                if (result.resultCode == android.app.Activity.RESULT_OK) {
                    app.container.trashRepository.onTrashConfirmed(prep.mediaIds)
                    val msg = if (moveToTrashByDefaultForDelete) {
                        if (prep.mediaIds.size == 1) context.getString(R.string.toast_moved_to_trash_single)
                        else context.getString(R.string.toast_moved_to_trash_multi, prep.mediaIds.size)
                    } else {
                        if (prep.mediaIds.size == 1) context.getString(R.string.toast_deleted_permanently_single)
                        else context.getString(R.string.toast_deleted_permanently_multi, prep.mediaIds.size)
                    }
                    app.showSnackbar.tryEmit(msg)
                    val removedItem = items.firstOrNull { it.id in prep.mediaIds }
                    if (removedItem != null) animateAndRemoveItem(removedItem) else onClose()
                } else {
                    app.container.trashRepository.rollback(prep.trashIds)
                }
                activeTrashPrep = null
            }
        }
    }

    val handleDelete: () -> Unit = {
        val item = items.getOrNull(pagerState.currentPage.coerceIn(0, items.lastIndex))
        if (item != null) {
            if (item.trashId != null || item.secureId != null) {
                if (skipConfirmationsAndToasts) {
                    app.deleteInternalItem(item)
                    animateAndRemoveItem(item)
                } else {
                    showTrashDeleteConfirm = item
                }
            } else if (skipConfirmationsAndToasts) {
                app.moveToTrash(listOf(item)) { deleted ->
                    if (deleted) animateAndRemoveItem(item)
                }
            } else {
                showDeleteConfirm = item
            }
        }
    }

    BackHandler(enabled = !isEditorOpen) {
        if (showInfo) {
            showInfo = false
        } else if (showOptions) {
            showOptions = false
        } else if (showEditMetadata) {
            showEditMetadata = false
        } else if (showWallpaperConfirm) {
            showWallpaperConfirm = false
        } else if (showFolderPicker) {
            showFolderPicker = false
        } else if (showDeleteConfirm != null) {
            showDeleteConfirm = null
        } else if (showTrashDeleteConfirm != null) {
            showTrashDeleteConfirm = null
        } else if (showMoveOutConfirm != null) {
            showMoveOutConfirm = null
        } else {
            dismissToGrid()
        }
    }

    val safePage = pagerState.currentPage.coerceIn(0, items.lastIndex)
    val current = items[safePage]
    val currentUri = current.uri
    // Only fall back to sourceBounds if we're still looking at the initially clicked photo.
    // If they swiped to a new photo and it's off-screen (so itemBounds is missing), we want a centered crossfade (source=null).
    val fallbackBounds = if (currentUri == selectedUri) sourceBounds else null
    val initialBounds = remember(currentUri) {
        if (currentUri == selectedUri) {
            sourceBounds ?: (context.applicationContext as com.gorilla.gallery.GalleryApp).itemBounds[currentUri]
        } else {
            (context.applicationContext as com.gorilla.gallery.GalleryApp).itemBounds[currentUri]
        }
    }
    val liveBounds = (context.applicationContext as com.gorilla.gallery.GalleryApp).itemBounds[currentUri]
    val source = liveBounds ?: initialBounds ?: fallbackBounds
    LaunchedEffect(currentUri) {
        fullResDecodePaused = false
    }
    LaunchedEffect(selectedUri) {
        val targetIndex = items.indexOfFirst { it.uri == selectedUri }
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage) {
            pagerState.scrollToPage(targetIndex)
        }
    }
    LaunchedEffect(pagerState, items) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                items.getOrNull(page)?.let {
                    app.onPhotoFocused(it)
                    onCurrentItemChanged(it)
                }
                pageScale = 1f
            }
    }

    LaunchedEffect(current.isVideo, isEditorOpen, activity) {
        if ((!current.isVideo || isEditorOpen) && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && activity != null) {
            try {
                val params = android.app.PictureInPictureParams.Builder()
                    .setAutoEnterEnabled(false)
                    .build()
                activity.setPictureInPictureParams(params)
            } catch (e: Exception) {}
        }
    }

    val dragProgressState = remember(screenHeightPx) {
        derivedStateOf { (abs(dragY) / (screenHeightPx * 0.48f)).coerceIn(0f, 1f) }
    }
    val dragProgress by dragProgressState
    val dismissProgressState = remember(screenHeightPx) {
        derivedStateOf { maxOf(dragProgressState.value, handoffProgress.value, minimizeProgress.value) }
    }
    val dismissProgress by dismissProgressState

    // Report drag progress up so the host's opaque backdrop fades in step, letting the grid show
    // through the swipe-down instead of the photo dragging over black.
    LaunchedEffect(Unit) {
        snapshotFlow { dismissProgressState.value }.collect { onDismissProgress(it) }
    }

    val viewerBackdrop = if (isEditorOpen || isEnteringEdit) Color.Black else Color.Black.copy(alpha = 0.82f)
    val viewerShade = if (appColors.isDark) {
        Color.Black.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }
    val isCurrentGif = current.mimeType.equals("image/gif", ignoreCase = true) ||
        current.displayName.endsWith(".gif", ignoreCase = true)
    var activeGifBackdrop by remember { mutableStateOf<com.kyant.backdrop.Backdrop?>(null) }
    val activeGifFrameTick = remember { mutableIntStateOf(0) }
    LaunchedEffect(isCurrentGif) {
        if (!isCurrentGif) activeGifBackdrop = null
    }
    LaunchedEffect(current.isVideo) {
        if (!current.isVideo) activeVideoBackdrop = null
    }
    val viewerContentBackdrop = rememberLayerBackdrop {
        if (isCurrentGif) {
            @Suppress("UNUSED_VARIABLE")
            val tick = activeGifFrameTick.intValue
        }
        drawContent()
    }

    CompositionLocalProvider(LocalLiquidGlassContentBackdrop provides viewerContentBackdrop) {
    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - dismissProgressState.value }
                .background(viewerBackdrop)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - dismissProgressState.value }
                .background(viewerShade)
        )

        var currentSvgSize by remember(current.id) {
            mutableStateOf(
                if (current.isSvg) {
                    app.container.thumbnailRepository.svgDimensionsCache[current.id]?.let {
                        IntSize(it.width, it.height)
                    } ?: app.container.thumbnailRepository.getSvgDimensions(current.id, current.uri)?.let {
                        IntSize(it.width, it.height)
                    }
                } else null
            )
        }

        val triggerEdit: (MediaItem) -> Unit = { targetItem ->
            if (!isEnteringEdit) {
                isEnteringEdit = true
                if (targetItem.isVideo) {
                    try {
                        app.editorVideoFrame = app.videoTextureViews[targetItem.id]?.bitmap
                    } catch (_: Exception) {}
                } else {
                    try {
                        val memCache = app.container.imageLoader.memoryCache
                        val cached = memCache?.get(coil.memory.MemoryCache.Key("${targetItem.uri}_${targetItem.dateModifiedSec}_${app.refreshTrigger}"))?.bitmap
                            ?: memCache?.keys?.firstOrNull { it.key.startsWith(targetItem.uri.toString()) }?.let { memCache[it]?.bitmap }
                            ?: app.container.thumbnailRepository.getAnyCached(targetItem.id, targetItem.dateModifiedSec, false)
                            ?: (context.applicationContext as? com.gorilla.gallery.GalleryApp)?.itemThumbnails?.get(targetItem.uri)
                        app.editorPhotoBitmap = cached
                    } catch (_: Exception) {}
                }
                coroutineScope.launch {
                    kotlinx.coroutines.delay(140)
                    onEdit(targetItem)
                }
            }
        }
        LaunchedEffect(current.id) {
            if (current.isSvg && (current.displayWidth == 0 || current.displayHeight == 0) && currentSvgSize == null) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val size = app.container.thumbnailRepository.getSvgDimensions(current.id, current.uri)
                    if (size != null) {
                        currentSvgSize = IntSize(size.width, size.height)
                    }
                }
            }
        }

        val curW = currentSvgSize?.width ?: current.displayWidth
        val curH = currentSvgSize?.height ?: current.displayHeight
        val mediaAspect = if (curW > 0 && curH > 0) {
            curW.toFloat() / curH.toFloat()
        } else {
            screenWidthPx / screenHeightPx
        }
        val screenAspect = screenWidthPx / screenHeightPx
        val fittedWidth: Float
        val fittedHeight: Float
        if (mediaAspect > screenAspect) {
            fittedWidth = screenWidthPx
            fittedHeight = screenWidthPx / mediaAspect
        } else {
            fittedHeight = screenHeightPx
            fittedWidth = screenHeightPx * mediaAspect
        }
        val fittedCenterX = screenWidthPx / 2f
        val fittedCenterY = screenHeightPx / 2f
        val targetCenterX = source?.center?.x ?: fittedCenterX
        val targetCenterY = source?.center?.y ?: screenHeightPx
        val targetTranslationX = targetCenterX - fittedCenterX
        val targetTranslationY = targetCenterY - fittedCenterY
        val fittedWidthDp = with(density) { fittedWidth.toDp() }
        val fittedHeightDp = with(density) { fittedHeight.toDp() }
        val returnProgress = minimizeProgress.value.coerceIn(0f, 1f)
        val dragScale = 1f - dragProgress * 0.11f
        val settledScale = dragScale + (1f - dragScale) * returnProgress
        val dragTranslationX = dragX
        val settledTranslationX = (dragTranslationX * (1f - returnProgress)) + (targetTranslationX * maxOf(handoffProgress.value, returnProgress))
        val dragTranslationY = dragY
        val settledTranslationY = (dragTranslationY * (1f - returnProgress)) + (targetTranslationY * returnProgress)
        val cornerProgress = maxOf(handoffProgress.value, minimizeProgress.value).coerceIn(0f, 1f)
        val cornerRadiusDp = 0f
        val targetWidthPx = source?.width ?: fittedWidth
        val targetHeightPx = source?.height ?: fittedHeight
        val targetScale = if (fittedWidth > 0f && fittedHeight > 0f) {
            maxOf(targetWidthPx / fittedWidth, targetHeightPx / fittedHeight)
        } else 1f
        val currentScale = (1f + (targetScale - 1f) * returnProgress) * settledScale
        val screenClipW = (fittedWidth + (targetWidthPx - fittedWidth) * returnProgress) * settledScale
        val screenClipH = (fittedHeight + (targetHeightPx - fittedHeight) * returnProgress) * settledScale
        val clipLocalW = if (currentScale > 0.0001f) {
            (screenClipW / currentScale).coerceIn(0f, fittedWidth)
        } else fittedWidth
        val clipLocalH = if (currentScale > 0.0001f) {
            (screenClipH / currentScale).coerceIn(0f, fittedHeight)
        } else fittedHeight
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (dismissProgress < 0.02f) {
                        Modifier.layerBackdrop(viewerContentBackdrop)
                    } else {
                        Modifier
                    }
                )
                .pointerInput(pageScale <= 1.01f && !isEditorOpen) {
                    if (pageScale <= 1.01f && !isEditorOpen) {
                        awaitPointerEventScope {
                            while (true) {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                var isVerticalDrag = false
                                var accumulatedDrag = 0f
                                var lastDragTimeMs = down.uptimeMillis
                                var lastDragDelta = 0f
                                var dragYAccumulator = 0f
                                var dragXAccumulator = 0f
                                var swipeDownOccurred = false
                                var infoTriggeredInThisGesture = false
                                var pointerId = down.id
                                
                                val touchSlop = 4f

                                do {
                                    val event = awaitPointerEvent(pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)

                                    if (event.changes.count { it.pressed } >= 2) {
                                        dragY = 0f
                                        dragX = 0f
                                        fullResDecodePaused = false
                                        dragYAccumulator = 0f
                                        dragXAccumulator = 0f
                                        isVerticalDrag = false
                                        break
                                    }

                                    val dragEvent = event.changes.firstOrNull { it.id == pointerId }
                                    if (dragEvent == null) break

                                    if (!isVerticalDrag) {
                                        val dx = dragEvent.position.x - down.position.x
                                        val dy = dragEvent.position.y - down.position.y
                                        if (kotlin.math.abs(dy) > touchSlop && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 0.5f) {
                                            isVerticalDrag = true
                                            if (dy > 0f) {
                                                fullResDecodePaused = true
                                            }
                                            dragEvent.consume()
                                            coroutineScope.launch {
                                                dragReset.stop()
                                                dragXReset.stop()
                                                handoffProgress.snapTo(0f)
                                                minimizeProgress.snapTo(0f)
                                            }
                                        } else if (kotlin.math.abs(dx) > touchSlop * 2f && kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                                            break
                                        }
                                    }

                                    if (isVerticalDrag) {
                                        val deltaY = dragEvent.position.y - dragEvent.previousPosition.y
                                        val deltaX = dragEvent.position.x - dragEvent.previousPosition.x
                                        dragEvent.consume()
                                        accumulatedDrag += deltaY
                                        val elapsedMs = (dragEvent.uptimeMillis - lastDragTimeMs).coerceAtLeast(1L)
                                        val velocityY = if (lastDragTimeMs == down.uptimeMillis) 0f else deltaY / elapsedMs * 1000f
                                        lastDragTimeMs = dragEvent.uptimeMillis
                                        lastDragDelta = velocityY

                                        if (!infoTriggeredInThisGesture && (swipeDownOccurred || accumulatedDrag > 0f || dragYAccumulator > 0f)) {
                                            swipeDownOccurred = true
                                            val maxDragX = screenWidthPx * 0.80f
                                            val maxDragY = screenHeightPx * 0.80f
                                            dragYAccumulator = (dragYAccumulator + deltaY).coerceIn(-maxDragY, maxDragY)
                                            dragXAccumulator = (dragXAccumulator + deltaX).coerceIn(-maxDragX, maxDragX)
                                            dragY = dragYAccumulator
                                            dragX = dragXAccumulator
                                            fullResDecodePaused = dragYAccumulator > 0f
                                        } else {
                                            if (!swipeDownOccurred && accumulatedDrag < -100f && !showInfo) {
                                                showInfo = true
                                                infoTriggeredInThisGesture = true
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })

                                if (isVerticalDrag) {
                                    val shouldDismiss = dragYAccumulator > screenHeightPx * 0.10f || lastDragDelta > 760f
                                    if (shouldDismiss) {
                                        dismissToGrid()
                                    } else {
                                        coroutineScope.launch {
                                            dragReset.snapTo(dragY)
                                            dragXReset.snapTo(dragX)
                                            launch {
                                                dragXReset.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 520f)) {
                                                    dragX = value
                                                }
                                            }
                                            dragReset.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 520f)) {
                                                dragY = value
                                            }
                                            fullResDecodePaused = false
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            HorizontalPager(
                state = pagerState,
                key = { page -> items.getOrNull(page)?.uri ?: page },
                beyondViewportPageCount = if (enableAdjacentPreload) 1 else 0,
                pageSpacing = 16.dp,
                userScrollEnabled = pageScale <= 1.01f && !isEditorOpen && enableAdjacentPreload,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val item = items.getOrNull(page) ?: return@HorizontalPager
                val itemSvgDim = if (item.isSvg) {
                    app.container.thumbnailRepository.svgDimensionsCache[item.id]
                        ?: app.container.thumbnailRepository.getSvgDimensions(item.id, item.uri)
                } else null
                val pageTrueWidth = itemSvgDim?.width ?: item.displayWidth
                val pageTrueHeight = itemSvgDim?.height ?: item.displayHeight
                val pageMediaAspect = if (pageTrueWidth > 0 && pageTrueHeight > 0) {
                    pageTrueWidth.toFloat() / pageTrueHeight.toFloat()
                } else {
                    screenWidthPx / screenHeightPx
                }
                val pageFittedWidth: Float
                val pageFittedHeight: Float
                if (pageMediaAspect > screenAspect) {
                    pageFittedWidth = screenWidthPx
                    pageFittedHeight = screenWidthPx / pageMediaAspect
                } else {
                    pageFittedHeight = screenHeightPx
                    pageFittedWidth = screenHeightPx * pageMediaAspect
                }
                val pageFittedWidthDp = with(density) { pageFittedWidth.toDp() }
                val pageFittedHeightDp = with(density) { pageFittedHeight.toDp() }

                ZoomablePage(
                    item = item,
                    isActivelyDismissing = closeInProgress || kotlin.math.abs(dragY) > 5f || handoffProgress.value > 0f,
                    fittedWidth = pageFittedWidthDp,
                    fittedHeight = pageFittedHeightDp,
                    uiVisible = uiVisible && !showInfo && !showOptions && (!isEditorOpen && editorReturnSettle) && !isEnteringEdit && dismissProgress < 0.02f,
                    isCurrent = page == pagerState.currentPage,
                    isFavorite = favOverride[item.id] ?: item.isFavorite,
                    onFavorite = { app.toggleFavorite(item); favOverride[item.id] = !(favOverride[item.id] ?: item.isFavorite) },
                    onShare = { shareItems(context, listOf(item)) },
                    onDelete = handleDelete,
                    onInfo = { showInfo = true },
                    onMenu = { showOptions = true },
                    onEdit = { triggerEdit(item) },
                    onTap = { uiVisible = !uiVisible },
                    onHide = { dismissToGrid() },
                    onScaleChange = { if (page == pagerState.currentPage) pageScale = it },
                    isEditorOpen = isEditorOpen,
                    dismissRequested = dismissRequested,
                    refreshTrigger = app.refreshTrigger,
                    pauseFullResDecode = page == pagerState.currentPage && fullResDecodePaused,
                    highQualityThumbnails = highQualityThumbnails,
                    animationDurationMs = animationDurationMs,
                    zoomDurationMs = zoomDurationMs,
                    skipEnterAnimation = skipEnterAnimation,
                    onProvideBackdrop = { backdrop ->
                        if (page == pagerState.currentPage) activeVideoBackdrop = backdrop
                    },
                    onProvideGifBackdrop = { backdrop ->
                        if (page == pagerState.currentPage) activeGifBackdrop = backdrop
                    },
                    onGifFramePublished = {
                        if (page == pagerState.currentPage) activeGifFrameTick.intValue++
                    },
                    onVideoTextureUpdate = { view -> 
                        if (view != null) app.videoTextureViews[item.id] = view 
                        else app.videoTextureViews.remove(item.id) 
                    },
                    onVideoFirstFrameRendered = { app.isViewerVideoReady = true },
                    dismissTransform = if (page == pagerState.currentPage) {
                        ViewerDismissTransform(
                            scale = currentScale,
                            translationX = settledTranslationX,
                            translationY = settledTranslationY,
                            clipLocalWidth = clipLocalW,
                            clipLocalHeight = clipLocalH,
                            cornerRadius = cornerRadiusDp.dp,
                            clip = dismissProgress > 0f && source != null,
                            alpha = 1f,
                            crop = dismissProgress > 0.001f,
                        )
                    } else {
                        ViewerDismissTransform.None
                    },
                )
            }
        }

        // Top glass bar.
        AnimatedVisibility(
            visible = !inPip && uiVisible && !closeInProgress && (!isEditorOpen && editorReturnSettle) && !isEnteringEdit && dismissProgress < 0.02f && (!current.isVideo || !isLandscape || current.trashId != null || current.secureId != null),
            enter = slideInVertically(animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)) { -it } + fadeIn(animationSpec = tween(durationMillis = 200, easing = LinearEasing)),
            exit = slideOutVertically(animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)) { -it } + fadeOut(animationSpec = tween(durationMillis = 140, easing = LinearEasing)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            TopBar(item = current, onClose = { dismissToGrid() }, onMenu = { showOptions = true }, onInfo = { showInfo = true })
        }

        // Bottom glass bar.
        AnimatedVisibility(
            visible = !inPip && uiVisible && !closeInProgress && (!isEditorOpen && editorReturnSettle) && !isEnteringEdit && !showOptions && !showInfo && dismissProgress < 0.02f && (!current.isVideo || current.trashId != null || current.secureId != null),
            enter = slideInVertically(animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)) { it } + fadeIn(animationSpec = tween(durationMillis = 200, easing = LinearEasing)),
            exit = slideOutVertically(animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)) { it } + fadeOut(animationSpec = tween(durationMillis = 140, easing = LinearEasing)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(12.dp),
        ) {
            if (current.trashId != null || current.secureId != null) {
                InternalFolderBottomBar(
                    isImage = !current.isVideo,
                    restoreLabel = if (current.trashId != null) stringResource(R.string.action_restore) else stringResource(R.string.action_move_out),
                    onRestore = {
                        if (current.trashId != null) {
                            app.restoreFromTrash(current.trashId)
                            onClose()
                        } else {
                            if (skipConfirmationsAndToasts) {
                                app.moveOutOfSecure(current)
                                onClose()
                            } else {
                                showMoveOutConfirm = current
                            }
                        }
                    },
                    onDelete = {
                        if (skipConfirmationsAndToasts) {
                            app.deleteInternalItem(current)
                            animateAndRemoveItem(current)
                        } else {
                            showTrashDeleteConfirm = current
                        }
                    },
                    onEdit = { triggerEdit(current) },
                    onShare = { shareItems(context, listOf(current)) },
                    onInfo = { showInfo = true },
                )
            } else {
                BottomBar(
                    isFavorite = favOverride[current.id] ?: current.isFavorite,
                    isImage = !current.isVideo,
                    onFavorite = { app.toggleFavorite(current); favOverride[current.id] = !(favOverride[current.id] ?: current.isFavorite) },
                    onEdit = { triggerEdit(current) },
                    onShare = { shareItems(context, listOf(current)) },
                    onDelete = handleDelete,
                    onInfo = { showInfo = true },
                )
            }
        }
    }

    val dialogBackdrop = when {
        current.isVideo -> activeVideoBackdrop
        isCurrentGif -> activeGifBackdrop
        else -> null
    }
    CompositionLocalProvider(LocalLiquidGlassContentBackdrop provides (dialogBackdrop ?: LocalLiquidGlassContentBackdrop.current)) {
    if (showInfo) {
        PhotoInfoSheet(
            app = app,
            item = current,
            onDismiss = { showInfo = false },
            onEditMetadata = { showInfo = false; showEditMetadata = true }
        )
    }

    showDeleteConfirm?.let { item ->
        GlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = null },
            title = stringResource(R.string.dialog_delete_title_single),
            text = if (moveToTrashByDefaultForDelete) stringResource(R.string.dialog_delete_trash_prompt) else stringResource(R.string.dialog_delete_permanent_prompt),
            confirmLabel = stringResource(R.string.dialog_delete_confirm),
            onConfirm = {
                val itemToTrash = showDeleteConfirm
                showDeleteConfirm = null
                if (itemToTrash != null) {
                    app.moveToTrash(listOf(itemToTrash)) { deleted ->
                        if (deleted) animateAndRemoveItem(itemToTrash)
                    }
                }
            },
            dismissLabel = stringResource(R.string.dialog_cancel),
            onDismiss = { showDeleteConfirm = null }
        )
    }

    showMoveOutConfirm?.let { item ->
        GlassAlertDialog(
            onDismissRequest = { showMoveOutConfirm = null },
            title = stringResource(R.string.dialog_unsecure_title),
            text = stringResource(R.string.dialog_unsecure_prompt_single),
            confirmLabel = stringResource(R.string.action_move_out),
            onConfirm = {
                app.moveOutOfSecure(item)
                showMoveOutConfirm = null
                onClose()
            },
            dismissLabel = stringResource(R.string.dialog_cancel),
            onDismiss = { showMoveOutConfirm = null }
        )
    }

    showTrashDeleteConfirm?.let { item ->
        GlassAlertDialog(
            onDismissRequest = { showTrashDeleteConfirm = null },
            title = stringResource(R.string.dialog_delete_title_single),
            text = if (item.secureId != null) stringResource(R.string.dialog_secure_delete_single) else stringResource(R.string.dialog_delete_permanent_prompt),
            confirmLabel = stringResource(R.string.dialog_delete_confirm),
            onConfirm = {
                app.deleteInternalItem(item)
                showTrashDeleteConfirm = null
                animateAndRemoveItem(item)
            },
            dismissLabel = stringResource(R.string.dialog_cancel),
            onDismiss = { showTrashDeleteConfirm = null }
        )
    }

    if (showOptions) {
        ViewerOptionsSheet(
                item = current,
                onSecure = {
                    showOptions = false
                    if (current.isSecured) {
                        if (skipConfirmationsAndToasts) {
                            app.moveOutOfSecure(current)
                            onClose()
                        } else {
                            showMoveOutConfirm = current
                        }
                    } else {
                        if (skipConfirmationsAndToasts) {
                            app.moveToSecure(listOf(current))
                            onClose()
                        } else {
                            showSecureConfirm = true
                        }
                    }
                },
                onInfo = { showOptions = false; showInfo = true },
                onEditMetadata = { showOptions = false; showEditMetadata = true },
                onCopy = { showOptions = false; app.copyToClipboard(current) },
                onMove = { showOptions = false; showFolderPicker = true },
                onWallpaper = { showOptions = false; showWallpaperConfirm = true },
                onDismiss = { showOptions = false },
            )
    }

    if (showEditMetadata) {
        EditMetadataDialog(
            currentBaseName = current.displayName.substringBeforeLast('.'),
            currentDateMs = current.dateTakenMs,
            currentLocationName = null,
            onConfirm = { newName, newDateMs, newLat, newLng -> 
                showEditMetadata = false
                val changedDate = if (newDateMs != current.dateTakenMs) newDateMs else null
                android.util.Log.d("GorillaGallery", "UI onConfirm: newName=$newName newDateMs=$newDateMs newLat=$newLat newLng=$newLng")
                app.editMetadata(current, newName, changedDate, newLat, newLng) {
                    val updated = current.copy(
                        displayName = newName,
                        dateTakenMs = newDateMs ?: current.dateTakenMs,
                        dateModifiedSec = if (newDateMs != null) newDateMs / 1000 else current.dateModifiedSec,
                    )
                    items = items.toMutableList().apply {
                        val index = indexOfFirst { it.id == updated.id }
                        if (index >= 0) this[index] = updated
                    }
                }
            },
            onDismiss = { showEditMetadata = false },
            isVideo = current.isVideo,
        )
    }

    if (showSecureConfirm) {
        GlassAlertDialog(
            surfaceAlpha = 0.92f,
            enableLens = false,
            onDismissRequest = { showSecureConfirm = false },
            title = stringResource(R.string.dialog_secure_title),
            text = stringResource(R.string.dialog_secure_prompt_single),
            confirmLabel = stringResource(R.string.dialog_secure_confirm),
            onConfirm = {
                showSecureConfirm = false
                app.moveToSecure(listOf(current))
                onClose()
            },
            dismissLabel = stringResource(R.string.dialog_cancel),
            onDismiss = { showSecureConfirm = false },
        )
    }

    if (showWallpaperConfirm) {
        WallpaperConfirmDialog(
            onConfirm = { showWallpaperConfirm = false; app.setAsWallpaper(current) },
            onDismiss = { showWallpaperConfirm = false },
            isVideo = current.isVideo,
        )
    }

    if (showFolderPicker) {
        FolderPickerDialog(
            folders = folders,
            onPick = { path -> showFolderPicker = false; app.moveToAlbum(current, path) },
            onDismiss = { showFolderPicker = false },
            isVideo = current.isVideo,
        )
    }
    }
    }
}

/** Format the media's DateTaken as (day-of-week, "HH:mm"); null day + "Unknown date" if absent. */
internal fun viewerDateLabels(dateTakenMs: Long): Pair<String?, String> {
    if (dateTakenMs <= 0L) return null to "Unknown date"
    val zdt = Instant.ofEpochMilli(dateTakenMs).atZone(ZoneId.systemDefault())
    val day = zdt.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()))
    val time = zdt.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
    return day to time
}

/** Maximum pinch-zoom factor in the viewer. */
private const val MAX_VIEWER_ZOOM = 8f

/**
 * Longest-edge pixel cap for the viewer's full-image decode. 4096 stays within the common GPU
 * texture limit for hardware bitmaps while giving pinch-zoom real detail to resolve.
 */
private val VIEWER_DECODE_CAP = coil.size.Size(4096, 4096)

/**
 * Longest-edge cap for the instant low-res preview shown while the full image decodes. Small enough
 * to decode (heavily subsampled) in tens of milliseconds, eliminating the black flash on big shots.
 */
private const val VIEWER_PREVIEW_SIZE_PX = 640

/** Photos above this size animate dismiss with the preview bitmap to avoid large texture jank. */
private const val HIGH_RES_DISMISS_PIXEL_THRESHOLD = 24_000_000L

/** Minimum release speed (px/s) for a one-finger pan to coast; below this we just stop. */
private const val MIN_FLING_VELOCITY = 80f

private data class PanBounds(val x: Float, val y: Float)

private data class ViewerDismissTransform(
    val scale: Float,
    val translationX: Float,
    val translationY: Float,
    val clipLocalWidth: Float,
    val clipLocalHeight: Float,
    val cornerRadius: Dp = 0.dp,
    val clip: Boolean,
    val alpha: Float,
    val crop: Boolean,
) {
    companion object {
        val None = ViewerDismissTransform(
            scale = 1f,
            translationX = 0f,
            translationY = 0f,
            clipLocalWidth = Float.POSITIVE_INFINITY,
            clipLocalHeight = Float.POSITIVE_INFINITY,
            cornerRadius = 0.dp,
            clip = false,
            alpha = 1f,
            crop = false,
        )
    }
}

private class RectangularWindowClipShape(
    private val clipWidth: Float,
    private val clipHeight: Float,
    private val cornerRadius: Dp = 0.dp
) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density
    ): androidx.compose.ui.graphics.Outline {
        val cw = clipWidth.coerceIn(0f, size.width)
        val ch = clipHeight.coerceIn(0f, size.height)
        val left = (size.width - cw) / 2f
        val top = (size.height - ch) / 2f
        val cornerPx = with(density) { cornerRadius.toPx() }
        return if (cornerPx > 0f) {
            androidx.compose.ui.graphics.Outline.Rounded(
                androidx.compose.ui.geometry.RoundRect(
                    left = left,
                    top = top,
                    right = left + cw,
                    bottom = top + ch,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerPx)
                )
            )
        } else {
            androidx.compose.ui.graphics.Outline.Rectangle(
                androidx.compose.ui.geometry.Rect(left, top, left + cw, top + ch)
            )
        }
    }
}

private fun MediaItem.panBounds(containerSize: IntSize, scale: Float): PanBounds {
    if (scale <= 1f || containerSize.width <= 0 || containerSize.height <= 0) return PanBounds(0f, 0f)

    val containerWidth = containerSize.width.toFloat()
    val containerHeight = containerSize.height.toFloat()
    val bitmapWidth = displayWidth.toFloat()
    val bitmapHeight = displayHeight.toFloat()
    val bitmapRatio = if (bitmapHeight > 0f) bitmapWidth / bitmapHeight else 1f
    val containerRatio = containerWidth / containerHeight

    val imageWidth: Float
    val imageHeight: Float
    if (bitmapRatio > containerRatio) {
        imageWidth = containerWidth
        imageHeight = if (bitmapRatio > 0f) containerWidth / bitmapRatio else containerHeight
    } else {
        imageHeight = containerHeight
        imageWidth = containerHeight * bitmapRatio
    }

    return PanBounds(
        x = ((imageWidth * scale) - containerWidth).coerceAtLeast(0f) / 2f,
        y = ((imageHeight * scale) - containerHeight).coerceAtLeast(0f) / 2f,
    )
}

// Both photos AND videos store their UNROTATED pixel dimensions in MediaStore alongside an
// ORIENTATION quarter-turn. A portrait phone video is stored as e.g. 1920x1080 with ORIENTATION=90,
// so we must swap width/height here or the viewer builds a landscape-shaped box and letterboxes the
// (correctly-rotated) video inside it. When ORIENTATION is 0 the stored dimensions are already
// upright and no swap happens.
private val MediaItem.displayWidth: Int
    get() = if (orientation.normalizedQuarterTurn()) height else width

private val MediaItem.displayHeight: Int
    get() = if (orientation.normalizedQuarterTurn()) width else height

private val MediaItem.isHighResolutionPhoto: Boolean
    get() = !isVideo && width.toLong() * height.toLong() >= HIGH_RES_DISMISS_PIXEL_THRESHOLD

private fun Int.normalizedQuarterTurn(): Boolean {
    val normalized = ((this % 360) + 360) % 360
    return normalized == 90 || normalized == 270
}

@OptIn(me.saket.telephoto.ExperimentalTelephotoApi::class)
@Composable
private fun ZoomablePage(
    item: MediaItem,
    uiVisible: Boolean,
    isCurrent: Boolean,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
    onMenu: () -> Unit,
    onEdit: () -> Unit,
    onTap: () -> Unit,
    onHide: () -> Unit,
    onScaleChange: (Float) -> Unit,
    isEditorOpen: Boolean,
    dismissRequested: Boolean,
    refreshTrigger: Int = 0,
    pauseFullResDecode: Boolean = false,
    highQualityThumbnails: Boolean = false,
    animationDurationMs: Int = 250,
    zoomDurationMs: Int = 350,
    skipEnterAnimation: Boolean = false,
    onProvideBackdrop: (com.kyant.backdrop.Backdrop) -> Unit = {},
    onProvideGifBackdrop: (com.kyant.backdrop.Backdrop?) -> Unit = {},
    onGifFramePublished: () -> Unit = {},
    onVideoSize: (Int, Int) -> Unit = { _, _ -> },
    onVideoTextureUpdate: (android.view.TextureView?) -> Unit = {},
    onVideoFirstFrameRendered: () -> Unit = {},
    fittedWidth: Dp = Dp.Unspecified,
    fittedHeight: Dp = Dp.Unspecified,
    isActivelyDismissing: Boolean = false,
    dismissTransform: ViewerDismissTransform = ViewerDismissTransform.None
) {
    val context = LocalContext.current
    val galleryApp = context.applicationContext as GalleryApp

    var fullResLoaded by remember(item.id, item.uri, item.dateModifiedSec, refreshTrigger) {
        mutableStateOf(false)
    }
    var previewBitmap by remember(item.id, item.uri, item.dateModifiedSec, refreshTrigger, highQualityThumbnails) {
        mutableStateOf(
            galleryApp.container.thumbnailRepository.getAnyCached(
                mediaId = item.id,
                cacheVersion = item.dateModifiedSec,
            )
        )
    }
    LaunchedEffect(item.id, item.uri, item.dateModifiedSec, refreshTrigger, highQualityThumbnails) {
        if (previewBitmap == null) {
            previewBitmap = galleryApp.container.thumbnailRepository.load(
                uri = item.uri,
                mediaId = item.id,
                sizePx = VIEWER_PREVIEW_SIZE_PX,
                cacheVersion = item.dateModifiedSec,
            )
        }
    }
    val zoomableState = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 8f)).apply { contentScale = ContentScale.None }
    val scope = rememberCoroutineScope()
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    var svgSize by remember(item.id) {
        mutableStateOf(
            if (item.isSvg) {
                galleryApp.container.thumbnailRepository.svgDimensionsCache[item.id]?.let {
                    IntSize(it.width, it.height)
                } ?: galleryApp.container.thumbnailRepository.getSvgDimensions(item.id, item.uri)?.let {
                    IntSize(it.width, it.height)
                }
            } else null
        )
    }
    LaunchedEffect(item.id) {
        if (item.isSvg && (item.displayWidth == 0 || item.displayHeight == 0) && svgSize == null) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val size = galleryApp.container.thumbnailRepository.getSvgDimensions(item.id, item.uri)
                if (size != null) {
                    svgSize = IntSize(size.width, size.height)
                }
            }
        }
    }
    var videoSize by remember(item.id) { mutableStateOf<IntSize?>(null) }
    var gifSize by remember(item.id) { mutableStateOf<IntSize?>(null) }
    val effectiveWidth = (svgSize?.width ?: item.displayWidth).takeIf { it > 0 } ?: (videoSize?.width ?: gifSize?.width ?: 0)
    val effectiveHeight = (svgSize?.height ?: item.displayHeight).takeIf { it > 0 } ?: (videoSize?.height ?: gifSize?.height ?: 0)

    LaunchedEffect(effectiveWidth, effectiveHeight) {
        if (effectiveWidth > 0 && effectiveHeight > 0) {
            zoomableState.setContentLocation(
                me.saket.telephoto.zoomable.ZoomableContentLocation.scaledToFitAndCenterAligned(
                    androidx.compose.ui.geometry.Size(effectiveWidth.toFloat(), effectiveHeight.toFloat())
                )
            )
        }
    }
    
    
    LaunchedEffect(zoomableState.zoomFraction) {
        val zoom = zoomableState.zoomFraction
        if (zoom != null) {
            onScaleChange(1f + zoom)
        } else {
            onScaleChange(1f)
        }
    }
    
    val dismissingMedia = dismissTransform.crop || dismissTransform.clip
    val previewOnlyDismiss = dismissingMedia && item.isHighResolutionPhoto && previewBitmap != null && !highQualityThumbnails

    val zoomAnimSpec = remember(zoomDurationMs) {
        tween<Float>(durationMillis = zoomDurationMs, easing = FastOutSlowInEasing)
    }

    val isZoomedIn by remember { androidx.compose.runtime.derivedStateOf { (zoomableState.zoomFraction ?: 0f) > 0.01f } }
    BackHandler(enabled = !isEditorOpen && isCurrent && isZoomedIn) {
        scope.launch {
            zoomableState.resetZoom(animationSpec = zoomAnimSpec)
        }
    }

    val zoomModifier = Modifier.zoomable(
        state = zoomableState,
        onClick = { onTap() },
        onDoubleClick = { state, centroid ->
            val currentlyZoomed = (state.zoomFraction ?: 0f) > 0.01f
            if (currentlyZoomed) {
                state.resetZoom(animationSpec = zoomAnimSpec)
            } else {
                state.zoomTo(
                    zoomFactor = 2.5f,
                    centroid = centroid,
                    animationSpec = zoomAnimSpec
                )
            }
        }
    )

    val mediaLayerModifier = if (fittedWidth != Dp.Unspecified && fittedHeight != Dp.Unspecified) {
        Modifier
            .size(fittedWidth, fittedHeight)
            .graphicsLayer {
                scaleX = dismissTransform.scale
                scaleY = dismissTransform.scale
                translationX = dismissTransform.translationX
                translationY = dismissTransform.translationY
                transformOrigin = TransformOrigin.Center
                alpha = dismissTransform.alpha
                if (dismissTransform.clip) {
                    clip = true
                    shape = RectangularWindowClipShape(
                        clipWidth = dismissTransform.clipLocalWidth,
                        clipHeight = dismissTransform.clipLocalHeight,
                        cornerRadius = dismissTransform.cornerRadius
                    )
                } else {
                    clip = false
                }
            }
    } else {
        Modifier.fillMaxSize()
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it },
        contentAlignment = Alignment.Center,
    ) {
        if (item.isVideo) {
            VideoSurface(
                item = item,
                onClose = onHide,
                onMenu = onMenu,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
                onShare = onShare,
                onDelete = onDelete,
                onInfo = onInfo,
                onEdit = onEdit,
                controlsVisible = uiVisible && isCurrent,
                onToggleControls = onTap,
                onHideControls = onHide,
                isActive = isCurrent && !isEditorOpen,
                dismissRequested = dismissRequested,
                cropToFill = dismissTransform.crop,
                isDismissingMedia = isActivelyDismissing,
                previewBitmap = previewBitmap,
                skipEnterAnimation = skipEnterAnimation,
                highQualityThumbnails = highQualityThumbnails,
                onProvideBackdrop = onProvideBackdrop,
                onVideoSize = { w, h ->
                    videoSize = IntSize(w, h)
                    onVideoSize(w, h)
                },
                modifier = Modifier.fillMaxSize(),
                videoModifier = mediaLayerModifier,
                onVideoTextureUpdate = onVideoTextureUpdate,
                zoomModifier = if (!isEditorOpen && !dismissingMedia) zoomModifier else Modifier,
                refreshTrigger = refreshTrigger,
                onFirstFrameRendered = onVideoFirstFrameRendered
            )
        } else {
            val isGif = item.mimeType.equals("image/gif", ignoreCase = true) ||
                item.displayName.endsWith(".gif", ignoreCase = true)
            var gifHasFrame by remember(item.id, item.uri, refreshTrigger) { mutableStateOf(false) }
            var gifContainerCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { gifContainerCoords = it },
                contentAlignment = Alignment.Center,
            ) {
                val zoomableImageState = me.saket.telephoto.zoomable.rememberZoomableImageState(zoomableState)
                
                // Manually animate the background fade out when high-res loads to prevent opening flicker
                var loadedBgAlpha by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(1f) }
                androidx.compose.runtime.LaunchedEffect(zoomableImageState.isImageDisplayed) {
                    if (zoomableImageState.isImageDisplayed) {
                        kotlinx.coroutines.delay(80) // Wait 80ms for texture to fully paint to screen
                        androidx.compose.animation.core.animate(
                            initialValue = 1f,
                            targetValue = 0f,
                            animationSpec = androidx.compose.animation.core.tween(250)
                        ) { value, _ -> loadedBgAlpha = value }
                    } else {
                        loadedBgAlpha = 1f
                    }
                }
                
                // Instantly snap to 1f during dismiss to prevent dismiss flicker (no black frames)
                val bgAlpha = if (dismissingMedia) 1f else if (isGif && gifHasFrame) 0f else loadedBgAlpha
                val bgModifier = mediaLayerModifier.graphicsLayer { alpha = bgAlpha }

                // Reuse the grid thumbnail underneath so huge photos never open on a black frame.
                previewBitmap?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = if (dismissTransform.crop) ContentScale.Crop else ContentScale.Fit,
                        modifier = bgModifier,
                    )
                }
                
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val coilRequest = androidx.compose.runtime.remember(item.uri, item.dateModifiedSec, refreshTrigger) {
                        coil.request.ImageRequest.Builder(context)
                            .data(item.uri)
                            .setParameter("date_modified", item.dateModifiedSec)
                            .memoryCacheKey("${item.uri}_${item.dateModifiedSec}_${refreshTrigger}")
                            .diskCacheKey("${item.uri}_${item.dateModifiedSec}_${refreshTrigger}")
                            .build()
                    }

                // Screen-sized smooth preview (always visible during dismiss, hidden during zoom)
                // Shares Coil memory cache with ZoomableAsyncImage so it decodes instantly with 0 lag.
                if (!item.isSvg && !isGif) {
                    coil.compose.AsyncImage(
                        model = coilRequest,
                        contentDescription = null,
                        contentScale = if (dismissTransform.crop) ContentScale.Crop else ContentScale.Fit,
                        modifier = bgModifier
                    )
                }

                if (isGif) {
                    val shouldPlayGif = isCurrent && !dismissingMedia
                    val gifPlayer = rememberGifFramePlayer(
                        context = context,
                        uri = item.uri,
                        refreshTrigger = refreshTrigger,
                        isPlaying = shouldPlayGif,
                        onFramePublished = onGifFramePublished,
                    )
                    val previewImageBitmap = remember(previewBitmap) { previewBitmap?.asImageBitmap() }
                    val latestPreviewImageBitmap by androidx.compose.runtime.rememberUpdatedState(previewImageBitmap)
                    LaunchedEffect(gifPlayer.decodedSize) {
                        gifPlayer.decodedSize?.let { gifSize = it }
                    }
                    LaunchedEffect(gifPlayer.frame) {
                        if (gifPlayer.frame != null) {
                            gifHasFrame = true
                        }
                    }
                    val directGifBackdrop = remember(gifPlayer, zoomableState) {
                        createDirectGifBackdrop(
                            frameState = gifPlayer.frameState,
                            fallbackPreviewProvider = { latestPreviewImageBitmap },
                            containerCoordsProvider = { gifContainerCoords },
                            zoomableState = zoomableState,
                        )
                    }
                    LaunchedEffect(isCurrent, gifPlayer.fallbackToCoil, directGifBackdrop) {
                        if (isCurrent) {
                            onProvideGifBackdrop(if (gifPlayer.fallbackToCoil) null else directGifBackdrop)
                        }
                    }

                    val gifZoomModifier = if (!isEditorOpen && !dismissingMedia) zoomModifier else Modifier
                    if (!gifPlayer.fallbackToCoil) {
                        val frame = gifPlayer.frame
                        if (frame != null) {
                            Image(
                                bitmap = frame,
                                contentDescription = item.displayName,
                                contentScale = if (dismissTransform.crop) ContentScale.Crop else ContentScale.Fit,
                                modifier = (if (dismissingMedia) bgModifier else Modifier.fillMaxSize().then(gifZoomModifier))
                                    .graphicsLayer {
                                        alpha = if (dismissingMedia && previewBitmap != null) 0f else 1f
                                    },
                            )
                        }
                    } else {
                        var gifAnimatable by androidx.compose.runtime.remember(item.uri, refreshTrigger) {
                            androidx.compose.runtime.mutableStateOf<android.graphics.drawable.Animatable?>(null)
                        }
                        androidx.compose.runtime.LaunchedEffect(gifAnimatable, shouldPlayGif) {
                            val anim = gifAnimatable
                            if (shouldPlayGif) {
                                anim?.start()
                            } else {
                                anim?.stop()
                            }
                        }
                        coil.compose.AsyncImage(
                            model = coilRequest,
                            contentDescription = item.displayName,
                            contentScale = if (dismissTransform.crop) ContentScale.Crop else ContentScale.Fit,
                            onSuccess = { state ->
                                gifHasFrame = true
                                val d = state.result.drawable
                                val anim = (d as? android.graphics.drawable.Animatable)
                                    ?: ((d as? coil.drawable.ScaleDrawable)?.child as? android.graphics.drawable.Animatable)
                                gifAnimatable = anim
                                if (shouldPlayGif) anim?.start() else anim?.stop()
                            },
                            modifier = (if (dismissingMedia) bgModifier else Modifier.fillMaxSize().then(gifZoomModifier))
                                .graphicsLayer {
                                    alpha = if (dismissingMedia && previewBitmap != null) 0f else 1f
                                },
                        )
                    }
                } else {
                    val doubleClickListener = androidx.compose.runtime.remember(containerSize, effectiveWidth, effectiveHeight, zoomAnimSpec) {
                        object : me.saket.telephoto.zoomable.DoubleClickToZoomListener {
                            override suspend fun onDoubleClick(state: me.saket.telephoto.zoomable.ZoomableState, centroid: androidx.compose.ui.geometry.Offset) {
                                if (containerSize.width > 0 && containerSize.height > 0 && effectiveWidth > 0 && effectiveHeight > 0) {
                                    val baseZoom = kotlin.math.min(containerSize.width.toFloat() / effectiveWidth, containerSize.height.toFloat() / effectiveHeight)
                                    val targetScale = baseZoom * 2.5f
                                    if (state.contentTransformation.scale.scaleX > baseZoom * 1.05f) {
                                        state.resetZoom(animationSpec = zoomAnimSpec)
                                    } else {
                                        state.zoomTo(
                                            zoomFactor = targetScale,
                                            centroid = centroid,
                                            animationSpec = zoomAnimSpec
                                        )
                                    }
                                }
                            }
                        }
                    }


                    // Full-resolution 4K image on top. Uses fillMaxSize so it NEVER clips when zooming!
                    me.saket.telephoto.zoomable.coil.ZoomableAsyncImage(
                        model = if (pauseFullResDecode && !fullResLoaded) null else coilRequest,
                        contentDescription = item.displayName,
                        contentScale = if (dismissTransform.crop) ContentScale.Crop else ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = if (dismissingMedia) 0f else 1f
                            },
                        state = zoomableImageState,
                        onClick = { onTap() },
                        onDoubleClick = doubleClickListener
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBar(item: MediaItem, onClose: () -> Unit, onMenu: () -> Unit, onInfo: () -> Unit) {
    val pillShape = RoundedCornerShape(percent = 50)
    val viewerTextPrimary = viewerChromeContentColor()
    val viewerTextSecondary = viewerChromeSecondaryColor()
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    Row(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        val (day, time) = remember(item.dateTakenMs) { viewerDateLabels(item.dateTakenMs) }
        
        if (isLandscape) {
            androidx.compose.runtime.CompositionLocalProvider(com.gorilla.gallery.ui.theme.LocalAppColors provides com.gorilla.gallery.ui.theme.DarkAppColors) {
                Box(
                    modifier = Modifier
                        .height(52.dp)
                        .wrapContentWidth()
                        .clip(pillShape)
                        .pressScale(scale = 0.94f)
                        .pointerInput(Unit) { detectTapGestures(onTap = { onClose() }) }
                        .kernelSuGlassBackdrop(
                            backdrop = LocalLiquidGlassContentBackdrop.current,
                            shape = pillShape
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight().padding(start = 8.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = viewerTextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.Start
                        ) {
                            if (day != null) {
                                Text(
                                    day,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    ),
                                    color = viewerTextPrimary,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                time,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                    fontSize = 10.5.sp
                                ),
                                color = viewerTextSecondary,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            // Back chevron — 48.dp glass circle.
            CirclePill(pillShape, onClick = onClose) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = viewerTextPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
    
            // Centre — day of week + time from DateTaken.
            androidx.compose.runtime.CompositionLocalProvider(com.gorilla.gallery.ui.theme.LocalAppColors provides com.gorilla.gallery.ui.theme.DarkAppColors) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 8.dp)
                        .wrapContentWidth()
                        .pressScale(scale = 0.94f)
                        .kernelSuGlassBackdrop(
                            backdrop = LocalLiquidGlassContentBackdrop.current,
                            shape = pillShape
                        )
                ) {
                    Column(
                        Modifier
                            .pointerInput(Unit) { detectTapGestures(onTap = { onInfo() }) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (day != null) {
                            Text(
                                day,
                                style = MaterialTheme.typography.titleSmall,
                                color = viewerTextPrimary,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            time,
                            style = MaterialTheme.typography.labelMedium,
                            color = viewerTextSecondary,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Three-dot menu — 48.dp glass circle.
        CirclePill(pillShape, onClick = onMenu) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.action_more),
                tint = viewerTextPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun CirclePill(
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    androidx.compose.runtime.CompositionLocalProvider(com.gorilla.gallery.ui.theme.LocalAppColors provides com.gorilla.gallery.ui.theme.DarkAppColors) {
        Box(
            modifier = Modifier
                .pressScale(scale = 0.88f)
                .kernelSuGlassBackdrop(
                    backdrop = LocalLiquidGlassContentBackdrop.current,
                    shape = shape
                )
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) },
                contentAlignment = Alignment.Center,
            ) { content() }
        }
    }
}

@Composable
private fun BottomBar(
    isFavorite: Boolean,
    isImage: Boolean,
    onFavorite: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
) {
    val accent = LocalDynamicColors.current.accent
    val iconTint = viewerChromeContentColor()
    androidx.compose.runtime.CompositionLocalProvider(com.gorilla.gallery.ui.theme.LocalAppColors provides com.gorilla.gallery.ui.theme.DarkAppColors) {
        Box(
            modifier = Modifier.kernelSuGlassBackdrop(
                backdrop = LocalLiquidGlassContentBackdrop.current,
                shape = CapsuleShape
            )
        ) {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewerActionIcon(onClick = onFavorite) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.action_favorite),
                        tint = if (isFavorite) accent else iconTint,
                    )
                }
                if (isImage) {
                    ViewerActionIcon(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit), tint = iconTint) }
                }
                ViewerActionIcon(onClick = onShare) { Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share), tint = iconTint) }
                ViewerActionIcon(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = iconTint) }
                ViewerActionIcon(onClick = onInfo) { Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.action_info), tint = iconTint) }
            }
        }
    }
}

@Composable
private fun InternalFolderBottomBar(
    isImage: Boolean,
    restoreLabel: String,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
) {
    val iconTint = viewerChromeContentColor()
    androidx.compose.runtime.CompositionLocalProvider(com.gorilla.gallery.ui.theme.LocalAppColors provides com.gorilla.gallery.ui.theme.DarkAppColors) {
        Box(
            modifier = Modifier.kernelSuGlassBackdrop(
                backdrop = LocalLiquidGlassContentBackdrop.current,
                shape = CapsuleShape
            )
        ) {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewerActionIcon(onClick = onRestore) {
                    Icon(Icons.Rounded.RestoreFromTrash, contentDescription = restoreLabel, tint = iconTint)
                }
                if (isImage) {
                    ViewerActionIcon(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit), tint = iconTint)
                    }
                }
                ViewerActionIcon(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share), tint = iconTint)
                }
                ViewerActionIcon(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = iconTint)
                }
                ViewerActionIcon(onClick = onInfo) {
                    Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.action_info), tint = iconTint)
                }
            }
        }
    }
}

@Composable
internal fun viewerChromeColor(): Color {
    return if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) {
        Color(0xFF1E1E2A).copy(alpha = 0.72f)
    } else {
        Color.Black.copy(alpha = 0.34f)
    }
}

@Composable
internal fun viewerChromeSurfaceColor(): Color {
    return viewerChromeColor()
}

@Composable
internal fun viewerChromeTintAlpha(): Float {
    return 0.07f
}

@Composable
internal fun viewerChromeSaturation(): Float {
    return 1.55f
}

@Composable
internal fun viewerChromeContentColor(): Color {
    return Color.White
}

@Composable
internal fun viewerChromeSecondaryColor(): Color {
    return Color.White.copy(alpha = 0.72f)
}

@Composable
private fun ViewerActionIcon(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.pressScale(scale = 0.88f),
        content = content,
    )
}

