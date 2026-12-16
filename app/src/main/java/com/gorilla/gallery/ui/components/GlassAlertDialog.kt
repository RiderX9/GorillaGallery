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
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            var hasOpened by remember { mutableStateOf(false) }

            LaunchedEffect(isVisible) {
                if (isVisible) {
                    hasOpened = true
                } else if (hasOpened) {
                    focusManager.clearFocus(force = true)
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
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current
            val dismissWithKeyboardHide: () -> Unit = {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                handleDismiss()
            }
            if (scrimAlpha == 0f) {
                val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
                SideEffect {
                    dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    dialogWindow?.setDimAmount(0f)
                }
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
                    focusManager.clearFocus(force = true)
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

    AnimatedGlassDialog(onDismissRequest = onDismissRequest) { scale ->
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
                            onClick = onDismiss
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    DialogPillButton(
                        text = confirmLabel,
                        onClick = onConfirm,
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
