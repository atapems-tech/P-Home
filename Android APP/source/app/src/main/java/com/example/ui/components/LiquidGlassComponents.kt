package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalBackgroundImageStorage
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.LocalUiAppearance
import com.example.ui.theme.ParmisGlassColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.hypot

/**
 * Optical density tier for P-Home's multi-layer Liquid Glass engine.
 * - [FLOATING]: Floating dock, top header capsule, overlays & pills (maximum translucency & refraction).
 * - [CARD]: Standard dashboard & content glass cards (balanced translucency + specular depth).
 * - [DENSE]: Financial ledgers, reports, settlement tables & forms (high-opacity frost for sharp Persian numerals).
 * - [SUBTLE]: Nested icon wells, badges, secondary glass cells.
 */
enum class GlassTier {
    FLOATING,
    CARD,
    DENSE,
    SUBTLE
}

/**
 * Insets communicated from the true floating overlay shell (top header capsule & floating bottom dock)
 * so scrolling content flows visibly underneath the glass chrome without losing bottom reachability.
 */
data class FloatingChromeInsets(
    val topPadding: Dp = 0.dp,
    val bottomPadding: Dp = 0.dp
)

val LocalFloatingChromeInsets = staticCompositionLocalOf { FloatingChromeInsets() }

@Composable
fun glassFillBrush(
    tier: GlassTier = GlassTier.CARD,
    accentTint: Color? = null,
    glass: ParmisGlassColors = LocalGlassColors.current
): Brush {
    val (topBase, bottomBase) = when (tier) {
        GlassTier.FLOATING -> glass.floatingFillTop to glass.floatingFillBottom
        GlassTier.CARD -> glass.cardFillTop to glass.cardFillBottom
        GlassTier.DENSE -> glass.denseFillTop to glass.denseFillBottom
        GlassTier.SUBTLE -> glass.subtleFillTop to glass.subtleFillBottom
    }
    val tintAlpha = when (tier) {
        GlassTier.DENSE -> if (glass.isDark) 0.14f else 0.06f
        GlassTier.FLOATING -> if (glass.isDark) 0.22f else 0.11f
        else -> if (glass.isDark) 0.18f else 0.09f
    }
    val top = if (accentTint != null) blendOver(accentTint.copy(alpha = tintAlpha), topBase) else topBase
    val mid = blendOver(top.copy(alpha = (top.alpha * 0.6f + bottomBase.alpha * 0.4f)), bottomBase)
    val bottom = if (accentTint != null) blendOver(accentTint.copy(alpha = tintAlpha * 0.55f), bottomBase) else bottomBase
    return Brush.linearGradient(
        colors = listOf(top, mid, bottom),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
}

@Composable
fun glassSpecularBorderBrush(
    accentTint: Color? = null,
    glass: ParmisGlassColors = LocalGlassColors.current
): Brush {
    val startColor = if (accentTint != null && !glass.isDark) {
        blendOver(accentTint.copy(alpha = 0.18f), glass.rimHighlight)
    } else {
        glass.rimHighlight
    }
    val lowerMid = if (accentTint != null) {
        accentTint.copy(alpha = if (glass.isDark) 0.22f else 0.16f)
    } else {
        glass.rimMid
    }
    val endColor = if (accentTint != null) {
        accentTint.copy(alpha = if (glass.isDark) 0.58f else 0.42f)
    } else {
        glass.rimShadow
    }
    return Brush.linearGradient(
        colors = listOf(startColor, glass.rimMid, lowerMid, endColor),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
}

private fun blendOver(fg: Color, bg: Color): Color {
    val alpha = fg.alpha + bg.alpha * (1f - fg.alpha)
    if (alpha <= 0f) return Color.Transparent
    val r = (fg.red * fg.alpha + bg.red * bg.alpha * (1f - fg.alpha)) / alpha
    val g = (fg.green * fg.alpha + bg.green * bg.alpha * (1f - fg.alpha)) / alpha
    val b = (fg.blue * fg.alpha + bg.blue * bg.alpha * (1f - fg.alpha)) / alpha
    return Color(r, g, b, alpha)
}

/**
 * Rich multi-layered atmospheric silk aurora backdrop rendered in a single GPU pass via [drawBehind].
 * Combines Cloud Dancer 2026 alabaster warmth with deep glacial azure, twilight indigo, and arctic aqua
 * so every translucent Liquid Glass pane, card, and floating dock visibly refracts light and color.
 */
@Composable
fun LiquidGlassAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassColors.current
    val appearance = LocalUiAppearance.current
    val customBgPath = appearance.backgroundImagePath
    val blurDp = appearance.backgroundBlurDp
    var cachedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val baseBitmap by produceState<Bitmap?>(initialValue = cachedBitmap, key1 = customBgPath) {
        value = if (customBgPath.isNullOrBlank()) {
            cachedBitmap = null
            null
        } else {
            val decoded = withContext(Dispatchers.IO) {
                LocalBackgroundImageStorage.decodeSampledBitmap(customBgPath, maxDimensionPx = 1440)
            }
            if (decoded != null) {
                cachedBitmap = decoded
            }
            decoded
        }
    }

    val legacyBlurredBitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = baseBitmap,
        key2 = blurDp
    ) {
        val src = baseBitmap
        value = when {
            src == null -> null
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> src
            blurDp < 0.5f -> src
            else -> withContext(Dispatchers.IO) {
                LocalBackgroundImageStorage.applyFastBlur(src, blurDp)
            }
        }
    }

    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val driftPhase: Float = if (animationsEnabled && customBgPath.isNullOrBlank()) {
        val infinite = rememberInfiniteTransition(label = "liquid_aurora_drift")
        val value by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "aurora_phase"
        )
        value
    } else {
        0.5f
    }

    Box(
        modifier = modifier
            .drawBehind {
                val w = size.width
                val h = size.height
                val drift = (driftPhase - 0.5f) * 2f // -1..+1

                // Base directional silk atmosphere (Cloud Dancer 2026 Light / Abyssal Obsidian Dark)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(glass.backdropBase, glass.backdropMid, glass.backdropEnd),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                )

                // Orb 1 — Primary azure/sapphire optical spotlight (upper start, gentle drift)
                val orb1Center = Offset(w * (0.14f + 0.045f * drift), h * (0.09f - 0.025f * drift))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbPrimary, Color.Transparent),
                        center = orb1Center,
                        radius = w * 0.78f
                    ),
                    center = orb1Center,
                    radius = w * 0.78f
                )

                // Orb 2 — Twilight indigo silk mass (mid-end, counter-drift)
                val orb2Center = Offset(w * (0.92f - 0.05f * drift), h * (0.30f + 0.03f * drift))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbSecondary, Color.Transparent),
                        center = orb2Center,
                        radius = w * 0.80f
                    ),
                    center = orb2Center,
                    radius = w * 0.80f
                )

                // Orb 3 — Cloud Dancer champagne pearl warmth (upper-mid center)
                val orb3Center = Offset(w * (0.62f + 0.04f * drift), h * (0.12f + 0.02f * drift))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbQuaternary, Color.Transparent),
                        center = orb3Center,
                        radius = w * 0.65f
                    ),
                    center = orb3Center,
                    radius = w * 0.65f
                )

                // Orb 4 — Arctic aqua caustic pool behind floating bottom dock
                val orb4Center = Offset(w * (0.24f - 0.04f * drift), h * (0.86f - 0.02f * drift))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbTertiary, Color.Transparent),
                        center = orb4Center,
                        radius = w * 0.86f
                    ),
                    center = orb4Center,
                    radius = w * 0.86f
                )

                // Orb 5 — Deep sapphire/periwinkle anchor behind lower-end dock edge
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.orbPrimary.copy(alpha = glass.orbPrimary.alpha * 0.75f), Color.Transparent),
                        center = Offset(w * 0.84f, h * 0.80f),
                        radius = w * 0.70f
                    ),
                    center = Offset(w * 0.84f, h * 0.80f),
                    radius = w * 0.70f
                )

                // Subtle diagonal ambient light ribbon simulating distant skylight refraction
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.36f to (if (glass.isDark) Color(0x12FFFFFF) else Color(0x47FFFFFF)),
                            0.52f to Color.Transparent,
                            1.0f to Color.Transparent
                        ),
                        start = Offset(0f, h * 0.65f),
                        end = Offset(w, h * 0.08f)
                    )
                )
            }
    ) {
        val displayBitmap = if (customBgPath.isNullOrBlank()) {
            null
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            baseBitmap ?: cachedBitmap
        } else {
            legacyBlurredBitmap ?: baseBitmap ?: cachedBitmap
        }
        if (displayBitmap != null) {
            val blurScale = 1f + (blurDp / 100f).coerceIn(0f, 0.28f)
            val imageModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.2f) {
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = blurScale
                        scaleY = blurScale
                    }
                    .blur(radius = blurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            } else {
                Modifier.fillMaxSize()
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(androidx.compose.ui.graphics.RectangleShape)
            ) {
                Image(
                    bitmap = displayBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = imageModifier
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (glass.isDark) Color.Black.copy(alpha = 0.22f)
                            else Color.White.copy(alpha = 0.08f)
                        )
                )
            }
        }
        content()
    }
}

/**
 * Multi-layer physical Liquid Glass surface modifier (zero CPU blur, pure 60/120fps GPU optics):
 * 1. Tinted outer elevation bloom shadow
 * 2. Diagonal translucent glass body fill
 * 3. Curved concave top specular sheen reflection
 * 4. Bottom internal caustic bounce glow
 * 5. Prismatic outer rim stroke + subtle inner recessed bevel hairline
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    tier: GlassTier = GlassTier.CARD,
    accentTint: Color? = null,
    elevation: Dp = 0.dp,
    borderWidth: Dp = 1.dp,
    enableInternalOptics: Boolean = true
): Modifier {
    val glass = LocalGlassColors.current
    val fillBrush = glassFillBrush(tier = tier, accentTint = accentTint, glass = glass)
    val rimBrush = glassSpecularBorderBrush(accentTint = accentTint, glass = glass)
    val shadowAmbient = if (glass.isDark) Color(0x8A000000) else Color(0x2E284E7D)
    val shadowSpot = accentTint?.copy(alpha = if (glass.isDark) 0.34f else 0.24f)
        ?: if (glass.isDark) Color(0x520A84FF) else Color(0x29255A9C)

    val sheenStrength = when (tier) {
        GlassTier.FLOATING -> 0.92f
        GlassTier.CARD -> 0.42f
        GlassTier.DENSE -> 0.22f
        GlassTier.SUBTLE -> 0.0f
    }
    val sheenTopColor = glass.specularSheenTop.copy(alpha = glass.specularSheenTop.alpha * sheenStrength)
    val causticColor = (accentTint ?: glass.causticGlowBottom).copy(
        alpha = glass.causticGlowBottom.alpha * when (tier) {
            GlassTier.FLOATING -> 0.85f
            GlassTier.CARD -> 0.30f
            GlassTier.DENSE -> 0.10f
            GlassTier.SUBTLE -> 0.0f
        }
    )
    val effectiveElevation = if (tier == GlassTier.SUBTLE) 0.dp else elevation
    val showBorder = tier != GlassTier.SUBTLE && borderWidth > 0.dp

    return this
        .then(
            if (effectiveElevation > 0.dp) {
                Modifier.shadow(
                    elevation = effectiveElevation,
                    shape = shape,
                    ambientColor = shadowAmbient,
                    spotColor = shadowSpot,
                    clip = false
                )
            } else {
                Modifier
            }
        )
        .clip(shape)
        .background(brush = fillBrush, shape = shape)
        .then(
            if (enableInternalOptics && tier != GlassTier.SUBTLE) {
                Modifier.drawBehind {
                    val w = size.width
                    val h = size.height

                    // Soft upper specular reflection — strongest on floating glass chrome, calm on cards
                    if (sheenStrength > 0f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    sheenTopColor,
                                    sheenTopColor.copy(alpha = sheenTopColor.alpha * 0.20f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = (h * (if (tier == GlassTier.FLOATING) 0.44f else 0.30f)).coerceAtLeast(16f)
                            )
                        )
                    }

                    // Concentrated lens glint reserved strictly for FLOATING chrome (dock, top bar, hero)
                    if (tier == GlassTier.FLOATING && w > 24f && h > 24f) {
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    sheenTopColor.copy(alpha = sheenTopColor.alpha * 0.70f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.24f, h * 0.08f),
                                radius = (w * 0.50f).coerceAtLeast(24f)
                            ),
                            topLeft = Offset(-w * 0.14f, -h * 0.22f),
                            size = Size(w * 0.72f, (h * 0.54f).coerceAtLeast(26f))
                        )
                    }

                    // Subtle bottom caustic bounce glow for depth separation
                    if (tier == GlassTier.FLOATING || tier == GlassTier.CARD) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    causticColor
                                ),
                                startY = (h * 0.70f).coerceAtLeast(0f),
                                endY = h
                            )
                        )
                    }

                    // Crisp top beveled glass lip hairline
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                glass.rimHighlight.copy(alpha = if (glass.isDark) (if (tier == GlassTier.FLOATING) 0.55f else 0.28f) else (if (tier == GlassTier.FLOATING) 0.90f else 0.60f)),
                                Color.Transparent
                            )
                        ),
                        start = Offset(w * 0.10f, 1.dp.toPx()),
                        end = Offset(w * 0.90f, 1.dp.toPx()),
                        strokeWidth = 0.9.dp.toPx()
                    )
                }
            } else {
                Modifier
            }
        )
        .then(
            if (showBorder) {
                Modifier.border(width = borderWidth, brush = rimBrush, shape = shape)
            } else {
                Modifier
            }
        )
        .then(
            if (tier == GlassTier.FLOATING && enableInternalOptics) {
                Modifier.drawWithContent {
                    drawContent()
                    val inset = (borderWidth.toPx() + 1.dp.toPx())
                    val cornerPx = (size.minDimension * 0.45f).coerceAtMost(28.dp.toPx())
                    drawRoundRect(
                        color = glass.bevelInner,
                        topLeft = Offset(inset, inset),
                        size = Size(
                            width = (size.width - inset * 2f).coerceAtLeast(0f),
                            height = (size.height - inset * 2f).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = 0.6.dp.toPx())
                    )
                }
            } else {
                Modifier
            }
        )
}

/**
 * Quiet borderless recessed well designed to sit cleanly inside a [LiquidGlassCard]
 * without introducing competing borders, double shadows, or visual noise.
 */
@Composable
fun Modifier.glassInnerWell(
    shape: Shape = RoundedCornerShape(14.dp),
    accentTint: Color? = null
): Modifier {
    val glass = LocalGlassColors.current
    val baseFill = if (glass.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color(0xFF0E1D33).copy(alpha = 0.045f)
    }
    val fill = if (accentTint != null) {
        blendOver(accentTint.copy(alpha = if (glass.isDark) 0.14f else 0.09f), baseFill)
    } else {
        baseFill
    }
    return this
        .clip(shape)
        .background(color = fill, shape = shape)
}

/**
 * Slow, understated diagonal glass shimmer sweep reserved strictly for focal hero cards
 * (ManagerHeroCard / ResidentDuesHeroCard). Respects [LocalUiAppearance.current.animationsEnabled].
 */
fun Modifier.liquidGlassShimmer(
    shape: Shape = RoundedCornerShape(28.dp),
    periodMillis: Int = 5_800,
    peakAlphaLight: Float = 0.26f,
    peakAlphaDark: Float = 0.11f
): Modifier = composed {
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    if (!animationsEnabled) return@composed this
    val glass = LocalGlassColors.current
    val infinite = rememberInfiniteTransition(label = "liquid_glass_shimmer")
    val sweep by infinite.animateFloat(
        initialValue = -0.55f,
        targetValue = 1.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_sweep"
    )
    val sheenColor = if (glass.isDark) Color.White.copy(alpha = peakAlphaDark) else Color.White.copy(alpha = peakAlphaLight)
    this
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (sweep in -0.35f..1.35f && size.width > 16f && size.height > 16f) {
                val band = size.width * 0.34f
                val cx = size.width * sweep
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, sheenColor, Color.Transparent),
                        start = Offset(cx - band, 0f),
                        end = Offset(cx + band, size.height)
                    )
                )
            }
        }
}

/**
 * Quiet borderless specular refraction flash triggered on pointer press or hover.
 */
@Composable
private fun Modifier.glassInteractionHighlight(
    interactionSource: MutableInteractionSource,
    shape: Shape
): Modifier {
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    if (!animationsEnabled) return this
    val glass = LocalGlassColors.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val glowAlpha by animateFloatAsState(
        targetValue = when {
            isPressed -> if (glass.isDark) 0.14f else 0.24f
            isHovered -> if (glass.isDark) 0.08f else 0.13f
            else -> 0f
        },
        animationSpec = tween(durationMillis = if (isPressed) 90 else 200),
        label = "glass_interaction_glow"
    )
    if (glowAlpha <= 0.004f) return this
    return this
        .clip(shape)
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = glowAlpha),
                        Color.White.copy(alpha = glowAlpha * 0.25f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.72f
                )
            )
        }
}

/**
 * GPU-accelerated spring scale + hover lift + subtle opacity response bound to a [MutableInteractionSource].
 * Designed to sit cleanly before surface/clip modifiers so border, fill, shadow, and content scale together.
 */
@Composable
fun Modifier.pressScaleFeedback(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.972f,
    pressedAlpha: Float = 0.965f,
    hoverScale: Float = 1.012f
): Modifier {
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    if (!animationsEnabled) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val targetScale = when {
        isPressed -> pressedScale
        isHovered -> hoverScale
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glass_press_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) pressedAlpha else 1f,
        animationSpec = tween(durationMillis = if (isPressed) 75 else 180),
        label = "glass_press_alpha"
    )
    return this
        .hoverable(interactionSource = interactionSource)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
}

/**
 * Convenience clickable modifier combining Material ripple feedback with a minimal liquid press-scale cushion.
 */
fun Modifier.pressScaleClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.955f,
    pressedAlpha: Float = 0.965f,
    shape: Shape = RoundedCornerShape(16.dp),
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    this
        .pressScaleFeedback(
            interactionSource = interactionSource,
            pressedScale = pressedScale,
            pressedAlpha = pressedAlpha
        )
        .glassInteractionHighlight(interactionSource = interactionSource, shape = shape)
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Non-consuming touch observer giving subtle physical cushion feedback on dashboard cards
 * without interfering with child buttons or vertical scrolling in LazyColumn.
 */
fun Modifier.touchScaleObserver(
    enabled: Boolean = true,
    pressedScale: Float = 0.985f,
    pressedAlpha: Float = 0.985f
): Modifier = composed {
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val active = enabled && animationsEnabled
    if (!active) return@composed this
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "glass_touch_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedAlpha else 1f,
        animationSpec = tween(durationMillis = if (isPressed) 90 else 180),
        label = "glass_touch_alpha"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial
                )
                isPressed = true
                val startPos = down.position
                try {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            break
                        }
                        val dx = change.position.x - startPos.x
                        val dy = change.position.y - startPos.y
                        if (hypot(dx, dy) > slop) {
                            break
                        }
                    }
                } finally {
                    isPressed = false
                }
            }
        }
}

/**
 * Calm, spring-settled GPU-only entrance animation for dashboard cards (subtle rise + gentle scale + fade).
 * Nodes remain fully interactive and present in the semantics tree from the first frame.
 */
fun Modifier.liquidCardEntrance(
    index: Int = 0,
    durationMillis: Int = 260,
    offsetDp: Dp = 12.dp
): Modifier = composed {
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    if (!animationsEnabled) return@composed this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val staggerMs = (index.coerceIn(0, 6)) * 42L
        if (staggerMs > 0L) delay(staggerMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.80f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    this.graphicsLayer {
        val p = progress.value.coerceIn(0f, 1.05f)
        alpha = (0.30f + (0.70f * p)).coerceIn(0f, 1f)
        translationY = offsetDp.toPx() * (1f - progress.value)
        val s = 0.972f + (0.028f * progress.value)
        scaleX = s
        scaleY = s
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tier: GlassTier = GlassTier.CARD,
    accentTint: Color? = null,
    elevation: Dp = 6.dp,
    borderWidth: Dp = 1.1.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    pressScale: Float = 0.972f,
    enablePressFeedback: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val baseMod = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        modifier
            .then(
                if (enablePressFeedback) {
                    Modifier.pressScaleFeedback(
                        interactionSource = interactionSource,
                        pressedScale = pressScale
                    )
                } else {
                    Modifier
                }
            )
            .liquidGlassSurface(
                shape = shape,
                tier = tier,
                accentTint = accentTint,
                elevation = elevation,
                borderWidth = borderWidth
            )
            .glassInteractionHighlight(interactionSource = interactionSource, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
    } else {
        modifier
            .then(
                if (enablePressFeedback) {
                    Modifier.touchScaleObserver(
                        enabled = true,
                        pressedScale = pressScale.coerceAtLeast(0.985f)
                    )
                } else {
                    Modifier
                }
            )
            .liquidGlassSurface(
                shape = shape,
                tier = tier,
                accentTint = accentTint,
                elevation = elevation,
                borderWidth = borderWidth
            )
    }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier = baseMod.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun LiquidGlassFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    content: @Composable RowScope.() -> Unit
) {
    val glass = LocalGlassColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            if (glass.isDark) glass.subtleFillTop else glass.cardFillTop
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_chip_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_chip_fg"
    )
    val border = if (selected) {
        BorderStroke(1.1.dp, glass.rimHighlight.copy(alpha = 0.85f))
    } else {
        BorderStroke(
            1.dp,
            glassSpecularBorderBrush(glass = glass)
        )
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = shape,
        color = bgColor,
        contentColor = contentColor,
        border = border,
        shadowElevation = if (selected) 6.dp else 2.dp,
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressScaleFeedback(interactionSource = interactionSource, pressedScale = 0.95f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

@Composable
fun LiquidGlassDialogContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    tier: GlassTier = GlassTier.DENSE,
    content: @Composable ColumnScope.() -> Unit
) {
    LiquidGlassCard(
        modifier = modifier,
        shape = shape,
        tier = tier,
        elevation = 20.dp,
        borderWidth = 1.3.dp,
        content = content
    )
}

@Composable
fun liquidGlassTextFieldColors(): TextFieldColors {
    val glass = LocalGlassColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = glass.inputBg,
        unfocusedContainerColor = glass.inputBg.copy(alpha = if (glass.isDark) 0.62f else 0.72f),
        disabledContainerColor = glass.subtleFillBottom,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = if (glass.isDark) Color.White.copy(alpha = 0.22f) else Color(0x707294BE),
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = MaterialTheme.colorScheme.primary
    )
}
