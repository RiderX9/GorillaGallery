package com.gorilla.gallery.ui.screens.viewer

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.input.pointer.changedToUp

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.activity.ComponentActivity
import com.gorilla.gallery.data.repo.TrashPrep
import com.gorilla.gallery.ui.components.GlassAlertDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import com.gorilla.gallery.data.model.PhotoExif
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.GlassDepth
import com.gorilla.gallery.ui.theme.LiquidGlassSurface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.CalendarMonth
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.compositeOver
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
    var enterAnimationFinished by remember { mutableStateOf(skipEnterAnimation || sourceBounds == null) }
    var enableAdjacentPreload by remember { mutableStateOf(skipEnterAnimation || sourceBounds == null) }

    LaunchedEffect(Unit) {
        try {
            if (minimizeProgress.value > 0f) {
                minimizeProgress.animateTo(0f, tween(durationMillis = animationDurationMs, easing = FastOutSlowInEasing))
            }
        } finally {
            enterAnimationFinished = true
        }
        // Let the 280ms TopBar/BottomBar slide-in finish before composing & decoding 2 adjacent heavy pages.
        if (!enableAdjacentPreload) {
            kotlinx.coroutines.delay(300)
            enableAdjacentPreload = true
        }
    }
    
    val handoffProgress = remember { Animatable(0f) }
    var showInfo by remember { mutableStateOf(false) }
    val infoMorphAnim = remember { Animatable(0f) }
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
    val allMediaItems by app.allMediaItems.collectAsStateWithLifecycle()
    val favOverride = remember { mutableStateMapOf<Long, Boolean>() }
    var showDeleteConfirm by remember { mutableStateOf<MediaItem?>(null) }
    var showTrashDeleteConfirm by remember { mutableStateOf<MediaItem?>(null) }
    // Plain non-observable holders so onGloballyPositioned updates during animations NEVER recompose ViewerScreen!
    val deleteAnchorBoundsRef = remember { ViewerRectRef() }
    var hideDeleteIcon by remember { mutableStateOf(false) }
    val moveOutAnchorBoundsRef = remember { ViewerRectRef() }
    var hideMoveOutIcon by remember { mutableStateOf(false) }
    val moreAnchorBoundsRef = remember { ViewerRectRef() }
    var hideMoreButton by remember { mutableStateOf(false) }
    val videoInfoAnchorBoundsRef = remember { ViewerRectRef() }
    var hideVideoInfoIcon by remember { mutableStateOf(false) }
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
            try {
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
            } finally {
                onSwipeDismiss()
            }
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
        val triggerDelete: () -> Unit = {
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
        if (showInfo) {
            showInfo = false
            coroutineScope.launch {
                kotlinx.coroutines.delay(220)
                triggerDelete()
            }
        } else {
            triggerDelete()
        }
    }

    BackHandler(enabled = !isEditorOpen) {
        if (showInfo || infoMorphAnim.value > 0.01f) {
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
    // Preload EXIF in a state holder read only inside infoContent so EXIF/GPS completion never recomposes ViewerScreen mid-slide
    val preloadedPhotoExifState = remember(current.id) { mutableStateOf(PhotoExif()) }
    LaunchedEffect(current.id) {
        preloadedPhotoExifState.value = app.container.photoEditorRepository.readExif(current)
    }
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
    var trackedUri by remember { mutableStateOf(selectedUri) }
    LaunchedEffect(selectedUri) {
        trackedUri = selectedUri
        val targetIndex = items.indexOfFirst { it.uri == selectedUri }
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage) {
            pagerState.scrollToPage(targetIndex)
        }
    }
    LaunchedEffect(pagerState, items) {
        // If items shifted (e.g. a saved copy was prepended at index 0), stay anchored on the
        // current photo instead of jumping to its neighbor.
        val currentPageUri = items.getOrNull(pagerState.currentPage)?.uri
        if (currentPageUri != trackedUri) {
            val anchoredIndex = items.indexOfFirst { it.uri == trackedUri }
            if (anchoredIndex >= 0 && anchoredIndex != pagerState.currentPage) {
                pagerState.scrollToPage(anchoredIndex)
            }
        }
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                items.getOrNull(page)?.let {
                    trackedUri = it.uri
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
    val dismissProgressState = remember(screenHeightPx) {
        derivedStateOf { maxOf(dragProgressState.value, handoffProgress.value, minimizeProgress.value) }
    }
    // Threshold-only derived booleans so ViewerScreen / HorizontalPager / ZoomablePage never recompose per frame during open, drag, or close.
    val isChromeVisibleByDismiss by remember { derivedStateOf { dismissProgressState.value < 0.02f } }
    val isDismissCropActive by remember { derivedStateOf { dismissProgressState.value > 0.001f } }
    val isDismissProgressPositive by remember { derivedStateOf { dismissProgressState.value > 0f } }
    val isDragOrHandoffDismissing by remember { derivedStateOf { abs(dragY) > 5f || handoffProgress.value > 0f } }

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
        val targetWidthPx = source?.width ?: fittedWidth
        val targetHeightPx = source?.height ?: fittedHeight
        val targetScale = if (fittedWidth > 0f && fittedHeight > 0f) {
            maxOf(targetWidthPx / fittedWidth, targetHeightPx / fittedHeight)
        } else 1f
        val hasSourceBounds = source != null
        val currentDismissTransformProvider: () -> ViewerDismissTransform = remember(
            fittedWidth,
            fittedHeight,
            targetTranslationX,
            targetTranslationY,
            targetWidthPx,
            targetHeightPx,
            targetScale,
            hasSourceBounds,
            dragProgressState,
            dismissProgressState,
            minimizeProgress,
            handoffProgress,
        ) {
            {
                val returnProgress = minimizeProgress.value.coerceIn(0f, 1f)
                val dragScale = 1f - dragProgressState.value * 0.11f
                val settledScale = dragScale + (1f - dragScale) * returnProgress
                val settledTranslationX = (dragX * (1f - returnProgress)) + (targetTranslationX * maxOf(handoffProgress.value, returnProgress))
                val settledTranslationY = (dragY * (1f - returnProgress)) + (targetTranslationY * returnProgress)
                val currentScale = (1f + (targetScale - 1f) * returnProgress) * settledScale
                val screenClipW = (fittedWidth + (targetWidthPx - fittedWidth) * returnProgress) * settledScale
                val screenClipH = (fittedHeight + (targetHeightPx - fittedHeight) * returnProgress) * settledScale
                val clipLocalW = if (currentScale > 0.0001f) {
                    (screenClipW / currentScale).coerceIn(0f, fittedWidth)
                } else fittedWidth
                val clipLocalH = if (currentScale > 0.0001f) {
                    (screenClipH / currentScale).coerceIn(0f, fittedHeight)
                } else fittedHeight
                val dp = dismissProgressState.value
                ViewerDismissTransform(
                    scale = currentScale,
                    translationX = settledTranslationX,
                    translationY = settledTranslationY,
                    clipLocalWidth = clipLocalW,
                    clipLocalHeight = clipLocalH,
                    cornerRadius = 0.dp,
                    clip = dp > 0f && hasSourceBounds,
                    alpha = 1f,
                    crop = dp > 0.001f,
                )
            }
        }
        val anyOverlayOpen = showInfo || showOptions || showEditMetadata || showWallpaperConfirm || showFolderPicker || showSecureConfirm || showDeleteConfirm != null || showTrashDeleteConfirm != null || showMoveOutConfirm != null
        val verticalGestureEnabled = pageScale <= 1.01f && !isEditorOpen && !closeInProgress && !isEnteringEdit && !anyOverlayOpen
        Box(
            Modifier
                .fillMaxSize()
                // Own RenderNode isolates LayerBackdropNode from sibling overlay animations (••• & File Info).
                // Keep layerBackdrop permanently attached so close/open never rebuilds HorizontalPager's
                // modifier chain or invalidates sliding glass pills mid-exit.
                .graphicsLayer {}
                .layerBackdrop(viewerContentBackdrop)
                .pointerInput(verticalGestureEnabled) {
                    if (verticalGestureEnabled) {
                        val touchSlop = (viewConfiguration.touchSlop * 0.5f).coerceAtLeast(4f)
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
                                        if (kotlin.math.abs(dy) > touchSlop && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.15f) {
                                            isVerticalDrag = true
                                            dragEvent.consume()
                                            if (dy > 0f) {
                                                fullResDecodePaused = true
                                            }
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
                                                uiVisible = true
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
                userScrollEnabled = pageScale <= 1.01f && !isEditorOpen && enterAnimationFinished && !closeInProgress && !isEnteringEdit && !anyOverlayOpen,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val item = items.getOrNull(page) ?: return@HorizontalPager
                val itemSvgDim = remember(item.id, item.isSvg) {
                    if (item.isSvg) {
                        app.container.thumbnailRepository.svgDimensionsCache[item.id]
                            ?: app.container.thumbnailRepository.getSvgDimensions(item.id, item.uri)
                    } else null
                }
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

                val pageIdleInfoProgress = remember(item.id) { Animatable(0f) }
                val useSharedVideoInfoMorph = page == pagerState.currentPage && item.isVideo && !isLandscape && item.trashId == null && item.secureId == null

                ZoomablePage(
                    item = item,
                    isActivelyDismissing = closeInProgress || isDragOrHandoffDismissing,
                    fittedWidth = pageFittedWidthDp,
                    fittedHeight = pageFittedHeightDp,
                    uiVisible = uiVisible && (!isEditorOpen && editorReturnSettle) && !isEnteringEdit && isChromeVisibleByDismiss,
                    isCurrent = page == pagerState.currentPage,
                    isFavorite = favOverride[item.id] ?: item.isFavorite,
                    onFavorite = { app.toggleFavorite(item); favOverride[item.id] = !(favOverride[item.id] ?: item.isFavorite) },
                    onShare = { shareItems(context, listOf(item)) },
                    onDelete = handleDelete,
                    onInfo = { showInfo = !showInfo },
                    onMenu = { showOptions = true },
                    onEdit = {
                        if (showInfo) {
                            showInfo = false
                            coroutineScope.launch {
                                kotlinx.coroutines.delay(220)
                                triggerEdit(item)
                            }
                        } else {
                            triggerEdit(item)
                        }
                    },
                    onTap = { if (showInfo) showInfo = false else uiVisible = !uiVisible },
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
                    hideDelete = hideDeleteIcon,
                    onDeleteBoundsChanged = { if (page == pagerState.currentPage) deleteAnchorBoundsRef.value = it },
                    hideInfo = hideVideoInfoIcon,
                    onInfoBoundsChanged = { if (page == pagerState.currentPage) videoInfoAnchorBoundsRef.value = it },
                    hideMore = hideMoreButton,
                    onMoreBoundsChanged = { if (page == pagerState.currentPage) moreAnchorBoundsRef.value = it },
                    isInfoOpen = showInfo,
                    infoExpanded = showInfo && useSharedVideoInfoMorph,
                    infoProgress = if (useSharedVideoInfoMorph) infoMorphAnim else pageIdleInfoProgress,
                    onDismissInfo = { showInfo = false },
                    infoContent = {
                        ViewerInfoMorphContent(
                            app = app,
                            item = item,
                            preloadedExif = preloadedPhotoExifState.value,
                            onDismiss = { showInfo = false },
                        )
                    },
                    isDismissCrop = page == pagerState.currentPage && isDismissCropActive,
                    isDismissClip = page == pagerState.currentPage && isDismissProgressPositive && hasSourceBounds,
                    dismissTransformProvider = if (page == pagerState.currentPage) currentDismissTransformProvider else IdleDismissTransformProvider,
                )
            }
        }

        // Top glass bar (GPU-only slide + resting-coordinate backdrop compensation so all 3 glass pills blur once instead of every frame).
        ViewerChromeSlideHost(
            visible = !inPip && uiVisible && !closeInProgress && (!isEditorOpen && editorReturnSettle) && !isEnteringEdit && isChromeVisibleByDismiss && (!current.isVideo || !isLandscape || current.trashId != null || current.secureId != null),
            slideDirection = -1f,
            layerBackdrop = viewerContentBackdrop,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) { slideYRef ->
            TopBar(
                item = current,
                onClose = {
                    if (showInfo) showInfo = false
                    dismissToGrid()
                },
                onMenu = {
                    if (showInfo) showInfo = false
                    showOptions = true
                },
                onInfo = { showInfo = true },
                hideMore = hideMoreButton,
                onMoreBoundsChanged = { moreAnchorBoundsRef.value = it.translate(0f, -slideYRef.value) },
            )
        }

        val showInfoDimScrim by remember { derivedStateOf { infoMorphAnim.value > 0.001f } }
        LaunchedEffect(pagerState.currentPage, isLandscape, current.isVideo) {
            if (showInfo && (current.isVideo && isLandscape)) {
                infoMorphAnim.snapTo(0f)
            } else if (!showInfo && infoMorphAnim.value > 0f) {
                infoMorphAnim.snapTo(0f)
            }
        }
        LaunchedEffect(pagerState.currentPage) {
            if (showInfo) showInfo = false
            videoInfoAnchorBoundsRef.value = null
            hideVideoInfoIcon = false
        }
        LaunchedEffect(isLandscape) {
            hideVideoInfoIcon = false
            if (!showInfo) infoMorphAnim.snapTo(0f)
        }
        LaunchedEffect(pagerState.isScrollInProgress) {
            if (pagerState.isScrollInProgress && !showInfo && infoMorphAnim.value > 0f) {
                infoMorphAnim.snapTo(0f)
            }
        }
        val usesInlineInfoMorph = !current.isVideo || (!isLandscape && current.trashId == null && current.secureId == null)
        // Visual dim scrim behind the expanded photo/video info panel (reads infoMorphAnim inside graphicsLayer only so ViewerScreen never recomposes per frame)
        if (usesInlineInfoMorph && showInfoDimScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = infoMorphAnim.value.coerceIn(0f, 1f) }
                    .background(Color.Black.copy(alpha = 0.55f))
            )
        }
        // Dedicated touch layer only while inline photo/video info is open: tap or swipe down closes it; left/right swipes are ignored; unmounts immediately on close
        if (usesInlineInfoMorph && showInfo) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        val slop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            var movedBeyondSlop = false
                            var dismissed = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                val dx = change.position.x - down.position.x
                                val dy = change.position.y - down.position.y
                                if (kotlin.math.abs(dx) > slop || kotlin.math.abs(dy) > slop) {
                                    movedBeyondSlop = true
                                }
                                if (!dismissed && dy > 48.dp.toPx() && dy > kotlin.math.abs(dx) * 1.2f) {
                                    dismissed = true
                                    showInfo = false
                                }
                                val isRealUp = change.changedToUp()
                                change.consume()
                                if (!change.pressed) {
                                    if (isRealUp && !movedBeyondSlop && !dismissed) {
                                        showInfo = false
                                    }
                                    break
                                }
                            }
                        }
                    }
            )
        }

        // Bottom glass bar (GPU-only slide + resting-coordinate backdrop compensation; morphs upward into the inline info panel when showInfo is true).
        ViewerChromeSlideHost(
            visible = !inPip && uiVisible && !closeInProgress && (!isEditorOpen && editorReturnSettle) && !isEnteringEdit && (!showInfo || usesInlineInfoMorph) && isChromeVisibleByDismiss && (!current.isVideo || !isLandscape || current.trashId != null || current.secureId != null),
            slideDirection = 1f,
            layerBackdrop = viewerContentBackdrop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 12.dp,
                    bottom = if (current.isVideo && isLandscape && (current.trashId != null || current.secureId != null)) 72.dp else 12.dp,
                ),
        ) { slideYRef ->
            if (current.trashId != null || current.secureId != null) {
                InternalFolderBottomBar(
                    isImage = !current.isVideo,
                    restoreLabel = if (current.trashId != null) stringResource(R.string.action_restore) else stringResource(R.string.action_move_out),
                    onRestore = {
                        if (showInfo) showInfo = false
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
                        val triggerInternalDelete: () -> Unit = {
                            if (skipConfirmationsAndToasts) {
                                app.deleteInternalItem(current)
                                animateAndRemoveItem(current)
                            } else {
                                showTrashDeleteConfirm = current
                            }
                        }
                        if (showInfo) {
                            showInfo = false
                            coroutineScope.launch {
                                kotlinx.coroutines.delay(220)
                                triggerInternalDelete()
                            }
                        } else {
                            triggerInternalDelete()
                        }
                    },
                    onEdit = {
                        if (showInfo) {
                            showInfo = false
                            coroutineScope.launch {
                                kotlinx.coroutines.delay(220)
                                triggerEdit(current)
                            }
                        } else {
                            triggerEdit(current)
                        }
                    },
                    onShare = { shareItems(context, listOf(current)) },
                    onInfo = { showInfo = if (!current.isVideo) !showInfo else true },
                    infoExpanded = showInfo && !current.isVideo,
                    infoProgress = infoMorphAnim,
                    onDismissInfo = { showInfo = false },
                    infoContent = {
                        ViewerInfoMorphContent(
                            app = app,
                            item = current,
                            preloadedExif = preloadedPhotoExifState.value,
                            onDismiss = { showInfo = false },
                            interactionsEnabled = showInfo && !current.isVideo,
                        )
                    },
                    hideDelete = hideDeleteIcon,
                    onDeleteBoundsChanged = { deleteAnchorBoundsRef.value = it.translate(0f, -slideYRef.value) },
                    hideMoveOut = hideMoveOutIcon,
                    onMoveOutBoundsChanged = { moveOutAnchorBoundsRef.value = it.translate(0f, -slideYRef.value) },
                )
            } else {
                BottomBar(
                    isFavorite = favOverride[current.id] ?: current.isFavorite,
                    isImage = true,
                    onFavorite = { app.toggleFavorite(current); favOverride[current.id] = !(favOverride[current.id] ?: current.isFavorite) },
                    onEdit = {
                        if (showInfo) {
                            showInfo = false
                            coroutineScope.launch {
                                kotlinx.coroutines.delay(220)
                                triggerEdit(current)
                            }
                        } else {
                            triggerEdit(current)
                        }
                    },
                    onShare = { shareItems(context, listOf(current)) },
                    onDelete = handleDelete,
                    onInfo = { showInfo = if (usesInlineInfoMorph) !showInfo else true },
                    infoExpanded = showInfo && usesInlineInfoMorph,
                    infoProgress = infoMorphAnim,
                    onDismissInfo = { showInfo = false },
                    infoContent = {
                        ViewerInfoMorphContent(
                            app = app,
                            item = current,
                            preloadedExif = preloadedPhotoExifState.value,
                            onDismiss = { showInfo = false },
                            interactionsEnabled = showInfo && usesInlineInfoMorph,
                        )
                    },
                    backdropOverride = if (current.isVideo) activeVideoBackdrop else if (isCurrentGif) activeGifBackdrop else null,
                    hideDelete = hideDeleteIcon,
                    onDeleteBoundsChanged = { deleteAnchorBoundsRef.value = it.translate(0f, -slideYRef.value) },
                    hideMoveOut = hideMoveOutIcon,
                    onMoveOutBoundsChanged = { moveOutAnchorBoundsRef.value = it.translate(0f, -slideYRef.value) },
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
    val applyEditMetadata: (String, Long?, Double?, Double?) -> Unit = { newName, newDateMs, newLat, newLng ->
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
    }

    val isLandscapeNow = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    if (showInfo && current.isVideo && (isLandscapeNow || current.trashId != null || current.secureId != null)) {
        val anchor = videoInfoAnchorBoundsRef.value
        if (anchor != null) {
            com.gorilla.gallery.ui.components.MorphingGlassDialog(
                anchorBounds = anchor,
                onDismissRequest = {
                    hideVideoInfoIcon = false
                    showInfo = false
                },
                startCornerDp = 24f,
                endCornerDp = 28f,
                backdrop = dialogBackdrop ?: LocalLiquidGlassContentBackdrop.current,
                surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f),
                hideRestingPill = true,
                pillContent = {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = viewerChromeContentColor(),
                        modifier = Modifier.size(20.dp),
                    )
                },
                onPillHiddenChange = { hideVideoInfoIcon = it },
            ) { dismiss ->
                Box(modifier = Modifier.width(332.dp)) {
                    ViewerInfoMorphContent(
                        app = app,
                        item = current,
                        preloadedExif = preloadedPhotoExifState.value,
                        onDismiss = dismiss,
                    )
                }
            }
        } else {
            com.gorilla.gallery.ui.components.AnimatedGlassDialog(
                onDismissRequest = { showInfo = false },
            ) { scale ->
                val dismissDialog = com.gorilla.gallery.ui.components.LocalAnimatedDialogDismiss.current ?: { showInfo = false }
                LiquidGlassSurface(
                    depth = GlassDepth.MID,
                    shape = RoundedCornerShape(28.dp),
                    backdrop = dialogBackdrop ?: LocalLiquidGlassContentBackdrop.current,
                    surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f),
                    enableLens = false,
                    shadow = false,
                    border = true,
                    tintAlphaOverride = 0.07f,
                    saturationOverride = 1.55f,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
                ) {
                    Box(modifier = Modifier.width(332.dp)) {
                        ViewerInfoMorphContent(
                            app = app,
                            item = current,
                            preloadedExif = preloadedPhotoExifState.value,
                            onDismiss = dismissDialog,
                        )
                    }
                }
            }
        }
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
            onDismiss = { showDeleteConfirm = null },
            anchorBounds = deleteAnchorBoundsRef.value,
            startCornerDp = 24f,
            hideRestingPill = true,
            pillContent = {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = viewerChromeContentColor(),
                    modifier = if (item.isVideo && isLandscapeNow) Modifier.size(20.dp) else Modifier,
                )
            },
            onPillHiddenChange = { hideDeleteIcon = it },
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
            onDismiss = { showMoveOutConfirm = null },
            anchorBounds = moveOutAnchorBoundsRef.value,
            startCornerDp = 24f,
            hideRestingPill = true,
            pillContent = { Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null, tint = viewerChromeContentColor()) },
            onPillHiddenChange = { hideMoveOutIcon = it },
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
            onDismiss = { showTrashDeleteConfirm = null },
            anchorBounds = deleteAnchorBoundsRef.value,
            startCornerDp = 24f,
            hideRestingPill = true,
            pillContent = {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = viewerChromeContentColor(),
                    modifier = if (item.isVideo && isLandscapeNow) Modifier.size(20.dp) else Modifier,
                )
            },
            onPillHiddenChange = { hideDeleteIcon = it },
        )
    }

    if (showOptions) {
        val anchor = moreAnchorBoundsRef.value
        if (anchor != null) {
            ViewerMoreMenuMorphDialog(
                anchorBounds = anchor,
                item = current,
                allMediaItems = allMediaItems,
                folders = folders,
                skipConfirmations = skipConfirmationsAndToasts,
                backdrop = dialogBackdrop ?: LocalLiquidGlassContentBackdrop.current,
                iconTint = viewerChromeContentColor(),
                onCopy = { app.copyToClipboard(current) },
                onInfo = { showInfo = true },
                onWallpaper = { app.setAsWallpaper(current) },
                onSecure = {
                    if (current.isSecured) {
                        app.moveOutOfSecure(current)
                        onClose()
                    } else {
                        app.moveToSecure(listOf(current))
                        onClose()
                    }
                },
                onEditMetadataConfirm = applyEditMetadata,
                onMoveConfirm = { path -> app.moveToAlbum(current, path) },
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
                onMoreHiddenChange = { hideMoreButton = it },
                onDismissRequest = {
                    hideMoreButton = false
                    showOptions = false
                },
            )
        } else {
            ViewerOptionsSheet(
                item = current,
                app = app,
                allMediaItems = allMediaItems,
                folders = folders,
                skipConfirmations = skipConfirmationsAndToasts,
                initialPage = "opts",
                onSecure = {
                    if (current.isSecured) {
                        app.moveOutOfSecure(current)
                        onClose()
                    } else {
                        app.moveToSecure(listOf(current))
                        onClose()
                    }
                },
                onInfo = { showOptions = false; showInfo = true },
                onEditMetadata = { showOptions = false; showEditMetadata = true },
                onCopy = { app.copyToClipboard(current) },
                onMove = { showOptions = false; showFolderPicker = true },
                onWallpaper = { app.setAsWallpaper(current) },
                onEditMetadataConfirm = applyEditMetadata,
                onMoveConfirm = { path -> app.moveToAlbum(current, path) },
                onDismiss = { showOptions = false },
            )
        }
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

private val IdleDismissTransformProvider: () -> ViewerDismissTransform = { ViewerDismissTransform.None }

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
    hideDelete: Boolean = false,
    onDeleteBoundsChanged: (Rect) -> Unit = {},
    hideInfo: Boolean = false,
    onInfoBoundsChanged: (Rect) -> Unit = {},
    hideMore: Boolean = false,
    onMoreBoundsChanged: (Rect) -> Unit = {},
    isInfoOpen: Boolean = false,
    infoExpanded: Boolean = false,
    infoProgress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D> = remember { Animatable(0f) },
    onDismissInfo: () -> Unit = {},
    infoContent: @Composable () -> Unit = {},
    fittedWidth: Dp = Dp.Unspecified,
    fittedHeight: Dp = Dp.Unspecified,
    isActivelyDismissing: Boolean = false,
    isDismissCrop: Boolean = false,
    isDismissClip: Boolean = false,
    dismissTransformProvider: () -> ViewerDismissTransform = IdleDismissTransformProvider,
) {
    val context = LocalContext.current
    val galleryApp = context.applicationContext as GalleryApp

    var fullResLoaded by remember(item.id, item.uri, item.dateModifiedSec, refreshTrigger) {
        mutableStateOf(false)
    }
    var previewBitmap by remember(item.id, item.uri, item.dateModifiedSec, refreshTrigger, highQualityThumbnails) {
        mutableStateOf(
            galleryApp.itemThumbnails[item.uri]
                ?: galleryApp.container.thumbnailRepository.getAnyCached(
                    mediaId = item.id,
                    cacheVersion = item.dateModifiedSec,
                    allowDisk = true,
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
    
    val dismissingMedia = isDismissCrop || isDismissClip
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
            if (isInfoOpen) {
                onDismissInfo()
            } else {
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
        }
    )

    val mediaLayerModifier = if (fittedWidth != Dp.Unspecified && fittedHeight != Dp.Unspecified) {
        Modifier
            .size(fittedWidth, fittedHeight)
            .graphicsLayer {
                val transform = dismissTransformProvider()
                scaleX = transform.scale
                scaleY = transform.scale
                translationX = transform.translationX
                translationY = transform.translationY
                transformOrigin = TransformOrigin.Center
                alpha = transform.alpha
                if (transform.clip) {
                    clip = true
                    shape = RectangularWindowClipShape(
                        clipWidth = transform.clipLocalWidth,
                        clipHeight = transform.clipLocalHeight,
                        cornerRadius = transform.cornerRadius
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
                hideMore = hideMore,
                onMoreBoundsChanged = onMoreBoundsChanged,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
                onShare = onShare,
                onDelete = onDelete,
                hideDelete = hideDelete,
                onDeleteBoundsChanged = onDeleteBoundsChanged,
                onInfo = onInfo,
                hideInfo = hideInfo,
                onInfoBoundsChanged = onInfoBoundsChanged,
                infoExpanded = infoExpanded,
                infoProgress = infoProgress,
                onDismissInfo = onDismissInfo,
                infoContent = infoContent,
                onEdit = onEdit,
                controlsVisible = uiVisible && isCurrent,
                onToggleControls = onTap,
                onHideControls = onHide,
                isActive = isCurrent && !isEditorOpen,
                dismissRequested = dismissRequested,
                cropToFill = isDismissCrop,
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
                
                // GPU-only background fade out when high-res loads (zero per-frame ZoomablePage recomposition).
                // On opaque JPEG/HEIC photos, ZoomableAsyncImage already paints 100% on top after 80ms settle,
                // so snapping avoids 250ms of invisible viewerContentBackdrop invalidations during the pill slide-in.
                val loadedBgAlphaAnim = remember(item.id, item.uri, refreshTrigger) { Animatable(1f) }
                val isOpaquePhotoFormat = remember(item.mimeType, item.displayName, item.isSvg, isGif) {
                    !item.isSvg && !isGif && (
                        item.mimeType.equals("image/jpeg", ignoreCase = true) ||
                            item.mimeType.equals("image/jpg", ignoreCase = true) ||
                            item.mimeType.equals("image/heic", ignoreCase = true) ||
                            item.mimeType.equals("image/heif", ignoreCase = true) ||
                            item.displayName.endsWith(".jpg", ignoreCase = true) ||
                            item.displayName.endsWith(".jpeg", ignoreCase = true) ||
                            item.displayName.endsWith(".heic", ignoreCase = true) ||
                            item.displayName.endsWith(".heif", ignoreCase = true)
                        )
                }
                androidx.compose.runtime.LaunchedEffect(zoomableImageState.isImageDisplayed, isOpaquePhotoFormat) {
                    if (zoomableImageState.isImageDisplayed) {
                        fullResLoaded = true
                        kotlinx.coroutines.delay(80) // Wait 80ms for texture to fully paint to screen
                        if (isOpaquePhotoFormat) {
                            loadedBgAlphaAnim.snapTo(0f)
                        } else {
                            loadedBgAlphaAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = androidx.compose.animation.core.tween(250),
                            )
                        }
                    } else {
                        loadedBgAlphaAnim.snapTo(1f)
                    }
                }

                // Instantly snap to 1f during dismiss to prevent dismiss flicker (no black frames)
                val bgModifier = mediaLayerModifier.graphicsLayer {
                    alpha = if (dismissingMedia) 1f else if (isGif && gifHasFrame) 0f else loadedBgAlphaAnim.value
                }

                // Reuse the grid thumbnail underneath so huge photos never open on a black frame.
                val previewImageBitmap = remember(previewBitmap) { previewBitmap?.asImageBitmap() }
                previewImageBitmap?.let { imageBitmap ->
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = null,
                        contentScale = if (isDismissCrop) ContentScale.Crop else ContentScale.Fit,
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
                        contentScale = if (isDismissCrop) ContentScale.Crop else ContentScale.Fit,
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
                                contentScale = if (isDismissCrop) ContentScale.Crop else ContentScale.Fit,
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
                            contentScale = if (isDismissCrop) ContentScale.Crop else ContentScale.Fit,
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
                    // Always Fit (hidden via alpha = 0f during dismiss so Telephoto never recalculates 48MP tiles on close).
                    me.saket.telephoto.zoomable.coil.ZoomableAsyncImage(
                        model = if (pauseFullResDecode && !fullResLoaded) null else coilRequest,
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Fit,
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
private fun TopBar(
    item: MediaItem,
    onClose: () -> Unit,
    onMenu: () -> Unit,
    onInfo: () -> Unit,
    hideMore: Boolean = false,
    onMoreBoundsChanged: (Rect) -> Unit = {},
) {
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
        val latestOnClose by androidx.compose.runtime.rememberUpdatedState(onClose)
        val latestOnInfo by androidx.compose.runtime.rememberUpdatedState(onInfo)
        
        if (isLandscape) {
            androidx.compose.runtime.CompositionLocalProvider(com.gorilla.gallery.ui.theme.LocalAppColors provides com.gorilla.gallery.ui.theme.DarkAppColors) {
                Box(
                    modifier = Modifier
                        .height(52.dp)
                        .wrapContentWidth()
                        .clip(pillShape)
                        .pressScale(scale = 0.94f)
                        .pointerInput(Unit) { detectTapGestures(onTap = { latestOnClose() }) }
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
                            .pointerInput(Unit) { detectTapGestures(onTap = { latestOnInfo() }) }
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
        Box(
            modifier = Modifier
                .onGloballyPositioned { onMoreBoundsChanged(it.boundsInWindow()) }
                .graphicsLayer { alpha = if (hideMore) 0f else 1f },
        ) {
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
}

@Composable
private fun CirclePill(
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val latestOnClick by androidx.compose.runtime.rememberUpdatedState(onClick)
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
                    .pointerInput(Unit) { detectTapGestures(onTap = { latestOnClick() }) },
                contentAlignment = Alignment.Center,
            ) { content() }
        }
    }
}

private class ViewerRectRef(var value: Rect? = null)

private class ViewerFloatRef(var value: Float = 0f)

/**
 * Cancels out temporary GPU slide translationY when [com.kyant.backdrop.drawBackdrop] records its
 * backdrop layer, so sliding viewer chrome pills sample their exact resting coordinates once on
 * frame 0 with zero per-frame re-blur and zero landing snap.
 */
private class SlideCompensatedBackdrop(
    private val delegate: com.kyant.backdrop.Backdrop,
    private val slideYRef: ViewerFloatRef,
) : com.kyant.backdrop.Backdrop {
    override val isCoordinatesDependent: Boolean = delegate.isCoordinatesDependent

    override fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBackdrop(
        density: Density,
        coordinates: androidx.compose.ui.layout.LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val offsetY = slideYRef.value
        if (offsetY != 0f) {
            withTransform({ translate(0f, offsetY) }) {
                with(delegate) { drawBackdrop(density, coordinates, layerBlock) }
            }
        } else {
            with(delegate) { drawBackdrop(density, coordinates, layerBlock) }
        }
    }
}

@Composable
private fun ViewerChromeSlideHost(
    visible: Boolean,
    slideDirection: Float,
    layerBackdrop: com.kyant.backdrop.Backdrop,
    modifier: Modifier = Modifier,
    content: @Composable (slideYRef: ViewerFloatRef) -> Unit,
) {
    val slideAnim = remember { Animatable(if (visible) 1f else 0f) }
    val fadeAnim = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible) {
        if (visible) {
            launch {
                slideAnim.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
            }
            fadeAnim.animateTo(1f, tween(durationMillis = 200, easing = LinearEasing))
        } else {
            launch {
                slideAnim.animateTo(0f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
            }
            fadeAnim.animateTo(0f, tween(durationMillis = 140, easing = LinearEasing))
        }
    }
    val mounted by remember(visible) {
        derivedStateOf { visible || slideAnim.value > 0.001f || fadeAnim.value > 0.001f }
    }
    val slideYRef = remember { ViewerFloatRef(0f) }
    val compensatedBackdrop = remember(layerBackdrop, slideYRef) {
        SlideCompensatedBackdrop(layerBackdrop, slideYRef)
    }
    if (mounted) {
        val maxSlidePx = with(LocalDensity.current) { 96.dp.toPx() }
        Box(
            modifier = modifier.graphicsLayer {
                val slideDist = size.height.coerceAtMost(maxSlidePx)
                val y = slideDirection * slideDist * (1f - slideAnim.value)
                slideYRef.value = y
                translationY = y
                alpha = fadeAnim.value.coerceIn(0f, 1f)
            },
        ) {
            CompositionLocalProvider(LocalLiquidGlassContentBackdrop provides compensatedBackdrop) {
                content(slideYRef)
            }
        }
    }
}

@Composable
internal fun MorphingBottomBarContainer(
    infoExpanded: Boolean,
    infoProgress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    infoContent: @Composable () -> Unit,
    onDismissInfo: () -> Unit = {},
    iconCount: Int = 5,
    backdropOverride: com.kyant.backdrop.Backdrop? = null,
    actionRow: @Composable (rowModifier: Modifier, iconSlotModifier: (index: Int) -> Modifier) -> Unit,
) {
    val backdrop = backdropOverride ?: LocalLiquidGlassContentBackdrop.current
    val density = LocalDensity.current
    var pillSize by remember { mutableStateOf(IntSize.Zero) }
    var infoHeightPx by remember { mutableStateOf(0) }

    val canOpen = infoHeightPx > 0 && pillSize != IntSize.Zero
    LaunchedEffect(infoExpanded, canOpen) {
        if (infoExpanded) {
            if (canOpen) {
                infoProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 440,
                        easing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 1.2f, 0.45f, 1f),
                    ),
                )
            }
        } else {
            if (infoProgress.value > 0f) {
                infoProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = 340,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
            infoHeightPx = 0
        }
    }

    // Read infoProgress via derivedStateOf ONLY for mount/unmount threshold — ZERO per-frame recompositions!
    val showInfoSlot by remember(infoExpanded) {
        derivedStateOf { infoExpanded || infoProgress.value > 0.001f }
    }

    // Read real dynamic theme colors BEFORE providing DarkAppColors for the resting pill chrome.
    val frostedSurfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f)
    val restingPillSurfaceColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
    val realAppColors = com.gorilla.gallery.ui.theme.LocalAppColors.current
    val accent = LocalDynamicColors.current.accent
    val glassIntensity = com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassIntensity.current
    val isPortrait = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenHeightDp >= it.screenWidthDp }

    androidx.compose.runtime.CompositionLocalProvider(com.gorilla.gallery.ui.theme.LocalAppColors provides com.gorilla.gallery.ui.theme.DarkAppColors) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {}
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val expandedWidthDp = maxWidth.coerceAtMost(460.dp)
            val expandedWidthPx = with(density) { expandedWidthDp.toPx() }
            val hasMeasurements = pillSize != IntSize.Zero
            val morphReady = hasMeasurements && infoHeightPx > 0 && showInfoSlot
            val pillHeightDp = with(density) { pillSize.height.toDp() }
            val startCornerDp = if (pillSize.height > 0) (pillSize.height / density.density) / 2f else 28f
            val restingPillShape = RoundedCornerShape(startCornerDp.dp)

            val deltaGapPx = remember(isPortrait, hasMeasurements, expandedWidthPx, pillSize.width, iconCount, density) {
                if (isPortrait && hasMeasurements) {
                    val extraWidthPx = (expandedWidthPx - pillSize.width.toFloat()).coerceAtLeast(0f)
                    val extraEdgePx = with(density) { 8.dp.toPx() }
                    val totalGapExtraPx = (extraWidthPx - 2f * extraEdgePx).coerceAtLeast(0f)
                    val gaps = (iconCount - 1).coerceAtLeast(1)
                    totalGapExtraPx / gaps
                } else {
                    0f
                }
            }
            val midIndex = (iconCount - 1) * 0.5f
            val iconSlotModifier: (Int) -> Modifier = remember(deltaGapPx, midIndex, infoProgress, showInfoSlot) {
                { index ->
                    if (showInfoSlot && deltaGapPx > 0.01f) {
                        Modifier.graphicsLayer {
                            translationX = (index - midIndex) * deltaGapPx * infoProgress.value.coerceIn(0f, 1f)
                        }
                    } else {
                        Modifier
                    }
                }
            }

            // Single persistent container: keeps the REAL resting bottom pill and 5-icon action row
            // permanently mounted in the same composition slot (zero recreation blink, zero BlendMode.Plus
            // Offscreen mismatch on the resting lens pill, zero last-frame snap).
            Box(
                modifier = Modifier.then(
                    if (infoExpanded) {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial,
                                )
                                var dismissed = false
                                while (true) {
                                    val event = awaitPointerEvent(pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    val dx = change.position.x - down.position.x
                                    val dy = change.position.y - down.position.y
                                    if (!dismissed && dy > 48.dp.toPx() && dy > kotlin.math.abs(dx) * 1.2f) {
                                        dismissed = true
                                        change.consume()
                                        onDismissInfo()
                                    }
                                    if (!change.pressed) break
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                // Slot 1 (PERMANENT): untouched 1:1 resting kernelSuGlassBackdrop bottom pill (curved lens + chromatic dispersion + Highlight.Default).
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .then(
                            if (hasMeasurements) {
                                with(density) { Modifier.size(pillSize.width.toDp(), pillSize.height.toDp()) }
                            } else {
                                Modifier.matchParentSize()
                            }
                        )
                        .graphicsLayer {
                            alpha = if (morphReady && infoProgress.value > 0.001f) 0f else 1f
                        }
                        .clip(restingPillShape)
                        .kernelSuGlassBackdrop(backdrop = backdrop, shape = restingPillShape),
                )

                // 1-frame hidden measurement of infoHeightPx before opening
                if (hasMeasurements && showInfoSlot && !morphReady) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = pillHeightDp)
                            .wrapContentSize(unbounded = true, align = Alignment.BottomCenter)
                            .width(expandedWidthDp)
                            .onSizeChanged { if (it.height > 0) infoHeightPx = it.height }
                            .graphicsLayer { alpha = 0f },
                    ) {
                        androidx.compose.runtime.CompositionLocalProvider(com.gorilla.gallery.ui.theme.LocalAppColors provides realAppColors) {
                            infoContent()
                        }
                    }
                }

                // Slot 2 (ONLY while morphing/open): stationary GPU-cached vibrancy+blur layer with exact
                // kyant-backdrop AGSL lens + 7-tap chromatic dispersion + DefaultHighlight rim (zero resizing, zero snap, zero stutter).
                if (morphReady) {
                    val cardH = (pillSize.height + infoHeightPx).toFloat()
                    val overshootTopPx = kotlin.math.ceil(infoHeightPx * 0.03f).coerceAtLeast(with(density) { 12.dp.toPx() })
                    val hostW = expandedWidthPx.coerceAtLeast(pillSize.width.toFloat())
                    val hostH = cardH + overshootTopPx
                    val dpPx = density.density
                    val morphShader = rememberMorphGlassRuntimeShader()

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .size(with(density) { hostW.toDp() }, with(density) { hostH.toDp() })
                            .graphicsLayer {
                                val p = infoProgress.value
                                val maxW = size.width
                                val maxH = size.height
                                if (p <= 0.001f || maxW < 1f || maxH < 1f) {
                                    alpha = 0f
                                    clip = false
                                } else {
                                    alpha = 1f
                                    val clampedP = p.coerceIn(0f, 1f)
                                    val minW = pillSize.width.toFloat().coerceAtMost(maxW)
                                    val minH = pillSize.height.toFloat().coerceAtMost(maxH)
                                    val curW = androidx.compose.ui.util.lerp(pillSize.width.toFloat(), expandedWidthPx, p)
                                        .coerceIn(minW, maxW)
                                    val curH = androidx.compose.ui.util.lerp(pillSize.height.toFloat(), cardH, p)
                                        .coerceIn(minH, maxH)
                                    val localLeft = (maxW - curW) * 0.5f
                                    val localTop = maxH - curH
                                    val cornerPx = androidx.compose.ui.util.lerp(startCornerDp, 28f, clampedP) * dpPx
                                    clip = true
                                    shape = SubRectRoundedShape(
                                        left = localLeft,
                                        top = localTop,
                                        right = localLeft + curW,
                                        bottom = maxH,
                                        cornerRadiusPx = cornerPx,
                                    )
                                }
                            }
                            .then(
                                if (morphShader == null) {
                                    Modifier.drawWithContent {
                                        drawContent()
                                        val p = infoProgress.value
                                        val maxW = size.width
                                        val maxH = size.height
                                        if (p > 0.001f && maxW >= 1f && maxH >= 1f) {
                                            val clampedP = p.coerceIn(0f, 1f)
                                            val minW = pillSize.width.toFloat().coerceAtMost(maxW)
                                            val minH = pillSize.height.toFloat().coerceAtMost(maxH)
                                            val curW = androidx.compose.ui.util.lerp(pillSize.width.toFloat(), expandedWidthPx, p)
                                                .coerceIn(minW, maxW)
                                            val curH = androidx.compose.ui.util.lerp(pillSize.height.toFloat(), cardH, p)
                                                .coerceIn(minH, maxH)
                                            val localLeft = (maxW - curW) * 0.5f
                                            val localTop = maxH - curH
                                            val cornerPx = androidx.compose.ui.util.lerp(startCornerDp, 28f, clampedP) * dpPx
                                            drawMorphGlassRim(
                                                left = localLeft,
                                                top = localTop,
                                                right = localLeft + curW,
                                                bottom = maxH,
                                                cornerRadiusPx = cornerPx,
                                                isDark = realAppColors.isDark,
                                                intensity = glassIntensity,
                                                alpha = 1f,
                                                restingBlend = 1f - clampedP,
                                            )
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (morphShader != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .graphicsLayer {
                                        val maxW = size.width
                                        val maxH = size.height
                                        if (maxW < 1f || maxH < 1f) {
                                            renderEffect = null
                                            return@graphicsLayer
                                        }
                                        val p = infoProgress.value
                                        val clampedP = p.coerceIn(0f, 1f)
                                        val minW = pillSize.width.toFloat().coerceAtMost(maxW)
                                        val minH = pillSize.height.toFloat().coerceAtMost(maxH)
                                        val curW = androidx.compose.ui.util.lerp(pillSize.width.toFloat(), expandedWidthPx, p)
                                            .coerceIn(minW, maxW)
                                        val curH = androidx.compose.ui.util.lerp(pillSize.height.toFloat(), cardH, p)
                                            .coerceIn(minH, maxH)
                                        val localLeft = (maxW - curW) * 0.5f
                                        val localTop = maxH - curH
                                        val cornerPx = androidx.compose.ui.util.lerp(startCornerDp, 28f, clampedP) * dpPx
                                        renderEffect = buildMorphLiquidGlassRenderEffect(
                                            shader = morphShader,
                                            hostWidthPx = maxW,
                                            hostHeightPx = maxH,
                                            rectLeftPx = localLeft,
                                            rectTopPx = localTop,
                                            rectWidthPx = curW,
                                            rectHeightPx = curH,
                                            cornerRadiusPx = cornerPx,
                                            density = dpPx,
                                            glassAlpha = clampedP,
                                            baseAlpha = 1f - clampedP,
                                            compositeMode = MORPH_COMPOSITE_GLASS_OVER_RESTING,
                                            frostedColor = frostedSurfaceColor,
                                            restingColor = restingPillSurfaceColor,
                                            accentColor = accent,
                                            glassTintAlpha = 0.07f * clampedP,
                                            restingTintAlpha = 0.052f,
                                            isDark = realAppColors.isDark,
                                            intensity = glassIntensity,
                                        )
                                    },
                            ) {
                                StationaryPureBlurBackdrop(
                                    backdrop = backdrop,
                                    intensity = glassIntensity,
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                        } else {
                            StationaryPureBlurBackdrop(
                                backdrop = backdrop,
                                intensity = glassIntensity,
                                modifier = Modifier.matchParentSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .drawBehind {
                                        val clampedP = infoProgress.value.coerceIn(0f, 1f)
                                        val baseAlpha = 1f - clampedP
                                        if (baseAlpha > 0.001f) {
                                            drawRect(restingPillSurfaceColor.copy(alpha = restingPillSurfaceColor.alpha * baseAlpha))
                                        }
                                        if (clampedP > 0.001f) {
                                            drawRect(frostedSurfaceColor.copy(alpha = frostedSurfaceColor.alpha * clampedP))
                                        }
                                    },
                            )
                        }

                        // Visible card touch surface (exact card height, excludes invisible top overshoot strip)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .size(expandedWidthDp, with(density) { cardH.toDp() })
                                .then(
                                    if (infoExpanded) {
                                        Modifier.clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = {},
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = pillHeightDp)
                                    .wrapContentSize(unbounded = true, align = Alignment.BottomCenter)
                                    .width(expandedWidthDp)
                                    .onSizeChanged { if (it.height > 0 && infoExpanded) infoHeightPx = it.height }
                                    .graphicsLayer {
                                        val clampedP = infoProgress.value.coerceIn(0f, 1f)
                                        alpha = ((clampedP - 0.18f) / 0.82f).coerceIn(0f, 1f)
                                    },
                            ) {
                                androidx.compose.runtime.CompositionLocalProvider(com.gorilla.gallery.ui.theme.LocalAppColors provides realAppColors) {
                                    infoContent()
                                }
                            }
                        }
                    }
                }

                // Slot 3 (PERMANENT): 5-icon action row always stays on top of both resting pill & morphing card
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .then(
                            if (morphReady) {
                                Modifier.width(expandedWidthDp).height(pillHeightDp)
                            } else {
                                Modifier
                            }
                        )
                        .onSizeChanged { if ((!showInfoSlot || pillSize == IntSize.Zero) && it.width > 0 && it.height > 0) pillSize = it },
                    contentAlignment = Alignment.Center,
                ) {
                    actionRow(if (morphReady) Modifier.fillMaxWidth() else Modifier, iconSlotModifier)
                }
            }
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
    infoExpanded: Boolean = false,
    infoProgress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D> = remember { Animatable(0f) },
    onDismissInfo: () -> Unit = {},
    infoContent: @Composable () -> Unit = {},
    backdropOverride: com.kyant.backdrop.Backdrop? = null,
    hideDelete: Boolean = false,
    onDeleteBoundsChanged: (Rect) -> Unit = {},
    hideInfo: Boolean = false,
    onInfoBoundsChanged: (Rect) -> Unit = {},
    hideMoveOut: Boolean = false,
    onMoveOutBoundsChanged: (Rect) -> Unit = {},
) {
    val accent = LocalDynamicColors.current.accent
    val realAppColors = com.gorilla.gallery.ui.theme.LocalAppColors.current
    val restingTint = viewerChromeContentColor()
    val infoActiveCircleBg = if (realAppColors.isDark) Color.White.copy(alpha = 0.12f) else accent.copy(alpha = 0.14f)
    val iconCount = if (isImage) 5 else 4
    val iconTint by androidx.compose.animation.animateColorAsState(
        targetValue = if (!realAppColors.isDark && infoExpanded) realAppColors.textPrimary else restingTint,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "bottomBarIconTint",
    )
    MorphingBottomBarContainer(
        infoExpanded = infoExpanded,
        infoProgress = infoProgress,
        infoContent = infoContent,
        onDismissInfo = onDismissInfo,
        iconCount = iconCount,
        backdropOverride = backdropOverride,
    ) { rowModifier, iconSlotModifier ->
        var slot = 0
        Row(
            rowModifier.padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = iconSlotModifier(slot++)) {
                ViewerActionIcon(onClick = onFavorite) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.action_favorite),
                        tint = if (isFavorite) accent else iconTint,
                    )
                }
            }
            if (isImage) {
                Box(modifier = iconSlotModifier(slot++)) {
                    ViewerActionIcon(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit), tint = iconTint)
                    }
                }
            }
            Box(
                modifier = iconSlotModifier(slot++),
                contentAlignment = Alignment.Center,
            ) {
                if (infoExpanded) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(infoActiveCircleBg, CircleShape),
                    )
                }
                ViewerActionIcon(onClick = onInfo) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = stringResource(R.string.action_info),
                        tint = if (infoExpanded) accent else restingTint,
                    )
                }
            }
            Box(modifier = iconSlotModifier(slot++)) {
                ViewerActionIcon(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share), tint = iconTint)
                }
            }
            Box(
                modifier = iconSlotModifier(slot++)
                    .onGloballyPositioned { onDeleteBoundsChanged(it.boundsInWindow()) }
                    .graphicsLayer { alpha = if (hideDelete) 0f else 1f }
            ) {
                ViewerActionIcon(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = iconTint)
                }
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
    infoExpanded: Boolean = false,
    infoProgress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D> = remember { Animatable(0f) },
    onDismissInfo: () -> Unit = {},
    infoContent: @Composable () -> Unit = {},
    backdropOverride: com.kyant.backdrop.Backdrop? = null,
    hideDelete: Boolean = false,
    onDeleteBoundsChanged: (Rect) -> Unit = {},
    hideInfo: Boolean = false,
    onInfoBoundsChanged: (Rect) -> Unit = {},
    hideMoveOut: Boolean = false,
    onMoveOutBoundsChanged: (Rect) -> Unit = {},
) {
    val accent = LocalDynamicColors.current.accent
    val realAppColors = com.gorilla.gallery.ui.theme.LocalAppColors.current
    val restingTint = viewerChromeContentColor()
    val infoActiveCircleBg = if (realAppColors.isDark) Color.White.copy(alpha = 0.12f) else accent.copy(alpha = 0.14f)
    val iconCount = if (isImage) 5 else 4
    val iconTint by androidx.compose.animation.animateColorAsState(
        targetValue = if (!realAppColors.isDark && infoExpanded) realAppColors.textPrimary else restingTint,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "internalBottomBarIconTint",
    )
    MorphingBottomBarContainer(
        infoExpanded = infoExpanded,
        infoProgress = infoProgress,
        infoContent = infoContent,
        onDismissInfo = onDismissInfo,
        iconCount = iconCount,
        backdropOverride = backdropOverride,
    ) { rowModifier, iconSlotModifier ->
        var slot = 0
        Row(
            rowModifier.padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = iconSlotModifier(slot++)
                    .onGloballyPositioned { onMoveOutBoundsChanged(it.boundsInWindow()) }
                    .graphicsLayer { alpha = if (hideMoveOut) 0f else 1f }
            ) {
                ViewerActionIcon(onClick = onRestore) {
                    Icon(Icons.Rounded.RestoreFromTrash, contentDescription = restoreLabel, tint = iconTint)
                }
            }
            if (isImage) {
                Box(modifier = iconSlotModifier(slot++)) {
                    ViewerActionIcon(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit), tint = iconTint)
                    }
                }
            }
            Box(
                modifier = iconSlotModifier(slot++),
                contentAlignment = Alignment.Center,
            ) {
                if (infoExpanded) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(infoActiveCircleBg, CircleShape),
                    )
                }
                ViewerActionIcon(onClick = onInfo) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = stringResource(R.string.action_info),
                        tint = if (infoExpanded) accent else restingTint,
                    )
                }
            }
            Box(modifier = iconSlotModifier(slot++)) {
                ViewerActionIcon(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share), tint = iconTint)
                }
            }
            Box(
                modifier = iconSlotModifier(slot++)
                    .onGloballyPositioned { onDeleteBoundsChanged(it.boundsInWindow()) }
                    .graphicsLayer { alpha = if (hideDelete) 0f else 1f }
            ) {
                ViewerActionIcon(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = iconTint)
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
    Box(
        modifier = Modifier
            .size(48.dp)
            .pressScale(scale = 0.88f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

