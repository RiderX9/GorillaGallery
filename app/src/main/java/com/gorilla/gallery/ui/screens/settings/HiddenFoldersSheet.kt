package com.gorilla.gallery.ui.screens.settings

import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gorilla.gallery.R
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.GlassDepth
import com.gorilla.gallery.ui.theme.LiquidGlassSurface
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop
import com.gorilla.gallery.ui.theme.SheetShape
import com.gorilla.gallery.ui.theme.pressScale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private data class FolderEntry(
    val normalizedPath: String,
    val displayPath: String,
    val name: String,
    val itemCount: Int,
)

@Composable
fun HiddenFoldersSheet(
    app: AppViewModel,
    onDismiss: () -> Unit,
) {
    val allItems by app.allMediaItems.collectAsStateWithLifecycle()
    val excludedFolders by app.excludedFolders.collectAsStateWithLifecycle()
    val legacyDeletedAlbums by app.container.albumRepository.hiddenAlbumKeys.collectAsStateWithLifecycle()
    val appColors = LocalAppColors.current
    val accent = LocalDynamicColors.current.accent
    val contentBackdrop = LocalLiquidGlassContentBackdrop.current

    val initialHiddenOnOpen = remember { excludedFolders }
    val folders = remember(allItems, initialHiddenOnOpen, legacyDeletedAlbums) {
        val grouped = LinkedHashMap<String, Pair<String, MutableList<com.gorilla.gallery.data.model.MediaItem>>>()
        for (item in allItems) {
            val cleanPath = item.relativePath.trim().trimEnd('/')
            if (cleanPath.isEmpty()) continue
            val norm = cleanPath.lowercase()
            if (norm in legacyDeletedAlbums && norm !in initialHiddenOnOpen) continue
            val bucket = grouped.getOrPut(norm) { cleanPath to mutableListOf() }
            bucket.second.add(item)
        }
        for (hiddenNorm in initialHiddenOnOpen) {
            if (hiddenNorm !in grouped) {
                grouped[hiddenNorm] = hiddenNorm to mutableListOf()
            }
        }
        grouped.entries.map { (norm, pair) ->
            val (displayPath, items) = pair
            val name = items.firstOrNull()?.bucketName?.takeIf { it.isNotBlank() && it != "Unknown" }
                ?: displayPath.substringAfterLast('/').ifBlank { displayPath }
            FolderEntry(
                normalizedPath = norm,
                displayPath = displayPath,
                name = name,
                itemCount = items.size,
            )
        }.sortedWith(
            compareByDescending<FolderEntry> { it.normalizedPath in initialHiddenOnOpen }
                .thenBy { it.name.lowercase() }
        )
    }

    val hiddenCount = folders.count { it.normalizedPath in excludedFolders }
    val subtitleText = when (hiddenCount) {
        0 -> stringResource(R.string.setting_hidden_folders_desc)
        1 -> stringResource(R.string.setting_hidden_folders_count_one)
        else -> stringResource(R.string.setting_hidden_folders_count_other, hiddenCount)
    }

    var showDialog by remember { mutableStateOf(true) }
    var isClosing by remember { mutableStateOf(false) }
    var sheetHeightPx by remember { mutableIntStateOf(0) }
    val slideProgress = remember { Animatable(0f) } // 0f = hidden below, 1f = fully shown
    val dragOffsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val dismissWithAnimation: () -> Unit = {
        if (!isClosing) {
            isClosing = true
        }
    }

    if (showDialog) {
        Dialog(
            onDismissRequest = dismissWithAnimation,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                dialogWindow?.setDimAmount(0f)
            }

            LaunchedEffect(Unit) {
                snapshotFlow { sheetHeightPx }.first { it > 0 }
                withFrameNanos {}
                if (!isClosing) {
                    slideProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 280,
                            easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                        ),
                    )
                }
            }

            val extraBottomPadding = 6.dp
            val extraBottomPx = with(LocalDensity.current) { extraBottomPadding.toPx() }

            LaunchedEffect(isClosing) {
                if (isClosing) {
                    val h = (sheetHeightPx.toFloat() + extraBottomPx).coerceAtLeast(1f)
                    val currentOffset = ((1f - slideProgress.value) * h + dragOffsetY.value).coerceIn(0f, h)
                    val startProgress = (1f - currentOffset / h).coerceIn(0f, 1f)
                    dragOffsetY.snapTo(0f)
                    slideProgress.snapTo(startProgress)
                    slideProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    )
                    showDialog = false
                    onDismiss()
                }
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                // Scrim backdrop (fades smoothly with sheet position)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val h = sheetHeightPx.toFloat().coerceAtLeast(1f)
                            val dragRatio = (dragOffsetY.value / h).coerceIn(0f, 1f)
                            val visibility = (slideProgress.value * (1f - dragRatio)).coerceIn(0f, 1f)
                            alpha = visibility
                        }
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = dismissWithAnimation,
                        ),
                )

                // Liquid-glass bottom sheet surface
                LiquidGlassSurface(
                    depth = GlassDepth.MID,
                    shape = SheetShape,
                    shadow = false,
                    surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f),
                    tintAlphaOverride = 0.07f,
                    saturationOverride = 1.55f,
                    enableLens = false,
                    backdrop = contentBackdrop,
                    modifier = Modifier
                        .statusBarsPadding()
                        .fillMaxWidth()
                        .onSizeChanged { sheetHeightPx = it.height }
                        .graphicsLayer {
                            val h = sheetHeightPx.toFloat()
                            if (h <= 0f) {
                                alpha = 0f
                            } else {
                                alpha = 1f
                                translationY = ((1f - slideProgress.value) * (h + extraBottomPx) + dragOffsetY.value).coerceAtLeast(0f)
                            }
                        }
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height - extraBottomPadding.roundToPx()) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = extraBottomPadding)
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        // Top drag handle + header — ONLY this zone drags/dismisses the sheet
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    enabled = !isClosing,
                                    state = rememberDraggableState { delta ->
                                        scope.launch {
                                            dragOffsetY.snapTo((dragOffsetY.value + delta).coerceAtLeast(0f))
                                        }
                                    },
                                    onDragStopped = { velocity ->
                                        val threshold = sheetHeightPx * 0.25f
                                        if (dragOffsetY.value > threshold || velocity > 900f) {
                                            dismissWithAnimation()
                                        } else {
                                            scope.launch {
                                                dragOffsetY.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                        stiffness = 420f,
                                                    ),
                                                )
                                            }
                                        }
                                    },
                                ),
                        ) {
                            // Centered drag handle
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(top = 8.dp)
                                    .size(width = 32.dp, height = 4.dp)
                                    .background(
                                        color = if (appColors.isDark) {
                                            DesignTokens.BgGlassStrong
                                        } else {
                                            Color.Black.copy(alpha = 0.28f)
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                    ),
                            )

                            // Header
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.16f)),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.setting_hidden_folders),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = appColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = subtitleText,
                                        fontSize = 12.5.sp,
                                        color = appColors.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Folder list card + Close button (zero sheet-drag listener here)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .heightIn(min = 100.dp, max = 380.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (appColors.isDark) Color.White.copy(alpha = 0.06f)
                                        else Color.Black.copy(alpha = 0.04f)
                                    ),
                            ) {
                                if (folders.isEmpty()) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 36.dp, horizontal = 20.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.hidden_folders_empty),
                                            fontSize = 14.sp,
                                            color = appColors.textSecondary,
                                        )
                                    }
                                } else {
                                    val scrollState = rememberScrollState()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .verticalScroll(scrollState),
                                    ) {
                                        folders.forEachIndexed { index, folder ->
                                            val isHidden = folder.normalizedPath in excludedFolders
                                            val countLabel = if (folder.itemCount == 1) {
                                                stringResource(R.string.album_item_count, 1)
                                            } else {
                                                stringResource(R.string.album_items_count, folder.itemCount)
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        app.setFolderHidden(folder.normalizedPath, !isHidden)
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                            ) {
                                                Icon(
                                                    imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Folder,
                                                    contentDescription = null,
                                                    tint = if (isHidden) accent else appColors.textSecondary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = folder.name,
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = if (isHidden) appColors.textPrimary else appColors.textPrimary.copy(alpha = 0.9f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "$countLabel · ${folder.displayPath}",
                                                        fontSize = 11.5.sp,
                                                        color = appColors.textSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Switch(
                                                    checked = isHidden,
                                                    onCheckedChange = { checked ->
                                                        app.setFolderHidden(folder.normalizedPath, checked)
                                                    },
                                                )
                                            }
                                            if (index < folders.lastIndex) {
                                                HorizontalDivider(
                                                    color = if (appColors.isDark) Color.White.copy(alpha = 0.08f)
                                                    else Color.Black.copy(alpha = 0.06f),
                                                    modifier = Modifier.padding(horizontal = 14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Close pill button
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .pressScale()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(accent)
                                    .clickable { dismissWithAnimation() },
                            ) {
                                Text(
                                    text = stringResource(R.string.action_close),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (accent.luminance() > 0.5f) Color(0xFF111111) else Color.White,
                                )
                            }

                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}
