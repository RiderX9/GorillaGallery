package com.gorilla.gallery.ui.nav

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop
import com.gorilla.gallery.ui.theme.pressScale
import com.gorilla.gallery.ui.theme.rememberHaptic
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private val NavItemWidth = 56.dp
private val NavItemSpacing = 8.dp
private val NavHorizontalPadding = 20.dp
private val NavVerticalPadding = 10.dp
private val NavIndicatorHeight = 40.dp

@Composable
fun GlassNavigationBar(
    current: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
    destinations: List<Destination> = Destination.bottomBar,
    itemMinWidthOverride: androidx.compose.ui.unit.Dp? = null,
    selectionDock: com.gorilla.gallery.ui.components.SelectionDockData? = null,
    expandedWidth: androidx.compose.ui.unit.Dp? = null,
    expandAlignment: Alignment = Alignment.BottomStart,
) {
    LiquidGlassNavigationBar(
        current = current,
        onSelect = onSelect,
        modifier = modifier,
        destinations = destinations,
        itemMinWidthOverride = itemMinWidthOverride,
        selectionDock = selectionDock,
        expandedWidth = expandedWidth,
        expandAlignment = expandAlignment,
    )
}

@Composable
private fun LiquidGlassNavigationBar(
    current: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
    destinations: List<Destination> = Destination.bottomBar,
    itemMinWidthOverride: androidx.compose.ui.unit.Dp? = null,
    selectionDock: com.gorilla.gallery.ui.components.SelectionDockData? = null,
    expandedWidth: androidx.compose.ui.unit.Dp? = null,
    expandAlignment: Alignment = Alignment.BottomStart,
) {
    val contentBackdrop = LocalLiquidGlassContentBackdrop.current ?: com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    var lastValidIndex by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val selectedIndex = remember(current, destinations) {
        val idx = destinations.indexOf(current)
        if (idx >= 0) {
            lastValidIndex = idx
            idx
        } else {
            lastValidIndex.coerceIn(0, (destinations.size - 1).coerceAtLeast(0))
        }
    }
    val haptic = rememberHaptic()

    FloatingBottomBar(
        modifier = modifier,
        selectedIndex = selectedIndex,
        onSelected = { index -> 
            val dest = destinations.getOrNull(index)
            if (dest != null) {
                if (dest != current) haptic()
                onSelect(dest)
            }
        },
        backdrop = contentBackdrop,
        tabsCount = destinations.size,
        isBlurEnabled = true,
        showHighlight = destinations.indexOf(current) != -1,
        selectionDock = selectionDock,
        expandedWidth = expandedWidth,
        expandAlignment = expandAlignment,
    ) {
        destinations.forEach { dest ->
            val isSelected = dest == current
            val accent = LocalDynamicColors.current.accent
            val inactiveColor = DesignTokens.TextSecondary
            val tint = if (isSelected) accent.copy(alpha = 0.75f) else inactiveColor

            val label = stringResource(dest.labelRes)
            val itemMinWidth = itemMinWidthOverride ?: if (destinations.size <= 3) 84.dp else 76.dp
            val labelFontSize = when {
                label.length >= 12 -> 9.5.sp
                label.length >= 10 -> 10.sp
                else -> 11.sp
            }
            val labelLetterSpacing = if (label.length >= 10) (-0.2).sp else 0.sp
            FloatingBottomBarItem(
                onClick = {
                    if (!isSelected) haptic()
                    onSelect(dest)
                },
                modifier = Modifier
                    .defaultMinSize(minWidth = itemMinWidth)
                    .padding(horizontal = 6.dp)
            ) {
                Icon(
                    imageVector = dest.icon,
                    contentDescription = label,
                    modifier = Modifier.size(24.dp),
                    tint = tint
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = labelFontSize,
                        letterSpacing = labelLetterSpacing
                    ),
                    color = tint,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NavItem(
    destination: Destination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalDynamicColors.current.accent
    val inactiveColor = DesignTokens.TextSecondary
    val tint = if (selected) accent.copy(alpha = 0.75f) else inactiveColor
    val haptic = rememberHaptic()
    val interaction = remember { MutableInteractionSource() }
    val label = stringResource(destination.labelRes)

    Column(
        modifier = modifier
            .pressScale(interaction)
            .clickable(interaction, indication = null) {
                if (!selected) haptic()
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(width = NavItemWidth, height = NavIndicatorHeight),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = label,
                modifier = Modifier.size(24.dp),
                tint = tint
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun GlassNavigationRail(
    current: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
    selectionDock: com.gorilla.gallery.ui.components.SelectionDockData? = null,
    expandedMaxHeight: androidx.compose.ui.unit.Dp? = null,
) {
    val haptic = rememberHaptic()
    val contentBackdrop = LocalLiquidGlassContentBackdrop.current ?: com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    
    val destinations = listOf(Destination.Timeline, Destination.Albums, Destination.Settings, Destination.Search)
    var lastValidIndex by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val selectedIndex = remember(current) {
        val idx = destinations.indexOf(current)
        if (idx >= 0) {
            lastValidIndex = idx
            idx
        } else {
            lastValidIndex
        }
    }

    FloatingSideBar(
        modifier = modifier,
        selectedIndex = selectedIndex,
        onSelected = { index -> 
            val dest = destinations.getOrNull(index)
            if (dest != null) {
                if (dest != current) haptic()
                onSelect(dest)
            }
        },
        backdrop = contentBackdrop,
        tabsCount = destinations.size,
        isBlurEnabled = true,
        showHighlight = destinations.indexOf(current) != -1,
        selectionDock = selectionDock,
        expandedMaxHeight = expandedMaxHeight,
    ) {
        destinations.forEach { dest ->
            val isSelected = dest == current
            val accent = LocalDynamicColors.current.accent
            val inactiveColor = DesignTokens.TextSecondary
            val tint = if (isSelected) accent.copy(alpha = 0.75f) else inactiveColor
            val label = stringResource(dest.labelRes)

            FloatingSideBarItem(
                onClick = {
                    if (!isSelected) haptic()
                    onSelect(dest)
                },
                modifier = Modifier.defaultMinSize(minHeight = 68.dp)
            ) {
                Icon(
                    imageVector = dest.icon,
                    contentDescription = label,
                    modifier = Modifier.size(24.dp),
                    tint = tint
                )
            }
        }
    }
}
