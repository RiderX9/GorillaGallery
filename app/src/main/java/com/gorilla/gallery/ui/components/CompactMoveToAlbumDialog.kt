package com.gorilla.gallery.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.Album
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.GlassDepth
import com.gorilla.gallery.ui.theme.LiquidGlassSurface
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop
import com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop
import com.gorilla.gallery.ui.theme.pressScale
import com.gorilla.gallery.ui.theme.rememberHaptic
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class CompactAlbumOption(
    val name: String,
    val relativePath: String,
    val count: Int,
)

private fun normalizeAlbumPath(path: String): String =
    path.trim('/').let { if (it.isEmpty()) "" else "$it/" }

/**
 * Compact single-column album picker matching the selection-dock-v42 design:
 * - Slim 34dp header row: title + "+ New" pill + "✕" close circle
 * - In-place new-album input + "Create" pill inside the header row (zero layout jump)
 * - Compact 42dp single-line rows with 28dp tinted folder icon, full album name, and item count -> bouncy "✓"
 * - Alpha-masked bottom fade scrim when more albums are scrollable below
 * - Full-width "Move" / "Move to <Album>" footer pill
 */
@Composable
fun CompactMoveToAlbumContent(
    albums: List<CompactAlbumOption>,
    itemCount: Int,
    titleOverride: String? = null,
    currentRelativePath: String? = null,
    onCreateAlbum: (String) -> CompactAlbumOption?,
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appColors = LocalAppColors.current
    val accent = LocalDynamicColors.current.accent
    val haptic = rememberHaptic()
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val imeInsets = WindowInsets.ime
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val normalizedCurrent = remember(currentRelativePath) {
        currentRelativePath?.let(::normalizeAlbumPath)?.takeIf { it.isNotEmpty() }
    }
    var localCreated by remember { mutableStateOf<List<CompactAlbumOption>>(emptyList()) }
    val mergedAlbums = remember(albums, localCreated) {
        val createdKeys = localCreated.map { normalizeAlbumPath(it.relativePath).lowercase() }.toHashSet()
        val byPath = LinkedHashMap<String, CompactAlbumOption>()
        albums.forEach { a ->
            val key = normalizeAlbumPath(a.relativePath).lowercase()
            if (key.isNotEmpty() && key !in createdKeys) byPath[key] = a
        }
        val baseList = byPath.values.toList()
        val latestByKey = albums.associateBy { normalizeAlbumPath(it.relativePath).lowercase() }
        val appendedCreated = localCreated.map { created ->
            val key = normalizeAlbumPath(created.relativePath).lowercase()
            latestByKey[key] ?: created
        }
        baseList + appendedCreated
    }

    var selectedPath by remember { mutableStateOf<String?>(null) }
    var showNewAlbumBar by remember { mutableStateOf(false) }
    var newAlbumName by remember { mutableStateOf("") }
    var popTrigger by remember { mutableStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val hideNewAlbumBarSmoothly: () -> Unit = {
        keyboardController?.hide()
        scope.launch {
            withTimeoutOrNull(340L) {
                snapshotFlow { imeInsets.getBottom(density) }.first { it == 0 }
            }
            showNewAlbumBar = false
        }
    }

    val selectedAlbum = remember(selectedPath, mergedAlbums) {
        val norm = selectedPath?.let(::normalizeAlbumPath)
        if (norm.isNullOrEmpty()) null
        else mergedAlbums.firstOrNull { normalizeAlbumPath(it.relativePath).equals(norm, ignoreCase = true) }
    }

    LaunchedEffect(showNewAlbumBar) {
        if (showNewAlbumBar) {
            delay(80)
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        } else {
            keyboardController?.hide()
        }
    }

    val confirmScale by animateFloatAsState(
        targetValue = if (selectedAlbum != null) 1f else 0.98f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "moveConfirmScale",
    )
    val newPlusRotation by animateFloatAsState(
        targetValue = if (showNewAlbumBar) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "moveNewPlusRotation",
    )

    val cardBg = if (appColors.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f)
    val cardBorder = if (appColors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    val onAccent = if (accent.luminance() > 0.5f) Color(0xFF1C1D08) else Color.White

    val submitNewAlbum: () -> Unit = {
        val clean = newAlbumName.trim().replace(Regex("""[\\/:*?"<>|]+"""), " ").replace(Regex("\\s+"), " ").trim()
        if (clean.isNotEmpty()) {
            haptic()
            val existing = mergedAlbums.firstOrNull { it.name.equals(clean, ignoreCase = true) }
            val targetOption = existing ?: onCreateAlbum(clean)?.also { created ->
                localCreated = localCreated + created
            }
            if (targetOption != null) {
                val targetNorm = normalizeAlbumPath(targetOption.relativePath)
                if (normalizedCurrent == null || !targetNorm.equals(normalizedCurrent, ignoreCase = true)) {
                    selectedPath = targetOption.relativePath
                    popTrigger++
                }
                newAlbumName = ""
                hideNewAlbumBarSmoothly()
                scope.launch {
                    delay(60)
                    val idx = mergedAlbums.indexOfFirst {
                        normalizeAlbumPath(it.relativePath).equals(targetNorm, ignoreCase = true)
                    }
                    if (idx >= 0) {
                        listState.animateScrollToItem(idx)
                    } else if (mergedAlbums.isNotEmpty()) {
                        listState.animateScrollToItem(mergedAlbums.lastIndex)
                    }
                }
            }
        }
    }

    val titleText = titleOverride ?: if (itemCount == 1) {
        stringResource(R.string.move_title_single)
    } else {
        stringResource(R.string.move_title_multi, itemCount)
    }
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = config.screenWidthDp > config.screenHeightDp
    val dialogWidth = if (isLandscape) 400.dp else 332.dp
    val maxListHeight = if (isLandscape) (config.screenHeightDp * 0.36f).dp.coerceIn(112.dp, 156.dp) else 208.dp
    val canConfirm = selectedAlbum != null

    Column(
        modifier = modifier
            .width(dialogWidth)
            .padding(14.dp),
    ) {
        // Slim 34dp header: Title + rotating "+ New" pill + "✕" close button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = titleText,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                color = appColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
            )
            Row(
                modifier = Modifier
                    .pressScale(0.94f)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(if (showNewAlbumBar) accent.copy(alpha = 0.24f) else accent.copy(alpha = 0.12f))
                    .border(1.dp, accent.copy(alpha = if (showNewAlbumBar) 0.60f else 0.45f), CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptic()
                        if (showNewAlbumBar) {
                            newAlbumName = ""
                            hideNewAlbumBarSmoothly()
                        } else {
                            showNewAlbumBar = true
                        }
                    }
                    .padding(start = 10.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.move_new_album),
                    tint = accent,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = newPlusRotation },
                )
                Text(
                    text = stringResource(R.string.action_new),
                    color = accent,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Slide-down "+ New album" input bar below the header
        AnimatedVisibility(
            visible = showNewAlbumBar,
            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(130)),
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, accent.copy(alpha = 0.60f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (newAlbumName.isEmpty()) {
                            Text(
                                text = stringResource(R.string.move_album_name_hint),
                                fontSize = 14.sp,
                                color = appColors.textSecondary.copy(alpha = 0.72f),
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = newAlbumName,
                            onValueChange = { newAlbumName = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = appColors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitNewAlbum() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }
                    val canCreate = newAlbumName.trim().replace(Regex("""[\\/:*?"<>|]+"""), " ").trim().isNotEmpty()
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(42.dp)
                            .alpha(if (canCreate) 1f else 0.42f)
                            .then(if (canCreate) Modifier.pressScale(scale = 0.94f) else Modifier)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.22f))
                            .border(1.dp, accent.copy(alpha = 0.40f), CircleShape)
                            .clickable(
                                enabled = canCreate,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = submitNewAlbum,
                            )
                            .padding(horizontal = 15.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_create),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        // Compact 42dp single-line album list (clean hard clip, no bottom scrim)
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 1.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxListHeight),
        ) {
            items(
                items = mergedAlbums,
                key = { normalizeAlbumPath(it.relativePath).lowercase() },
            ) { album ->
                val albumNorm = normalizeAlbumPath(album.relativePath)
                val isCurrent = normalizedCurrent != null && albumNorm.equals(normalizedCurrent, ignoreCase = true)
                val isSelected = !isCurrent && selectedPath != null &&
                    normalizeAlbumPath(selectedPath!!).equals(albumNorm, ignoreCase = true)

                val rowBg = if (isSelected) accent.copy(alpha = 0.14f) else cardBg
                val rowBorder = if (isSelected) accent.copy(alpha = 0.72f) else cardBorder
                val iconBoxBg = if (isSelected) accent else accent.copy(alpha = 0.16f)
                val iconTint = if (isSelected) onAccent else accent
                val checkScale by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.52f, stiffness = 460f),
                    label = "moveRowCheckScale",
                )

                Row(
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = tween(durationMillis = 280),
                            placementSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                            fadeOutSpec = tween(durationMillis = 180),
                        )
                        .fillMaxWidth()
                        .height(42.dp)
                        .alpha(if (isCurrent) 0.42f else 1f)
                        .then(if (!isCurrent) Modifier.pressScale(scale = 0.94f) else Modifier)
                        .clip(RoundedCornerShape(15.dp))
                        .background(rowBg)
                        .border(if (isSelected) 1.2.dp else 1.dp, rowBorder, RoundedCornerShape(15.dp))
                        .clickable(
                            enabled = !isCurrent,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            haptic()
                            keyboardController?.hide()
                            selectedPath = if (isSelected) null else album.relativePath
                            popTrigger++
                        }
                        .padding(start = 7.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(iconBoxBg),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = album.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = appColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer {
                                    scaleX = checkScale
                                    scaleY = checkScale
                                },
                        )
                    } else {
                        Text(
                            text = if (isCurrent) stringResource(R.string.move_album_current) else album.count.toString(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = appColors.textSecondary.copy(alpha = 0.65f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Footer: "Cancel" pill on the left + text-only "Move" / "Move to <Album>" pill on the right
        val confirmLabel = when {
            selectedAlbum == null -> stringResource(R.string.action_move)
            itemCount <= 1 -> stringResource(R.string.move_confirm_single, selectedAlbum.name)
            else -> stringResource(R.string.move_confirm_multi, itemCount, selectedAlbum.name)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(46.dp)
                    .pressScale(scale = 0.94f)
                    .clip(CircleShape)
                    .background(if (appColors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptic()
                        keyboardController?.hide()
                        onCancel()
                    }
                    .padding(horizontal = 20.dp),
            ) {
                Text(
                    text = stringResource(R.string.dialog_cancel),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = appColors.textPrimary.copy(alpha = 0.88f),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .graphicsLayer {
                        scaleX = confirmScale
                        scaleY = confirmScale
                    }
                    .alpha(if (canConfirm) 1f else 0.45f)
                    .then(if (canConfirm) Modifier.pressScale(scale = 0.94f) else Modifier)
                    .clip(CircleShape)
                    .background(if (canConfirm) accent else cardBg)
                    .clickable(
                        enabled = canConfirm,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptic()
                        keyboardController?.hide()
                        selectedAlbum?.let { onConfirm(it.relativePath) }
                    }
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = confirmLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (canConfirm) onAccent else appColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Dock-anchored morphing Move to Album dialog.
 * Morphs straight out of the tapped "Move" pill in the Selection Dock via [LocalDockMorphOverlaySetter]
 * (same-window, flash-free) and falls back to [AnimatedGlassDialog] if no anchor bounds are provided.
 */
@Composable
fun MoveToAlbumMorphDialog(
    albums: List<Album>,
    itemCount: Int,
    anchorBounds: Rect?,
    currentRelativePath: String? = null,
    onCreateAlbum: (String) -> CompactAlbumOption?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember(albums) {
        albums.map { album ->
            CompactAlbumOption(
                name = album.name,
                relativePath = album.relativePath,
                count = album.itemCount,
            )
        }
    }
    val currentBackdrop = LocalLiquidGlassContentBackdrop.current ?: LocalLiquidGlassBackdrop.current
    var pendingPath by remember { mutableStateOf<String?>(null) }

    val resolvedDismiss: () -> Unit = {
        val path = pendingPath
        pendingPath = null
        if (path != null) onConfirm(path) else onDismiss()
    }

    val body: @Composable (dismiss: () -> Unit) -> Unit = { dismiss ->
        CompactMoveToAlbumContent(
            albums = options,
            itemCount = itemCount,
            currentRelativePath = currentRelativePath,
            onCreateAlbum = onCreateAlbum,
            onConfirm = { path ->
                pendingPath = path
                dismiss()
            },
            onCancel = dismiss,
        )
    }

    if (anchorBounds != null) {
        val setDockActionHidden = LocalDockActionHiddenSetter.current
        val dockActionBg = LocalDockActionBg.current.value
        val dockPillContent = LocalDockActionPillContent.current.value
        val dockMorphOverlaySetter = LocalDockMorphOverlaySetter.current
        if (dockMorphOverlaySetter != null) {
            val currentBody = rememberUpdatedState(body)
            val currentDismiss = rememberUpdatedState(resolvedDismiss)
            val currentPillContent = rememberUpdatedState(dockPillContent)
            val currentAnchor = rememberUpdatedState(anchorBounds)
            val currentDockBg = rememberUpdatedState(dockActionBg)
            DisposableEffect(Unit) {
                dockMorphOverlaySetter {
                    val liveAnchor = LocalDockActionBounds.current.value ?: currentAnchor.value
                    val livePillContent = LocalDockActionPillContent.current.value ?: currentPillContent.value
                    val liveDockBg = LocalDockActionBg.current.value ?: currentDockBg.value
                    MorphingGlassDialog(
                        anchorBounds = liveAnchor,
                        onDismissRequest = {
                            dockMorphOverlaySetter(null)
                            currentDismiss.value()
                        },
                        startCornerDp = 20f,
                        endCornerDp = 28f,
                        backdrop = currentBackdrop,
                        surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f),
                        restingPillColor = liveDockBg,
                        pillContent = livePillContent,
                        onPillHiddenChange = setDockActionHidden,
                        enableStepResize = false,
                        reserveFullHeight = true,
                        useInPlaceOverlay = true,
                        imeAware = false,
                    ) { dismiss ->
                        currentBody.value(dismiss)
                    }
                }
                onDispose {
                    dockMorphOverlaySetter(null)
                }
            }
        } else {
            MorphingGlassDialog(
                anchorBounds = anchorBounds,
                onDismissRequest = resolvedDismiss,
                startCornerDp = 20f,
                endCornerDp = 28f,
                backdrop = currentBackdrop,
                surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f),
                restingPillColor = dockActionBg,
                pillContent = dockPillContent,
                onPillHiddenChange = setDockActionHidden,
                enableStepResize = false,
                reserveFullHeight = true,
                imeAware = false,
            ) { dismiss ->
                body(dismiss)
            }
        }
    } else {
        AnimatedGlassDialog(onDismissRequest = resolvedDismiss) { scale ->
            val dismissDialog = LocalAnimatedDialogDismiss.current ?: resolvedDismiss
            LiquidGlassSurface(
                depth = GlassDepth.MID,
                shape = RoundedCornerShape(28.dp),
                backdrop = currentBackdrop,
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
                body(dismissDialog)
            }
        }
    }
}
