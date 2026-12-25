package com.gorilla.gallery.ui.screens.viewer

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.components.DialogPillButton
import com.gorilla.gallery.ui.theme.BlurIntensity
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalTrueLiquidGlassIntensity
import com.gorilla.gallery.ui.theme.pressScale
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import kotlin.math.ceil
import kotlin.math.roundToInt

internal val ZeroRoundedCornerShape = RoundedCornerShape(0.dp)
private val ZeroShapeProvider: () -> Shape = { ZeroRoundedCornerShape }

internal const val MORPH_COMPOSITE_RESTING_OVER_GLASS = 0f
internal const val MORPH_COMPOSITE_GLASS_OVER_RESTING = 1f

/**
 * Exact 1:1 AGSL port of `kyant-backdrop`'s `RoundedRectRefractionWithDispersionShaderString`,
 * `DefaultHighlightShaderString`, `BlendMode.Hue`, and `LiquidGlassSurface`/`kernelSuGlassBackdrop`
 * surface compositing — runs on a stationary fixed-size GPU-cached `vibrancy() + blur()` layer
 * so open/close animations never resize `drawBackdrop`, never re-blur static photos/SVGs,
 * never allocate per-frame FBOs or CPU `BlurMaskFilter`s, and match resting `kernelSuGlassBackdrop`
 * pills pixel-for-pixel at `p = 0.000` (zero snap, zero stutter).
 */
private const val MorphLiquidGlassShaderSource = """
uniform shader content;
uniform float2 hostSize;
uniform float2 rectCenter;
uniform float2 halfSize;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float glassAlpha;
uniform float baseAlpha;
uniform float compositeMode;
uniform float glassLensEnabled;
layout(color) uniform half4 frostedColor;
uniform float frostedAlpha;
layout(color) uniform half4 restingColor;
uniform float restingAlpha;
layout(color) uniform half4 accentColor;
uniform float glassTintAlpha;
uniform float restingTintAlpha;
uniform float whitePlusAlpha;
uniform float glassHighlightAlpha;
uniform float rimStrokeHalf;
uniform float rimBlur;
uniform float innerShadowRadius;
uniform float innerShadowAlpha;
uniform float glassSubtleTintAlpha;
uniform float extraBlurRadius;

float radiusAt(float2 coord, float4 radii) {
    if (coord.x >= 0.0) {
        if (coord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (coord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 hs, float radius) {
    float2 cornerCoord = abs(coord) - (hs - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 hs, float radius) {
    float2 cornerCoord = abs(coord) - (hs - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        float2 mc = max(cornerCoord, 0.0);
        float len = length(mc);
        return sign(coord) * (len > 1e-5 ? mc / len : float2(0.70710678));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float circleMap(float x) {
    float xc = clamp(x, 0.0, 1.0);
    return 1.0 - sqrt(max(0.0, 1.0 - xc * xc));
}

float lum(float3 c) {
    return dot(c, float3(0.30, 0.59, 0.11));
}

float sat(float3 c) {
    return max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
}

float3 clipColor(float3 c) {
    float l = lum(c);
    float n = min(c.r, min(c.g, c.b));
    float x = max(c.r, max(c.g, c.b));
    if (n < 0.0) {
        c = l + ((c - l) * l) / max(l - n, 1e-4);
    }
    if (x > 1.0) {
        c = l + ((c - l) * (1.0 - l)) / max(x - l, 1e-4);
    }
    return c;
}

float3 setLum(float3 c, float l) {
    return clipColor(c + float3(l - lum(c)));
}

float3 setSat(float3 c, float s) {
    float mn = min(c.r, min(c.g, c.b));
    float mx = max(c.r, max(c.g, c.b));
    if (mx > mn) {
        return ((c - mn) * s) / (mx - mn);
    }
    return float3(0.0);
}

float4 blendHuePremul(float3 dstPremul, float dstA, float3 srcRgb, float srcA) {
    if (srcA <= 0.0001) return float4(dstPremul, dstA);
    float3 dstStraight = (dstA > 0.0001) ? clamp(dstPremul / dstA, 0.0, 1.0) : float3(0.0);
    float3 h = setLum(setSat(srcRgb, sat(dstStraight)), lum(dstStraight));
    float3 outPremul = (1.0 - srcA) * dstPremul
        + (1.0 - dstA) * (srcRgb * srcA)
        + (srcA * dstA) * h;
    float outA = srcA + dstA * (1.0 - srcA);
    return float4(clamp(outPremul, 0.0, 1.0), clamp(outA, 0.0, 1.0));
}

half4 evalClamped(float2 p) {
    return content.eval(clamp(p, float2(0.5), hostSize - float2(0.5)));
}

half4 evalSoft(float2 p) {
    if (extraBlurRadius <= 0.5) {
        return evalClamped(p);
    }
    float r1 = extraBlurRadius * 0.5;
    float r2 = extraBlurRadius;
    float d2 = r2 * 0.70710678;
    half4 c = evalClamped(p) * 0.16;
    c += (evalClamped(p + float2(r1, 0.0)) + evalClamped(p + float2(-r1, 0.0))
        + evalClamped(p + float2(0.0, r1)) + evalClamped(p + float2(0.0, -r1))) * 0.11;
    c += (evalClamped(p + float2(r2, 0.0)) + evalClamped(p + float2(-r2, 0.0))
        + evalClamped(p + float2(0.0, r2)) + evalClamped(p + float2(0.0, -r2))) * 0.05;
    c += (evalClamped(p + float2(d2, d2)) + evalClamped(p + float2(-d2, d2))
        + evalClamped(p + float2(d2, -d2)) + evalClamped(p + float2(-d2, -d2))) * 0.05;
    return c;
}

half4 main(float2 coord) {
    float2 centeredCoord = coord - rectCenter;
    float maxR = min(halfSize.x, halfSize.y);
    float radius = min(radiusAt(centeredCoord, cornerRadii), maxR);
    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (sd > 2.0) {
        return half4(0.0);
    }

    float gradRadius = min(radius * 1.5, maxR);
    float2 shapeGrad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);

    // Exact kyant-backdrop DefaultHighlightShaderString (45 deg, falloff = 1.0, BlendMode.Plus)
    float hiIntensity = abs(dot(shapeGrad, float2(0.70710678, 0.70710678)));
    float rimMask = smoothstep(-(rimStrokeHalf + rimBlur * 1.25), -(rimStrokeHalf - rimBlur * 1.25), sd);
    float rimBase = 0.5 * hiIntensity * rimMask;

    float3 accentRgb = float3(accentColor.rgb);

    // Shared exact kyant-backdrop curved lens + 7-tap chromatic dispersion (computed once if needed),
    // preserving premultiplied alpha so transparent backdrop areas (e.g. letterbox borders) match Skia 1:1.
    bool needLens = (baseAlpha > 0.001) || (glassAlpha > 0.001 && glassLensEnabled > 0.5);
    float3 lensBg = float3(0.0);
    float lensBgA = 0.0;
    if (needLens) {
        if (-sd >= refractionHeight) {
            half4 softSample = evalSoft(coord);
            lensBg = float3(softSample.rgb);
            lensBgA = float(softSample.a);
        } else {
            float sdClamped = min(sd, 0.0);
            float d = circleMap(1.0 - (-sdClamped) / max(refractionHeight, 1.0)) * refractionAmount;
            float cLen = length(centeredCoord);
            float2 cDir = cLen > 1e-4 ? centeredCoord / cLen : float2(0.0);
            float2 gSum = shapeGrad + cDir;
            float gLen = length(gSum);
            float2 refrGrad = gLen > 1e-5 ? gSum / gLen : shapeGrad;

            float2 refractedCoord = coord + d * refrGrad;
            float dispersionIntensity = (centeredCoord.x * centeredCoord.y) / max(halfSize.x * halfSize.y, 1.0);
            float2 dispersedCoord = d * refrGrad * dispersionIntensity;

            float3 dispColor = float3(0.0);
            float dispAlpha = 0.0;
            half4 red = evalClamped(refractedCoord + dispersedCoord);
            dispColor.r += float(red.r) / 3.5;
            dispAlpha += float(red.a) / 7.0;

            half4 orange = evalClamped(refractedCoord + dispersedCoord * (2.0 / 3.0));
            dispColor.r += float(orange.r) / 3.5;
            dispColor.g += float(orange.g) / 7.0;
            dispAlpha += float(orange.a) / 7.0;

            half4 yellow = evalClamped(refractedCoord + dispersedCoord * (1.0 / 3.0));
            dispColor.r += float(yellow.r) / 3.5;
            dispColor.g += float(yellow.g) / 3.5;
            dispAlpha += float(yellow.a) / 7.0;

            half4 green = evalClamped(refractedCoord);
            dispColor.g += float(green.g) / 3.5;
            dispAlpha += float(green.a) / 7.0;

            half4 cyan = evalClamped(refractedCoord - dispersedCoord * (1.0 / 3.0));
            dispColor.g += float(cyan.g) / 3.5;
            dispColor.b += float(cyan.b) / 3.0;
            dispAlpha += float(cyan.a) / 7.0;

            half4 blue = evalClamped(refractedCoord - dispersedCoord * (2.0 / 3.0));
            dispColor.b += float(blue.b) / 3.0;
            dispAlpha += float(blue.a) / 7.0;

            half4 purple = evalClamped(refractedCoord - dispersedCoord);
            dispColor.r += float(purple.r) / 7.0;
            dispColor.b += float(purple.b) / 3.0;
            dispAlpha += float(purple.a) / 7.0;

            if (extraBlurRadius > 0.5) {
                float rimBlurFade = smoothstep(0.0, max(refractionHeight, 1.0), -sdClamped);
                half4 softRefr = evalSoft(refractedCoord);
                lensBg = mix(dispColor, float3(softRefr.rgb), rimBlurFade);
                lensBgA = mix(dispAlpha, float(softRefr.a), rimBlurFade);
            } else {
                lensBg = dispColor;
                lensBgA = dispAlpha;
            }
        }
    }

    // Layer 1: LiquidGlassSurface (vibrancy+blur [+ optional lens], Hue tint, BgSurface, white Plus sheen, Highlight.Default, top InnerShadow)
    float3 l1Premul = float3(0.0);
    float l1A = 0.0;
    if (glassAlpha > 0.001) {
        float3 baseBg;
        float baseBgA;
        if (glassLensEnabled > 0.5) {
            baseBg = lensBg;
            baseBgA = lensBgA;
        } else {
            half4 softSample = evalSoft(coord);
            baseBg = float3(softSample.rgb);
            baseBgA = float(softSample.a);
        }
        baseBgA = clamp(baseBgA, 0.0, 1.0);
        float4 b1 = blendHuePremul(baseBg, baseBgA, accentRgb, glassTintAlpha);
        l1A = frostedAlpha + b1.a * (1.0 - frostedAlpha);
        l1Premul = float3(frostedColor.rgb) * frostedAlpha + b1.rgb * (1.0 - frostedAlpha);
        l1Premul = clamp(l1Premul + float3(whitePlusAlpha), 0.0, 1.0);
        l1A = clamp(l1A + whitePlusAlpha, 0.0, 1.0);
        float4 b2 = blendHuePremul(l1Premul, l1A, accentRgb, glassSubtleTintAlpha);
        l1Premul = b2.rgb;
        l1A = b2.a;
        float l1Rim = rimBase * glassHighlightAlpha;
        l1Premul = clamp(l1Premul + float3(l1Rim), 0.0, 1.0);
        l1A = clamp(l1A + l1Rim, 0.0, 1.0);
        if (innerShadowAlpha > 0.0001 && innerShadowRadius > 0.5) {
            float topDist = max(0.0, coord.y - (rectCenter.y - halfSize.y));
            float topFade = 1.0 - smoothstep(0.0, innerShadowRadius, topDist);
            l1Premul = l1Premul * (1.0 - topFade * innerShadowAlpha);
        }
    }

    // Layer 2: kernelSuGlassBackdrop (exact kyant-backdrop lens + 7-tap chromatic dispersion + surfaceContainer(0.4) + Skia Hue + Highlight.Default(1.0))
    float3 l2Premul = float3(0.0);
    float l2A = 0.0;
    if (baseAlpha > 0.001) {
        float bgA = clamp(lensBgA, 0.0, 1.0);
        float rA = restingAlpha + bgA * (1.0 - restingAlpha);
        float3 rPremul = float3(restingColor.rgb) * restingAlpha + lensBg * (1.0 - restingAlpha);
        float4 b2 = blendHuePremul(rPremul, rA, accentRgb, restingTintAlpha);
        l2Premul = clamp(b2.rgb + float3(rimBase), 0.0, 1.0);
        l2A = clamp(b2.a + rimBase, 0.0, 1.0);
    }

    half4 c1 = half4(half3(l1Premul), half(l1A)) * half(glassAlpha);
    half4 c2 = half4(half3(l2Premul), half(l2A)) * half(baseAlpha);
    if (compositeMode < 0.5) {
        return c2 + c1 * (1.0 - c2.a);
    } else {
        return c1 + c2 * (1.0 - c1.a);
    }
}
"""

@Composable
internal fun rememberMorphGlassRuntimeShader(): RuntimeShader? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        remember {
            runCatching { RuntimeShader(MorphLiquidGlassShaderSource) }
                .onFailure { android.util.Log.e("GorillaGallery", "MorphGlass AGSL compile failed", it) }
                .getOrNull()
        }
    } else {
        null
    }
}

@androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun buildMorphLiquidGlassRenderEffect(
    shader: RuntimeShader,
    hostWidthPx: Float,
    hostHeightPx: Float,
    rectLeftPx: Float,
    rectTopPx: Float,
    rectWidthPx: Float,
    rectHeightPx: Float,
    cornerRadiusPx: Float,
    density: Float,
    glassAlpha: Float,
    baseAlpha: Float,
    compositeMode: Float,
    frostedColor: Color,
    restingColor: Color,
    accentColor: Color,
    glassTintAlpha: Float,
    restingTintAlpha: Float,
    isDark: Boolean,
    intensity: BlurIntensity,
    cornerTopLeftPx: Float = cornerRadiusPx,
    cornerTopRightPx: Float = cornerRadiusPx,
    cornerBottomRightPx: Float = cornerRadiusPx,
    cornerBottomLeftPx: Float = cornerRadiusPx,
    enableGlassLens: Boolean = false,
    glassHighlightAlphaOverride: Float? = null,
    whitePlusAlphaOverride: Float? = null,
    innerShadowAlphaOverride: Float? = null,
    extraBlurRadiusPx: Float = 0f,
): androidx.compose.ui.graphics.RenderEffect {
    val reflectScale = when (intensity) {
        BlurIntensity.LOW -> 0.3f
        BlurIntensity.MEDIUM -> 1f
        BlurIntensity.HIGH -> 1.5f
    }
    val refractionPx = 24f * density
    val rimStrokeHalfPx = ceil(0.5f * density)
    val rimBlurPx = 0.25f * density
    val innerShadowRadiusPx = 9f * density
    val innerShadowBaseAlpha = if (isDark) 0.28f else 0.24f
    val innerShadowAlpha = innerShadowAlphaOverride
        ?: (0.15f * (innerShadowBaseAlpha * reflectScale).coerceIn(0f, 1f))
    val glassHighlightAlpha = glassHighlightAlphaOverride
        ?: ((if (isDark) 0.48f else 0.24f) * reflectScale).coerceIn(0f, 1f)
    val whitePlusAlpha = whitePlusAlphaOverride ?: if (isDark) 0.014f else 0.006f
    val hasAccent = accentColor != Color.Unspecified
    val safeAccent = if (hasAccent) accentColor else Color.Transparent

    shader.setFloatUniform("hostSize", hostWidthPx.coerceAtLeast(1f), hostHeightPx.coerceAtLeast(1f))
    shader.setFloatUniform(
        "rectCenter",
        rectLeftPx + rectWidthPx * 0.5f,
        rectTopPx + rectHeightPx * 0.5f,
    )
    shader.setFloatUniform(
        "halfSize",
        (rectWidthPx * 0.5f).coerceAtLeast(0.5f),
        (rectHeightPx * 0.5f).coerceAtLeast(0.5f),
    )
    shader.setFloatUniform(
        "cornerRadii",
        cornerTopLeftPx.coerceAtLeast(0f),
        cornerTopRightPx.coerceAtLeast(0f),
        cornerBottomRightPx.coerceAtLeast(0f),
        cornerBottomLeftPx.coerceAtLeast(0f),
    )
    shader.setFloatUniform("refractionHeight", refractionPx)
    shader.setFloatUniform("refractionAmount", -refractionPx)
    shader.setFloatUniform("glassAlpha", glassAlpha.coerceIn(0f, 1f))
    shader.setFloatUniform("baseAlpha", baseAlpha.coerceIn(0f, 1f))
    shader.setFloatUniform("compositeMode", compositeMode)
    shader.setFloatUniform("glassLensEnabled", if (enableGlassLens) 1f else 0f)
    shader.setColorUniform("frostedColor", frostedColor.copy(alpha = 1f).toArgb())
    shader.setFloatUniform("frostedAlpha", frostedColor.alpha)
    shader.setColorUniform("restingColor", restingColor.copy(alpha = 1f).toArgb())
    shader.setFloatUniform("restingAlpha", restingColor.alpha)
    shader.setColorUniform("accentColor", safeAccent.copy(alpha = 1f).toArgb())
    shader.setFloatUniform("glassTintAlpha", if (hasAccent) glassTintAlpha else 0f)
    shader.setFloatUniform("restingTintAlpha", if (hasAccent) restingTintAlpha else 0f)
    shader.setFloatUniform("whitePlusAlpha", whitePlusAlpha)
    shader.setFloatUniform("glassHighlightAlpha", glassHighlightAlpha)
    shader.setFloatUniform("rimStrokeHalf", rimStrokeHalfPx)
    shader.setFloatUniform("rimBlur", rimBlurPx)
    shader.setFloatUniform("innerShadowRadius", innerShadowRadiusPx)
    shader.setFloatUniform("innerShadowAlpha", innerShadowAlpha)
    shader.setFloatUniform("glassSubtleTintAlpha", if (hasAccent) 0.0099f else 0f)
    shader.setFloatUniform("extraBlurRadius", extraBlurRadiusPx.coerceAtLeast(0f))

    return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}

/**
 * Isolated stationary pure `vibrancy() + blur(2/5/8dp)` live backdrop cached in a fixed-size
 * GPU `Offscreen` layer: never reads animation progress, never resizes, never runs Highlight or
 * InnerShadow offscreen passes, blurs once on frame 0 for static photos/SVGs, and stays 100% live
 * for playing videos & GIFs.
 */
@Composable
internal fun StationaryPureBlurBackdrop(
    backdrop: com.kyant.backdrop.Backdrop?,
    intensity: BlurIntensity,
    modifier: Modifier = Modifier,
) {
    val blurDp = when (intensity) {
        BlurIntensity.LOW -> 2.dp
        BlurIntensity.MEDIUM -> 5.dp
        BlurIntensity.HIGH -> 8.dp
    }
    Box(
        modifier = modifier.graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        },
    ) {
        if (backdrop != null) {
            val effectsBlock: com.kyant.backdrop.BackdropEffectScope.() -> Unit = remember(blurDp) {
                {
                    vibrancy()
                    blur(blurDp.toPx())
                }
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawPlainBackdrop(
                        backdrop = backdrop,
                        shape = ZeroShapeProvider,
                        effects = effectsBlock,
                    ),
            )
        }
    }
}

/**
 * Clips a stationary GPU-cached glass layer to an animating rounded sub-rectangle without
 * resizing or recomposing the underlying `drawBackdrop` node.
 */
internal data class SubRectRoundedShape(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val topLeftPx: Float,
    val topRightPx: Float = topLeftPx,
    val bottomRightPx: Float = topLeftPx,
    val bottomLeftPx: Float = topLeftPx,
) : Shape {
    constructor(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        cornerRadiusPx: Float,
    ) : this(left, top, right, bottom, cornerRadiusPx, cornerRadiusPx, cornerRadiusPx, cornerRadiusPx)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val l = left.coerceIn(0f, size.width)
        val t = top.coerceIn(0f, size.height)
        val r = right.coerceIn(l, size.width)
        val b = bottom.coerceIn(t, size.height)
        val maxR = minOf(r - l, b - t) * 0.5f
        val tl = topLeftPx.coerceIn(0f, maxR)
        val tr = topRightPx.coerceIn(0f, maxR)
        val br = bottomRightPx.coerceIn(0f, maxR)
        val bl = bottomLeftPx.coerceIn(0f, maxR)
        return Outline.Rounded(
            RoundRect(
                left = l,
                top = t,
                right = r,
                bottom = b,
                topLeftCornerRadius = CornerRadius(tl, tl),
                topRightCornerRadius = CornerRadius(tr, tr),
                bottomRightCornerRadius = CornerRadius(br, br),
                bottomLeftCornerRadius = CornerRadius(bl, bl),
            )
        )
    }
}

/**
 * Fallback specular rim for API < 33 (where AGSL RuntimeShader is unavailable).
 */
internal fun DrawScope.drawMorphGlassRim(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    cornerRadiusPx: Float,
    isDark: Boolean,
    intensity: BlurIntensity,
    alpha: Float,
    restingBlend: Float = 0f,
) {
    if (alpha <= 0.001f) return
    val w = right - left
    val h = bottom - top
    if (w <= 2f || h <= 2f) return
    val reflectScale = when (intensity) {
        BlurIntensity.LOW -> 0.45f
        BlurIntensity.MEDIUM -> 1f
        BlurIntensity.HIGH -> 1.35f
    }
    val strokePx = 1.dp.toPx()
    val halfStroke = strokePx * 0.5f
    val insetW = (w - strokePx).coerceAtLeast(0f)
    val insetH = (h - strokePx).coerceAtLeast(0f)
    val cr = (cornerRadiusPx - halfStroke).coerceIn(0f, minOf(insetW, insetH) * 0.5f)
    val rb = restingBlend.coerceIn(0f, 1f)
    val useAdditiveWhite = isDark || rb > 0.5f
    val colors = if (useAdditiveWhite) {
        val topLeftA = lerp(0.26f * reflectScale, 0.38f, rb) * alpha
        val midA = lerp(0.05f * reflectScale, 0.10f, rb) * alpha
        val botRightA = lerp(0.20f * reflectScale, 0.28f, rb) * alpha
        listOf(
            Color.White.copy(alpha = topLeftA.coerceIn(0f, 1f)),
            Color.White.copy(alpha = midA.coerceIn(0f, 1f)),
            Color.White.copy(alpha = midA.coerceIn(0f, 1f)),
            Color.White.copy(alpha = botRightA.coerceIn(0f, 1f)),
        )
    } else {
        listOf(
            Color.White.copy(alpha = (0.48f * reflectScale * alpha).coerceIn(0f, 1f)),
            Color.Black.copy(alpha = (0.09f * reflectScale * alpha).coerceIn(0f, 1f)),
            Color.Black.copy(alpha = (0.09f * reflectScale * alpha).coerceIn(0f, 1f)),
            Color.White.copy(alpha = (0.34f * reflectScale * alpha).coerceIn(0f, 1f)),
        )
    }
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = colors,
            start = Offset(left, top),
            end = Offset(right, bottom),
        ),
        topLeft = Offset(left + halfStroke, top + halfStroke),
        size = Size(insetW, insetH),
        cornerRadius = CornerRadius(cr, cr),
        style = Stroke(width = strokePx),
        blendMode = if (useAdditiveWhite) BlendMode.Plus else DrawScope.DefaultBlendMode,
    )
}

/**
 * In-place viewer `•••` popup menu that morphs out of the top-right 48.dp circle pill
 * and smoothly expands into the centered glass dialog for Wallpaper / Edit Metadata /
 * Move to Album / Secure Folder — matching [com.gorilla.gallery.ui.components.AlbumHeader]'s
 * `•••` menu → Rename morph, rendered in the same window for zero flicker.
 */
@Composable
fun ViewerMoreMenuMorphDialog(
    anchorBounds: Rect,
    item: MediaItem,
    allMediaItems: List<MediaItem>,
    folders: List<Pair<String, String>>,
    skipConfirmations: Boolean,
    backdrop: com.kyant.backdrop.Backdrop?,
    iconTint: Color,
    onCopy: () -> Unit,
    onInfo: () -> Unit,
    onWallpaper: () -> Unit,
    onSecure: () -> Unit,
    onEditMetadataConfirm: (newName: String, newDateMs: Long?, newLat: Double?, newLng: Double?) -> Unit,
    onMoveConfirm: (String) -> Unit,
    onCreateAlbum: (String) -> com.gorilla.gallery.ui.components.CompactAlbumOption? = { name ->
        com.gorilla.gallery.ui.components.CompactAlbumOption(name = name, relativePath = "Pictures/$name/", count = 0)
    },
    onMoreHiddenChange: (Boolean) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var step by remember { mutableStateOf("menu") } // "menu" | "wall" | "meta" | "move" | "lock"
    var isClosing by remember { mutableStateOf(false) }
    var morphStarted by remember { mutableStateOf(false) }
    var hideForHandoff by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val progress = remember { Animatable(0f) }
    val dialogFrac = remember { Animatable(0f) }

    val keyboardController = LocalSoftwareKeyboardController.current

    val handleDismiss: () -> Unit = remember(keyboardController) {
        {
            keyboardController?.hide()
            isClosing = true
        }
    }

    val closeWithAction: (() -> Unit) -> Unit = remember(keyboardController) {
        { action ->
            keyboardController?.hide()
            pendingAction = action
            isClosing = true
        }
    }

    BackHandler(enabled = true) {
        if (isClosing) return@BackHandler
        if (step != "menu") {
            keyboardController?.hide()
            step = "menu"
        } else {
            handleDismiss()
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            onMoreHiddenChange(false)
        }
    }

    var menuSize by remember { mutableStateOf(IntSize.Zero) }
    var dialogSize by remember { mutableStateOf(IntSize.Zero) }
    var containerOrigin by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val appColors = LocalAppColors.current
    val accent = LocalDynamicColors.current.accent
    val glassIntensity = LocalTrueLiquidGlassIntensity.current
    val textColor = if (appColors.isDark) Color.White else Color.Black
    val surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f)
    val restingPillSurfaceColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
    val configuration = LocalConfiguration.current
    val screenHeightDp = configuration.screenHeightDp
    val isLandscapeMenu = configuration.screenWidthDp > configuration.screenHeightDp

    val readyToOpen = menuSize != IntSize.Zero && containerSize != IntSize.Zero
    val isLandscapeVideo = item.isVideo && item.trashId == null && item.secureId == null && containerSize.width > containerSize.height
    LaunchedEffect(readyToOpen) {
        if (readyToOpen && !isClosing && progress.targetValue != 1f) {
            onMoreHiddenChange(true)
            morphStarted = true
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 460,
                    easing = CubicBezierEasing(0.3f, 1.2f, 0.45f, 1f),
                ),
            )
        }
    }
    LaunchedEffect(step) {
        if (!isClosing) {
            dialogFrac.animateTo(
                targetValue = if (step != "menu") 1f else 0f,
                animationSpec = tween(
                    durationMillis = 460,
                    easing = CubicBezierEasing(0.3f, 1.2f, 0.45f, 1f),
                ),
            )
        }
    }
    LaunchedEffect(isClosing) {
        if (isClosing) {
            keyboardController?.hide()
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
            )
            val action = pendingAction
            pendingAction = null
            hideForHandoff = true
            onMoreHiddenChange(false)
            androidx.compose.runtime.withFrameNanos {}
            onDismissRequest()
            action?.invoke()
        }
    }

    val dialogActive by remember {
        derivedStateOf { step != "menu" || dialogFrac.value > 0.001f }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {}
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInWindow()
                containerOrigin = bounds.topLeft
                containerSize = coords.size
            },
        contentAlignment = Alignment.TopStart,
    ) {
        // Dim scrim reads progress.value ONLY inside graphicsLayer (zero recompositions per frame)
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

        val ready = menuSize != IntSize.Zero && containerSize != IntSize.Zero
        val edgeMarginPx = with(density) { 16.dp.toPx() }
        val gapPx = with(density) { 8.dp.toPx() }
        val overshootPx = with(density) { 16.dp.toPx() }
        val anchorRelX = anchorBounds.left - containerOrigin.x
        val anchorRelY = anchorBounds.top - containerOrigin.y
        val anchorRelRight = anchorBounds.right - containerOrigin.x
        val anchorRelBottom = anchorBounds.bottom - containerOrigin.y

        val menuTargetX = if (isLandscapeVideo) {
            (containerSize.width - menuSize.width) / 2f
        } else {
            (anchorRelRight - menuSize.width)
                .coerceIn(edgeMarginPx, (containerSize.width - menuSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx))
        }
        val menuTargetY = if (isLandscapeVideo) {
            ((containerSize.height - menuSize.height) / 2f).coerceAtLeast(edgeMarginPx)
        } else {
            (anchorRelBottom + gapPx)
                .coerceIn(edgeMarginPx, (containerSize.height - menuSize.height - edgeMarginPx).coerceAtLeast(edgeMarginPx))
        }

        // Only subscribe to WindowInsets.ime when a text-entry sub-dialog is actually open
        val imeBottomPx = if (step != "menu" && step != "move") WindowInsets.ime.getBottom(density) else 0
        val dlgW = if (dialogSize.width > 0) dialogSize.width.toFloat() else menuSize.width.toFloat()
        val dlgH = if (dialogSize.height > 0) dialogSize.height.toFloat() else menuSize.height.toFloat()
        val dlgTargetX = (containerSize.width - dlgW) / 2f
        val dlgTargetY = ((containerSize.height - imeBottomPx - dlgH) / 2f).coerceAtLeast(edgeMarginPx)

        // Stationary bounding box covering the entire morph trajectory (+ spring overshoot headroom),
        // snapped to integer pixel origins so IntOffset matches local shader coordinates to 0.0px.
        val hostLeft = if (ready) {
            val rawLeft = if (dialogActive) minOf(anchorRelX, menuTargetX, dlgTargetX) else minOf(anchorRelX, menuTargetX)
            kotlin.math.floor((rawLeft - overshootPx).coerceAtLeast(0f))
        } else 0f
        val hostTop = if (ready) {
            val rawTop = if (dialogActive) minOf(anchorRelY, menuTargetY, dlgTargetY) else minOf(anchorRelY, menuTargetY)
            kotlin.math.floor((rawTop - overshootPx).coerceAtLeast(0f))
        } else 0f
        val hostRight = if (ready) {
            val rawRight = if (dialogActive) {
                maxOf(anchorRelRight, menuTargetX + menuSize.width, dlgTargetX + dlgW)
            } else {
                maxOf(anchorRelRight, menuTargetX + menuSize.width)
            }
            (rawRight + overshootPx).coerceAtMost(containerSize.width.toFloat())
        } else 1f
        val hostBottom = if (ready) {
            val rawBottom = if (dialogActive) {
                maxOf(anchorRelBottom, menuTargetY + menuSize.height, dlgTargetY + dlgH)
            } else {
                maxOf(anchorRelBottom, menuTargetY + menuSize.height)
            }
            (rawBottom + overshootPx).coerceAtMost(containerSize.height.toFloat())
        } else 1f
        val hostW = (hostRight - hostLeft).coerceAtLeast(1f)
        val hostH = (hostBottom - hostTop).coerceAtLeast(1f)

        val dpPx = density.density
        val morphShader = rememberMorphGlassRuntimeShader()

        // Stationary morph container: NEVER changes layout size or resizes drawBackdrop.
        // Uses exact kyant-backdrop AGSL lens + 7-tap chromatic dispersion + DefaultHighlight rim
        // over a stationary GPU-cached vibrancy+blur layer (1:1 visual match, zero snap, zero stutter).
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
                    if (!ready || !morphStarted || hideForHandoff) {
                        alpha = 0f
                        clip = false
                    } else {
                        alpha = 1f
                        val p = progress.value
                        val clampedP = p.coerceIn(0f, 1f)
                        val t = dialogFrac.value.coerceIn(0f, 1f)
                        val targetW = lerp(menuSize.width.toFloat(), dlgW, t)
                        val targetH = lerp(menuSize.height.toFloat(), dlgH, t)
                        val targetX = lerp(menuTargetX, dlgTargetX, t)
                        val targetY = lerp(menuTargetY, dlgTargetY, t)
                        val curW = lerp(anchorBounds.width, targetW, p).coerceAtLeast(1f)
                        val curH = lerp(anchorBounds.height, targetH, p).coerceAtLeast(1f)
                        val curX = lerp(anchorRelX, targetX, p)
                        val curY = lerp(anchorRelY, targetY, p)
                        val cornerPx = lerp(24f, lerp(22f, 28f, t), clampedP) * dpPx
                        clip = true
                        shape = SubRectRoundedShape(
                            left = curX - hostLeft,
                            top = curY - hostTop,
                            right = curX + curW - hostLeft,
                            bottom = curY + curH - hostTop,
                            cornerRadiusPx = cornerPx,
                        )
                    }
                }
                .then(
                    if (morphShader == null) {
                        Modifier.drawWithContent {
                            drawContent()
                            if (ready && morphStarted && !hideForHandoff) {
                                val p = progress.value
                                val clampedP = p.coerceIn(0f, 1f)
                                val t = dialogFrac.value.coerceIn(0f, 1f)
                                val targetW = lerp(menuSize.width.toFloat(), dlgW, t)
                                val targetH = lerp(menuSize.height.toFloat(), dlgH, t)
                                val targetX = lerp(menuTargetX, dlgTargetX, t)
                                val targetY = lerp(menuTargetY, dlgTargetY, t)
                                val curW = lerp(anchorBounds.width, targetW, p).coerceAtLeast(1f)
                                val curH = lerp(anchorBounds.height, targetH, p).coerceAtLeast(1f)
                                val curX = lerp(anchorRelX, targetX, p)
                                val curY = lerp(anchorRelY, targetY, p)
                                val cornerPx = lerp(24f, lerp(22f, 28f, t), clampedP) * dpPx
                                val rimAlpha = if (isLandscapeVideo) (clampedP / 0.30f).coerceIn(0f, 1f) else 1f
                                drawMorphGlassRim(
                                    left = (curX - hostLeft).coerceIn(0f, size.width),
                                    top = (curY - hostTop).coerceIn(0f, size.height),
                                    right = (curX + curW - hostLeft).coerceIn(0f, size.width),
                                    bottom = (curY + curH - hostTop).coerceIn(0f, size.height),
                                    cornerRadiusPx = cornerPx,
                                    isDark = appColors.isDark,
                                    intensity = glassIntensity,
                                    alpha = rimAlpha,
                                    restingBlend = if (isLandscapeVideo) 0f else (1f - clampedP).coerceIn(0f, 1f),
                                )
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
        ) {
            if (ready) {
                if (morphShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                if (size.width < 1f || size.height < 1f) {
                                    renderEffect = null
                                    return@graphicsLayer
                                }
                                val p = progress.value
                                val clampedP = p.coerceIn(0f, 1f)
                                val t = dialogFrac.value.coerceIn(0f, 1f)
                                val targetW = lerp(menuSize.width.toFloat(), dlgW, t)
                                val targetH = lerp(menuSize.height.toFloat(), dlgH, t)
                                val targetX = lerp(menuTargetX, dlgTargetX, t)
                                val targetY = lerp(menuTargetY, dlgTargetY, t)
                                val curW = lerp(anchorBounds.width, targetW, p).coerceAtLeast(1f)
                                val curH = lerp(anchorBounds.height, targetH, p).coerceAtLeast(1f)
                                val curX = lerp(anchorRelX, targetX, p)
                                val curY = lerp(anchorRelY, targetY, p)
                                val cornerPx = lerp(24f, lerp(22f, 28f, t), clampedP) * dpPx
                                val glassAlpha = (clampedP / 0.30f).coerceIn(0f, 1f)
                                val baseAlpha = if (isLandscapeVideo) 0f else (1f - clampedP).coerceIn(0f, 1f)
                                renderEffect = buildMorphLiquidGlassRenderEffect(
                                    shader = morphShader,
                                    hostWidthPx = size.width,
                                    hostHeightPx = size.height,
                                    rectLeftPx = curX - hostLeft,
                                    rectTopPx = curY - hostTop,
                                    rectWidthPx = curW,
                                    rectHeightPx = curH,
                                    cornerRadiusPx = cornerPx,
                                    density = dpPx,
                                    glassAlpha = glassAlpha,
                                    baseAlpha = baseAlpha,
                                    compositeMode = MORPH_COMPOSITE_RESTING_OVER_GLASS,
                                    frostedColor = surfaceColor,
                                    restingColor = restingPillSurfaceColor,
                                    accentColor = accent,
                                    glassTintAlpha = 0.07f,
                                    restingTintAlpha = 0.052f,
                                    isDark = appColors.isDark,
                                    intensity = glassIntensity,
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
                                val glassAlpha = (clampedP / 0.30f).coerceIn(0f, 1f)
                                if (glassAlpha > 0.001f) {
                                    drawRect(surfaceColor.copy(alpha = surfaceColor.alpha * glassAlpha))
                                }
                                if (!isLandscapeVideo) {
                                    val baseAlpha = (1f - clampedP).coerceIn(0f, 1f)
                                    if (baseAlpha > 0.001f) {
                                        drawRect(restingPillSurfaceColor.copy(alpha = restingPillSurfaceColor.alpha * baseAlpha))
                                    }
                                }
                            },
                    )
                }
            }

            // Resting `•••` icon (1:1 TopStart alignment with backup)
            if (ready) {
                Box(
                    modifier = Modifier
                        .size(with(density) { anchorBounds.width.toDp() }, with(density) { anchorBounds.height.toDp() })
                        .graphicsLayer {
                            val p = progress.value
                            val clampedP = p.coerceIn(0f, 1f)
                            val t = dialogFrac.value.coerceIn(0f, 1f)
                            val targetX = lerp(menuTargetX, dlgTargetX, t)
                            val targetY = lerp(menuTargetY, dlgTargetY, t)
                            val curX = lerp(anchorRelX, targetX, p)
                            val curY = lerp(anchorRelY, targetY, p)
                            translationX = curX - hostLeft
                            translationY = curY - hostTop
                            alpha = ((0.30f - clampedP) / 0.30f).coerceIn(0f, 1f)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(if (isLandscapeVideo) 20.dp else 24.dp),
                    )
                }
            }

            // Menu content — isolated skippable composable positioned via GPU translation only
            Box(
                modifier = Modifier
                    .then(
                        if (ready) {
                            Modifier.offset { IntOffset((menuTargetX - hostLeft).roundToInt(), (menuTargetY - hostTop).roundToInt()) }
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
                            val t = dialogFrac.value.coerceIn(0f, 1f)
                            val targetX = lerp(menuTargetX, dlgTargetX, t)
                            val targetY = lerp(menuTargetY, dlgTargetY, t)
                            translationX = lerp(anchorRelX, targetX, p) - menuTargetX
                            translationY = lerp(anchorRelY, targetY, p) - menuTargetY
                            alpha = ((clampedP - 0.25f) / 0.75f).coerceIn(0f, 1f) * (1f - t)
                        }
                    }
                    .clickable(
                        enabled = step == "menu",
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                ViewerMoreMenuBody(
                    isVideo = item.isVideo,
                    isTrash = item.trashId != null,
                    isSecured = item.isSecured,
                    isLandscapeMenu = isLandscapeMenu,
                    screenHeightDp = screenHeightDp,
                    textColor = textColor,
                    accent = accent,
                    skipConfirmations = skipConfirmations,
                    onStepWallpaper = { step = "wall" },
                    onCopy = { closeWithAction(onCopy) },
                    onInfo = { closeWithAction(onInfo) },
                    onStepMeta = { step = "meta" },
                    onStepMove = { step = "move" },
                    onSecureImmediate = { closeWithAction(onSecure) },
                    onStepLock = { step = "lock" },
                )
            }

            // Centered sub-dialog content (only mounted while a sub-dialog step is active)
            if (dialogActive) {
                Box(
                    modifier = Modifier
                        .then(
                            if (ready) {
                                Modifier.offset { IntOffset((dlgTargetX - hostLeft).roundToInt(), (dlgTargetY - hostTop).roundToInt()) }
                            } else {
                                Modifier
                            }
                        )
                        .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                        .onSizeChanged { if (it != IntSize.Zero) dialogSize = it }
                        .graphicsLayer {
                            if (!ready) {
                                alpha = 0f
                            } else {
                                val p = progress.value
                                val clampedP = p.coerceIn(0f, 1f)
                                val t = dialogFrac.value.coerceIn(0f, 1f)
                                val targetW = lerp(menuSize.width.toFloat(), dlgW, t)
                                val targetH = lerp(menuSize.height.toFloat(), dlgH, t)
                                val targetX = lerp(menuTargetX, dlgTargetX, t)
                                val targetY = lerp(menuTargetY, dlgTargetY, t)
                                val curW = lerp(anchorBounds.width, targetW, p).coerceAtLeast(1f)
                                val curH = lerp(anchorBounds.height, targetH, p).coerceAtLeast(1f)
                                val curX = lerp(anchorRelX, targetX, p)
                                val curY = lerp(anchorRelY, targetY, p)
                                translationX = (curX + curW * 0.5f) - (dlgTargetX + dlgW * 0.5f)
                                translationY = (curY + curH * 0.5f) - (dlgTargetY + dlgH * 0.5f)
                                alpha = ((t - 0.25f) / 0.75f).coerceIn(0f, 1f) * clampedP
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    AnimatedContent(
                        targetState = step,
                        transitionSpec = { fadeIn(tween(180)).togetherWith(fadeOut(tween(120))) },
                        label = "viewerMenuDialogStep",
                    ) { activeStep ->
                        when (activeStep) {
                            "wall" -> {
                                Column(
                                    Modifier
                                        .widthIn(min = 290.dp, max = 340.dp)
                                        .padding(24.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.dialog_wallpaper_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = appColors.textPrimary,
                                    )
                                    Text(
                                        text = stringResource(R.string.dialog_wallpaper_prompt),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = appColors.textSecondary,
                                        modifier = Modifier.padding(top = 12.dp),
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 22.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        DialogPillButton(
                                            text = stringResource(R.string.dialog_cancel),
                                            onClick = { step = "menu" },
                                        )
                                        DialogPillButton(
                                            text = stringResource(R.string.action_set_wallpaper),
                                            isPrimary = true,
                                            onClick = { closeWithAction(onWallpaper) },
                                        )
                                    }
                                }
                            }

                            "lock" -> {
                                val isSec = item.isSecured
                                Column(
                                    Modifier
                                        .widthIn(min = 290.dp, max = 340.dp)
                                        .padding(24.dp),
                                ) {
                                    Text(
                                        text = if (isSec) stringResource(R.string.dialog_unsecure_title) else stringResource(R.string.dialog_secure_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = appColors.textPrimary,
                                    )
                                    Text(
                                        text = if (isSec) stringResource(R.string.dialog_unsecure_prompt_single) else stringResource(R.string.dialog_secure_prompt_single),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = appColors.textSecondary,
                                        modifier = Modifier.padding(top = 12.dp),
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 22.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        DialogPillButton(
                                            text = stringResource(R.string.dialog_cancel),
                                            onClick = { step = "menu" },
                                        )
                                        DialogPillButton(
                                            text = if (isSec) stringResource(R.string.action_move_out) else stringResource(R.string.dialog_secure_confirm),
                                            isPrimary = true,
                                            onClick = { closeWithAction(onSecure) },
                                        )
                                    }
                                }
                            }

                            "meta" -> {
                                val isLandscapeMeta = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
                                Box(
                                    Modifier
                                        .width(if (isLandscapeMeta) 440.dp else 332.dp)
                                        .heightIn(max = (screenHeightDp * if (isLandscapeMeta) 0.82f else 0.68f).dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(if (isLandscapeMeta) 16.dp else 20.dp),
                                ) {
                                    EditMetadataFormContent(
                                        currentBaseName = item.displayName.substringBeforeLast('.'),
                                        currentDateMs = item.dateTakenMs,
                                        currentLocationName = null,
                                        showTitle = true,
                                        showLocation = !item.isVideo,
                                        onConfirm = { newName, newDateMs, newLat, newLng ->
                                            closeWithAction { onEditMetadataConfirm(newName, newDateMs, newLat, newLng) }
                                        },
                                        onDismiss = {
                                            keyboardController?.hide()
                                            step = "menu"
                                        },
                                    )
                                }
                            }

                            "move" -> {
                                val albumOptions = remember(folders, allMediaItems) {
                                    val countByPath = allMediaItems
                                        .filter { !it.isSecured && it.relativePath.isNotBlank() }
                                        .groupingBy { it.relativePath.trim('/').lowercase() }
                                        .eachCount()
                                    folders.map { (name, path) ->
                                        val key = path.trim('/').lowercase()
                                        com.gorilla.gallery.ui.components.CompactAlbumOption(
                                            name = name,
                                            relativePath = path,
                                            count = countByPath[key] ?: 0,
                                        )
                                    }
                                }
                                com.gorilla.gallery.ui.components.CompactMoveToAlbumContent(
                                    albums = albumOptions,
                                    itemCount = 1,
                                    titleOverride = stringResource(R.string.opt_move_title),
                                    currentRelativePath = item.relativePath,
                                    onCreateAlbum = onCreateAlbum,
                                    onConfirm = { path -> closeWithAction { onMoveConfirm(path) } },
                                    onCancel = { step = "menu" },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerMoreMenuBody(
    isVideo: Boolean,
    isTrash: Boolean,
    isSecured: Boolean,
    isLandscapeMenu: Boolean,
    screenHeightDp: Int,
    textColor: Color,
    accent: Color,
    skipConfirmations: Boolean,
    onStepWallpaper: () -> Unit,
    onCopy: () -> Unit,
    onInfo: () -> Unit,
    onStepMeta: () -> Unit,
    onStepMove: () -> Unit,
    onSecureImmediate: () -> Unit,
    onStepLock: () -> Unit,
) {
    Column(
        Modifier
            .width(IntrinsicSize.Max)
            .widthIn(min = 230.dp, max = 280.dp)
            .then(
                if (isLandscapeMenu) {
                    Modifier
                        .heightIn(max = (screenHeightDp * 0.80f).dp)
                        .verticalScroll(rememberScrollState())
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        if (!isVideo && !isTrash) {
            ViewerPopupMenuRow(
                icon = Icons.Rounded.Wallpaper,
                label = stringResource(R.string.opt_wallpaper_title),
                tint = textColor,
                onClick = onStepWallpaper,
            )
            ViewerPopupMenuRow(
                icon = Icons.Rounded.ContentCopy,
                label = stringResource(R.string.opt_clipboard_title),
                tint = textColor,
                onClick = onCopy,
            )
            HorizontalDivider(
                color = textColor.copy(alpha = 0.07f),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        ViewerPopupMenuRow(
            icon = Icons.Rounded.Info,
            label = stringResource(R.string.opt_info_title),
            tint = textColor,
            onClick = onInfo,
        )
        ViewerPopupMenuRow(
            icon = Icons.Rounded.Edit,
            label = stringResource(R.string.opt_metadata_title),
            tint = textColor,
            onClick = onStepMeta,
        )
        ViewerPopupMenuRow(
            icon = Icons.AutoMirrored.Rounded.DriveFileMove,
            label = stringResource(R.string.opt_move_title),
            tint = textColor,
            onClick = onStepMove,
        )
        HorizontalDivider(
            color = textColor.copy(alpha = 0.07f),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
        ViewerPopupMenuRow(
            icon = if (isSecured) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
            label = if (isSecured) stringResource(R.string.opt_unsecure_title) else stringResource(R.string.opt_secure_title),
            tint = accent,
            onClick = if (skipConfirmations) onSecureImmediate else onStepLock,
        )
    }
}

@Composable
private fun ViewerPopupMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .pressScale(0.95f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(tint.copy(alpha = 0.08f), RoundedCornerShape(9.dp))
                .border(1.dp, tint.copy(alpha = 0.12f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            color = tint,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
