package com.gorilla.gallery.ui.nav

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassIntensity
import com.gorilla.gallery.ui.theme.BlurIntensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import com.gorilla.gallery.ui.nav.animation.DampedDragAnimation
import com.gorilla.gallery.ui.nav.animation.InteractiveHighlight
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import kotlin.math.abs
import kotlin.math.sign

val LocalFloatingSideBarTabScale = staticCompositionLocalOf { { 1f } }

@Composable
fun ColumnScope.FloatingSideBarItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalFloatingSideBarTabScale.current
    Column(
        modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .fillMaxWidth()
            .weight(1f)
            .graphicsLayer {
                val scale = scale()
                scaleX = scale
                scaleY = scale
            },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

@Composable
fun FloatingSideBar(
    modifier: Modifier = Modifier,
    selectedIndex: Int,
    onSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    isBlurEnabled: Boolean = true,
    showHighlight: Boolean = true,
    selectionDock: com.gorilla.gallery.ui.components.SelectionDockData? = null,
    expandedMaxHeight: androidx.compose.ui.unit.Dp? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var lastDock by remember { mutableStateOf(selectionDock) }
    if (selectionDock != null) lastDock = selectionDock
    val isExpanded = selectionDock != null
    val morphAnim = remember { Animatable(if (isExpanded) 1f else 0f) }
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            morphAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 460, easing = CubicBezierEasing(0.3f, 1.3f, 0.45f, 1f)),
            )
        } else {
            morphAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 360, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
            )
        }
    }
    val morphP = morphAnim.value
    var collapsedHeightPx by remember(tabsCount, expandedMaxHeight) { mutableFloatStateOf(0f) }
    val isInLightTheme = !com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark
    val accentColor = MaterialTheme.colorScheme.primary
    val tabsBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    val isLtr = true
    val animationScope = androidx.compose.runtime.rememberCoroutineScope()
    val intensity = com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassIntensity.current
    val surfaceOpacity = com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassSurfaceOpacity.current

    val containerColor = if (isBlurEnabled) {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = surfaceOpacity)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    var tabHeightPx by remember { mutableFloatStateOf(0f) }
    var totalHeightPx by remember { mutableFloatStateOf(0f) }

    val offsetAnimation = remember { Animatable(0f) }
    val panelOffset by remember(density) {
        derivedStateOf {
            if (totalHeightPx == 0f) 0f else {
                val fraction = (offsetAnimation.value / totalHeightPx).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }
    }

    var currentIndex by remember { mutableIntStateOf(selectedIndex) }
    val highlightAlphaState by androidx.compose.animation.core.animateFloatAsState(targetValue = if (showHighlight) 1f else 0f, label = "highlightAlpha")
    val currentOnSelected by rememberUpdatedState(onSelected)

    class DampedDragAnimationHolder {
        var instance: DampedDragAnimation? = null
    }

    val holder = remember { DampedDragAnimationHolder() }

    val dampedDragAnimation = remember(animationScope, tabsCount, density, isLtr) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..(tabsCount - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
            canDrag = { offset ->
                val anim = holder.instance ?: return@DampedDragAnimation true
                if (tabHeightPx == 0f) return@DampedDragAnimation false

                val currentValue = anim.value
                val indicatorX = currentValue * tabHeightPx
                val padding = with(density) { 4.dp.toPx() }
                val globalTouchX = if (isLtr) {
                    val touchX = indicatorX + offset.y
                    padding + touchX
                } else {
                    val touchX = totalHeightPx - padding - tabHeightPx - indicatorX + offset.y
                    touchX
                }
                globalTouchX in 0f..totalHeightPx
            },
            onDragStarted = {},
            onDragStopped = {
                val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                currentOnSelected(targetIndex)
                currentIndex = targetIndex
                animateToValue(targetIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDrag = { _, dragAmount ->
                if (tabHeightPx > 0) {
                    updateValue(
                        (targetValue + dragAmount.y / tabHeightPx * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.y)
                    }
                }
            }
        ).also { holder.instance = it }
    }

    LaunchedEffect(selectedIndex) {
        currentIndex = selectedIndex
    }
    
    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { currentIndex }.drop(1).collectLatest { index ->
            dampedDragAnimation.animateToValue(index.toFloat())
        }
    }

    val interactiveHighlight = remember(animationScope, tabHeightPx) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = { size, _ ->
                Offset(
                    size.width / 2f,
                    if (isLtr) (dampedDragAnimation.value + 0.5f) * tabHeightPx + panelOffset
                    else size.height - (dampedDragAnimation.value + 0.5f) * tabHeightPx + panelOffset
                )
            }
        )
    }

    val clampedMorph = morphP.coerceIn(0f, 1f)
    val collapsedHeightDp = with(density) { collapsedHeightPx.toDp() }
    val targetExpandedHeightDp = if (expandedMaxHeight != null) {
        336.dp.coerceAtMost(expandedMaxHeight)
    } else {
        336.dp
    }
    val dockWidthDp = (64f + (196f - 64f) * morphP).coerceAtLeast(64f).dp
    val dockHeightModifier = if (collapsedHeightPx > 0f) {
        val targetH = collapsedHeightDp + (targetExpandedHeightDp.coerceAtLeast(collapsedHeightDp) - collapsedHeightDp) * morphP
        Modifier.height(targetH.coerceAtLeast(collapsedHeightDp))
    } else {
        Modifier.height(IntrinsicSize.Min)
    }
    val dockCornerDp = lerp(32f, 28f, clampedMorph).dp
    val appColors = com.gorilla.gallery.ui.theme.LocalAppColors.current
    val expandedSurfaceColor = appColors.bgSurface.copy(alpha = 0.90f)
    val morphedSurfaceColor = androidx.compose.ui.graphics.lerp(containerColor, expandedSurfaceColor, clampedMorph)
    val expandedHighlightAlpha = if (appColors.isDark) 0.55f else 0.30f
    val morphedHighlightAlpha = lerp(1f, expandedHighlightAlpha, clampedMorph)

    Box(
        modifier = modifier
            .width(dockWidthDp)
            .then(dockHeightModifier)
            .graphicsLayer { translationY = panelOffset },
        contentAlignment = Alignment.TopStart,
    ) {
        // Glass background layer as a sibling so drawBackdrop never clips the draggable side-rail pill
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { RoundedCornerShape(dockCornerDp) },
                    effects = {
                        if (isBlurEnabled) {
                            val scale = when (intensity) {
                                BlurIntensity.LOW -> 0.25f // 2dp
                                BlurIntensity.MEDIUM -> 0.625f // 5dp
                                BlurIntensity.HIGH -> 1f // 8dp
                            }
                            vibrancy()
                            blur(lerp(8f, 18f, clampedMorph).dp.toPx() * scale)
                            lens(24f.dp.toPx(), 24f.dp.toPx(), depthEffect = true, chromaticAberration = true)
                        }
                    },
                    highlight = {
                        Highlight.Default.copy(alpha = if (isBlurEnabled) morphedHighlightAlpha else 0f)
                    },
                    shadow = { null },
                    layerBlock = {
                        if (isBlurEnabled && morphP <= 0.01f) {
                            val progress = dampedDragAnimation.pressProgress
                            val scale = lerp(1f, 1f + 16f.dp.toPx() / size.height, progress)
                            scaleX = scale
                            scaleY = scale
                        }
                    },
                    onDrawSurface = { drawRect(morphedSurfaceColor) }
                )
                .then(if (isBlurEnabled && !isExpanded) interactiveHighlight.modifier else Modifier),
        )

        // Normal Nav Rail Tabs + Highlight (slides left & fades out during selection morph)
        Box(
            modifier = Modifier
                .width(64.dp)
                .then(if (collapsedHeightPx > 0f) Modifier.height(collapsedHeightDp) else Modifier)
                .graphicsLayer {
                    alpha = (1f - clampedMorph * 2.5f).coerceIn(0f, 1f)
                    translationX = -24.dp.toPx() * clampedMorph
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .onGloballyPositioned { coords ->
                        totalHeightPx = coords.size.height.toFloat()
                        if (morphP <= 0.01f && coords.size.height > 0) {
                            collapsedHeightPx = coords.size.height.toFloat()
                        }
                        val contentHeightPx = totalHeightPx - with(density) { 8.dp.toPx() }
                        tabHeightPx = contentHeightPx / tabsCount
                    }
                    .width(64.dp)
                    .padding(4.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content
            )

            CompositionLocalProvider(
                LocalFloatingSideBarTabScale provides {
                    if (isBlurEnabled) lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
                    else 1f
                }
            ) {
                Column(
                    Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(tabsBackdrop)
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { CircleShape },
                            effects = {
                                if (isBlurEnabled) {
                                    val progress = dampedDragAnimation.pressProgress
                                    vibrancy()
                                    blur(8f.dp.toPx())
                                    lens(24f.dp.toPx() * progress, 24f.dp.toPx() * progress, depthEffect = true, chromaticAberration = true)
                                }
                            },
                            highlight = {
                                Highlight.Default.copy(alpha = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f)
                            },
                            onDrawSurface = { drawRect(containerColor) }
                        )
                        .then(if (isBlurEnabled) interactiveHighlight.modifier else Modifier)
                        .width(56.dp)
                        .padding(vertical = 4.dp)
                        .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    content = content
                )
            }

            if (tabHeightPx > 0f) {
                Box(
                    Modifier
                        .padding(vertical = 4.dp)
                        .alpha(highlightAlphaState)
                        .graphicsLayer {
                            val contentHeight = totalHeightPx - with(density) { 8.dp.toPx() }
                            val singleTabHeight = contentHeight / tabsCount

                            val progressOffset = dampedDragAnimation.value * singleTabHeight

                            translationY = if (isLtr) {
                                progressOffset
                            } else {
                                -progressOffset
                            }
                        }
                        .then(if (isBlurEnabled && showHighlight && !isExpanded) interactiveHighlight.gestureModifier else Modifier)
                        .then(if (showHighlight && !isExpanded) dampedDragAnimation.modifier else Modifier)
                        .drawBackdrop(
                            backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                            shape = { CircleShape },
                            effects = {
                                if (isBlurEnabled) {
                                    val progress = dampedDragAnimation.pressProgress
                                    lens(14f.dp.toPx() * progress, 10f.dp.toPx() * progress, true)
                                }
                            },
                            highlight = {
                                Highlight.Default.copy(alpha = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f)
                            },
                            shadow = { Shadow(alpha = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f) },
                            innerShadow = {
                                InnerShadow(
                                    radius = 8f.dp * dampedDragAnimation.pressProgress,
                                    alpha = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f
                                )
                            },
                            layerBlock = {
                                if (isBlurEnabled) {
                                    val progress = dampedDragAnimation.pressProgress
                                    scaleX = dampedDragAnimation.scaleX
                                    scaleY = dampedDragAnimation.scaleY * (1f + 0.12f * progress)
                                    val velocity = dampedDragAnimation.velocity / 10f
                                    scaleX *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                                    scaleY /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                }
                            },
                            onDrawSurface = {
                                val progress = if (isBlurEnabled) dampedDragAnimation.pressProgress else 0f
                                drawRect(
                                    color = if (isInLightTheme) {
                                        Color.Black.copy(0.1f)
                                    } else {
                                        Color.White.copy(0.1f)
                                    },
                                    alpha = 1f - progress
                                )
                                drawRect(
                                    Color.Black.copy(alpha = 0.03f * progress)
                                )
                            }
                        )
                        .width(56.dp)
                        .height(with(density) { ((totalHeightPx - 8.dp.toPx()) / tabsCount).toDp() })
                )
            }
        }

        // Morphing Vertical Selection Dock Panel (slides in from left & fades in)
        if (morphP > 0.001f) {
            lastDock?.let { dockData ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(dockCornerDp))
                        .graphicsLayer {
                            alpha = ((clampedMorph - 0.15f) / 0.85f).coerceIn(0f, 1f)
                            translationX = -24.dp.toPx() * (1f - clampedMorph)
                        },
                    contentAlignment = Alignment.TopStart,
                ) {
                    com.gorilla.gallery.ui.components.SelectionDockPanel(
                        data = dockData,
                        vertical = true,
                    )
                }
            }
        }
    }
}