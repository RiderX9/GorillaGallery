package com.gorilla.gallery.ui.components

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.gorilla.gallery.ui.screens.viewer.ZeroRoundedCornerShape
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.drawPlainBackdrop

private val FrostedHeaderShapeProvider: () -> Shape = { ZeroRoundedCornerShape }

// Empty effects: captures the raw, flat, neutral backdrop pixels with zero vibrancy boost and
// zero extra padding above y = 0.
private val FrostedHeaderRawCaptureEffects: BackdropEffectScope.() -> Unit = {}

private val FrostedHeaderBottomTail = 22.dp
private val FrostedHeaderPreBlurRadius = 6.dp
private val FrostedHeaderMainBlurRadius = 11.dp
private const val FrostedHeaderFadeStart = 0.56f

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private class Api31AlphaMaskSpec(
    fadeStart: Float,
    fadeEnd: Float,
    steps: Int = 32,
) {
    val positions = FloatArray(steps + 1) { i -> i.toFloat() / steps }
    val colors = IntArray(steps + 1) { i ->
        val y = positions[i]
        val alpha = ((1f - smoothstep(fadeStart, fadeEnd, y)) * 255f).toInt().coerceIn(0, 255)
        android.graphics.Color.argb(alpha, 0, 0, 0)
    }
}

private val Api31BlurMaskSpec = Api31AlphaMaskSpec(fadeStart = FrostedHeaderFadeStart, fadeEnd = 1.00f)

// Single-pass float composite chained directly after hardware RenderEffect.createBlurEffect:
// - Mixes the top scrim in pure float (no 8-bit SRC_OVER blending of bgBase over bgBase).
// - Detects empty bgBase pixels (rawDiff <= 1.5/255) and passes them through untouched so dark
//   adaptive themes never show ±1 horizontal Venetian-blind banding lines.
// - Applies subtle RGB interleaved-gradient-noise dithering only where real photo content exists.
private const val FrostedHeaderCompositeShaderSource = """
uniform shader content;
uniform float2 headerSize;
uniform float fadeStart;
layout(color) uniform half4 scrimColor;
uniform float topAlpha;

float smooth01(float x) {
    float t = clamp(x, 0.0, 1.0);
    return t * t * (3.0 - 2.0 * t);
}

float ign(float2 p) {
    return fract(52.9829189 * fract(dot(p, float2(0.06711056, 0.00583715))));
}

half4 main(float2 coord) {
    half3 blurred = content.eval(coord).rgb;
    float yNorm = clamp(coord.y / max(headerSize.y, 1.0), 0.0, 1.0);

    // Measure whether real thumbnail content is behind this pixel vs empty bgBase
    half3 rawDelta = abs(blurred - scrimColor.rgb);
    float rawDiff = max(max(float(rawDelta.r), float(rawDelta.g)), float(rawDelta.b));
    float contentPresence = smooth01(clamp((rawDiff - 0.0025) / 0.0055, 0.0, 1.0));

    // Apply top scrim in pure floating point (eliminates 8-bit SRC_OVER stripes)
    float scrimT = 1.0 - smooth01(yNorm);
    half3 tinted = mix(blurred, scrimColor.rgb, half(topAlpha * scrimT));
    half3 cleanTinted = mix(scrimColor.rgb, tinted, half(contentPresence));

    // Smooth vertical fade at bottom of header
    float fadeT = clamp((yNorm - fadeStart) / max(1.0 - fadeStart, 0.001), 0.0, 1.0);
    float blurMask = 1.0 - smooth01(fadeT);

    // Top zone writes opaque (alpha = 1.0, zero SRC_OVER); fade zone suppresses empty
    // bgBase pixels (alpha = 0.0) so untouched bgBase passes straight through with zero error.
    float finalAlpha = (blurMask >= 0.999) ? 1.0 : (blurMask * contentPresence);

    // Subtle RGB dithering on actual photo content (breaks up 8-bit OLED gradient banding)
    float noise = (ign(coord) - 0.5) * (1.3 / 255.0) * contentPresence;
    half3 finalRgb = clamp(cleanTinted + half3(noise), half3(0.0), half3(1.0));

    return half4(finalRgb * half(finalAlpha), half(finalAlpha));
}
"""

/**
 * Single-layer frosted top header matching Focus Go:
 * - On Android 13+ (API 33+): chains a single hardware [RenderEffect.createBlurEffect] (`14.dp`,
 *   `MIRROR`) directly into a float AGSL composite shader that handles the vertical fade, top
 *   scrim, empty-background suppression, and RGB dithering in one pass with zero 8-bit `SRC_OVER`
 *   banding lines on dark adaptive themes.
 * - On Android 12 (API 31–32): falls back to a single hardware Gaussian blur + smooth mask/scrim.
 */
@Composable
fun FrostedTopHeaderContainer(
    enabled: Boolean,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val appColors = LocalAppColors.current
    if (!enabled || backdrop == null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(appColors.bgBase),
            content = content,
        )
        return
    }

    val bgBase = appColors.bgBase
    val isDark = appColors.isDark
    val topScrimAlpha = if (isDark) 0.80f else 0.86f

    val compositeShader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        remember { runCatching { RuntimeShader(FrostedHeaderCompositeShaderSource) }.getOrNull() }
    } else {
        null
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .layout { measurable, constraints ->
                    val extraTailPx = FrostedHeaderBottomTail.roundToPx()
                    val extendedHeight = if (constraints.hasBoundedHeight) {
                        constraints.maxHeight + extraTailPx
                    } else {
                        constraints.minHeight + extraTailPx
                    }
                    val placeable = measurable.measure(
                        constraints.copy(
                            minHeight = extendedHeight,
                            maxHeight = extendedHeight,
                        )
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(0, 0)
                    }
                },
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && compositeShader != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clipToBounds()
                        .graphicsLayer {
                            val w = size.width
                            val h = size.height
                            if (w < 1f || h < 1f) {
                                renderEffect = null
                                return@graphicsLayer
                            }
                            val prePx = FrostedHeaderPreBlurRadius.toPx()
                            val mainPx = FrostedHeaderMainBlurRadius.toPx()
                            val preBlurEffect = RenderEffect.createBlurEffect(prePx, prePx, Shader.TileMode.MIRROR)
                            val mainBlurEffect = RenderEffect.createBlurEffect(mainPx, mainPx, Shader.TileMode.MIRROR)
                            val blurEffect = RenderEffect.createChainEffect(mainBlurEffect, preBlurEffect)
                            compositeShader.setFloatUniform("headerSize", w, h)
                            compositeShader.setFloatUniform("fadeStart", FrostedHeaderFadeStart)
                            compositeShader.setColorUniform("scrimColor", bgBase.copy(alpha = 1f).toArgb())
                            compositeShader.setFloatUniform("topAlpha", topScrimAlpha)
                            val compositeEffect = RenderEffect.createRuntimeShaderEffect(compositeShader, "content")
                            renderEffect = RenderEffect
                                .createChainEffect(compositeEffect, blurEffect)
                                .asComposeRenderEffect()
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .drawPlainBackdrop(
                                    backdrop = backdrop,
                                    shape = FrostedHeaderShapeProvider,
                                    effects = FrostedHeaderRawCaptureEffects,
                                ),
                        )
                    }
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val maskPaint = remember {
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        isDither = true
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                    }
                }
                val maskCacheState = remember { floatArrayOf(-1f) }
                val scrimPaint = remember {
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        isDither = true
                    }
                }
                val scrimCacheState = remember(bgBase, topScrimAlpha) { floatArrayOf(-1f) }

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clipToBounds()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val h = size.height
                            if (h > 0f) {
                                if (maskCacheState[0] != h) {
                                    maskCacheState[0] = h
                                    maskPaint.shader = LinearGradient(
                                        0f, 0f, 0f, h,
                                        Api31BlurMaskSpec.colors,
                                        Api31BlurMaskSpec.positions,
                                        Shader.TileMode.CLAMP,
                                    )
                                }
                                drawIntoCanvas { canvas ->
                                    canvas.nativeCanvas.drawRect(0f, 0f, size.width, h, maskPaint)
                                }
                            }
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                val prePx = FrostedHeaderPreBlurRadius.toPx()
                                val mainPx = FrostedHeaderMainBlurRadius.toPx()
                                val preBlur = RenderEffect.createBlurEffect(prePx, prePx, Shader.TileMode.MIRROR)
                                val mainBlur = RenderEffect.createBlurEffect(mainPx, mainPx, Shader.TileMode.MIRROR)
                                renderEffect = RenderEffect
                                    .createChainEffect(mainBlur, preBlur)
                                    .asComposeRenderEffect()
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .drawPlainBackdrop(
                                        backdrop = backdrop,
                                        shape = FrostedHeaderShapeProvider,
                                        effects = FrostedHeaderRawCaptureEffects,
                                    ),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawBehind {
                            val h = size.height
                            if (h <= 0f) return@drawBehind
                            if (scrimCacheState[0] != h) {
                                scrimCacheState[0] = h
                                val steps = 32
                                val positions = FloatArray(steps + 1) { i -> i.toFloat() / steps }
                                val colors = IntArray(steps + 1) { i ->
                                    val a = (topScrimAlpha * (1f - smoothstep(0f, 1f, positions[i]))).coerceIn(0f, 1f)
                                    bgBase.copy(alpha = a).toArgb()
                                }
                                scrimPaint.shader = LinearGradient(
                                    0f, 0f, 0f, h,
                                    colors,
                                    positions,
                                    Shader.TileMode.CLAMP,
                                )
                            }
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawRect(0f, 0f, size.width, h, scrimPaint)
                            }
                        },
                )
            } else {
                val fallbackBrush = remember(bgBase) {
                    Brush.verticalGradient(
                        0.00f to bgBase.copy(alpha = 0.94f),
                        0.72f to bgBase.copy(alpha = 0.78f),
                        1.00f to Color.Transparent,
                    )
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(fallbackBrush),
                )
            }
        }

        content()
    }
}
