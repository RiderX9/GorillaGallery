package com.gorilla.gallery.ui.components

import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gorilla.gallery.R
import com.gorilla.gallery.ui.theme.kernelSuGlassBackdrop
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop
import com.gorilla.gallery.ui.theme.pressScale
import com.gorilla.gallery.ui.theme.rememberHaptic

import com.kyant.backdrop.Backdrop

@Composable
fun SelectionActionBar(
    count: Int,
    allSelected: Boolean = false,
    onSelectAll: () -> Unit = {},
    onShare: () -> Unit,
    onFavorite: () -> Unit,
    onSecure: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
) {
    val surfaceOpacity = com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassSurfaceOpacity.current
    val deleteTint = if (LocalAppColors.current.isDark) Color(0xFFFF3B30) else Color(0xFFE50012)
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .wrapContentWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 16.dp)
            .kernelSuGlassBackdrop(
                backdrop = backdrop ?: LocalLiquidGlassContentBackdrop.current ?: com.kyant.backdrop.backdrops.rememberLayerBackdrop(),
                shape = RoundedCornerShape(percent = 50),
                surfaceAlphaOverride = surfaceOpacity
            )
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.selection_count, count),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = LocalAppColors.current.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val interaction = remember { MutableInteractionSource() }
                Text(
                    text = if (allSelected) stringResource(R.string.action_deselect_all) else stringResource(R.string.action_select_all),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LocalDynamicColors.current.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .pressScale(scale = 0.94f)
                        .clickable(interactionSource = interaction, indication = null) { onSelectAll() }
                        .padding(top = 2.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(19.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionIcon(Icons.Rounded.Share, stringResource(R.string.action_share), onShare)
                ActionIcon(Icons.Rounded.Favorite, stringResource(R.string.action_favorite), onFavorite)
                ActionIcon(Icons.Rounded.Lock, stringResource(R.string.action_lock), onSecure)
                ActionIcon(Icons.Rounded.Delete, stringResource(R.string.action_delete), onDelete, tint = deleteTint)
            }
        }
    }
}

@Composable
private fun ActionIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.Unspecified
) {
    val actualTint = if (tint == Color.Unspecified) LocalAppColors.current.textPrimary else tint
    val interaction = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    val setBounds = LocalDockActionBoundsSetter.current
    val setActiveKey = LocalDockActionActiveKeySetter.current
    val setBg = LocalDockActionBgSetter.current
    val setPillContent = LocalDockActionPillContentSetter.current
    val isHidden = LocalDockActionHiddenKey.current.value == label
    val iconBounds = remember { arrayOfNulls<androidx.compose.ui.geometry.Rect>(1) }
    Icon(
        icon,
        contentDescription = label,
        tint = actualTint,
        modifier = Modifier
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInWindow()
                iconBounds[0] = bounds
                if (isHidden) {
                    setBounds?.invoke(bounds)
                }
            }
            .graphicsLayer { this.alpha = if (isHidden) 0f else 1f }
            .pressScale(scale = 0.92f)
            .clickable(interaction, indication = null) {
                haptic()
                setBounds?.invoke(iconBounds[0])
                setActiveKey?.invoke(label)
                setBg?.invoke(null)
                setPillContent?.invoke {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = actualTint,
                        modifier = Modifier.size(26.dp),
                    )
                }
                onClick()
            }
            .size(26.dp),
    )
}

@Composable
fun InternalSelectionActionBar(
    count: Int,
    allSelected: Boolean = false,
    onSelectAll: () -> Unit = {},
    onShare: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    restoreLabel: String = stringResource(R.string.action_restore),
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
) {
    val surfaceOpacity = com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassSurfaceOpacity.current
    val deleteTint = if (LocalAppColors.current.isDark) Color(0xFFFF3B30) else Color(0xFFE50012)
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .wrapContentWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 16.dp)
            .kernelSuGlassBackdrop(
                backdrop = backdrop ?: LocalLiquidGlassContentBackdrop.current ?: com.kyant.backdrop.backdrops.rememberLayerBackdrop(),
                shape = RoundedCornerShape(percent = 50),
                surfaceAlphaOverride = surfaceOpacity
            )
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.selection_count, count),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = LocalAppColors.current.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val interaction = remember { MutableInteractionSource() }
                Text(
                    text = if (allSelected) stringResource(R.string.action_deselect_all) else stringResource(R.string.action_select_all),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LocalDynamicColors.current.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .pressScale(scale = 0.94f)
                        .clickable(interactionSource = interaction, indication = null) { onSelectAll() }
                        .padding(top = 2.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(19.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionIcon(Icons.Rounded.Share, stringResource(R.string.action_share), onShare)
                ActionIcon(Icons.Rounded.RestoreFromTrash, restoreLabel, onRestore)
                ActionIcon(Icons.Rounded.Delete, stringResource(R.string.action_delete), onDelete, tint = deleteTint)
            }
        }
    }
}

data class DockCustomTile(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val isDestructive: Boolean = false,
    val isHighlighted: Boolean = false,
    val onClick: () -> Unit,
)

data class SelectionDockData(
    val count: Int = 0,
    val allSelected: Boolean = false,
    val allFavorited: Boolean = false,
    val titleOverride: String? = null,
    val showBackIcon: Boolean = false,
    val onCancel: () -> Unit,
    val onSelectAll: () -> Unit = {},
    val onShare: (() -> Unit)? = null,
    val onMove: (() -> Unit)? = null,
    val onFavorite: (() -> Unit)? = null,
    val onSecure: (() -> Unit)? = null,
    val onRestore: (() -> Unit)? = null,
    val restoreLabel: String? = null,
    val onDelete: (() -> Unit)? = null,
    val customTiles: List<DockCustomTile>? = null,
)

val LocalSelectionDockSetter = staticCompositionLocalOf<((SelectionDockData?) -> Unit)?>(defaultFactory = { null })
val LocalDockActionBounds = staticCompositionLocalOf<androidx.compose.runtime.State<androidx.compose.ui.geometry.Rect?>> { androidx.compose.runtime.mutableStateOf(null) }
val LocalDockActionBoundsSetter = staticCompositionLocalOf<((androidx.compose.ui.geometry.Rect?) -> Unit)?> { null }
val LocalDockActionHiddenKey = staticCompositionLocalOf<androidx.compose.runtime.State<String?>> { androidx.compose.runtime.mutableStateOf(null) }
val LocalDockActionActiveKeySetter = staticCompositionLocalOf<((String?) -> Unit)?> { null }
val LocalDockActionHiddenSetter = staticCompositionLocalOf<((Boolean) -> Unit)?> { null }
val LocalDockActionBg = staticCompositionLocalOf<androidx.compose.runtime.State<Color?>> { androidx.compose.runtime.mutableStateOf(null) }
val LocalDockActionBgSetter = staticCompositionLocalOf<((Color?) -> Unit)?> { null }
val LocalDockActionPillContent = staticCompositionLocalOf<androidx.compose.runtime.State<(@Composable () -> Unit)?>> { androidx.compose.runtime.mutableStateOf(null) }
val LocalDockActionPillContentSetter = staticCompositionLocalOf<(((@Composable () -> Unit)?) -> Unit)?> { null }
val LocalDockMorphOverlaySetter = staticCompositionLocalOf<(((@Composable () -> Unit)?) -> Unit)?> { null }

@Composable
fun BindSelectionDockEffect(
    selectionMode: Boolean,
    vararg keys: Any?,
    buildData: () -> SelectionDockData,
): Boolean {
    val setSelectionDock = LocalSelectionDockSetter.current
    androidx.compose.runtime.LaunchedEffect(selectionMode, setSelectionDock, *keys) {
        if (setSelectionDock != null) {
            setSelectionDock(if (selectionMode) buildData() else null)
        }
    }
    androidx.compose.runtime.DisposableEffect(setSelectionDock) {
        onDispose { setSelectionDock?.invoke(null) }
    }
    return setSelectionDock != null
}

@Composable
fun SelectionDockPanel(
    data: SelectionDockData,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
) {
    val appColors = LocalAppColors.current
    val accent = LocalDynamicColors.current.accent
    val haptic = rememberHaptic()
    val deleteTint = if (appColors.isDark) Color(0xFFFF8A7E) else Color(0xFFE50012)
    val deleteBg = if (appColors.isDark) Color(0xFFFF5042).copy(alpha = 0.17f) else Color(0xFFE50012).copy(alpha = 0.12f)
    val cardBg = if (appColors.isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
    val favColor = Color(0xFFFF6F91)
    val hasMoreSubmenu = data.customTiles == null && data.onMove != null && (data.onFavorite != null || data.onSecure != null)
    val activeHiddenKey = LocalDockActionHiddenKey.current.value
    val favLabelForRestore = stringResource(R.string.action_favorite)
    val lockLabelForRestore = stringResource(R.string.action_lock)
    var showMorePage by remember {
        mutableStateOf(hasMoreSubmenu && (activeHiddenKey == favLabelForRestore || activeHiddenKey == lockLabelForRestore))
    }
    LaunchedEffect(hasMoreSubmenu, data.count == 0) {
        if (!hasMoreSubmenu || data.count == 0) showMorePage = false
    }
    val effectiveBackIcon = data.showBackIcon || showMorePage

    val selectAllPill: @Composable (Modifier) -> Unit = { pillModifier ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = pillModifier
                .height(40.dp)
                .pressScale(scale = 0.92f)
                .clip(CircleShape)
                .background(accent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    haptic()
                    data.onSelectAll()
                }
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = if (data.allSelected) stringResource(R.string.action_deselect_all) else stringResource(R.string.action_select_all),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (accent.luminance() > 0.5f) Color(0xFF1C1D08) else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    val fillVerticalCustom = vertical && data.customTiles != null

    Column(
        modifier = modifier
            .then(
                if (fillVerticalCustom) {
                    Modifier.fillMaxSize().padding(10.dp)
                } else if (vertical) {
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(8.dp)
                } else {
                    Modifier.fillMaxWidth().padding(10.dp)
                }
            ),
        verticalArrangement = Arrangement.spacedBy(if (vertical && !fillVerticalCustom) 8.dp else 10.dp),
    ) {
        // Top row: ×/‹ button, "N Selected" or album name, and (in portrait) Select all pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .pressScale(scale = 0.90f)
                    .clip(CircleShape)
                    .background(if (appColors.isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.08f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptic()
                        if (showMorePage) {
                            showMorePage = false
                        } else {
                            data.onCancel()
                        }
                    },
            ) {
                Icon(
                    imageVector = if (effectiveBackIcon) Icons.Rounded.ChevronLeft else Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.dialog_cancel),
                    tint = appColors.textPrimary,
                    modifier = Modifier.size(if (effectiveBackIcon) 24.dp else 20.dp),
                )
            }

            val titleText = data.titleOverride ?: stringResource(R.string.selection_count, data.count)
            androidx.compose.animation.AnimatedContent(
                targetState = titleText to effectiveBackIcon,
                transitionSpec = {
                    val dir = if (targetState.second) 1 else -1
                    (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(240)) { dir * it / 4 } +
                        androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(240)))
                        .togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)))
                },
                modifier = Modifier.weight(1f),
                label = "dockTitle",
            ) { (text, _) ->
                Text(
                    text = text,
                    fontSize = if (vertical) 15.sp else 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = appColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (data.titleOverride == null && !vertical) {
                selectAllPill(Modifier)
            }
        }

        if (data.titleOverride == null && vertical) {
            selectAllPill(Modifier.fillMaxWidth())
        }

        // Action cards: horizontal row in portrait, vertical list in landscape
        val customTiles = data.customTiles
        if (customTiles != null) {
            androidx.compose.animation.AnimatedContent(
                targetState = data.showBackIcon to customTiles,
                contentKey = { it.first },
                transitionSpec = {
                    val dir = if (targetState.first) 1 else -1
                    (androidx.compose.animation.slideInHorizontally(
                        androidx.compose.animation.core.tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                    ) { dir * it / 3 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(240)))
                        .togetherWith(
                            androidx.compose.animation.slideOutHorizontally(
                                androidx.compose.animation.core.tween(200)
                            ) { -dir * it / 4 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140))
                        )
                },
                modifier = if (fillVerticalCustom) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth(),
                label = "dockCustomTiles",
            ) { (_, tiles) ->
                if (vertical) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tiles.forEach { tile ->
                            val tileTint = when {
                                tile.isDestructive -> deleteTint
                                tile.isHighlighted -> accent
                                else -> appColors.textPrimary
                            }
                            val tileBg = if (tile.isDestructive) deleteBg else cardBg
                            DockActionTile(
                                icon = tile.icon,
                                label = tile.label,
                                tint = tileTint,
                                background = tileBg,
                                enabled = tile.enabled,
                                vertical = true,
                                fillHeight = true,
                                onClick = tile.onClick,
                                modifier = Modifier.fillMaxWidth().weight(1f),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tiles.forEach { tile ->
                            val tileTint = when {
                                tile.isDestructive -> deleteTint
                                tile.isHighlighted -> accent
                                else -> appColors.textPrimary
                            }
                            val tileBg = if (tile.isDestructive) deleteBg else cardBg
                            DockActionTile(
                                icon = tile.icon,
                                label = tile.label,
                                tint = tileTint,
                                background = tileBg,
                                enabled = tile.enabled,
                                onClick = tile.onClick,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        } else if (hasMoreSubmenu) {
            androidx.compose.animation.AnimatedContent(
                targetState = showMorePage,
                transitionSpec = {
                    val dir = if (targetState) 1 else -1
                    (androidx.compose.animation.slideInHorizontally(
                        androidx.compose.animation.core.tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                    ) { dir * it / 3 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(240)))
                        .togetherWith(
                            androidx.compose.animation.slideOutHorizontally(
                                androidx.compose.animation.core.tween(200)
                            ) { -dir * it / 4 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140))
                        )
                },
                modifier = Modifier.fillMaxWidth(),
                label = "dockMoreSubmenu",
            ) { isMore ->
                if (vertical) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (!isMore) {
                            data.onShare?.let { onShare ->
                                DockActionTile(
                                    icon = Icons.Rounded.Share,
                                    label = stringResource(R.string.action_share),
                                    tint = appColors.textPrimary,
                                    background = cardBg,
                                    vertical = true,
                                    onClick = onShare,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            data.onMove?.let { onMove ->
                                DockActionTile(
                                    icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                                    label = stringResource(R.string.action_move),
                                    tint = appColors.textPrimary,
                                    background = cardBg,
                                    vertical = true,
                                    onClick = onMove,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            data.onDelete?.let { onDelete ->
                                DockActionTile(
                                    icon = Icons.Rounded.Delete,
                                    label = stringResource(R.string.action_delete),
                                    tint = deleteTint,
                                    background = deleteBg,
                                    vertical = true,
                                    onClick = onDelete,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            DockActionTile(
                                icon = Icons.Rounded.MoreHoriz,
                                label = stringResource(R.string.action_more),
                                tint = appColors.textPrimary,
                                background = cardBg,
                                vertical = true,
                                onClick = { showMorePage = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            data.onFavorite?.let { onFavorite ->
                                DockActionTile(
                                    icon = if (data.allFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    label = stringResource(R.string.action_favorite),
                                    tint = if (data.allFavorited) favColor else appColors.textPrimary,
                                    background = cardBg,
                                    vertical = true,
                                    fillHeight = true,
                                    onClick = onFavorite,
                                    modifier = Modifier.fillMaxWidth().height(97.dp),
                                )
                            }
                            data.onSecure?.let { onSecure ->
                                DockActionTile(
                                    icon = Icons.Rounded.Lock,
                                    label = stringResource(R.string.action_lock),
                                    tint = appColors.textPrimary,
                                    background = cardBg,
                                    vertical = true,
                                    fillHeight = true,
                                    onClick = onSecure,
                                    modifier = Modifier.fillMaxWidth().height(97.dp),
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!isMore) {
                            data.onShare?.let { onShare ->
                                DockActionTile(
                                    icon = Icons.Rounded.Share,
                                    label = stringResource(R.string.action_share),
                                    tint = appColors.textPrimary,
                                    background = cardBg,
                                    onClick = onShare,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            data.onMove?.let { onMove ->
                                DockActionTile(
                                    icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                                    label = stringResource(R.string.action_move),
                                    tint = appColors.textPrimary,
                                    background = cardBg,
                                    onClick = onMove,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            data.onDelete?.let { onDelete ->
                                DockActionTile(
                                    icon = Icons.Rounded.Delete,
                                    label = stringResource(R.string.action_delete),
                                    tint = deleteTint,
                                    background = deleteBg,
                                    onClick = onDelete,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            DockActionTile(
                                icon = Icons.Rounded.MoreHoriz,
                                label = stringResource(R.string.action_more),
                                tint = appColors.textPrimary,
                                background = cardBg,
                                onClick = { showMorePage = true },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            data.onFavorite?.let { onFavorite ->
                                DockActionTile(
                                    icon = if (data.allFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    label = stringResource(R.string.action_favorite),
                                    tint = if (data.allFavorited) favColor else appColors.textPrimary,
                                    background = cardBg,
                                    onClick = onFavorite,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            data.onSecure?.let { onSecure ->
                                DockActionTile(
                                    icon = Icons.Rounded.Lock,
                                    label = stringResource(R.string.action_lock),
                                    tint = appColors.textPrimary,
                                    background = cardBg,
                                    onClick = onSecure,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        } else if (vertical) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                data.onShare?.let { onShare ->
                    DockActionTile(
                        icon = Icons.Rounded.Share,
                        label = stringResource(R.string.action_share),
                        tint = appColors.textPrimary,
                        background = cardBg,
                        vertical = true,
                        onClick = onShare,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                data.onRestore?.let { onRestore ->
                    DockActionTile(
                        icon = Icons.Rounded.RestoreFromTrash,
                        label = data.restoreLabel ?: stringResource(R.string.action_restore),
                        tint = appColors.textPrimary,
                        background = cardBg,
                        vertical = true,
                        onClick = onRestore,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                data.onFavorite?.let { onFavorite ->
                    DockActionTile(
                        icon = if (data.allFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        label = stringResource(R.string.action_favorite),
                        tint = if (data.allFavorited) favColor else appColors.textPrimary,
                        background = cardBg,
                        vertical = true,
                        onClick = onFavorite,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                data.onSecure?.let { onSecure ->
                    DockActionTile(
                        icon = Icons.Rounded.Lock,
                        label = stringResource(R.string.action_lock),
                        tint = appColors.textPrimary,
                        background = cardBg,
                        vertical = true,
                        onClick = onSecure,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                data.onDelete?.let { onDelete ->
                    DockActionTile(
                        icon = Icons.Rounded.Delete,
                        label = stringResource(R.string.action_delete),
                        tint = deleteTint,
                        background = deleteBg,
                        vertical = true,
                        onClick = onDelete,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                data.onShare?.let { onShare ->
                    DockActionTile(
                        icon = Icons.Rounded.Share,
                        label = stringResource(R.string.action_share),
                        tint = appColors.textPrimary,
                        background = cardBg,
                        onClick = onShare,
                        modifier = Modifier.weight(1f),
                    )
                }
                data.onRestore?.let { onRestore ->
                    DockActionTile(
                        icon = Icons.Rounded.RestoreFromTrash,
                        label = data.restoreLabel ?: stringResource(R.string.action_restore),
                        tint = appColors.textPrimary,
                        background = cardBg,
                        onClick = onRestore,
                        modifier = Modifier.weight(1f),
                    )
                }
                data.onFavorite?.let { onFavorite ->
                    DockActionTile(
                        icon = if (data.allFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        label = stringResource(R.string.action_favorite),
                        tint = if (data.allFavorited) favColor else appColors.textPrimary,
                        background = cardBg,
                        onClick = onFavorite,
                        modifier = Modifier.weight(1f),
                    )
                }
                data.onSecure?.let { onSecure ->
                    DockActionTile(
                        icon = Icons.Rounded.Lock,
                        label = stringResource(R.string.action_lock),
                        tint = appColors.textPrimary,
                        background = cardBg,
                        onClick = onSecure,
                        modifier = Modifier.weight(1f),
                    )
                }
                data.onDelete?.let { onDelete ->
                    DockActionTile(
                        icon = Icons.Rounded.Delete,
                        label = stringResource(R.string.action_delete),
                        tint = deleteTint,
                        background = deleteBg,
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DockActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    background: Color,
    enabled: Boolean = true,
    vertical: Boolean = false,
    fillHeight: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHaptic()
    val alpha = if (enabled) 1f else 0.32f
    val setBounds = LocalDockActionBoundsSetter.current
    val setActiveKey = LocalDockActionActiveKeySetter.current
    val setBg = LocalDockActionBgSetter.current
    val setPillContent = LocalDockActionPillContentSetter.current
    val isHidden = LocalDockActionHiddenKey.current.value == label
    val tileBounds = remember { arrayOfNulls<androidx.compose.ui.geometry.Rect>(1) }
    val boundsModifier = Modifier
        .onGloballyPositioned { coords ->
            val bounds = coords.boundsInWindow()
            tileBounds[0] = bounds
            if (isHidden) {
                setBounds?.invoke(bounds)
            }
        }
        .graphicsLayer { this.alpha = if (isHidden) 0f else 1f }
    val pillInnerContent: @Composable () -> Unit = {
        if (vertical) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint.copy(alpha = tint.alpha * alpha),
                    modifier = Modifier.size(if (fillHeight) 22.dp else 20.dp),
                )
                Text(
                    text = label,
                    fontSize = if (fillHeight) 15.sp else 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = tint.copy(alpha = tint.alpha * alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint.copy(alpha = tint.alpha * alpha),
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = label,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = tint.copy(alpha = tint.alpha * alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    LaunchedEffect(isHidden, vertical, fillHeight) {
        if (isHidden) {
            setPillContent?.invoke(pillInnerContent)
            setBg?.invoke(background)
            tileBounds[0]?.let { setBounds?.invoke(it) }
        }
    }

    if (vertical) {
        Box(
            modifier = modifier
                .then(boundsModifier)
                .then(if (fillHeight) Modifier else Modifier.height(46.dp))
                .then(if (enabled) Modifier.pressScale(scale = 0.94f) else Modifier)
                .clip(RoundedCornerShape(16.dp))
                .background(background.copy(alpha = background.alpha * alpha))
                .clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    haptic()
                    setBounds?.invoke(tileBounds[0])
                    setActiveKey?.invoke(label)
                    setBg?.invoke(background)
                    setPillContent?.invoke(pillInnerContent)
                    onClick()
                },
        ) {
            pillInnerContent()
        }
    } else {
        Box(
            modifier = modifier
                .then(boundsModifier)
                .height(66.dp)
                .then(if (enabled) Modifier.pressScale(scale = 0.92f) else Modifier)
                .clip(RoundedCornerShape(20.dp))
                .background(background.copy(alpha = background.alpha * alpha))
                .clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    haptic()
                    setBounds?.invoke(tileBounds[0])
                    setActiveKey?.invoke(label)
                    setBg?.invoke(background)
                    setPillContent?.invoke(pillInnerContent)
                    onClick()
                },
        ) {
            pillInnerContent()
        }
    }
}
