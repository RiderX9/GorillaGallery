package com.gorilla.gallery.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.DialogWindowProvider
import android.view.WindowManager
import androidx.compose.runtime.SideEffect
import kotlin.math.roundToInt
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.gorilla.gallery.ui.screens.viewer.MORPH_COMPOSITE_RESTING_OVER_GLASS
import com.gorilla.gallery.ui.screens.viewer.StationaryPureBlurBackdrop
import com.gorilla.gallery.ui.screens.viewer.SubRectRoundedShape
import com.gorilla.gallery.ui.screens.viewer.buildMorphLiquidGlassRenderEffect
import com.gorilla.gallery.ui.screens.viewer.drawMorphGlassRim
import com.gorilla.gallery.ui.screens.viewer.rememberMorphGlassRuntimeShader
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassIntensity
import com.gorilla.gallery.ui.theme.kernelSuGlassBackdrop
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.GlassDepth
import com.gorilla.gallery.ui.theme.LiquidGlassSurface
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.pressScale
import kotlinx.coroutines.delay

val LocalAnimatedDialogDismiss = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun AnimatedGlassDialog(
    onDismissRequest: () -> Unit,
    content: @Composable (scale: Float) -> Unit
) {
    var isVisible by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        isVisible = true
    }

    val handleDismiss = {
        isVisible = false
    }

    if (showDialog) {
        Dialog(
            onDismissRequest = handleDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            val dialogView = LocalView.current
            SideEffect {
                (dialogView.parent as? DialogWindowProvider)?.window?.let { win ->
                    win.setWindowAnimations(0)
                    win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    win.setDimAmount(0f)
                }
            }
            val keyboardController = LocalSoftwareKeyboardController.current
            var hasOpened by remember { mutableStateOf(false) }

            LaunchedEffect(isVisible) {
                if (isVisible) {
                    hasOpened = true
                } else if (hasOpened) {
                    keyboardController?.hide()
                    delay(200)
                    showDialog = false
                    onDismissRequest()
                }
            }

            val scale by animateFloatAsState(
                targetValue = if (isVisible) 1f else 0.82f,
                animationSpec = spring(dampingRatio = 0.75f, stiffness = 380f),
                label = "dialogScale"
            )

            androidx.compose.runtime.CompositionLocalProvider(
                LocalAnimatedDialogDismiss provides handleDismiss,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = isVisible,
                        enter = fadeIn(animationSpec = tween(180)),
                        exit = fadeOut(animationSpec = tween(180))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.6f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = handleDismiss,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            content(scale)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Glass dialog that expands smoothly out of [anchorCenter] (in window coordinates) like an
 * iOS genie/menu pop-out and shrinks back into it on dismiss.
 */
@Composable
fun GenieGlassDialog(
    anchorCenter: Offset,
    onDismissRequest: () -> Unit,
    anchorBounds: Rect? = null,
    scrimAlpha: Float = 0.6f,
    content: @Composable (genieModifier: Modifier, dismiss: () -> Unit) -> Unit,
) {
    var isClosing by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(true) }
    val progress = remember { Animatable(0f) }

    val handleDismiss: () -> Unit = {
        isClosing = true
    }

    if (showDialog) {
        Dialog(
            onDismissRequest = handleDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            val keyboardController = LocalSoftwareKeyboardController.current
            val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                dialogWindow?.setWindowAnimations(0)
                dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                dialogWindow?.setDimAmount(0f)
            }
            val dismissWithKeyboardHide: () -> Unit = {
                keyboardController?.hide()
                handleDismiss()
            }
            LaunchedEffect(Unit) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = 320,
                        easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                    ),
                )
            }
            LaunchedEffect(isClosing) {
                if (isClosing) {
                    keyboardController?.hide()
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                    )
                    showDialog = false
                    onDismissRequest()
                }
            }

            var containerCenter by remember { mutableStateOf<Offset?>(null) }
            var containerOrigin by remember { mutableStateOf(Offset.Zero) }
            var containerSize by remember { mutableStateOf(IntSize.Zero) }
            var menuSize by remember { mutableStateOf(IntSize.Zero) }
            val density = LocalDensity.current
            val gapPx = with(density) { 8.dp.roundToPx() }
            val edgeMarginPx = with(density) { 12.dp.roundToPx() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        val bounds = coords.boundsInWindow()
                        containerCenter = bounds.center
                        containerOrigin = bounds.topLeft
                        containerSize = coords.size
                    },
                contentAlignment = if (anchorBounds != null) Alignment.TopStart else Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = progress.value.coerceIn(0f, 1f)
                        }
                        .background(Color.Black.copy(alpha = scrimAlpha))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = dismissWithKeyboardHide,
                        ),
                )
                val genieModifier = if (anchorBounds != null) {
                    val maxX = (containerSize.width - menuSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                    val targetX = if (menuSize.width > 0 && containerSize.width > 0) {
                        ((anchorBounds.right - containerOrigin.x).roundToInt() - menuSize.width)
                            .coerceIn(edgeMarginPx, maxX)
                    } else {
                        0
                    }
                    val targetY = ((anchorBounds.bottom - containerOrigin.y).roundToInt() + gapPx)
                        .coerceAtLeast(edgeMarginPx)
                    Modifier
                        .onSizeChanged { menuSize = it }
                        .offset { IntOffset(targetX, targetY) }
                        .graphicsLayer {
                            val p = progress.value
                            val clampedP = p.coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(0.9f, 0f)
                            scaleX = lerp(0.12f, 1f, p)
                            scaleY = lerp(0.10f, 1f, p)
                            alpha = (clampedP * 1.8f).coerceIn(0f, 1f)
                        }
                } else {
                    Modifier.graphicsLayer {
                        val p = progress.value
                        val clampedP = p.coerceIn(0f, 1f)
                        val restCenter = containerCenter
                        val dx = if (restCenter != null) anchorCenter.x - restCenter.x else 0f
                        val dy = if (restCenter != null) anchorCenter.y - restCenter.y else 0f
                        scaleX = lerp(0.12f, 1f, p)
                        scaleY = lerp(0.10f, 1f, p)
                        translationX = dx * (1f - clampedP)
                        translationY = dy * (1f - clampedP)
                        alpha = (clampedP * 1.8f).coerceIn(0f, 1f)
                    }
                }
                content(genieModifier, dismissWithKeyboardHide)
            }
        }
    }
}

/**
 * Bounds-morphing glass dialog that smoothly expands [LiquidGlassSurface] from [anchorBounds]
 * (in window coordinates) into its centered resting size with a springy ease, then morphs back on dismiss.
 */
@Composable
fun MorphingGlassDialog(
    anchorBounds: Rect,
    onDismissRequest: () -> Unit,
    backdrop: com.kyant.backdrop.Backdrop? = null,
    surfaceColor: Color = DesignTokens.BgSurface.copy(alpha = 0.92f),
    restingPillColor: Color? = null,
    restingPillBorderColor: Color? = null,
    hideRestingPill: Boolean = false,
    restingPillBackground: (@Composable (shape: RoundedCornerShape) -> Unit)? = null,
    startCornerDp: Float = 25f,
    startTopStartDp: Float = startCornerDp,
    startTopEndDp: Float = startCornerDp,
    startBottomEndDp: Float = startCornerDp,
    startBottomStartDp: Float = startCornerDp,
    endCornerDp: Float = 30f,
    pillContent: (@Composable () -> Unit)? = null,
    onPillHiddenChange: ((Boolean) -> Unit)? = null,
    enableStepResize: Boolean = false,
    useInPlaceOverlay: Boolean = false,
    imeAware: Boolean = false,
    reserveFullHeight: Boolean = false,
    content: @Composable (dismiss: () -> Unit) -> Unit,
) {
    var isClosing by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(true) }
    var morphStarted by remember { mutableStateOf(false) }
    var hideOverlayForClose by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }

    val handleDismiss: () -> Unit = remember {
        { isClosing = true }
    }

    if (showDialog) {
        val dialogBodyOverlay: @Composable () -> Unit = {
            val dialogKeyboardController = LocalSoftwareKeyboardController.current
            var targetSize by remember { mutableStateOf(IntSize.Zero) }
            var containerOrigin by remember { mutableStateOf(Offset.Zero) }
            var containerSize by remember { mutableStateOf(IntSize.Zero) }
            val density = LocalDensity.current
            val appColors = LocalAppColors.current
            val accent = LocalDynamicColors.current.accent
            val glassIntensity = LocalTrueLiquidGlassIntensity.current
            val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
            val stepResizeSpec = remember {
                tween<Float>(durationMillis = 420, easing = CubicBezierEasing(0.3f, 1.25f, 0.45f, 1f))
            }
            val animTargetW = remember { Animatable(0f) }
            val animTargetH = remember { Animatable(0f) }

            LaunchedEffect(targetSize, enableStepResize) {
                if (targetSize == IntSize.Zero) return@LaunchedEffect
                if (!enableStepResize || animTargetW.value <= 0f || animTargetH.value <= 0f) {
                    animTargetW.snapTo(targetSize.width.toFloat())
                    animTargetH.snapTo(targetSize.height.toFloat())
                } else {
                    coroutineScope {
                        launch { animTargetW.animateTo(targetSize.width.toFloat(), stepResizeSpec) }
                        launch { animTargetH.animateTo(targetSize.height.toFloat(), stepResizeSpec) }
                    }
                }
            }

            val readyToOpen = targetSize != IntSize.Zero && containerSize != IntSize.Zero
            LaunchedEffect(readyToOpen) {
                if (readyToOpen && !isClosing && progress.value == 0f) {
                    onPillHiddenChange?.invoke(true)
                    morphStarted = true
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 500,
                            easing = CubicBezierEasing(0.3f, 1.25f, 0.45f, 1f),
                        ),
                    )
                }
            }
            androidx.compose.runtime.DisposableEffect(Unit) {
                onDispose {
                    onPillHiddenChange?.invoke(false)
                }
            }
            LaunchedEffect(isClosing) {
                if (isClosing) {
                    dialogKeyboardController?.hide()
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                    )
                    if (useInPlaceOverlay) {
                        hideOverlayForClose = true
                        onPillHiddenChange?.invoke(false)
                        withFrameNanos {}
                        showDialog = false
                        onDismissRequest()
                    } else {
                        onPillHiddenChange?.invoke(false)
                        withFrameNanos {}
                        hideOverlayForClose = true
                        withFrameNanos {}
                        showDialog = false
                        onDismissRequest()
                    }
                }
            }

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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = handleDismiss,
                        ),
                )

                val ready = targetSize != IntSize.Zero && containerSize != IntSize.Zero
                val startX = anchorBounds.left - containerOrigin.x
                val startY = anchorBounds.top - containerOrigin.y
                val imeBottomPx = if (imeAware) androidx.compose.foundation.layout.WindowInsets.ime.getBottom(density) else 0
                val hasCustomRestingPill = restingPillBackground != null || restingPillColor != null
                val restingPillBg = restingPillColor
                    ?: appColors.bgSurface.copy(alpha = 0.9f)
                val pillBorder = restingPillBorderColor
                    ?: if (restingPillColor == null) appColors.borderGlass else Color.Transparent
                val resolvedBackdrop = backdrop
                    ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop.current
                    ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop.current

                val dpPx = density.density
                val overshootPx = with(density) { 24.dp.toPx() }
                val baseW = targetSize.width.toFloat().coerceAtLeast(1f)
                val baseH = targetSize.height.toFloat().coerceAtLeast(1f)
                val contW = containerSize.width.toFloat().coerceAtLeast(1f)
                val contH = containerSize.height.toFloat().coerceAtLeast(1f)
                val restVisibleH = (containerSize.height - imeBottomPx).toFloat().coerceAtLeast(baseH)
                val restContentX = (contW - baseW) * 0.5f
                val restContentY = (restVisibleH - baseH) * 0.5f

                // Fixed stationary host box covering anchor + centered dialog + overshoot (+ step-resize/IME headroom).
                // Integer pixel origins guarantee 0.0px alignment between IntOffset and AGSL coordinates.
                val hostLeft = if (ready) {
                    val rawLeft = minOf(startX, restContentX) - overshootPx
                    kotlin.math.floor(rawLeft.coerceIn(0f, (contW - 1f).coerceAtLeast(0f)))
                } else 0f
                val hostRight = if (ready) {
                    val rawRight = maxOf(startX + anchorBounds.width, restContentX + baseW) + overshootPx
                    kotlin.math.ceil(rawRight.coerceIn((hostLeft + 1f).coerceAtMost(contW), contW))
                } else 1f
                val hostTop = if (ready) {
                    if (enableStepResize || imeAware || reserveFullHeight) {
                        0f
                    } else {
                        val rawTop = minOf(startY, restContentY) - overshootPx
                        kotlin.math.floor(rawTop.coerceIn(0f, (contH - 1f).coerceAtLeast(0f)))
                    }
                } else 0f
                val hostBottom = if (ready) {
                    if (enableStepResize || imeAware || reserveFullHeight) {
                        contH
                    } else {
                        val rawBottom = maxOf(startY + anchorBounds.height, restContentY + baseH) + overshootPx
                        kotlin.math.ceil(rawBottom.coerceIn((hostTop + 1f).coerceAtMost(contH), contH))
                    }
                } else 1f
                val hostW = (hostRight - hostLeft).coerceAtLeast(1f)
                val hostH = (hostBottom - hostTop).coerceAtLeast(1f)

                val startTlDp = if (isLtr) startTopStartDp else startTopEndDp
                val startTrDp = if (isLtr) startTopEndDp else startTopStartDp
                val startBrDp = if (isLtr) startBottomEndDp else startBottomStartDp
                val startBlDp = if (isLtr) startBottomStartDp else startBottomEndDp
                val morphShader = rememberMorphGlassRuntimeShader()
                val restingPath = remember { Path() }

                // Stationary morph container: NEVER resizes drawBackdrop, NEVER recomposes dialog body per frame.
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
                                val rw = if (enableStepResize && animTargetW.value > 0f) animTargetW.value else baseW
                                val rh = if (enableStepResize && animTargetH.value > 0f) animTargetH.value else baseH
                                val visH = (containerSize.height - imeBottomPx).toFloat().coerceAtLeast(rh)
                                val endX = (contW - rw) * 0.5f
                                val endY = (visH - rh) * 0.5f
                                val curW = lerp(anchorBounds.width, rw, p).coerceAtLeast(1f)
                                val curH = lerp(anchorBounds.height, rh, p).coerceAtLeast(1f)
                                val curX = lerp(startX, endX, p)
                                val curY = lerp(startY, endY, p)
                                clip = true
                                shape = SubRectRoundedShape(
                                    left = curX - hostLeft,
                                    top = curY - hostTop,
                                    right = curX + curW - hostLeft,
                                    bottom = curY + curH - hostTop,
                                    topLeftPx = lerp(startTlDp, endCornerDp, clampedP) * dpPx,
                                    topRightPx = lerp(startTrDp, endCornerDp, clampedP) * dpPx,
                                    bottomRightPx = lerp(startBrDp, endCornerDp, clampedP) * dpPx,
                                    bottomLeftPx = lerp(startBlDp, endCornerDp, clampedP) * dpPx,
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
                                        val glassAlpha = if (hasCustomRestingPill) {
                                            (clampedP / 0.35f).coerceIn(0f, 1f)
                                        } else {
                                            ((clampedP - 0.05f) / 0.30f).coerceIn(0f, 1f)
                                        }
                                        val rw = if (enableStepResize && animTargetW.value > 0f) animTargetW.value else baseW
                                        val rh = if (enableStepResize && animTargetH.value > 0f) animTargetH.value else baseH
                                        val visH = (containerSize.height - imeBottomPx).toFloat().coerceAtLeast(rh)
                                        val endX = (contW - rw) * 0.5f
                                        val endY = (visH - rh) * 0.5f
                                        val curW = lerp(anchorBounds.width, rw, p).coerceAtLeast(1f)
                                        val curH = lerp(anchorBounds.height, rh, p).coerceAtLeast(1f)
                                        val curX = lerp(startX, endX, p)
                                        val curY = lerp(startY, endY, p)
                                        drawMorphGlassRim(
                                            left = (curX - hostLeft).coerceIn(0f, size.width),
                                            top = (curY - hostTop).coerceIn(0f, size.height),
                                            right = (curX + curW - hostLeft).coerceIn(0f, size.width),
                                            bottom = (curY + curH - hostTop).coerceIn(0f, size.height),
                                            cornerRadiusPx = lerp(startCornerDp, endCornerDp, clampedP) * dpPx,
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
                                        val glassAlpha = if (hasCustomRestingPill) {
                                            (clampedP / 0.35f).coerceIn(0f, 1f)
                                        } else {
                                            ((clampedP - 0.05f) / 0.30f).coerceIn(0f, 1f)
                                        }
                                        val rw = if (enableStepResize && animTargetW.value > 0f) animTargetW.value else baseW
                                        val rh = if (enableStepResize && animTargetH.value > 0f) animTargetH.value else baseH
                                        val visH = (containerSize.height - imeBottomPx).toFloat().coerceAtLeast(rh)
                                        val endX = (contW - rw) * 0.5f
                                        val endY = (visH - rh) * 0.5f
                                        val curW = lerp(anchorBounds.width, rw, p).coerceAtLeast(1f)
                                        val curH = lerp(anchorBounds.height, rh, p).coerceAtLeast(1f)
                                        val curX = lerp(startX, endX, p)
                                        val curY = lerp(startY, endY, p)
                                        renderEffect = buildMorphLiquidGlassRenderEffect(
                                            shader = morphShader,
                                            hostWidthPx = maxW,
                                            hostHeightPx = maxH,
                                            rectLeftPx = curX - hostLeft,
                                            rectTopPx = curY - hostTop,
                                            rectWidthPx = curW,
                                            rectHeightPx = curH,
                                            cornerRadiusPx = lerp(startCornerDp, endCornerDp, clampedP) * dpPx,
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
                                            cornerTopLeftPx = lerp(startTlDp, endCornerDp, clampedP) * dpPx,
                                            cornerTopRightPx = lerp(startTrDp, endCornerDp, clampedP) * dpPx,
                                            cornerBottomRightPx = lerp(startBrDp, endCornerDp, clampedP) * dpPx,
                                            cornerBottomLeftPx = lerp(startBlDp, endCornerDp, clampedP) * dpPx,
                                            enableGlassLens = true,
                                        )
                                    },
                            ) {
                                StationaryPureBlurBackdrop(
                                    backdrop = resolvedBackdrop,
                                    intensity = glassIntensity,
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                        } else {
                            StationaryPureBlurBackdrop(
                                backdrop = resolvedBackdrop,
                                intensity = glassIntensity,
                                modifier = Modifier.matchParentSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .drawBehind {
                                        val clampedP = progress.value.coerceIn(0f, 1f)
                                        val glassAlpha = if (hasCustomRestingPill) {
                                            (clampedP / 0.35f).coerceIn(0f, 1f)
                                        } else {
                                            ((clampedP - 0.05f) / 0.30f).coerceIn(0f, 1f)
                                        }
                                        if (glassAlpha > 0.001f) {
                                            drawRect(surfaceColor.copy(alpha = surfaceColor.alpha * glassAlpha))
                                        }
                                    },
                            )
                        }

                        // Resting pill overlay (exact 1:1 with original: zero recomposition when flat color/border)
                        if (!hideRestingPill && restingPillBackground == null) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .drawBehind {
                                        val p = progress.value
                                        val clampedP = p.coerceIn(0f, 1f)
                                        val baseAlpha = if (hasCustomRestingPill) {
                                            1f - clampedP
                                        } else {
                                            1f - ((clampedP - 0.15f) / 0.30f).coerceIn(0f, 1f)
                                        }
                                        if (baseAlpha <= 0.001f) return@drawBehind
                                        val rw = if (enableStepResize && animTargetW.value > 0f) animTargetW.value else baseW
                                        val rh = if (enableStepResize && animTargetH.value > 0f) animTargetH.value else baseH
                                        val visH = (containerSize.height - imeBottomPx).toFloat().coerceAtLeast(rh)
                                        val endX = (contW - rw) * 0.5f
                                        val endY = (visH - rh) * 0.5f
                                        val curW = lerp(anchorBounds.width, rw, p).coerceAtLeast(1f)
                                        val curH = lerp(anchorBounds.height, rh, p).coerceAtLeast(1f)
                                        val curX = lerp(startX, endX, p)
                                        val curY = lerp(startY, endY, p)
                                        val l = curX - hostLeft
                                        val t = curY - hostTop
                                        val maxR = minOf(curW, curH) * 0.5f
                                        val tl = (lerp(startTlDp, endCornerDp, clampedP) * dpPx).coerceIn(0f, maxR)
                                        val tr = (lerp(startTrDp, endCornerDp, clampedP) * dpPx).coerceIn(0f, maxR)
                                        val br = (lerp(startBrDp, endCornerDp, clampedP) * dpPx).coerceIn(0f, maxR)
                                        val bl = (lerp(startBlDp, endCornerDp, clampedP) * dpPx).coerceIn(0f, maxR)
                                        restingPath.reset()
                                        restingPath.addRoundRect(
                                            RoundRect(
                                                left = l,
                                                top = t,
                                                right = l + curW,
                                                bottom = t + curH,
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
                                        if (pillBorder != Color.Transparent) {
                                            val strokePx = 1.dp.toPx()
                                            val half = strokePx * 0.5f
                                            val iw = (curW - strokePx).coerceAtLeast(0f)
                                            val ih = (curH - strokePx).coerceAtLeast(0f)
                                            if (iw > 0f && ih > 0f) {
                                                val imaxR = minOf(iw, ih) * 0.5f
                                                restingPath.reset()
                                                restingPath.addRoundRect(
                                                    RoundRect(
                                                        left = l + half,
                                                        top = t + half,
                                                        right = l + half + iw,
                                                        bottom = t + half + ih,
                                                        topLeftCornerRadius = CornerRadius((tl - half).coerceIn(0f, imaxR), (tl - half).coerceIn(0f, imaxR)),
                                                        topRightCornerRadius = CornerRadius((tr - half).coerceIn(0f, imaxR), (tr - half).coerceIn(0f, imaxR)),
                                                        bottomRightCornerRadius = CornerRadius((br - half).coerceIn(0f, imaxR), (br - half).coerceIn(0f, imaxR)),
                                                        bottomLeftCornerRadius = CornerRadius((bl - half).coerceIn(0f, imaxR), (bl - half).coerceIn(0f, imaxR)),
                                                    )
                                                )
                                                drawPath(
                                                    path = restingPath,
                                                    color = pillBorder.copy(alpha = pillBorder.alpha * baseAlpha),
                                                    style = Stroke(width = strokePx),
                                                )
                                            }
                                        }
                                    },
                            )
                        } else if (!hideRestingPill && restingPillBackground != null) {
                            MorphingCustomRestingPillLayer(
                                progress = progress,
                                animTargetW = animTargetW,
                                animTargetH = animTargetH,
                                enableStepResize = enableStepResize,
                                anchorBounds = anchorBounds,
                                startX = startX,
                                startY = startY,
                                hostLeft = hostLeft,
                                hostTop = hostTop,
                                baseW = baseW,
                                baseH = baseH,
                                contW = contW,
                                containerHeight = containerSize.height,
                                imeBottomPx = imeBottomPx,
                                startTopStartDp = startTopStartDp,
                                startTopEndDp = startTopEndDp,
                                startBottomEndDp = startBottomEndDp,
                                startBottomStartDp = startBottomStartDp,
                                endCornerDp = endCornerDp,
                                restingPillBackground = restingPillBackground,
                            )
                        }

                        if (pillContent != null) {
                            Box(
                                modifier = Modifier
                                    .size(
                                        with(density) { anchorBounds.width.toDp() },
                                        with(density) { anchorBounds.height.toDp() },
                                    )
                                    .graphicsLayer {
                                        val p = progress.value
                                        val clampedP = p.coerceIn(0f, 1f)
                                        val rw = if (enableStepResize && animTargetW.value > 0f) animTargetW.value else baseW
                                        val rh = if (enableStepResize && animTargetH.value > 0f) animTargetH.value else baseH
                                        val visH = (containerSize.height - imeBottomPx).toFloat().coerceAtLeast(rh)
                                        val endX = (contW - rw) * 0.5f
                                        val endY = (visH - rh) * 0.5f
                                        val curX = lerp(startX, endX, p)
                                        val curY = lerp(startY, endY, p)
                                        translationX = curX - hostLeft
                                        translationY = curY - hostTop
                                        alpha = ((0.35f - clampedP) / 0.35f).coerceIn(0f, 1f)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                pillContent()
                            }
                        }
                    }

                    // Dialog content: measured unbounded once, moved purely on GPU (ZERO per-frame recompositions!)
                    Box(
                        modifier = Modifier
                            .then(
                                if (ready) {
                                    Modifier.offset {
                                        IntOffset(
                                            (restContentX - hostLeft).roundToInt(),
                                            (restContentY - hostTop).roundToInt(),
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                            .onSizeChanged {
                                if (it != IntSize.Zero) {
                                    targetSize = it
                                }
                            }
                            .graphicsLayer {
                                if (!ready) {
                                    alpha = 0f
                                } else {
                                    val p = progress.value
                                    val clampedP = p.coerceIn(0f, 1f)
                                    val rw = if (enableStepResize && animTargetW.value > 0f) animTargetW.value else baseW
                                    val rh = if (enableStepResize && animTargetH.value > 0f) animTargetH.value else baseH
                                    val visH = (containerSize.height - imeBottomPx).toFloat().coerceAtLeast(rh)
                                    val endX = (contW - rw) * 0.5f
                                    val endY = (visH - rh) * 0.5f
                                    val curW = lerp(anchorBounds.width, rw, p).coerceAtLeast(1f)
                                    val curX = lerp(startX, endX, p)
                                    val curY = lerp(startY, endY, p)
                                    val liveX = curX + (curW - baseW) * 0.5f
                                    translationX = liveX - restContentX
                                    translationY = curY - restContentY
                                    alpha = ((clampedP - 0.30f) / 0.70f).coerceIn(0f, 1f)
                                }
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                    ) {
                        content(handleDismiss)
                    }
                }
            }
        }
        if (useInPlaceOverlay) {
            androidx.activity.compose.BackHandler(enabled = !isClosing) { handleDismiss() }
            dialogBodyOverlay()
        } else {
            Dialog(
                onDismissRequest = handleDismiss,
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
            ) {
                val dialogView = LocalView.current
                SideEffect {
                    (dialogView.parent as? DialogWindowProvider)?.window?.let { win ->
                        win.setWindowAnimations(0)
                        win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                        win.setDimAmount(0f)
                    }
                }
                dialogBodyOverlay()
            }
        }
    }
}

@Composable
private fun MorphingCustomRestingPillLayer(
    progress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    animTargetW: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    animTargetH: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    enableStepResize: Boolean,
    anchorBounds: Rect,
    startX: Float,
    startY: Float,
    hostLeft: Float,
    hostTop: Float,
    baseW: Float,
    baseH: Float,
    contW: Float,
    containerHeight: Int,
    imeBottomPx: Int,
    startTopStartDp: Float,
    startTopEndDp: Float,
    startBottomEndDp: Float,
    startBottomStartDp: Float,
    endCornerDp: Float,
    restingPillBackground: @Composable (shape: RoundedCornerShape) -> Unit,
) {
    val active by remember { derivedStateOf { progress.value < 0.999f } }
    if (!active) return
    val density = LocalDensity.current
    val p = progress.value
    val clampedP = p.coerceIn(0f, 1f)
    val baseAlpha = (1f - clampedP).coerceIn(0f, 1f)
    if (baseAlpha <= 0.001f) return
    val rw = if (enableStepResize && animTargetW.value > 0f) animTargetW.value else baseW
    val rh = if (enableStepResize && animTargetH.value > 0f) animTargetH.value else baseH
    val visH = (containerHeight - imeBottomPx).toFloat().coerceAtLeast(rh)
    val endX = (contW - rw) * 0.5f
    val endY = (visH - rh) * 0.5f
    val curW = lerp(anchorBounds.width, rw, p).coerceAtLeast(1f)
    val curH = lerp(anchorBounds.height, rh, p).coerceAtLeast(1f)
    val curX = lerp(startX, endX, p)
    val curY = lerp(startY, endY, p)
    val morphShape = RoundedCornerShape(
        topStart = lerp(startTopStartDp, endCornerDp, clampedP).dp,
        topEnd = lerp(startTopEndDp, endCornerDp, clampedP).dp,
        bottomEnd = lerp(startBottomEndDp, endCornerDp, clampedP).dp,
        bottomStart = lerp(startBottomStartDp, endCornerDp, clampedP).dp,
    )
    Box(
        modifier = Modifier
            .offset { IntOffset((curX - hostLeft).roundToInt(), (curY - hostTop).roundToInt()) }
            .size(with(density) { curW.toDp() }, with(density) { curH.toDp() })
            .graphicsLayer { alpha = baseAlpha },
    ) {
        restingPillBackground(morphShape)
    }
}

@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String? = null,
    onDismiss: (() -> Unit)? = null,
    icon: ImageVector? = null,
    surfaceAlpha: Float = 0.92f,
    enableLens: Boolean = true,
    anchorBounds: Rect? = null,
    startCornerDp: Float = 20f,
    startTopStartDp: Float = startCornerDp,
    startTopEndDp: Float = startCornerDp,
    startBottomEndDp: Float = startCornerDp,
    startBottomStartDp: Float = startCornerDp,
    restingPillColor: Color? = null,
    hideRestingPill: Boolean = false,
    restingPillBackground: (@Composable (shape: RoundedCornerShape) -> Unit)? = null,
    pillContent: (@Composable () -> Unit)? = null,
    onPillHiddenChange: ((Boolean) -> Unit)? = null,
) {
    val accent = LocalDynamicColors.current.accent
    val currentBackdrop = com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop.current ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop.current
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val resolvedDismissRequest: () -> Unit = {
        val action = pendingAction
        pendingAction = null
        if (action != null) action() else onDismissRequest()
    }

    val bodyContent: @Composable (dismissDialog: (() -> Unit)?) -> Unit = { dismissDialog ->
        Column(
            modifier = Modifier.width(300.dp).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = accent
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = DesignTokens.TextPrimary,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = DesignTokens.TextSecondary,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dismissLabel != null && onDismiss != null) {
                    DialogPillButton(
                        text = dismissLabel,
                        onClick = {
                            pendingAction = onDismiss
                            dismissDialog?.invoke() ?: onDismiss()
                        }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }

                DialogPillButton(
                    text = confirmLabel,
                    onClick = {
                        pendingAction = onConfirm
                        dismissDialog?.invoke() ?: onConfirm()
                    },
                    isPrimary = true,
                    textColor = accent
                )
            }
        }
    }

    if (anchorBounds != null) {
        val setDockActionHidden = LocalDockActionHiddenSetter.current
        val dockActionBg = LocalDockActionBg.current.value
        val dockPillContent = LocalDockActionPillContent.current.value
        val dockMorphOverlaySetter = LocalDockMorphOverlaySetter.current
        val isDockMorph = onPillHiddenChange == null && dockMorphOverlaySetter != null
        val resolvedPillHiddenChange = onPillHiddenChange ?: setDockActionHidden
        val resolvedPillColor = restingPillColor ?: if (onPillHiddenChange == null) dockActionBg else null
        val resolvedPillContent = pillContent ?: if (onPillHiddenChange == null) dockPillContent else null
        if (isDockMorph) {
            val currentBody = androidx.compose.runtime.rememberUpdatedState(bodyContent)
            val currentDismiss = androidx.compose.runtime.rememberUpdatedState(resolvedDismissRequest)
            val currentPillContent = androidx.compose.runtime.rememberUpdatedState(resolvedPillContent)
            androidx.compose.runtime.DisposableEffect(anchorBounds) {
                dockMorphOverlaySetter {
                    MorphingGlassDialog(
                        anchorBounds = anchorBounds,
                        onDismissRequest = {
                            dockMorphOverlaySetter(null)
                            currentDismiss.value()
                        },
                        startCornerDp = startCornerDp,
                        startTopStartDp = startTopStartDp,
                        startTopEndDp = startTopEndDp,
                        startBottomEndDp = startBottomEndDp,
                        startBottomStartDp = startBottomStartDp,
                        endCornerDp = 28f,
                        backdrop = currentBackdrop,
                        surfaceColor = DesignTokens.BgSurface.copy(alpha = surfaceAlpha),
                        restingPillColor = resolvedPillColor,
                        hideRestingPill = hideRestingPill,
                        restingPillBackground = restingPillBackground,
                        pillContent = currentPillContent.value,
                        onPillHiddenChange = resolvedPillHiddenChange,
                        useInPlaceOverlay = true,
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
                onDismissRequest = resolvedDismissRequest,
                startCornerDp = startCornerDp,
                startTopStartDp = startTopStartDp,
                startTopEndDp = startTopEndDp,
                startBottomEndDp = startBottomEndDp,
                startBottomStartDp = startBottomStartDp,
                endCornerDp = 28f,
                backdrop = currentBackdrop,
                surfaceColor = DesignTokens.BgSurface.copy(alpha = surfaceAlpha),
                restingPillColor = resolvedPillColor,
                hideRestingPill = hideRestingPill,
                restingPillBackground = restingPillBackground,
                pillContent = resolvedPillContent,
                onPillHiddenChange = resolvedPillHiddenChange,
            ) { dismiss ->
                bodyContent(dismiss)
            }
        }
    } else {
        AnimatedGlassDialog(
            onDismissRequest = resolvedDismissRequest
        ) { scale ->
            val dismissDialog = LocalAnimatedDialogDismiss.current
            LiquidGlassSurface(
                depth = GlassDepth.MID,
                shape = RoundedCornerShape(28.dp),
                backdrop = currentBackdrop,
                surfaceColor = DesignTokens.BgSurface.copy(alpha = surfaceAlpha),
                saturationOverride = 1.55f,
                tintAlphaOverride = 0.07f,
                enableLens = enableLens,
                modifier = Modifier
                    .width(300.dp)
                    .scale(scale)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
            ) {
                bodyContent(dismissDialog)
            }
        }
    }
}

@Composable
fun GlassCustomDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier.width(300.dp),
    content: @Composable () -> Unit
) {
    val currentBackdrop = com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop.current ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop.current

    AnimatedGlassDialog(onDismissRequest = onDismissRequest) { scale ->
        LiquidGlassSurface(
            depth = GlassDepth.MID,
            shape = RoundedCornerShape(28.dp),
            backdrop = currentBackdrop,
            surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f),
            saturationOverride = 1.55f,
            tintAlphaOverride = 0.07f,
            modifier = modifier
                .scale(scale)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
        ) {
            content()
        }
    }
}

@Composable
fun DialogPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = false,
    textColor: Color = if (isPrimary) com.gorilla.gallery.ui.theme.LocalDynamicColors.current.accent else DesignTokens.TextPrimary.copy(alpha = 0.85f),
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 8.dp)
) {
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .pressScale(scale = 0.94f)
            .clip(RoundedCornerShape(percent = 50))
            .background(if (isPrimary) textColor.copy(alpha = 0.15f) else com.gorilla.gallery.ui.theme.LocalAppColors.current.textPrimary.copy(alpha = 0.08f))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) textColor else textColor.copy(alpha = 0.5f),
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EditorSaveMorphDialog(
    anchorBounds: Rect?,
    backdrop: com.kyant.backdrop.Backdrop?,
    saveTitle: String,
    saveMessage: String,
    overwriteTitle: String,
    overwriteMessage: String,
    saveCopyLabel: String,
    overwriteLabel: String,
    cancelLabel: String,
    onSaveCopy: () -> Unit,
    onOverwrite: () -> Unit,
    onPillHiddenChange: (Boolean) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var step by remember { mutableStateOf("save") }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val appColors = LocalAppColors.current
    val resolvedDismissRequest: () -> Unit = {
        val action = pendingAction
        pendingAction = null
        onPillHiddenChange(false)
        onDismissRequest()
        action?.invoke()
    }

    val dialogBody: @Composable (dismiss: (() -> Unit)?) -> Unit = { dismiss ->
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        val isLandscapeLocal = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        androidx.compose.animation.AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState == "overwrite"
                val dir = if (forward) 1 else -1
                (androidx.compose.animation.slideInHorizontally(tween(340, easing = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f))) { dir * it / 3 } +
                    androidx.compose.animation.fadeIn(tween(240)))
                    .togetherWith(
                        androidx.compose.animation.slideOutHorizontally(tween(220)) { -dir * it / 3 } +
                            androidx.compose.animation.fadeOut(tween(160))
                    )
            },
            label = "editorSaveStep",
        ) { currentStep ->
            if (currentStep == "save") {
                Column(
                    modifier = Modifier
                        .widthIn(min = 300.dp, max = if (isLandscapeLocal) 440.dp else 328.dp)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(saveTitle, style = MaterialTheme.typography.titleLarge, color = appColors.textPrimary)
                    Text(
                        saveMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = appColors.textSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        androidx.compose.material3.Button(
                            onClick = {
                                pendingAction = onSaveCopy
                                dismiss?.invoke() ?: resolvedDismissRequest()
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight().pressScale(scale = 0.92f),
                        ) {
                            Text(saveCopyLabel, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                        androidx.compose.material3.Button(
                            onClick = { step = "overwrite" },
                            modifier = Modifier.weight(1f).fillMaxHeight().pressScale(scale = 0.92f),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = Color.Red.copy(alpha = 0.2f),
                                contentColor = Color.Red,
                            ),
                        ) {
                            Text(overwriteLabel, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(min = 300.dp, max = if (isLandscapeLocal) 440.dp else 328.dp)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(overwriteTitle, style = MaterialTheme.typography.titleLarge, color = appColors.textPrimary)
                    Text(overwriteMessage, style = MaterialTheme.typography.bodyMedium, color = appColors.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DialogPillButton(
                            text = cancelLabel,
                            onClick = { step = "save" },
                        )
                        Spacer(Modifier.width(8.dp))
                        DialogPillButton(
                            text = overwriteLabel,
                            onClick = {
                                pendingAction = onOverwrite
                                dismiss?.invoke() ?: resolvedDismissRequest()
                            },
                            isPrimary = true,
                            textColor = Color(0xFFFF5252),
                        )
                    }
                }
            }
        }
    }

    if (anchorBounds != null) {
        val accent = LocalDynamicColors.current.accent
        val doneLabel = androidx.compose.ui.res.stringResource(com.gorilla.gallery.R.string.action_done)
        MorphingGlassDialog(
            anchorBounds = anchorBounds,
            onDismissRequest = resolvedDismissRequest,
            startCornerDp = 21f,
            endCornerDp = 28f,
            backdrop = backdrop,
            useInPlaceOverlay = true,
            restingPillBackground = { shape ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .kernelSuGlassBackdrop(
                            shape = shape,
                            backdrop = backdrop,
                            enableLens = true,
                        )
                        .background(accent.copy(alpha = 0.20f), shape)
                        .border(1.dp, accent.copy(alpha = 0.44f), shape),
                )
            },
            pillContent = {
                Text(
                    text = doneLabel,
                    color = accent,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            },
            onPillHiddenChange = onPillHiddenChange,
            enableStepResize = true,
        ) { dismiss ->
            dialogBody(dismiss)
        }
    } else {
        GlassCustomDialog(
            onDismissRequest = resolvedDismissRequest,
            modifier = Modifier.widthIn(min = 300.dp, max = 340.dp),
        ) {
            dialogBody(LocalAnimatedDialogDismiss.current)
        }
    }
}
