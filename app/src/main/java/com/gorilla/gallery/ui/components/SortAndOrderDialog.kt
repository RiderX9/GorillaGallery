package com.gorilla.gallery.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gorilla.gallery.R
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.GlassDepth
import com.gorilla.gallery.ui.theme.LiquidGlassSurface
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop
import com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop
import com.gorilla.gallery.ui.theme.rememberHaptic
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.geometry.Offset

enum class SortMode(@StringRes val labelRes: Int) {
    DATE_TAKEN(R.string.sort_date_taken),
    DATE_MODIFIED(R.string.sort_date_modified),
    NAME(R.string.sort_name_az),
    FILE_SIZE(R.string.sort_file_size)
}

@Composable
fun SortAndOrderDialog(
    sortMode: SortMode,
    sortAscending: Boolean,
    onDismissRequest: () -> Unit,
    onSortModeChange: (SortMode) -> Unit,
    onSortAscendingChange: (Boolean) -> Unit,
    backdrop: com.kyant.backdrop.Backdrop? = null,
    anchorCenter: Offset? = null,
    anchorBounds: Rect? = null,
    pillContent: (@Composable () -> Unit)? = null,
    onPillHiddenChange: ((Boolean) -> Unit)? = null,
) {
    val nameLabel = if (sortMode == SortMode.NAME && !sortAscending) {
        stringResource(R.string.sort_name_za)
    } else {
        stringResource(R.string.sort_name_az)
    }
    SortAndOrderDialogBase(
        options = listOf(
            stringResource(R.string.sort_date_taken) to (sortMode == SortMode.DATE_TAKEN),
            stringResource(R.string.sort_date_modified) to (sortMode == SortMode.DATE_MODIFIED),
            nameLabel to (sortMode == SortMode.NAME),
            stringResource(R.string.sort_file_size) to (sortMode == SortMode.FILE_SIZE),
        ),
        sortAscending = sortAscending,
        onSelectOption = { index ->
            when (index) {
                0 -> { onSortModeChange(SortMode.DATE_TAKEN); onSortAscendingChange(false) }
                1 -> { onSortModeChange(SortMode.DATE_MODIFIED); onSortAscendingChange(false) }
                2 -> { onSortModeChange(SortMode.NAME); onSortAscendingChange(true) }
                3 -> { onSortModeChange(SortMode.FILE_SIZE); onSortAscendingChange(false) }
            }
        },
        onSortAscendingChange = onSortAscendingChange,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        anchorCenter = anchorCenter,
        anchorBounds = anchorBounds,
        pillContent = pillContent,
        onPillHiddenChange = onPillHiddenChange,
    )
}

@Composable
fun AlbumSortAndOrderDialog(
    sortMode: com.gorilla.gallery.data.settings.AlbumSortMode,
    sortAscending: Boolean,
    onDismissRequest: () -> Unit,
    onSortModeChange: (com.gorilla.gallery.data.settings.AlbumSortMode) -> Unit,
    onSortAscendingChange: (Boolean) -> Unit,
    backdrop: com.kyant.backdrop.Backdrop? = null,
    anchorCenter: Offset? = null,
    anchorBounds: Rect? = null,
    pillContent: (@Composable () -> Unit)? = null,
    onPillHiddenChange: ((Boolean) -> Unit)? = null,
) {
    val nameLabel = if (sortMode == com.gorilla.gallery.data.settings.AlbumSortMode.NAME && !sortAscending) {
        stringResource(R.string.sort_name_za)
    } else {
        stringResource(R.string.sort_name_az)
    }
    SortAndOrderDialogBase(
        options = listOf(
            stringResource(R.string.sort_default) to (sortMode == com.gorilla.gallery.data.settings.AlbumSortMode.DEFAULT),
            stringResource(R.string.sort_date_modified) to (sortMode == com.gorilla.gallery.data.settings.AlbumSortMode.DATE_MODIFIED),
            nameLabel to (sortMode == com.gorilla.gallery.data.settings.AlbumSortMode.NAME),
            stringResource(R.string.sort_file_size) to (sortMode == com.gorilla.gallery.data.settings.AlbumSortMode.FILE_SIZE),
        ),
        sortAscending = sortAscending,
        onSelectOption = { index ->
            when (index) {
                0 -> { onSortModeChange(com.gorilla.gallery.data.settings.AlbumSortMode.DEFAULT); onSortAscendingChange(false) }
                1 -> { onSortModeChange(com.gorilla.gallery.data.settings.AlbumSortMode.DATE_MODIFIED); onSortAscendingChange(false) }
                2 -> { onSortModeChange(com.gorilla.gallery.data.settings.AlbumSortMode.NAME); onSortAscendingChange(true) }
                3 -> { onSortModeChange(com.gorilla.gallery.data.settings.AlbumSortMode.FILE_SIZE); onSortAscendingChange(false) }
            }
        },
        onSortAscendingChange = onSortAscendingChange,
        onDismissRequest = onDismissRequest,
        backdrop = backdrop,
        anchorCenter = anchorCenter,
        anchorBounds = anchorBounds,
        pillContent = pillContent,
        onPillHiddenChange = onPillHiddenChange,
    )
}

@Composable
private fun SortAndOrderDialogBase(
    options: List<Pair<String, Boolean>>,
    sortAscending: Boolean,
    onSelectOption: (Int) -> Unit,
    onSortAscendingChange: (Boolean) -> Unit,
    onDismissRequest: () -> Unit,
    backdrop: com.kyant.backdrop.Backdrop? = null,
    anchorCenter: Offset? = null,
    anchorBounds: Rect? = null,
    pillContent: (@Composable () -> Unit)? = null,
    onPillHiddenChange: ((Boolean) -> Unit)? = null,
) {
    val appColors = LocalAppColors.current
    val surfaceColor = appColors.bgSurface.copy(alpha = 0.92f)
    val resolvedBackdrop = backdrop ?: LocalLiquidGlassContentBackdrop.current ?: LocalLiquidGlassBackdrop.current

    val innerContent: @Composable (() -> Unit) -> Unit = { dismiss ->
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val accentColor = LocalDynamicColors.current.accent
        val haptic = rememberHaptic()

        var hoveredIndex by remember { mutableIntStateOf(-1) }
        var activeGroup by remember { mutableIntStateOf(-1) }
        val itemBounds = remember { mutableMapOf<Int, Rect>() } // Window coordinates
        var surfaceCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        androidx.compose.runtime.LaunchedEffect(isLandscape) {
            itemBounds.clear()
        }
        
        val getGroup = { index: Int -> if (index in 0..3) 0 else if (index in 4..5) 1 else -1 }
        
        val handleSelection = { index: Int ->
            when (index) {
                in 0..3 -> onSelectOption(index)
                4 -> onSortAscendingChange(true)
                5 -> onSortAscendingChange(false)
            }
            if (index in 0..5) {
                dismiss()
            }
        }
        val latestHandleSelection by androidx.compose.runtime.rememberUpdatedState(handleSelection)

        Box(
            modifier = Modifier
                .widthIn(min = 300.dp, max = if (isLandscape) 560.dp else 300.dp)
                .onGloballyPositioned { surfaceCoords = it }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.first()
                            
                            val surfaceC = surfaceCoords
                            if (surfaceC != null) {
                                val windowPos = surfaceC.localToWindow(change.position)
                                
                                if (!change.previousPressed && change.pressed) {
                                    // Touch Down
                                    var found = -1
                                    for ((idx, bounds) in itemBounds) {
                                        if (bounds.contains(windowPos)) {
                                            found = idx
                                            break
                                        }
                                    }
                                    if (found != -1) {
                                        activeGroup = getGroup(found)
                                        hoveredIndex = found
                                        haptic()
                                    }
                                } else if (change.previousPressed && change.pressed) {
                                    // Touch Move
                                    if (activeGroup != -1) {
                                        var found = -1
                                        for ((idx, bounds) in itemBounds) {
                                            if (bounds.contains(windowPos) && getGroup(idx) == activeGroup) {
                                                found = idx
                                                break
                                            }
                                        }
                                        if (found != hoveredIndex && found != -1) {
                                            haptic()
                                            hoveredIndex = found
                                        }
                                    }
                                } else if (change.previousPressed && !change.pressed) {
                                    // Touch Up
                                    if (hoveredIndex != -1) {
                                        latestHandleSelection(hoveredIndex)
                                    }
                                    hoveredIndex = -1
                                    activeGroup = -1
                                }
                            }
                        }
                    }
                }
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = stringResource(R.string.sort_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = DesignTokens.TextPrimary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
                )

                @Composable
                fun OptionItem(index: Int, label: String, icon: ImageVector? = null, selected: Boolean) {
                    val isHovered = hoveredIndex == index
                    val isDraggingInMyGroup = hoveredIndex != -1 && getGroup(hoveredIndex) == getGroup(index)
                    val isActive = isHovered || (selected && !isDraggingInMyGroup)
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { itemBounds[index] = it.boundsInWindow() }
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isActive) accentColor.copy(alpha = if (isHovered) 0.25f else 0.15f) else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontSize = 17.sp,
                            color = if (isActive) accentColor else appColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isActive) accentColor else appColors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (isLandscape) {
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.sort_by_label), color = DesignTokens.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            options.forEachIndexed { idx, (label, selected) ->
                                OptionItem(idx, label, selected = selected)
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Text(stringResource(R.string.sort_order_label), color = DesignTokens.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            OptionItem(4, stringResource(R.string.sort_asc), Icons.Rounded.ArrowUpward, selected = sortAscending)
                            OptionItem(5, stringResource(R.string.sort_desc), Icons.Rounded.ArrowDownward, selected = !sortAscending)

                            Spacer(modifier = Modifier.weight(1f))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                DialogPillButton(
                                    text = stringResource(R.string.action_close),
                                    onClick = dismiss
                                )
                            }
                        }
                    }
                } else {
                    Text(stringResource(R.string.sort_by_label), color = DesignTokens.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    options.forEachIndexed { idx, (label, selected) ->
                        OptionItem(idx, label, selected = selected)
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.sort_order_label), color = DesignTokens.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    OptionItem(4, stringResource(R.string.sort_asc), Icons.Rounded.ArrowUpward, selected = sortAscending)
                    OptionItem(5, stringResource(R.string.sort_desc), Icons.Rounded.ArrowDownward, selected = !sortAscending)

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        DialogPillButton(
                            text = stringResource(R.string.action_close),
                            onClick = dismiss
                        )
                    }
                }
            }
        }
    }

    if (anchorBounds != null) {
        MorphingGlassDialog(
            anchorBounds = anchorBounds,
            onDismissRequest = onDismissRequest,
            backdrop = resolvedBackdrop,
            surfaceColor = surfaceColor,
            pillContent = pillContent,
            onPillHiddenChange = onPillHiddenChange,
            content = innerContent,
        )
    } else if (anchorCenter != null) {
        GenieGlassDialog(
            anchorCenter = anchorCenter,
            onDismissRequest = onDismissRequest,
        ) { genieModifier, dismiss ->
            LiquidGlassSurface(
                depth = GlassDepth.MID,
                shape = RoundedCornerShape(28.dp),
                backdrop = resolvedBackdrop,
                surfaceColor = surfaceColor,
                saturationOverride = 1.55f,
                tintAlphaOverride = 0.07f,
                modifier = genieModifier,
            ) {
                innerContent(dismiss)
            }
        }
    } else {
        AnimatedGlassDialog(onDismissRequest = onDismissRequest) { scale ->
            LiquidGlassSurface(
                depth = GlassDepth.MID,
                shape = RoundedCornerShape(28.dp),
                backdrop = resolvedBackdrop,
                surfaceColor = surfaceColor,
                saturationOverride = 1.55f,
                tintAlphaOverride = 0.07f,
                modifier = Modifier.scale(scale),
            ) {
                innerContent(onDismissRequest)
            }
        }
    }
}
