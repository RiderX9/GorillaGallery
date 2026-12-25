package com.gorilla.gallery.ui.components

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.scale

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.pressScale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.List
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import com.gorilla.gallery.ui.screens.viewer.MORPH_COMPOSITE_RESTING_OVER_GLASS
import com.gorilla.gallery.ui.screens.viewer.StationaryPureBlurBackdrop
import com.gorilla.gallery.ui.screens.viewer.SubRectRoundedShape
import com.gorilla.gallery.ui.screens.viewer.buildMorphLiquidGlassRenderEffect
import com.gorilla.gallery.ui.screens.viewer.drawMorphGlassRim
import com.gorilla.gallery.ui.screens.viewer.rememberMorphGlassRuntimeShader
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassIntensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import android.view.WindowManager
import kotlin.math.roundToInt
import androidx.compose.ui.res.vectorResource

import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Share
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.res.stringResource
import com.gorilla.gallery.R

@Composable
fun AlbumHeader(
    title: String,
    eyebrow: String,
    countText: String,
    onBack: (() -> Unit)?,
    onSelectToggle: (() -> Unit)? = null,
    customActionText: String? = null,
    onCustomAction: (() -> Unit)? = null,
    isSelectionMode: Boolean = false,
    headerActions: @Composable (() -> Unit)? = null,
    searchQuery: String = "",
    onSearchQueryChange: ((String) -> Unit)? = null,
    onSelectAll: (() -> Unit)? = null,
    onRenameAlbum: ((String) -> Unit)? = null,
    onShareAlbum: (() -> Unit)? = null,
    onExportAlbum: (() -> Unit)? = null,
    sortMode: SortMode = SortMode.DATE_TAKEN,
    onSortModeChange: ((SortMode) -> Unit)? = null,
    sortAscending: Boolean = false,
    onSortAscendingChange: ((Boolean) -> Unit)? = null,
    filters: List<String> = emptyList(),
    selectedFilter: String = "",
    onFilterSelected: (String) -> Unit = {},
    backdrop: com.kyant.backdrop.Backdrop?,
    modifier: Modifier = Modifier,
    showMoreMenu: Boolean = true,
    hideRightPillExternal: Boolean = false,
    onRightPillBoundsChanged: ((Rect) -> Unit)? = null,
    onRightPillContent: ((@Composable () -> Unit) -> Unit)? = null,
) {
    val appColors = LocalAppColors.current
    val accentColor = com.gorilla.gallery.ui.theme.LocalDynamicColors.current.accent
    
    // Fallback colors for dark/light mode matching HTML design
    val successColor = Color(0xFF34d399) 
    
    var isSearchActive by remember { mutableStateOf(false) }
    var isMenuOpen by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var hideSortPill by remember { mutableStateOf(false) }
    var hideMoreButton by remember { mutableStateOf(false) }
    var sortAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var moreAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    val showAlbumFilterRow = com.gorilla.gallery.ui.theme.LocalAppSettings.current.showAlbumFilterRow
    val frostedTopHeader = com.gorilla.gallery.ui.theme.LocalAppSettings.current.frostedTopHeader

    val pillInnerContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .height(42.dp)
                .padding(horizontal = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.5.dp)
        ) {
            if (onCustomAction != null && customActionText != null) {
                Box(
                    modifier = Modifier
                        .pressScale(0.94f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                        .background(accentColor.copy(alpha = 0.15f))
                        .border(1.dp, accentColor.copy(alpha = 0.32f), RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                        .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onCustomAction() }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = customActionText,
                        color = accentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.01.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            } else if (onSelectToggle != null) {
                Box(
                    modifier = Modifier
                        .pressScale(0.94f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                        .background(accentColor.copy(alpha = 0.15f))
                        .border(1.dp, accentColor.copy(alpha = 0.32f), RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                        .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onSelectToggle() }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isSelectionMode) stringResource(R.string.dialog_cancel) else stringResource(R.string.action_select),
                        color = accentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.01.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            val hasStartAction = (onCustomAction != null && customActionText != null) || (onSelectToggle != null)
            Box(
                modifier = Modifier
                    .pressScale(0.94f)
                    .size(36.dp)
                    .clip(if (hasStartAction) RoundedCornerShape(6.dp) else RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                    .background(appColors.textPrimary.copy(alpha = 0.08f))
                    .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { showSortDialog = true },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(id = com.gorilla.gallery.R.drawable.ic_sort_custom),
                    contentDescription = stringResource(R.string.header_sort),
                    tint = appColors.textPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp)
                )
            }

            if (headerActions != null) {
                headerActions()
            }

            if (showMoreMenu) {
                Box(
                    modifier = Modifier
                        .onGloballyPositioned { coords ->
                            moreAnchorBounds = coords.boundsInWindow()
                        }
                        .graphicsLayer { alpha = if (hideMoreButton) 0f else 1f }
                        .pressScale(0.94f)
                        .size(36.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp))
                        .background(appColors.textPrimary.copy(alpha = 0.08f))
                        .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { isMenuOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = stringResource(R.string.header_more),
                        tint = appColors.textPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }

    FrostedTopHeaderContainer(
        enabled = frostedTopHeader,
        backdrop = backdrop,
        modifier = modifier,
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(bottom = 0.dp)
    ) {
        // Unified Top Floating Island
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 6.dp, bottom = if (showAlbumFilterRow && filters.isNotEmpty()) 14.dp else 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Navigation Pill
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(end = 8.dp)
                    .let { if (onBack != null) it.pressScale(0.96f) else it }
                    .height(42.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(21.dp))
                    .background(appColors.bgSurface.copy(alpha = 0.9f))
                    .background(appColors.textPrimary.copy(alpha = 0.08f))
                    .border(1.dp, appColors.borderGlass, androidx.compose.foundation.shape.RoundedCornerShape(21.dp))
                    .let { if (onBack != null) it.clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = { onBack() }) else it }
                    .padding(start = 5.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    val backIconTint = if (accentColor.luminance() > 0.5f) Color(0xFF111111) else Color.White
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(accentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.header_back),
                            tint = backIconTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box(Modifier.width(8.dp))
                }
                
                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = appColors.textPrimary,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    if (countText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = countText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 11.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            color = appColors.textSecondary
                        )
                    }
                }
            }
            
            Box(
                modifier = Modifier
                    .onGloballyPositioned { coords ->
                        val b = coords.boundsInWindow()
                        sortAnchorBounds = b
                        onRightPillBoundsChanged?.invoke(b)
                        onRightPillContent?.invoke(pillInnerContent)
                    }
                    .graphicsLayer { alpha = if (hideSortPill || hideRightPillExternal) 0f else 1f }
                    .background(appColors.bgSurface.copy(alpha = 0.9f), RoundedCornerShape(21.dp))
                    .border(1.dp, appColors.borderGlass, RoundedCornerShape(21.dp)),
            ) {
                pillInnerContent()
            }
        }
        
        val context = androidx.compose.ui.platform.LocalContext.current
        if (showRenameDialog) {
            var newName by remember { mutableStateOf(title) }
            var pendingRename by remember { mutableStateOf<String?>(null) }
            val canCreate = newName.isNotBlank()
            com.gorilla.gallery.ui.components.AnimatedGlassDialog(
                onDismissRequest = {
                    val toRename = pendingRename
                    pendingRename = null
                    showRenameDialog = false
                    if (toRename != null) {
                        onRenameAlbum?.invoke(toRename)
                    }
                }
            ) { scale ->
                val dismissDialog = com.gorilla.gallery.ui.components.LocalAnimatedDialogDismiss.current
                com.gorilla.gallery.ui.theme.LiquidGlassSurface(
                    depth = com.gorilla.gallery.ui.theme.GlassDepth.MID,
                    shape = RoundedCornerShape(28.dp),
                    backdrop = backdrop ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop.current ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop.current,
                    surfaceColor = appColors.bgSurface.copy(alpha = 0.92f),
                    saturationOverride = 1.55f, tintAlphaOverride = 0.07f,
                    modifier = Modifier.width(300.dp).scale(scale).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = {}),
                ) {
                        Column(modifier = Modifier.padding(28.dp)) {
                            Text(text = stringResource(R.string.action_rename), style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = com.gorilla.gallery.ui.theme.DesignTokens.TextPrimary, modifier = Modifier.fillMaxWidth())
                            Box(Modifier.height(18.dp))
                            androidx.compose.material3.OutlinedTextField(
                                value = newName, onValueChange = { newName = it }, singleLine = true,
                                label = { Text(stringResource(R.string.dialog_album_name_hint)) }, modifier = Modifier.fillMaxWidth(),
                                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accentColor, unfocusedBorderColor = appColors.textPrimary.copy(alpha = 0.2f),
                                    focusedContainerColor = appColors.textPrimary.copy(alpha = 0.1f), unfocusedContainerColor = appColors.textPrimary.copy(alpha = 0.05f)
                                )
                            )
                            Box(Modifier.height(24.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                com.gorilla.gallery.ui.components.DialogPillButton(
                                    text = stringResource(R.string.dialog_cancel),
                                    onClick = { dismissDialog?.invoke() ?: run { showRenameDialog = false } }
                                )
                                Box(Modifier.width(8.dp))
                                com.gorilla.gallery.ui.components.DialogPillButton(
                                    text = stringResource(R.string.action_rename),
                                    enabled = canCreate,
                                    onClick = {
                                        pendingRename = newName
                                        dismissDialog?.invoke() ?: run {
                                            showRenameDialog = false
                                            onRenameAlbum?.invoke(newName)
                                        }
                                    },
                                    isPrimary = true,
                                    textColor = accentColor
                                )
                            }
                        }
                    }
                }
            }

        if (showSortDialog) {
            com.gorilla.gallery.ui.components.SortAndOrderDialog(
                sortMode = sortMode,
                sortAscending = sortAscending,
                onDismissRequest = { showSortDialog = false; hideSortPill = false },
                onSortModeChange = { mode -> onSortModeChange?.invoke(mode) },
                onSortAscendingChange = { asc -> onSortAscendingChange?.invoke(asc) },
                backdrop = backdrop,
                anchorBounds = sortAnchorBounds,
                pillContent = pillInnerContent,
                onPillHiddenChange = { hideSortPill = it },
            )
        }

        if (isMenuOpen) {
            var pendingMenuAction by remember { mutableStateOf<(() -> Unit)?>(null) }
            var menuStep by remember { mutableStateOf("menu") } // "menu" | "rename"
            var newName by remember { mutableStateOf(title) }
            val menuDismiss: () -> Unit = {
                hideMoreButton = false
                isMenuOpen = false
                val action = pendingMenuAction
                pendingMenuAction = null
                action?.invoke()
            }
            val anchor = moreAnchorBounds
            if (anchor != null) {
                AlbumMenuToRenameMorphDialog(
                    anchorBounds = anchor,
                    step = menuStep,
                    backdrop = backdrop ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop.current ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop.current,
                    onMoreHiddenChange = { hideMoreButton = it },
                    onDismissRequest = menuDismiss,
                    menuContent = { dismiss ->
                        Column(
                            Modifier
                                .width(IntrinsicSize.Max)
                                .widthIn(min = 210.dp)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            AlbumMenuRow(
                                icon = Icons.Rounded.DoneAll,
                                label = stringResource(R.string.action_select_all),
                                tint = accentColor,
                                textColor = appColors.textPrimary,
                                onClick = {
                                    pendingMenuAction = { onSelectAll?.invoke() }
                                    dismiss()
                                }
                            )
                            if (onRenameAlbum != null) {
                                AlbumMenuRow(
                                    icon = Icons.Rounded.Edit,
                                    label = stringResource(R.string.action_rename),
                                    tint = appColors.textPrimary.copy(alpha = 0.85f),
                                    textColor = appColors.textPrimary,
                                    onClick = {
                                        newName = title
                                        menuStep = "rename"
                                    }
                                )
                            }
                            AlbumMenuRow(
                                icon = Icons.Rounded.Share,
                                label = stringResource(R.string.header_share_album),
                                tint = appColors.textPrimary.copy(alpha = 0.85f),
                                textColor = appColors.textPrimary,
                                onClick = {
                                    pendingMenuAction = { onShareAlbum?.invoke() }
                                    dismiss()
                                }
                            )
                            AlbumMenuRow(
                                icon = Icons.Rounded.FolderZip,
                                label = stringResource(R.string.header_export_zip),
                                tint = appColors.textPrimary.copy(alpha = 0.85f),
                                textColor = appColors.textPrimary,
                                onClick = {
                                    pendingMenuAction = { onExportAlbum?.invoke() }
                                    dismiss()
                                }
                            )
                        }
                    },
                    renameContent = { dismiss ->
                        val canCreate = newName.isNotBlank()
                        Column(modifier = Modifier.width(300.dp).padding(28.dp)) {
                            Text(
                                text = stringResource(R.string.action_rename),
                                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                                color = com.gorilla.gallery.ui.theme.DesignTokens.TextPrimary,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Box(Modifier.height(18.dp))
                            androidx.compose.material3.OutlinedTextField(
                                value = newName,
                                onValueChange = { newName = it },
                                singleLine = true,
                                label = { Text(stringResource(R.string.dialog_album_name_hint)) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accentColor,
                                    unfocusedBorderColor = appColors.textPrimary.copy(alpha = 0.2f),
                                    focusedContainerColor = appColors.textPrimary.copy(alpha = 0.1f),
                                    unfocusedContainerColor = appColors.textPrimary.copy(alpha = 0.05f),
                                )
                            )
                            Box(Modifier.height(24.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                com.gorilla.gallery.ui.components.DialogPillButton(
                                    text = stringResource(R.string.dialog_cancel),
                                    onClick = dismiss
                                )
                                Box(Modifier.width(8.dp))
                                com.gorilla.gallery.ui.components.DialogPillButton(
                                    text = stringResource(R.string.action_rename),
                                    enabled = canCreate,
                                    onClick = {
                                        val finalName = newName.trim()
                                        if (finalName.isNotEmpty()) {
                                            pendingMenuAction = { onRenameAlbum?.invoke(finalName) }
                                        }
                                        dismiss()
                                    },
                                    isPrimary = true,
                                    textColor = accentColor
                                )
                            }
                        }
                    },
                )
            } else {
                com.gorilla.gallery.ui.components.AnimatedGlassDialog(
                    onDismissRequest = menuDismiss,
                ) { scale ->
                    com.gorilla.gallery.ui.theme.LiquidGlassSurface(
                        depth = com.gorilla.gallery.ui.theme.GlassDepth.MID,
                        shape = RoundedCornerShape(22.dp),
                        backdrop = backdrop ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop.current ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop.current,
                        surfaceColor = appColors.bgSurface.copy(alpha = 0.94f),
                        saturationOverride = 1.55f,
                        tintAlphaOverride = 0.07f,
                        modifier = Modifier
                            .width(IntrinsicSize.Max)
                            .widthIn(min = 190.dp)
                            .scale(scale)
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                    ) {
                        Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                            AlbumMenuRow(
                                icon = Icons.Rounded.DoneAll,
                                label = stringResource(R.string.action_select_all),
                                tint = accentColor,
                                textColor = appColors.textPrimary,
                                onClick = {
                                    pendingMenuAction = { onSelectAll?.invoke() }
                                    menuDismiss()
                                }
                            )
                            if (onRenameAlbum != null) {
                                AlbumMenuRow(
                                    icon = Icons.Rounded.Edit,
                                    label = stringResource(R.string.action_rename),
                                    tint = appColors.textPrimary.copy(alpha = 0.85f),
                                    textColor = appColors.textPrimary,
                                    onClick = {
                                        pendingMenuAction = { showRenameDialog = true }
                                        menuDismiss()
                                    }
                                )
                            }
                            AlbumMenuRow(
                                icon = Icons.Rounded.Share,
                                label = stringResource(R.string.header_share_album),
                                tint = appColors.textPrimary.copy(alpha = 0.85f),
                                textColor = appColors.textPrimary,
                                onClick = {
                                    pendingMenuAction = { onShareAlbum?.invoke() }
                                    menuDismiss()
                                }
                            )
                            AlbumMenuRow(
                                icon = Icons.Rounded.FolderZip,
                                label = stringResource(R.string.header_export_zip),
                                tint = appColors.textPrimary.copy(alpha = 0.85f),
                                textColor = appColors.textPrimary,
                                onClick = {
                                    pendingMenuAction = { onExportAlbum?.invoke() }
                                    menuDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
        

        androidx.compose.runtime.LaunchedEffect(showAlbumFilterRow, filters) {
            if (!showAlbumFilterRow && filters.isNotEmpty() && selectedFilter != filters.first()) {
                onFilterSelected(filters.first())
            }
        }

        // Filter Strip
        if (showAlbumFilterRow && filters.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filters.forEach { filter ->
                    val isActive = filter == selectedFilter
                    
                    val chipBg = if (frostedTopHeader) {
                        if (isActive) {
                            accentColor.copy(alpha = 0.16f).compositeOver(appColors.bgSurface).copy(alpha = 0.80f)
                        } else {
                            appColors.bgSurface.copy(alpha = 0.78f)
                        }
                    } else {
                        if (isActive) accentColor.copy(alpha = 0.16f) else appColors.bgSurface.copy(alpha = 0.85f)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .pressScale(0.95f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(chipBg)
                            .border(1.dp, if (isActive) accentColor.copy(alpha = 0.35f) else appColors.borderGlass, RoundedCornerShape(12.dp))
                            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onFilterSelected(filter) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter,
                            color = if (isActive) accentColor else appColors.textPrimary.copy(alpha = 0.55f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun AlbumMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    textColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(scale = 0.94f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AlbumMenuToRenameMorphDialog(
    anchorBounds: Rect,
    step: String,
    backdrop: com.kyant.backdrop.Backdrop?,
    onMoreHiddenChange: (Boolean) -> Unit,
    onDismissRequest: () -> Unit,
    menuContent: @Composable (dismiss: () -> Unit) -> Unit,
    renameContent: @Composable (dismiss: () -> Unit) -> Unit,
) {
    var isClosing by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(true) }
    var morphStarted by remember { mutableStateOf(false) }
    var hideOverlayForClose by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val renameFrac = remember { Animatable(0f) }

    val handleDismiss: () -> Unit = remember {
        { isClosing = true }
    }

    if (showDialog) {
        Dialog(
            onDismissRequest = handleDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            val dialogView = LocalView.current
            val dialogKeyboardController = LocalSoftwareKeyboardController.current
            SideEffect {
                (dialogView.parent as? DialogWindowProvider)?.window?.let { win ->
                    win.setWindowAnimations(0)
                    win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    win.setDimAmount(0f)
                }
            }

            var menuSize by remember { mutableStateOf(IntSize.Zero) }
            var renameSize by remember { mutableStateOf(IntSize.Zero) }
            var containerOrigin by remember { mutableStateOf(Offset.Zero) }
            var containerSize by remember { mutableStateOf(IntSize.Zero) }
            val density = LocalDensity.current
            val appColors = LocalAppColors.current
            val accent = LocalDynamicColors.current.accent
            val glassIntensity = LocalTrueLiquidGlassIntensity.current
            val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr

            androidx.compose.runtime.DisposableEffect(Unit) {
                onDispose {
                    onMoreHiddenChange(false)
                }
            }

            val readyToOpen = menuSize != IntSize.Zero && containerSize != IntSize.Zero
            LaunchedEffect(readyToOpen) {
                if (readyToOpen && !isClosing && progress.targetValue != 1f) {
                    onMoreHiddenChange(true)
                    morphStarted = true
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 480,
                            easing = CubicBezierEasing(0.3f, 1.2f, 0.45f, 1f),
                        ),
                    )
                }
            }
            LaunchedEffect(step) {
                if (!isClosing) {
                    renameFrac.animateTo(
                        targetValue = if (step == "rename") 1f else 0f,
                        animationSpec = tween(
                            durationMillis = 480,
                            easing = CubicBezierEasing(0.3f, 1.2f, 0.45f, 1f),
                        ),
                    )
                }
            }
            LaunchedEffect(isClosing) {
                if (isClosing) {
                    dialogKeyboardController?.hide()
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                    )
                    onMoreHiddenChange(false)
                    withFrameNanos {}
                    hideOverlayForClose = true
                    withFrameNanos {}
                    showDialog = false
                    onDismissRequest()
                }
            }

            val showMenuSlot by remember { derivedStateOf { renameFrac.value < 0.85f } }
            val showRenameSlot by remember(step) { derivedStateOf { renameFrac.value > 0.05f || step == "rename" } }
            val renameActive by remember(step) { derivedStateOf { step == "rename" || renameFrac.value > 0.001f } }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (hideOverlayForClose) 0f else 1f }
                    .onGloballyPositioned { coords ->
                        val bounds = coords.boundsInWindow()
                        containerOrigin = bounds.topLeft
                        containerSize = coords.size
                    },
                contentAlignment = Alignment.TopStart,
            ) {
                // Dim scrim for Rename step + full-screen click-to-dismiss
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = progress.value.coerceIn(0f, 1f) * renameFrac.value.coerceIn(0f, 1f)
                        }
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = handleDismiss,
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = handleDismiss,
                        ),
                )

                val ready = menuSize != IntSize.Zero && containerSize != IntSize.Zero
                val dpPx = density.density
                val edgeMarginPx = with(density) { 16.dp.toPx() }
                val gapPx = with(density) { 8.dp.toPx() }
                val overshootPx = with(density) { 20.dp.toPx() }
                val anchorRelX = anchorBounds.left - containerOrigin.x
                val anchorRelY = anchorBounds.top - containerOrigin.y
                val anchorRelRight = anchorBounds.right - containerOrigin.x
                val anchorRelBottom = anchorBounds.bottom - containerOrigin.y

                val contW = containerSize.width.toFloat().coerceAtLeast(1f)
                val contH = containerSize.height.toFloat().coerceAtLeast(1f)
                val menuTargetX = (anchorRelRight - menuSize.width)
                    .coerceIn(edgeMarginPx, (contW - menuSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx))
                val menuTargetY = (anchorRelBottom + gapPx)
                    .coerceIn(edgeMarginPx, (contH - menuSize.height - edgeMarginPx).coerceAtLeast(edgeMarginPx))

                val renW = if (renameSize.width > 0) renameSize.width.toFloat() else menuSize.width.toFloat().coerceAtLeast(1f)
                val renH = if (renameSize.height > 0) renameSize.height.toFloat() else menuSize.height.toFloat().coerceAtLeast(1f)
                val renTargetX = (contW - renW) * 0.5f
                val renTargetY = (contH - renH) * 0.5f

                // Fixed stationary host box covering the full trajectory (+ rename target when active)
                val hostLeft = if (ready) {
                    val rawLeft = if (renameActive) minOf(anchorRelX, menuTargetX, renTargetX) else minOf(anchorRelX, menuTargetX)
                    kotlin.math.floor((rawLeft - overshootPx).coerceIn(0f, (contW - 1f).coerceAtLeast(0f)))
                } else 0f
                val hostRight = if (ready) {
                    val rawRight = if (renameActive) {
                        maxOf(anchorRelRight, menuTargetX + menuSize.width, renTargetX + renW)
                    } else {
                        maxOf(anchorRelRight, menuTargetX + menuSize.width)
                    }
                    kotlin.math.ceil((rawRight + overshootPx).coerceIn((hostLeft + 1f).coerceAtMost(contW), contW))
                } else 1f
                val hostTop = if (ready) {
                    val rawTop = if (renameActive) minOf(anchorRelY, menuTargetY, renTargetY) else minOf(anchorRelY, menuTargetY)
                    kotlin.math.floor((rawTop - overshootPx).coerceIn(0f, (contH - 1f).coerceAtLeast(0f)))
                } else 0f
                val hostBottom = if (ready) {
                    val rawBottom = if (renameActive) {
                        maxOf(anchorRelBottom, menuTargetY + menuSize.height, renTargetY + renH)
                    } else {
                        maxOf(anchorRelBottom, menuTargetY + menuSize.height)
                    }
                    kotlin.math.ceil((rawBottom + overshootPx).coerceIn((hostTop + 1f).coerceAtMost(contH), contH))
                } else 1f
                val hostW = (hostRight - hostLeft).coerceAtLeast(1f)
                val hostH = (hostBottom - hostTop).coerceAtLeast(1f)

                val startTlDp = if (isLtr) 6f else 20f
                val startTrDp = if (isLtr) 20f else 6f
                val startBrDp = if (isLtr) 20f else 6f
                val startBlDp = if (isLtr) 6f else 20f
                val surfaceColor = appColors.bgSurface.copy(alpha = 0.94f)
                val restingPillBg = appColors.textPrimary.copy(alpha = 0.08f).compositeOver(appColors.bgSurface.copy(alpha = 0.9f))
                val morphShader = rememberMorphGlassRuntimeShader()
                val restingPath = remember { Path() }

                // Stationary morph container: NEVER resizes drawBackdrop, NEVER recomposes menu/rename per frame.
                Box(
                    modifier = Modifier
                        .then(
                            if (ready) {
                                Modifier
                                    .offset { IntOffset(hostLeft.roundToInt(), hostTop.roundToInt()) }
                                    .size(with(density) { hostW.toDp() }, with(density) { hostH.toDp() })
                            } else {
                                Modifier
                            }
                        )
                        .graphicsLayer {
                            if (!ready || !morphStarted || hideOverlayForClose) {
                                alpha = 0f
                                clip = false
                            } else {
                                alpha = 1f
                                val p = progress.value
                                val clampedP = p.coerceIn(0f, 1f)
                                val t = renameFrac.value.coerceIn(0f, 1f)
                                val targetW = lerp(menuSize.width.toFloat(), renW, t)
                                val targetH = lerp(menuSize.height.toFloat(), renH, t)
                                val targetX = lerp(menuTargetX, renTargetX, t)
                                val targetY = lerp(menuTargetY, renTargetY, t)
                                val curW = lerp(anchorBounds.width, targetW, p).coerceAtLeast(1f)
                                val curH = lerp(anchorBounds.height, targetH, p).coerceAtLeast(1f)
                                val curX = lerp(anchorRelX, targetX, p)
                                val curY = lerp(anchorRelY, targetY, p)
                                val endCorner = lerp(22f, 28f, t)
                                clip = true
                                shape = SubRectRoundedShape(
                                    left = curX - hostLeft,
                                    top = curY - hostTop,
                                    right = curX + curW - hostLeft,
                                    bottom = curY + curH - hostTop,
                                    topLeftPx = lerp(startTlDp, endCorner, clampedP) * dpPx,
                                    topRightPx = lerp(startTrDp, endCorner, clampedP) * dpPx,
                                    bottomRightPx = lerp(startBrDp, endCorner, clampedP) * dpPx,
                                    bottomLeftPx = lerp(startBlDp, endCorner, clampedP) * dpPx,
                                )
                            }
                        }
                        .then(
                            if (morphShader == null) {
                                Modifier.drawWithContent {
                                    drawContent()
                                    if (ready && morphStarted && !hideOverlayForClose) {
                                        val p = progress.value
                                        val clampedP = p.coerceIn(0f, 1f)
                                        val t = renameFrac.value.coerceIn(0f, 1f)
                                        val glassAlpha = ((clampedP - 0.05f) / 0.30f).coerceIn(0f, 1f)
                                        val targetW = lerp(menuSize.width.toFloat(), renW, t)
                                        val targetH = lerp(menuSize.height.toFloat(), renH, t)
                                        val targetX = lerp(menuTargetX, renTargetX, t)
                                        val targetY = lerp(menuTargetY, renTargetY, t)
                                        val curW = lerp(anchorBounds.width, targetW, p).coerceAtLeast(1f)
                                        val curH = lerp(anchorBounds.height, targetH, p).coerceAtLeast(1f)
                                        val curX = lerp(anchorRelX, targetX, p)
                                        val curY = lerp(anchorRelY, targetY, p)
                                        val endCorner = lerp(22f, 28f, t)
                                        drawMorphGlassRim(
                                            left = (curX - hostLeft).coerceIn(0f, size.width),
                                            top = (curY - hostTop).coerceIn(0f, size.height),
                                            right = (curX + curW - hostLeft).coerceIn(0f, size.width),
                                            bottom = (curY + curH - hostTop).coerceIn(0f, size.height),
                                            cornerRadiusPx = lerp(13f, endCorner, clampedP) * dpPx,
                                            isDark = appColors.isDark,
                                            intensity = glassIntensity,
                                            alpha = glassAlpha,
                                            restingBlend = 0f,
                                        )
                                    }
                                }
                            } else {
                                Modifier
                            }
                        ),
                ) {
                    if (ready) {
                        // Resting pill base (drawn underneath LiquidGlassSurface, matching original order)
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .drawBehind {
                                    val p = progress.value
                                    val clampedP = p.coerceIn(0f, 1f)
                                    val baseAlpha = (1f - ((clampedP - 0.15f) / 0.30f).coerceIn(0f, 1f))
                                    if (baseAlpha <= 0.001f) return@drawBehind
                                    val t = renameFrac.value.coerceIn(0f, 1f)
                                    val targetW = lerp(menuSize.width.toFloat(), renW, t)
                                    val targetH = lerp(menuSize.height.toFloat(), renH, t)
                                    val targetX = lerp(menuTargetX, renTargetX, t)
                                    val targetY = lerp(menuTargetY, renTargetY, t)
                                    val curW = lerp(anchorBounds.width, targetW, p).coerceAtLeast(1f)
                                    val curH = lerp(anchorBounds.height, targetH, p).coerceAtLeast(1f)
                                    val curX = lerp(anchorRelX, targetX, p)
                                    val curY = lerp(anchorRelY, targetY, p)
                                    val endCorner = lerp(22f, 28f, t)
                                    val l = curX - hostLeft
                                    val topPx = curY - hostTop
                                    val maxR = minOf(curW, curH) * 0.5f
                                    val tl = (lerp(startTlDp, endCorner, clampedP) * dpPx).coerceIn(0f, maxR)
                                    val tr = (lerp(startTrDp, endCorner, clampedP) * dpPx).coerceIn(0f, maxR)
                                    val br = (lerp(startBrDp, endCorner, clampedP) * dpPx).coerceIn(0f, maxR)
                                    val bl = (lerp(startBlDp, endCorner, clampedP) * dpPx).coerceIn(0f, maxR)
                                    restingPath.reset()
                                    restingPath.addRoundRect(
                                        RoundRect(
                                            left = l,
                                            top = topPx,
                                            right = l + curW,
                                            bottom = topPx + curH,
                                            topLeftCornerRadius = CornerRadius(tl, tl),
                                            topRightCornerRadius = CornerRadius(tr, tr),
                                            bottomRightCornerRadius = CornerRadius(br, br),
                                            bottomLeftCornerRadius = CornerRadius(bl, bl),
                                        )
                                    )
                                    drawPath(
                                        path = restingPath,
                                        color = restingPillBg.copy(alpha = restingPillBg.alpha * baseAlpha),
                                    )
                                },
                        )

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
                                        val p = progress.value
                                        val clampedP = p.coerceIn(0f, 1f)
                                        val t = renameFrac.value.coerceIn(0f, 1f)
                                        val glassAlpha = ((clampedP - 0.05f) / 0.30f).coerceIn(0f, 1f)
                                        val targetW = lerp(menuSize.width.toFloat(), renW, t)
                                        val targetH = lerp(menuSize.height.toFloat(), renH, t)
                                        val targetX = lerp(menuTargetX, renTargetX, t)
                                        val targetY = lerp(menuTargetY, renTargetY, t)
                                        val curW = lerp(anchorBounds.width, targetW, p).coerceAtLeast(1f)
                                        val curH = lerp(anchorBounds.height, targetH, p).coerceAtLeast(1f)
                                        val curX = lerp(anchorRelX, targetX, p)
                                        val curY = lerp(anchorRelY, targetY, p)
                                        val endCorner = lerp(22f, 28f, t)
                                        renderEffect = buildMorphLiquidGlassRenderEffect(
                                            shader = morphShader,
                                            hostWidthPx = maxW,
                                            hostHeightPx = maxH,
                                            rectLeftPx = curX - hostLeft,
                                            rectTopPx = curY - hostTop,
                                            rectWidthPx = curW,
                                            rectHeightPx = curH,
                                            cornerRadiusPx = lerp(13f, endCorner, clampedP) * dpPx,
                                            density = dpPx,
                                            glassAlpha = glassAlpha,
                                            baseAlpha = 0f,
                                            compositeMode = MORPH_COMPOSITE_RESTING_OVER_GLASS,
                                            frostedColor = surfaceColor,
                                            restingColor = Color.Transparent,
                                            accentColor = accent,
                                            glassTintAlpha = 0.07f * clampedP,
                                            restingTintAlpha = 0f,
                                            isDark = appColors.isDark,
                                            intensity = glassIntensity,
                                            cornerTopLeftPx = lerp(startTlDp, endCorner, clampedP) * dpPx,
                                            cornerTopRightPx = lerp(startTrDp, endCorner, clampedP) * dpPx,
                                            cornerBottomRightPx = lerp(startBrDp, endCorner, clampedP) * dpPx,
                                            cornerBottomLeftPx = lerp(startBlDp, endCorner, clampedP) * dpPx,
                                            enableGlassLens = true,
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
                                        val clampedP = progress.value.coerceIn(0f, 1f)
                                        val glassAlpha = ((clampedP - 0.05f) / 0.30f).coerceIn(0f, 1f)
                                        if (glassAlpha > 0.001f) {
                                            drawRect(surfaceColor.copy(alpha = surfaceColor.alpha * glassAlpha))
                                        }
                                    },
                            )
                        }
                    }

                    // Menu content (TopEnd aligned in morph box, positioned purely on GPU)
                    Box(
                        modifier = Modifier
                            .then(
                                if (ready) {
                                    Modifier.offset {
                                        IntOffset(
                                            (menuTargetX - hostLeft).roundToInt(),
                                            (menuTargetY - hostTop).roundToInt(),
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                            .onSizeChanged { if (it != IntSize.Zero) menuSize = it }
                            .graphicsLayer {
                                if (!ready) {
                                    alpha = 0f
                                } else {
                                    val p = progress.value
                                    val clampedP = p.coerceIn(0f, 1f)
                                    val t = renameFrac.value.coerceIn(0f, 1f)
                                    val targetW = lerp(menuSize.width.toFloat(), renW, t)
                                    val targetX = lerp(menuTargetX, renTargetX, t)
                                    val targetY = lerp(menuTargetY, renTargetY, t)
                                    val curW = lerp(anchorBounds.width, targetW, p).coerceAtLeast(1f)
                                    val curX = lerp(anchorRelX, targetX, p)
                                    val curY = lerp(anchorRelY, targetY, p)
                                    translationX = (curX + curW - menuSize.width) - menuTargetX
                                    translationY = curY - menuTargetY
                                    alpha = ((0.35f - t) / 0.35f).coerceIn(0f, 1f) * ((clampedP - 0.25f) / 0.75f).coerceIn(0f, 1f)
                                }
                            }
                            .clickable(
                                enabled = step != "rename",
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                    ) {
                        if (showMenuSlot) {
                            menuContent(handleDismiss)
                        }
                    }

                    // Rename content (TopCenter aligned in morph box, positioned purely on GPU)
                    if (showRenameSlot) {
                        Box(
                            modifier = Modifier
                                .then(
                                    if (ready) {
                                        Modifier.offset {
                                            IntOffset(
                                                (renTargetX - hostLeft).roundToInt(),
                                                (renTargetY - hostTop).roundToInt(),
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                                .onSizeChanged { if (it != IntSize.Zero) renameSize = it }
                                .graphicsLayer {
                                    if (!ready) {
                                        alpha = 0f
                                    } else {
                                        val p = progress.value
                                        val clampedP = p.coerceIn(0f, 1f)
                                        val t = renameFrac.value.coerceIn(0f, 1f)
                                        val targetW = lerp(menuSize.width.toFloat(), renW, t)
                                        val targetX = lerp(menuTargetX, renTargetX, t)
                                        val targetY = lerp(menuTargetY, renTargetY, t)
                                        val curW = lerp(anchorBounds.width, targetW, p).coerceAtLeast(1f)
                                        val curX = lerp(anchorRelX, targetX, p)
                                        val curY = lerp(anchorRelY, targetY, p)
                                        translationX = (curX + (curW - renW) * 0.5f) - renTargetX
                                        translationY = curY - renTargetY
                                        alpha = ((t - 0.35f) / 0.65f).coerceIn(0f, 1f) * ((clampedP - 0.25f) / 0.75f).coerceIn(0f, 1f)
                                    }
                                }
                                .clickable(
                                    enabled = step == "rename",
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {},
                                ),
                        ) {
                            renameContent(handleDismiss)
                        }
                    }
                }
            }
        }
    }
}
