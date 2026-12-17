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
    showMoreMenu: Boolean = true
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
    var sortAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    var moreAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    val showAlbumFilterRow = com.gorilla.gallery.ui.theme.LocalAppSettings.current.showAlbumFilterRow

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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(appColors.bgBase)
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
                        sortAnchorBounds = coords.boundsInWindow()
                    }
                    .graphicsLayer { alpha = if (hideSortPill) 0f else 1f }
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
            val menuDismiss: () -> Unit = {
                isMenuOpen = false
                val action = pendingMenuAction
                pendingMenuAction = null
                action?.invoke()
            }
            val menuContent: @Composable (Modifier, () -> Unit) -> Unit = { transformModifier, dismiss ->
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
                        .then(transformModifier)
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
                                    pendingMenuAction = { showRenameDialog = true }
                                    dismiss()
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
                }
            }
            val anchor = moreAnchorBounds
            if (anchor != null) {
                com.gorilla.gallery.ui.components.GenieGlassDialog(
                    anchorCenter = anchor.center,
                    anchorBounds = anchor,
                    scrimAlpha = 0f,
                    onDismissRequest = menuDismiss,
                ) { genieModifier, dismiss ->
                    menuContent(genieModifier, dismiss)
                }
            } else {
                com.gorilla.gallery.ui.components.AnimatedGlassDialog(
                    onDismissRequest = menuDismiss,
                ) { scale ->
                    menuContent(Modifier.scale(scale), menuDismiss)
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
                    
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .pressScale(0.95f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isActive) accentColor.copy(alpha = 0.16f) else appColors.bgSurface.copy(alpha = 0.85f))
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
