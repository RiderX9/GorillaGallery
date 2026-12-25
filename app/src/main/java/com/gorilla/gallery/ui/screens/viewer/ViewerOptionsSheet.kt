package com.gorilla.gallery.ui.screens.viewer

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.res.stringResource
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.components.LightweightGlassPanel
import com.gorilla.gallery.ui.components.ModalSheetScaffold
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.GlassDepth
import com.gorilla.gallery.ui.theme.LiquidGlassSurface
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.pressScale
import android.content.res.Configuration
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import coil.compose.AsyncImage
import com.gorilla.gallery.ui.AppViewModel
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop
import com.gorilla.gallery.ui.theme.SheetShape
import com.gorilla.gallery.ui.components.LocalModalSheetDismiss
import kotlinx.coroutines.flow.first
import kotlin.math.abs

@Composable
fun ViewerOptionsSheet(
    item: MediaItem,
    onSecure: () -> Unit,
    onInfo: () -> Unit,
    onEditMetadata: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onWallpaper: () -> Unit,
    onDismiss: () -> Unit,
    app: AppViewModel? = null,
    allMediaItems: List<MediaItem> = emptyList(),
    folders: List<Pair<String, String>> = emptyList(),
    skipConfirmations: Boolean = false,
    initialPage: String = "opts",
    onEditMetadataConfirm: ((newName: String, newDateMs: Long?, newLat: Double?, newLng: Double?) -> Unit)? = null,
    onMoveConfirm: ((String) -> Unit)? = null,
) {
    val pageStack = remember { mutableStateListOf(initialPage) }
    var navigatingForward by remember { mutableStateOf(true) }
    val currentPage = pageStack.lastOrNull() ?: initialPage
    val isSubPage = pageStack.size > 1
    val hideHeader = pageStack.size == 1 && currentPage == "info"
    val appColors = LocalAppColors.current
    val textColor = if (appColors.isDark) Color.White else Color.Black
    var cachedExif by remember(item.id) { mutableStateOf<com.gorilla.gallery.data.model.PhotoExif?>(null) }
    LaunchedEffect(app, item.id) {
        if (app != null && cachedExif == null) {
            cachedExif = app.container.photoEditorRepository.readExif(item)
        }
    }

    var hideKeyboardFn by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun goPage(page: String) {
        navigatingForward = true
        pageStack.add(page)
    }

    fun goBack() {
        hideKeyboardFn?.invoke()
        if (pageStack.size > 1) {
            navigatingForward = false
            pageStack.removeAt(pageStack.lastIndex)
        }
    }

    val titleForPage: (String) -> String = { page ->
        when (page) {
            "wall" -> "" // filled in composable via stringResource
            else -> ""
        }
    }
    val optsTitle = stringResource(R.string.viewer_options_title)
    val wallTitle = stringResource(R.string.dialog_wallpaper_title)
    val metaTitle = stringResource(R.string.opt_metadata_title)
    val moveTitle = stringResource(R.string.opt_move_title)
    val infoTitle = stringResource(R.string.opt_info_title)
    val lockTitle = if (item.isSecured) stringResource(R.string.opt_unsecure_title) else stringResource(R.string.opt_secure_title)
    val currentTitle = when (currentPage) {
        "wall" -> wallTitle
        "meta" -> metaTitle
        "move" -> moveTitle
        "info" -> infoTitle
        "lock" -> lockTitle
        else -> optsTitle
    }

    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val maxPageHeight = (screenHeightDp * 0.72f).dp
    val htmlSlideEase = remember { CubicBezierEasing(0.28f, 1.12f, 0.45f, 1.0f) }
    val htmlSheetEase = remember { CubicBezierEasing(0.32f, 0.72f, 0.0f, 1.0f) }
    val sheetResizeEase = remember { CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f) }

    ModalSheetScaffold(
        onDismiss = onDismiss,
        skipPartiallyExpanded = true,
        enableLens = false,
    ) {
        val dialogKeyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        hideKeyboardFn = { dialogKeyboardController?.hide() }
        BackHandler(enabled = isSubPage) {
            goBack()
        }
        val rawDismissSheet = LocalModalSheetDismiss.current ?: onDismiss
        val dismissSheet: () -> Unit = {
            hideKeyboardFn?.invoke()
            rawDismissSheet()
        }
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding(),
        ) {
            // Animated Header Row (smoothly expands when leaving root `info` page, shows back arrow on sub-pages)
            AnimatedVisibility(
                visible = !hideHeader,
                enter = expandVertically(tween(420, easing = sheetResizeEase)) + fadeIn(tween(380, easing = sheetResizeEase)),
                exit = shrinkVertically(tween(420, easing = sheetResizeEase)) + fadeOut(tween(360, easing = sheetResizeEase)),
            ) {
                val backWidth by animateDpAsState(
                    targetValue = if (isSubPage) 36.dp else 0.dp,
                    animationSpec = tween(420, easing = sheetResizeEase),
                    label = "sheetBackW",
                )
                val backAlpha by animateFloatAsState(
                    targetValue = if (isSubPage) 1f else 0f,
                    animationSpec = tween(420, easing = sheetResizeEase),
                    label = "sheetBackAlpha",
                )
                val backGap by animateDpAsState(
                    targetValue = if (isSubPage) 10.dp else 0.dp,
                    animationSpec = tween(420, easing = sheetResizeEase),
                    label = "sheetBackGap",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .padding(bottom = 10.dp)
                        .height(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (backWidth > 1.dp) {
                        Box(
                            modifier = Modifier
                                .size(width = backWidth, height = 36.dp)
                                .graphicsLayer { alpha = backAlpha }
                                .clip(CircleShape)
                                .background(textColor.copy(alpha = 0.08f))
                                .pressScale(0.92f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    enabled = isSubPage,
                                    onClick = { goBack() },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                contentDescription = stringResource(R.string.header_back),
                                tint = textColor,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(backGap))
                    }
                    AnimatedContent(
                        targetState = currentTitle,
                        transitionSpec = {
                            val dir = if (navigatingForward) 1 else -1
                            (slideInHorizontally(tween(420, easing = htmlSlideEase)) { dir * 24 } + fadeIn(tween(360, easing = sheetResizeEase)))
                                .togetherWith(
                                    slideOutHorizontally(tween(420, easing = sheetResizeEase)) { -dir * 20 } + fadeOut(tween(320, easing = sheetResizeEase))
                                )
                        },
                        label = "sheetTitle",
                    ) { title ->
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            letterSpacing = (-0.1).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Sliding Page Stack (HTML selection-dock-v16.html curves, gently slowed)
            val moveMaxHeight = (screenHeightDp * 0.48f).dp.coerceIn(360.dp, 430.dp)
            AnimatedContent(
                targetState = currentPage,
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds(),
                transitionSpec = {
                    val fwd = navigatingForward
                    val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(440, easing = htmlSlideEase)
                    val transform = if (fwd) {
                        (slideInHorizontally(slideSpec) { it } + fadeIn(tween(380, delayMillis = 30, easing = sheetResizeEase)))
                            .togetherWith(slideOutHorizontally(tween(420, easing = sheetResizeEase)) { -(it * 0.26f).toInt() } + fadeOut(tween(340, easing = sheetResizeEase)))
                    } else {
                        (slideInHorizontally(slideSpec) { -(it * 0.26f).toInt() } + fadeIn(tween(380, easing = sheetResizeEase)))
                            .togetherWith(slideOutHorizontally(tween(420, easing = sheetResizeEase)) { it } + fadeOut(tween(340, easing = sheetResizeEase)))
                    }
                    transform.using(
                        SizeTransform(clip = true) { _, _ ->
                            tween(420, easing = sheetResizeEase)
                        }
                    )
                },
                label = "viewerSheetPages",
            ) { page ->
                when (page) {
                    "opts" -> {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!item.isVideo && item.trashId == null) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QuickTile(
                                        icon = Icons.Rounded.Wallpaper,
                                        label = stringResource(R.string.opt_wallpaper_title),
                                        sub = stringResource(R.string.opt_wallpaper_desc),
                                        onClick = { goPage("wall") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    QuickTile(
                                        icon = Icons.Rounded.ContentCopy,
                                        label = stringResource(R.string.opt_clipboard_title),
                                        sub = stringResource(R.string.opt_clipboard_desc),
                                        onClick = {
                                            dismissSheet()
                                            onCopy()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            LightweightGlassPanel(
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    ActionRow(
                                        icon = Icons.Rounded.Info,
                                        label = stringResource(R.string.opt_info_title),
                                        sub = stringResource(R.string.opt_info_desc),
                                        onClick = {
                                            if (app != null) goPage("info") else onInfo()
                                        }
                                    )
                                    HorizontalDivider(color = textColor.copy(alpha = 0.06f), thickness = 1.dp)
                                    ActionRow(
                                        icon = Icons.Rounded.Edit,
                                        label = stringResource(R.string.opt_metadata_title),
                                        sub = stringResource(R.string.opt_metadata_desc),
                                        onClick = {
                                            if (onEditMetadataConfirm != null) goPage("meta") else onEditMetadata()
                                        }
                                    )
                                    HorizontalDivider(color = textColor.copy(alpha = 0.06f), thickness = 1.dp)
                                    ActionRow(
                                        icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                                        label = stringResource(R.string.opt_move_title),
                                        sub = stringResource(R.string.opt_move_desc),
                                        onClick = {
                                            if (onMoveConfirm != null) goPage("move") else onMove()
                                        }
                                    )
                                }
                            }

                            SecurityActionCard(
                                isSecured = item.isSecured,
                                onClick = {
                                    if (skipConfirmations) {
                                        dismissSheet()
                                        onSecure()
                                    } else {
                                        goPage("lock")
                                    }
                                }
                            )

                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    "wall" -> {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.dialog_wallpaper_prompt),
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor.copy(alpha = 0.85f),
                            )
                            SheetActionButtons(
                                confirmLabel = stringResource(R.string.action_set_wallpaper),
                                onConfirm = {
                                    dismissSheet()
                                    onWallpaper()
                                },
                                onDismiss = { goBack() },
                            )
                        }
                    }

                    "lock" -> {
                        val prompt = if (item.isSecured) {
                            stringResource(R.string.dialog_unsecure_prompt_single)
                        } else {
                            stringResource(R.string.dialog_secure_prompt_single)
                        }
                        val confirmLabel = if (item.isSecured) {
                            stringResource(R.string.action_move_out)
                        } else {
                            stringResource(R.string.dialog_secure_confirm)
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 16.dp)
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor.copy(alpha = 0.85f),
                            )
                            SheetActionButtons(
                                confirmLabel = confirmLabel,
                                onConfirm = {
                                    dismissSheet()
                                    onSecure()
                                },
                                onDismiss = { goBack() },
                            )
                        }
                    }

                    "meta" -> {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = maxPageHeight)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 16.dp)
                        ) {
                            EditMetadataFormContent(
                                currentBaseName = item.displayName.substringBeforeLast('.'),
                                currentDateMs = item.dateTakenMs,
                                currentLocationName = null,
                                showTitle = false,
                                showLocation = !item.isVideo,
                                onConfirm = { newName, newDateMs, newLat, newLng ->
                                    dismissSheet()
                                    onEditMetadataConfirm?.invoke(newName, newDateMs, newLat, newLng)
                                },
                                onDismiss = { goBack() },
                            )
                        }
                    }

                    "move" -> {
                        MoveToAlbumPageContent(
                            currentItem = item,
                            allMediaItems = allMediaItems,
                            folders = folders,
                            maxHeight = moveMaxHeight,
                            onMove = { path ->
                                dismissSheet()
                                onMoveConfirm?.invoke(path)
                            },
                            onCancel = { goBack() },
                        )
                    }

                    "info" -> {
                        if (app != null) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = maxPageHeight)
                            ) {
                                PhotoInfoSheetContent(
                                    app = app,
                                    item = item,
                                    onDismiss = { dismissSheet() },
                                    onEditMetadata = {
                                        if (onEditMetadataConfirm != null) {
                                            goPage("meta")
                                        } else {
                                            onEditMetadata()
                                        }
                                    },
                                    preloadedExif = cachedExif,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionButtons(
    confirmLabel: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.gorilla.gallery.ui.components.DialogPillButton(
            text = stringResource(R.string.dialog_cancel),
            onClick = onDismiss,
        )
        if (confirmLabel != null) {
            com.gorilla.gallery.ui.components.DialogPillButton(
                text = confirmLabel,
                onClick = onConfirm,
                enabled = confirmEnabled,
                isPrimary = true,
            )
        }
    }
}

private data class MoveAlbumEntry(
    val name: String,
    val relativePath: String,
    val count: Int,
    val covers: List<android.net.Uri>,
    val isCurrent: Boolean,
    val isCreated: Boolean = false,
)

private fun monogramHue(name: String): Float {
    var h = 0
    for (ch in name) h = (h * 31 + ch.code) % 360
    return if (h < 0) (h + 360).toFloat() else h.toFloat()
}

private fun monogramGradient(name: String): Brush {
    val hue = monogramHue(name)
    return Brush.linearGradient(
        listOf(
            Color.hsl(hue, 0.55f, 0.46f),
            Color.hsl((hue + 45f) % 360f, 0.60f, 0.26f),
        )
    )
}

@Composable
internal fun MoveToAlbumPageContent(
    currentItem: MediaItem,
    allMediaItems: List<MediaItem>,
    folders: List<Pair<String, String>>,
    maxHeight: androidx.compose.ui.unit.Dp,
    onMove: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val appColors = LocalAppColors.current
    val textColor = if (appColors.isDark) Color.White else Color.Black
    val accent = com.gorilla.gallery.ui.theme.LocalDynamicColors.current.accent

    var searchQuery by remember { mutableStateOf("") }
    var createdAlbums by remember { mutableStateOf<List<MoveAlbumEntry>>(emptyList()) }
    var selectedPath by remember { mutableStateOf<String?>(null) }

    val baseEntries = remember(allMediaItems, folders, currentItem.relativePath) {
        val grouped = allMediaItems.groupBy { it.relativePath.trimEnd('/') }
        val currentRel = currentItem.relativePath.trimEnd('/')
        val fromFolders = folders.map { (name, rel) ->
            val clean = rel.trimEnd('/')
            val list = grouped[clean].orEmpty()
            MoveAlbumEntry(
                name = name,
                relativePath = rel,
                count = list.size,
                covers = list.take(4).map { it.uri },
                isCurrent = clean.equals(currentRel, ignoreCase = true) && clean.isNotEmpty(),
            )
        }
        fromFolders
    }

    val allEntries = remember(baseEntries, createdAlbums) {
        baseEntries + createdAlbums
    }

    val trimmedQuery = searchQuery.trim()
    val queryLower = trimmedQuery.lowercase()
    val filteredEntries = remember(allEntries, queryLower) {
        if (queryLower.isEmpty()) allEntries
        else allEntries.filter { it.name.lowercase().contains(queryLower) }
    }
    val hasExactMatch = trimmedQuery.isNotEmpty() && allEntries.any { it.name.equals(trimmedQuery, ignoreCase = true) }
    val showCreateCard = trimmedQuery.isNotEmpty() && !hasExactMatch
    val selectedEntry = allEntries.firstOrNull { it.relativePath == selectedPath }

    fun createNewAlbum() {
        if (trimmedQuery.isEmpty()) return
        val existing = allEntries.firstOrNull { it.name.equals(trimmedQuery, ignoreCase = true) }
        if (existing != null) {
            selectedPath = existing.relativePath
            searchQuery = ""
            return
        }
        val baseDir = if (currentItem.isVideo) "Movies" else "Pictures"
        val newRel = "$baseDir/$trimmedQuery/"
        val entry = MoveAlbumEntry(
            name = trimmedQuery,
            relativePath = newRel,
            count = 0,
            covers = emptyList(),
            isCurrent = false,
            isCreated = true,
        )
        createdAlbums = createdAlbums + entry
        selectedPath = newRel
        searchQuery = ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Inline Create "…" Card
        if (showCreateCard) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
                    .pressScale(0.96f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { createNewAlbum() },
                    )
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(monogramGradient(trimmedQuery)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = trimmedQuery.first().uppercaseChar().toString(),
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Create “$trimmedQuery”",
                        color = textColor,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "New album",
                        color = textColor.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
            }
        }

        val staticContext = androidx.compose.ui.platform.LocalContext.current

        // 2-Column Visual Album Grid (native Android elastic overscroll, like HiddenFoldersSheet)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(max = (maxHeight - 80.dp).coerceAtLeast(160.dp)),
        ) {
            gridItems(filteredEntries, key = { it.relativePath }) { entry ->
                val isSelected = entry.relativePath == selectedPath
                val checkScale by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
                    label = "moveCheckScale",
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) accent.copy(alpha = 0.14f) else textColor.copy(alpha = 0.05f))
                        .border(
                            width = 1.dp,
                            color = if (isSelected) accent else textColor.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(20.dp),
                        )
                        .pressScale(0.95f)
                        .clickable(
                            enabled = !entry.isCurrent,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            selectedPath = if (isSelected) null else entry.relativePath
                        }
                        .padding(8.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (entry.isCurrent) Modifier.graphicsLayer { alpha = 0.55f } else Modifier)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .then(
                                    if (entry.isCreated || entry.covers.isEmpty()) {
                                        Modifier.background(monogramGradient(entry.name))
                                    } else {
                                        Modifier.background(textColor.copy(alpha = 0.08f))
                                    }
                                )
                        ) {
                            if (entry.isCreated || entry.covers.isEmpty()) {
                                Text(
                                    text = entry.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                    color = Color.White,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            } else {
                                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        val cover0 = entry.covers.getOrNull(0)
                                        AsyncImage(
                                            model = remember(cover0) {
                                                cover0?.let {
                                                    coil.request.ImageRequest.Builder(staticContext)
                                                        .data(it)
                                                        .size(240)
                                                        .build()
                                                }
                                            },
                                            onSuccess = { state ->
                                                (state.result.drawable as? android.graphics.drawable.Animatable)?.stop()
                                            },
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.weight(1f).fillMaxSize(),
                                        )
                                        if (entry.covers.size > 1) {
                                            val cover1 = entry.covers.getOrNull(1)
                                            AsyncImage(
                                                model = remember(cover1) {
                                                    cover1?.let {
                                                        coil.request.ImageRequest.Builder(staticContext)
                                                            .data(it)
                                                            .size(240)
                                                            .build()
                                                    }
                                                },
                                                onSuccess = { state ->
                                                    (state.result.drawable as? android.graphics.drawable.Animatable)?.stop()
                                                },
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.weight(1f).fillMaxSize(),
                                            )
                                        }
                                    }
                                    if (entry.covers.size > 2) {
                                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            val cover2 = entry.covers.getOrNull(2)
                                            AsyncImage(
                                                model = remember(cover2) {
                                                    cover2?.let {
                                                        coil.request.ImageRequest.Builder(staticContext)
                                                            .data(it)
                                                            .size(240)
                                                            .build()
                                                    }
                                                },
                                                onSuccess = { state ->
                                                    (state.result.drawable as? android.graphics.drawable.Animatable)?.stop()
                                                },
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.weight(1f).fillMaxSize(),
                                            )
                                            if (entry.covers.size > 3) {
                                                val cover3 = entry.covers.getOrNull(3)
                                                AsyncImage(
                                                    model = remember(cover3) {
                                                        cover3?.let {
                                                            coil.request.ImageRequest.Builder(staticContext)
                                                                .data(it)
                                                                .size(240)
                                                                .build()
                                                        }
                                                    },
                                                    onSuccess = { state ->
                                                        (state.result.drawable as? android.graphics.drawable.Animatable)?.stop()
                                                    },
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.weight(1f).fillMaxSize(),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (entry.isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text("Current", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (checkScale > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = checkScale
                                            scaleY = checkScale
                                        }
                                        .clip(CircleShape)
                                        .background(accent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = entry.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp, top = 7.dp, end = 4.dp),
                        )
                        Text(
                            text = if (entry.count == 1) "1 item" else "${entry.count} items",
                            fontSize = 11.5.sp,
                            color = textColor.copy(alpha = 0.6f),
                            maxLines = 1,
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                        )
                    }
                }
            }
        }

        // Dynamic Footer Buttons
        SheetActionButtons(
            confirmLabel = if (selectedEntry != null) "Move to ${selectedEntry.name}" else "Select an album",
            confirmEnabled = selectedEntry != null,
            onConfirm = {
                selectedEntry?.let { onMove(it.relativePath) }
            },
            onDismiss = onCancel,
        )
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, sub: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    LightweightGlassPanel(
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .pressScale(scale = 0.94f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp, 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background((if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black).copy(alpha = 0.06f), RoundedCornerShape(10.dp))
                    .border(1.dp, (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black).copy(alpha = 0.08f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black), lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black).copy(alpha = 0.45f), modifier = Modifier.padding(top = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, sub: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(scale = 0.94f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(14.dp, 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background((if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black).copy(alpha = 0.05f), RoundedCornerShape(9.dp))
                    .border(1.dp, (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black).copy(alpha = 0.08f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black).copy(alpha = 0.85f))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black), lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black).copy(alpha = 0.42f), modifier = Modifier.padding(top = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black).copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SecurityActionCard(isSecured: Boolean, onClick: () -> Unit) {
    val title = if (isSecured) stringResource(R.string.opt_unsecure_title) else stringResource(R.string.opt_secure_title)
    val sub = if (isSecured) stringResource(R.string.opt_unsecure_desc) else stringResource(R.string.opt_secure_desc)
    val icon = if (isSecured) Icons.Rounded.LockOpen else Icons.Rounded.Lock
    
    val greenColor = MaterialTheme.colorScheme.primary

    LightweightGlassPanel(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(scale = 0.94f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .border(1.dp, greenColor.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp, 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(greenColor.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                        .border(1.dp, greenColor.copy(alpha = 0.32f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = greenColor)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black), lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(sub, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = (if (com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark) Color.White else Color.Black).copy(alpha = 0.42f), modifier = Modifier.padding(top = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            
            Box(
                modifier = Modifier
                    .background(greenColor.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                    .border(1.dp, greenColor.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(stringResource(R.string.status_locked), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = greenColor, letterSpacing = 0.03.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}


/** Liquid-glass edit metadata dialog with fields for name, date, and location. */
@Composable
fun EditMetadataDialog(
    currentBaseName: String,
    currentDateMs: Long?,
    currentLocationName: String?,
    onConfirm: (newName: String, newDateMs: Long?, newLat: Double?, newLng: Double?) -> Unit,
    onDismiss: () -> Unit,
    isVideo: Boolean = false,
) {
    GlassDialog(onDismiss = onDismiss, surfaceAlpha = 0.92f) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            EditMetadataFormContent(
                currentBaseName = currentBaseName,
                currentDateMs = currentDateMs,
                currentLocationName = currentLocationName,
                showTitle = true,
                showLocation = !isVideo,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
internal fun EditMetadataFormContent(
    currentBaseName: String,
    currentDateMs: Long?,
    currentLocationName: String?,
    showTitle: Boolean = true,
    showLocation: Boolean = true,
    onConfirm: (newName: String, newDateMs: Long?, newLat: Double?, newLng: Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(currentBaseName) }
    var locationStr by remember { mutableStateOf(currentLocationName ?: "") }
    var selectedLat by remember { mutableStateOf<Double?>(null) }
    var selectedLng by remember { mutableStateOf<Double?>(null) }
    var locationResults by remember { mutableStateOf<List<android.location.Address>>(emptyList()) }
    var showLocationDropdown by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    
    // Simple strings for date and time
    val cal = java.util.Calendar.getInstance()
    if (currentDateMs != null) cal.timeInMillis = currentDateMs
    var dateStr by remember { 
        mutableStateOf(if (currentDateMs != null) android.text.format.DateFormat.format("yyyy-MM-dd", cal).toString() else "") 
    }
    var timeStr by remember { 
        mutableStateOf(if (currentDateMs != null) android.text.format.DateFormat.format("HH:mm:ss", cal).toString() else "") 
    }
    
    Column(modifier = Modifier.fillMaxWidth()) {
        val contentColor = LocalAppColors.current.textPrimary
        if (showTitle) {
            Text(
                stringResource(R.string.metadata_edit_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
            )
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.metadata_filename), color = contentColor.copy(alpha = 0.7f)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedTextColor = contentColor,
                unfocusedTextColor = contentColor,
                cursorColor = contentColor,
            )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = dateStr,
                onValueChange = { dateStr = it },
                label = { Text(stringResource(R.string.metadata_date), color = contentColor.copy(alpha = 0.7f)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor = contentColor,
                    unfocusedTextColor = contentColor,
                    cursorColor = contentColor,
                )
            )
            OutlinedTextField(
                value = timeStr,
                onValueChange = { timeStr = it },
                label = { Text(stringResource(R.string.metadata_time), color = contentColor.copy(alpha = 0.7f)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor = contentColor,
                    unfocusedTextColor = contentColor,
                    cursorColor = contentColor,
                )
            )
        }
        if (showLocation) {
        androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = locationStr,
                onValueChange = { 
                    locationStr = it 
                    showLocationDropdown = false
                },
                label = { Text(stringResource(R.string.metadata_search_loc_hint), color = contentColor.copy(alpha = 0.7f), maxLines = 1) },
                placeholder = { Text(stringResource(R.string.metadata_search_loc_placeholder), color = contentColor.copy(alpha = 0.42f), maxLines = 1) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor = contentColor,
                    unfocusedTextColor = contentColor,
                    cursorColor = contentColor,
                ),
                trailingIcon = {
                    if (isSearching) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = contentColor,
                            strokeWidth = 2.dp
                        )
                    } else {
                        androidx.compose.material3.IconButton(
                            onClick = {
                                if (locationStr.isNotBlank()) {
                                    isSearching = true
                                    coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                        try {
                                            val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
                                            @Suppress("DEPRECATION")
                                            val results = geocoder.getFromLocationName(locationStr, 5)
                                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                if (results != null && results.isNotEmpty()) {
                                                    locationResults = results
                                                    showLocationDropdown = true
                                                } else {
                                                    android.widget.Toast.makeText(context, context.getString(R.string.metadata_no_results), android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                                isSearching = false
                                            }
                                        } catch (e: Exception) {
                                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                isSearching = false
                                                android.widget.Toast.makeText(context, context.getString(R.string.metadata_search_failed), android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.metadata_search_loc_hint), tint = contentColor.copy(alpha = 0.7f))
                        }
                    }
                }
            )
            
            androidx.compose.material3.DropdownMenu(
                expanded = showLocationDropdown,
                onDismissRequest = { showLocationDropdown = false },
                properties = androidx.compose.ui.window.PopupProperties(focusable = false),
                modifier = Modifier.fillMaxWidth(0.8f).background(LocalAppColors.current.bgSurface)
            ) {
                locationResults.forEach { address ->
                    val addressName = (0..address.maxAddressLineIndex).joinToString(", ") { address.getAddressLine(it) }
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(addressName, color = contentColor) },
                        onClick = {
                            locationStr = addressName
                            selectedLat = address.latitude
                            selectedLng = address.longitude
                            showLocationDropdown = false
                        }
                    )
                }
            }
        }
        }
        
        DialogButtons(
            confirmLabel = stringResource(R.string.action_save),
            onConfirm = {
                var newDateMs = currentDateMs
                try {
                    if (dateStr.isNotBlank() && timeStr.isNotBlank()) {
                        val format = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
                        val parsed = format.parse("$dateStr $timeStr")
                        if (parsed != null) newDateMs = parsed.time
                    }
                } catch (e: Exception) {
                    // Ignore parse errors for now
                }
                
                onConfirm(
                    name, 
                    newDateMs,
                    if (locationStr.isNotBlank()) selectedLat else null,
                    if (locationStr.isNotBlank()) selectedLng else null
                )
            },
            onDismiss = onDismiss,
        )
    }
}

/** Confirmation before overwriting the home-screen wallpaper. */
@Composable
fun WallpaperConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit, isVideo: Boolean = false) {
    GlassDialog(onDismiss = onDismiss, surfaceAlpha = 0.92f) {
        val contentColor = LocalAppColors.current.textPrimary
        Text(
            stringResource(R.string.dialog_wallpaper_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
        )
        Text(
            stringResource(R.string.dialog_wallpaper_prompt),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 16.dp),
            color = contentColor,
        )
        DialogButtons(
            confirmLabel = stringResource(R.string.action_set_wallpaper),
            onConfirm = onConfirm,
            onDismiss = onDismiss,
        )
    }
}

/** Pick a destination device folder. [folders] is a list of (display name, relative path). */
@Composable
fun FolderPickerDialog(
    folders: List<Pair<String, String>>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    isVideo: Boolean = false,
) {
    GlassDialog(onDismiss = onDismiss, surfaceAlpha = 0.92f) {
        val contentColor = LocalAppColors.current.textPrimary
        Text(
            stringResource(R.string.opt_move_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 8.dp),
            color = contentColor,
        )
        LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
            items(folders) { (folderName, relativePath) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .pressScale(scale = 0.94f)
                        .clickable { onPick(relativePath) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val itemColor = LocalAppColors.current.textPrimary
                    Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(22.dp), tint = itemColor)
                    Spacer(Modifier.width(14.dp))
                    Text(folderName, style = MaterialTheme.typography.bodyLarge, color = itemColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        DialogButtons(
            confirmLabel = null,
            onConfirm = {},
            onDismiss = onDismiss,
        )
    }
}

// ---- Shared dialog chrome -----------------------------------------------------

@Composable
private fun GlassDialog(onDismiss: () -> Unit, surfaceAlpha: Float = 0.92f, content: @Composable () -> Unit) {
    val currentBackdrop = com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop.current ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop.current

    com.gorilla.gallery.ui.components.AnimatedGlassDialog(
        onDismissRequest = onDismiss
    ) { scale ->
        LiquidGlassSurface(
            depth = GlassDepth.MID,
            shape = RoundedCornerShape(28.dp),
            backdrop = currentBackdrop,
            surfaceColor = DesignTokens.BgSurface.copy(alpha = surfaceAlpha),
            saturationOverride = 1.55f,
            tintAlphaOverride = 0.07f,
            enableLens = false,
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .scale(scale)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(Modifier.padding(20.dp)) { content() }
        }
    }
}

@Composable
private fun DialogButtons(
    confirmLabel: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
) {
    val dismissDialog = com.gorilla.gallery.ui.components.LocalAnimatedDialogDismiss.current
    Box(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            com.gorilla.gallery.ui.components.DialogPillButton(
                text = stringResource(R.string.dialog_cancel),
                onClick = { dismissDialog?.invoke() ?: onDismiss() }
            )
            if (confirmLabel != null) {
                com.gorilla.gallery.ui.components.DialogPillButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    enabled = confirmEnabled,
                    isPrimary = true
                )
            }
        }
    }
}
