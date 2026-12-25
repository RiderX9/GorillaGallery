package com.gorilla.gallery.ui.nav

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import com.gorilla.gallery.ui.screens.viewer.MORPH_COMPOSITE_GLASS_OVER_RESTING
import com.gorilla.gallery.ui.screens.viewer.StationaryPureBlurBackdrop
import com.gorilla.gallery.ui.screens.viewer.SubRectRoundedShape
import com.gorilla.gallery.ui.screens.viewer.buildMorphLiquidGlassRenderEffect
import com.gorilla.gallery.ui.screens.viewer.drawMorphGlassRim
import com.gorilla.gallery.ui.screens.viewer.rememberMorphGlassRuntimeShader
import com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassIntensity
import com.gorilla.gallery.ui.theme.BlurIntensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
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

val LocalFloatingBottomBarTabScale = staticCompositionLocalOf { { 1f } }

@Composable
fun RowScope.FloatingBottomBarItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalFloatingBottomBarTabScale.current
    Column(
        modifier
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val scale = scale()
                scaleX = scale
                scaleY = scale
            },
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

@Composable
fun FloatingBottomBar(
    modifier: Modifier = Modifier,
    selectedIndex: Int,
    onSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    isBlurEnabled: Boolean = true,
    showHighlight: Boolean = true,
    selectionDock: com.gorilla.gallery.ui.components.SelectionDockData? = null,
    expandedWidth: androidx.compose.ui.unit.Dp? = null,
    expandAlignment: Alignment = Alignment.BottomStart,
    content: @Composable RowScope.() -> Unit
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
    // Mount/unmount threshold only — ZERO per-frame recomposition during morph!
    val showMorphLayer by remember(isExpanded) {
        derivedStateOf { isExpanded || morphAnim.value > 0.001f }
    }
    var collapsedWidthPx by remember(tabsCount, expandedWidth) { mutableFloatStateOf(0f) }
    val isInLightTheme = !com.gorilla.gallery.ui.theme.LocalAppColors.current.isDark
    val accentColor = MaterialTheme.colorScheme.primary
    val tabsBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = androidx.compose.runtime.rememberCoroutineScope()
    val intensity = com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassIntensity.current
    val surfaceOpacity = com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassSurfaceOpacity.current

    val containerColor = if (isBlurEnabled) {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = surfaceOpacity)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }

    val offsetAnimation = remember { Animatable(0f) }
    val panelOffset by remember(density) {
        derivedStateOf {
            if (totalWidthPx == 0f) 0f else {
                val fraction = (offsetAnimation.value / totalWidthPx).fastCoerceIn(-1f, 1f)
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
                if (tabWidthPx == 0f) return@DampedDragAnimation false

                val currentValue = anim.value
                val indicatorX = currentValue * tabWidthPx
                val padding = with(density) { 4.dp.toPx() }
                val globalTouchX = if (isLtr) {
                    val touchX = indicatorX + offset.x
                    padding + touchX
                } else {
                    val touchX = totalWidthPx - padding - tabWidthPx - indicatorX + offset.x
                    touchX
                }
                globalTouchX in 0f..totalWidthPx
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
                if (tabWidthPx > 0) {
                    updateValue(
                        (targetValue + dragAmount.x / tabWidthPx * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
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

    val interactiveHighlight = remember(animationScope, tabWidthPx) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = { size, _ ->
                Offset(
                    if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidthPx + panelOffset
                    else size.width - (dampedDragAnimation.value + 0.5f) * tabWidthPx + panelOffset,
                    size.height / 2f
                )
            }
        )
    }

    val collapsedWidthDp = with(density) { collapsedWidthPx.toDp() }
    val fallbackCollapsedDp = if (expandedWidth != null) {
        if (tabsCount == 3) (expandedWidth - 76.dp).coerceAtMost(260.dp).coerceAtLeast(176.dp) else expandedWidth
    } else null
    val baseCollapsedDp = if (collapsedWidthPx > 0f) collapsedWidthDp else fallbackCollapsedDp
    val hostExpandedWidthDp = expandedWidth ?: baseCollapsedDp
    val appColors = com.gorilla.gallery.ui.theme.LocalAppColors.current
    val expandedSurfaceColor = appColors.bgSurface.copy(alpha = 0.90f)
    val expandedHighlightAlpha = if (appColors.isDark) 0.55f else 0.30f
    val dpPx = density.density
    val morphOvershootDp = 8.dp
    val hostHeightDp = 136.dp + morphOvershootDp
    val startWpx = with(density) { (baseCollapsedDp ?: 220.dp).toPx() }
    val endWpx = with(density) { (hostExpandedWidthDp ?: baseCollapsedDp ?: 220.dp).toPx() }.coerceAtLeast(startWpx)
    val startHpx = with(density) { 64.dp.toPx() }
    val endHpx = with(density) { 136.dp.toPx() }
    val blurScale = when (intensity) {
        BlurIntensity.LOW -> 0.25f
        BlurIntensity.MEDIUM -> 0.625f
        BlurIntensity.HIGH -> 1f
    }
    val extraBlurMaxPx = with(density) { (18f * blurScale).dp.toPx() }
    val isCenterAligned = expandAlignment == Alignment.BottomCenter
    val morphShader = rememberMorphGlassRuntimeShader()

    Box(
        modifier = modifier
            .then(if (!showMorphLayer && collapsedWidthPx <= 0f) Modifier.width(IntrinsicSize.Min) else Modifier)
            .graphicsLayer { translationX = panelOffset },
        contentAlignment = expandAlignment,
    ) {
        // Slot 1 (PERMANENT): untouched 1:1 resting drawBackdrop nav bar locked at collapsed size (zero unmount flash, zero resize stutter)
        Box(
            modifier = Modifier
                .align(expandAlignment)
                .then(
                    if (baseCollapsedDp != null) {
                        Modifier.size(baseCollapsedDp, 64.dp)
                    } else {
                        Modifier.matchParentSize()
                    }
                )
                .graphicsLayer {
                    alpha = if (showMorphLayer && morphAnim.value > 0.001f) 0f else 1f
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { RoundedCornerShape(32.dp) },
                    effects = {
                        if (isBlurEnabled) {
                            vibrancy()
                            blur(8f.dp.toPx() * blurScale)
                            lens(24f.dp.toPx(), 24f.dp.toPx(), depthEffect = true, chromaticAberration = true)
                        }
                    },
                    highlight = {
                        Highlight.Default.copy(alpha = if (isBlurEnabled) 1f else 0f)
                    },
                    shadow = { null },
                    layerBlock = {
                        if (isBlurEnabled && !isExpanded) {
                            val progress = dampedDragAnimation.pressProgress
                            val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width, progress)
                            scaleX = scale
                            scaleY = scale
                        }
                    },
                    onDrawSurface = { drawRect(containerColor) }
                )
                .then(if (isBlurEnabled && !isExpanded) interactiveHighlight.modifier else Modifier),
        )

        // Slot 2 (ONLY while morphing or expanded): stationary GPU-cached vibrancy+blur with exact
        // AGSL lens + 7-tap chromatic dispersion + smooth 8dp->18dp GPU blur ramp + Highlight.Default
        // (stays mounted at p = 1.0 so there is zero swap flash at open or close).
        if (showMorphLayer) {
            Box(
                modifier = Modifier
                    .align(expandAlignment)
                    .then(if (hostExpandedWidthDp != null) Modifier.width(hostExpandedWidthDp) else Modifier.fillMaxWidth())
                    .height(hostHeightDp)
                    .graphicsLayer {
                        val m = morphAnim.value
                        val maxW = size.width
                        val maxH = size.height
                        if (m <= 0.001f || maxW < 1f || maxH < 1f) {
                            alpha = 0f
                            clip = false
                        } else {
                            alpha = 1f
                            val clampedM = m.coerceIn(0f, 1f)
                            val minW = startWpx.coerceAtMost(maxW)
                            val minH = startHpx.coerceAtMost(maxH)
                            val curW = lerp(startWpx, endWpx, m).coerceIn(minW, maxW)
                            val curH = lerp(startHpx, endHpx, m).coerceIn(minH, maxH)
                            val localLeft = if (isCenterAligned) (maxW - curW) * 0.5f else 0f
                            val localTop = maxH - curH
                            val cornerPx = lerp(32f, 28f, clampedM) * dpPx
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
                        if (isBlurEnabled && (morphShader == null || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU)) {
                            Modifier.drawWithContent {
                                drawContent()
                                val m = morphAnim.value
                                val maxW = size.width
                                val maxH = size.height
                                if (m > 0.001f && maxW >= 1f && maxH >= 1f) {
                                    val clampedM = m.coerceIn(0f, 1f)
                                    val minW = startWpx.coerceAtMost(maxW)
                                    val minH = startHpx.coerceAtMost(maxH)
                                    val curW = lerp(startWpx, endWpx, m).coerceIn(minW, maxW)
                                    val curH = lerp(startHpx, endHpx, m).coerceIn(minH, maxH)
                                    val localLeft = if (isCenterAligned) (maxW - curW) * 0.5f else 0f
                                    drawMorphGlassRim(
                                        left = localLeft,
                                        top = maxH - curH,
                                        right = localLeft + curW,
                                        bottom = maxH,
                                        cornerRadiusPx = lerp(32f, 28f, clampedM) * dpPx,
                                        isDark = appColors.isDark,
                                        intensity = intensity,
                                        alpha = 1f,
                                        restingBlend = 1f - clampedM,
                                    )
                                }
                            }
                        } else {
                            Modifier
                        }
                    ),
            ) {
                if (isBlurEnabled && morphShader != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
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
                                val m = morphAnim.value
                                val clampedM = m.coerceIn(0f, 1f)
                                val minW = startWpx.coerceAtMost(maxW)
                                val minH = startHpx.coerceAtMost(maxH)
                                val curW = lerp(startWpx, endWpx, m).coerceIn(minW, maxW)
                                val curH = lerp(startHpx, endHpx, m).coerceIn(minH, maxH)
                                val localLeft = if (isCenterAligned) (maxW - curW) * 0.5f else 0f
                                val localTop = maxH - curH
                                val cornerPx = lerp(32f, 28f, clampedM) * dpPx
                                val morphedSurface = androidx.compose.ui.graphics.lerp(containerColor, expandedSurfaceColor, clampedM)
                                val morphedHighlight = lerp(1f, expandedHighlightAlpha, clampedM)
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
                                    glassAlpha = 1f,
                                    baseAlpha = 0f,
                                    compositeMode = MORPH_COMPOSITE_GLASS_OVER_RESTING,
                                    frostedColor = morphedSurface,
                                    restingColor = Color.Transparent,
                                    accentColor = Color.Unspecified,
                                    glassTintAlpha = 0f,
                                    restingTintAlpha = 0f,
                                    isDark = appColors.isDark,
                                    intensity = intensity,
                                    enableGlassLens = true,
                                    glassHighlightAlphaOverride = morphedHighlight,
                                    whitePlusAlphaOverride = 0f,
                                    innerShadowAlphaOverride = 0f,
                                    extraBlurRadiusPx = extraBlurMaxPx * clampedM,
                                )
                            },
                    ) {
                        StationaryPureBlurBackdrop(
                            backdrop = backdrop,
                            intensity = intensity,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                } else {
                    if (isBlurEnabled) {
                        StationaryPureBlurBackdrop(
                            backdrop = backdrop,
                            intensity = intensity,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .drawBehind {
                                val clampedM = morphAnim.value.coerceIn(0f, 1f)
                                drawRect(androidx.compose.ui.graphics.lerp(containerColor, expandedSurfaceColor, clampedM))
                            },
                    )
                }
            }
        }

        // Slot 3a: Normal Nav Tabs + Highlight (slides up & fades out during selection morph purely on GPU)
        Box(
            modifier = Modifier
                .align(expandAlignment)
                .then(if (baseCollapsedDp != null) Modifier.width(baseCollapsedDp) else Modifier)
                .height(64.dp)
                .graphicsLayer {
                    val m = morphAnim.value.coerceIn(0f, 1f)
                    alpha = (1f - m * 2.5f).coerceIn(0f, 1f)
                    translationY = -24.dp.toPx() * m
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                Modifier
                    .onGloballyPositioned { coords ->
                        totalWidthPx = coords.size.width.toFloat()
                        if (morphAnim.value <= 0.01f && coords.size.width > 0) {
                            collapsedWidthPx = coords.size.width.toFloat()
                        }
                        val contentWidthPx = totalWidthPx - with(density) { 8.dp.toPx() }
                        tabWidthPx = contentWidthPx / tabsCount
                    }
                    .height(64.dp)
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )

        CompositionLocalProvider(
            LocalFloatingBottomBarTabScale provides {
                if (isBlurEnabled) lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
                else 1f
            }
        ) {
            Row(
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
                    .height(56.dp)
                    .padding(horizontal = 4.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }

        if (tabWidthPx > 0f) {
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .alpha(highlightAlphaState)
                    .graphicsLayer {
                        val contentWidth = totalWidthPx - with(density) { 8.dp.toPx() }
                        val singleTabWidth = contentWidth / tabsCount

                        val progressOffset = dampedDragAnimation.value * singleTabWidth

                        translationX = if (isLtr) {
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
                                lens(10f.dp.toPx() * progress, 14f.dp.toPx() * progress, true)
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
                                scaleX = dampedDragAnimation.scaleX
                                scaleY = dampedDragAnimation.scaleY
                                val velocity = dampedDragAnimation.velocity / 10f
                                scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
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
                    .height(56.dp)
                    .width(with(density) { ((totalWidthPx - 8.dp.toPx()) / tabsCount).toDp() })
            )
        }
        }

        // Slot 3b: Morphing Selection Dock Panel (fixed expanded size, clipped to exact GPU morph rect)
        if (showMorphLayer) {
            lastDock?.let { dockData ->
                Box(
                    modifier = Modifier
                        .align(expandAlignment)
                        .then(if (hostExpandedWidthDp != null) Modifier.width(hostExpandedWidthDp) else Modifier.fillMaxWidth())
                        .height(hostHeightDp)
                        .graphicsLayer {
                            val m = morphAnim.value
                            val maxW = size.width
                            val maxH = size.height
                            if (m <= 0.001f || maxW < 1f || maxH < 1f) {
                                alpha = 0f
                                clip = false
                            } else {
                                alpha = 1f
                                val clampedM = m.coerceIn(0f, 1f)
                                val minW = startWpx.coerceAtMost(maxW)
                                val minH = startHpx.coerceAtMost(maxH)
                                val curW = lerp(startWpx, endWpx, m).coerceIn(minW, maxW)
                                val curH = lerp(startHpx, endHpx, m).coerceIn(minH, maxH)
                                val localLeft = if (isCenterAligned) (maxW - curW) * 0.5f else 0f
                                val localTop = maxH - curH
                                val cornerPx = lerp(32f, 28f, clampedM) * dpPx
                                clip = true
                                shape = SubRectRoundedShape(
                                    left = localLeft,
                                    top = localTop,
                                    right = localLeft + curW,
                                    bottom = maxH,
                                    cornerRadiusPx = cornerPx,
                                )
                            }
                        },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                            .then(
                                if (isExpanded) {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {},
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .graphicsLayer {
                                val m = morphAnim.value.coerceIn(0f, 1f)
                                alpha = ((m - 0.15f) / 0.85f).coerceIn(0f, 1f)
                                translationY = 24.dp.toPx() * (1f - m)
                            },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        com.gorilla.gallery.ui.components.SelectionDockPanel(data = dockData)
                    }
                }
            }
        }
    }
}