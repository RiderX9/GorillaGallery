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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.compositeOver
import com.gorilla.gallery.ui.theme.LocalAppColors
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
    startCornerDp: Float = 25f,
    endCornerDp: Float = 30f,
    pillContent: (@Composable () -> Unit)? = null,
    onPillHiddenChange: ((Boolean) -> Unit)? = null,
    content: @Composable (dismiss: () -> Unit) -> Unit,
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
            val dialogView = LocalView.current
            val dialogKeyboardController = LocalSoftwareKeyboardController.current
            SideEffect {
                (dialogView.parent as? DialogWindowProvider)?.window?.let { win ->
                    win.setWindowAnimations(0)
                    win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    win.setDimAmount(0f)
                }
            }
            var targetSize by remember { mutableStateOf(IntSize.Zero) }
            var containerOrigin by remember { mutableStateOf(Offset.Zero) }
            var containerSize by remember { mutableStateOf(IntSize.Zero) }
            val density = LocalDensity.current
            val appColors = LocalAppColors.current

            LaunchedEffect(targetSize, containerSize) {
                if (targetSize != IntSize.Zero && containerSize != IntSize.Zero && !isClosing && progress.value == 0f) {
                    onPillHiddenChange?.invoke(true)
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 500,
                            easing = CubicBezierEasing(0.3f, 1.25f, 0.45f, 1f),
                        ),
                    )
                }
            }
            LaunchedEffect(isClosing) {
                if (isClosing) {
                    dialogKeyboardController?.hide()
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
                    )
                    onPillHiddenChange?.invoke(false)
                    withFrameNanos {}
                    withFrameNanos {}
                    showDialog = false
                    onDismissRequest()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        val bounds = coords.boundsInWindow()
                        containerOrigin = bounds.topLeft
                        containerSize = coords.size
                    },
                contentAlignment = Alignment.TopStart,
            ) {
                val p = progress.value
                val clampedP = p.coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = clampedP }
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = handleDismiss,
                        ),
                )

                val ready = targetSize != IntSize.Zero && containerSize != IntSize.Zero
                val curW = if (ready) lerp(anchorBounds.width, targetSize.width.toFloat(), p).coerceAtLeast(1f) else 1f
                val curH = if (ready) lerp(anchorBounds.height, targetSize.height.toFloat(), p).coerceAtLeast(1f) else 1f
                val startX = anchorBounds.left - containerOrigin.x
                val startY = anchorBounds.top - containerOrigin.y
                val endX = (containerSize.width - targetSize.width) / 2f
                val endY = (containerSize.height - targetSize.height) / 2f
                val curX = if (ready) lerp(startX, endX, p) else 0f
                val curY = if (ready) lerp(startY, endY, p) else 0f
                val cornerDp = lerp(startCornerDp, endCornerDp, clampedP).dp
                val morphShape = RoundedCornerShape(cornerDp)
                val glassAlpha = ((clampedP - 0.05f) / 0.30f).coerceIn(0f, 1f)
                val baseAlpha = (1f - ((clampedP - 0.15f) / 0.30f).coerceIn(0f, 1f))
                val restingPillBg = appColors.bgSurface.copy(alpha = 0.9f).compositeOver(appColors.bgBase)
                val resolvedBackdrop = backdrop
                    ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop.current
                    ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop.current

                Box(
                    modifier = Modifier
                        .offset { IntOffset(curX.roundToInt(), curY.roundToInt()) }
                        .then(
                            if (ready) {
                                with(density) { Modifier.size(curW.toDp(), curH.toDp()) }
                            } else {
                                Modifier
                            }
                        )
                        .graphicsLayer {
                            alpha = if (ready) 1f else 0f
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    if (ready && baseAlpha > 0.001f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = baseAlpha }
                                .background(restingPillBg, morphShape)
                                .border(1.dp, appColors.borderGlass, morphShape),
                        )
                    }
                    if (ready && glassAlpha > 0.001f) {
                        LiquidGlassSurface(
                            depth = GlassDepth.MID,
                            shape = morphShape,
                            backdrop = resolvedBackdrop,
                            surfaceColor = surfaceColor,
                            saturationOverride = 1.55f,
                            tintAlphaOverride = 0.07f * clampedP,
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = glassAlpha },
                        ) {}
                    }
                    Box(
                        modifier = Modifier
                            .then(if (ready) Modifier.fillMaxSize().clip(morphShape) else Modifier),
                    ) {
                        if (pillContent != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .wrapContentSize(unbounded = true, align = Alignment.TopEnd)
                                    .graphicsLayer {
                                        alpha = if (ready) ((0.35f - clampedP) / 0.35f).coerceIn(0f, 1f) else 0f
                                    },
                            ) {
                                pillContent()
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .wrapContentSize(unbounded = true, align = Alignment.TopCenter)
                                .onSizeChanged { if (targetSize == IntSize.Zero) targetSize = it }
                                .graphicsLayer {
                                    alpha = if (ready) ((clampedP - 0.30f) / 0.70f).coerceIn(0f, 1f) else 0f
                                },
                        ) {
                            content(handleDismiss)
                        }
                    }
                }
            }
        }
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
) {
    val accent = LocalDynamicColors.current.accent
    val currentBackdrop = com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop.current ?: com.gorilla.gallery.ui.theme.LocalLiquidGlassBackdrop.current
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    AnimatedGlassDialog(
        onDismissRequest = {
            val action = pendingAction
            pendingAction = null
            if (action != null) action() else onDismissRequest()
        }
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
            Column(
                modifier = Modifier.padding(28.dp),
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
