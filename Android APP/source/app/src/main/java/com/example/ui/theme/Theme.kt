package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private val DarkColorScheme = darkColorScheme(
    primary = ParmisPrimaryDark,
    onPrimary = OnParmisPrimaryDark,
    primaryContainer = ParmisPrimaryContainerDark,
    onPrimaryContainer = OnParmisPrimaryContainerDark,
    secondary = ParmisSecondaryDark,
    onSecondary = OnParmisSecondaryDark,
    secondaryContainer = ParmisSecondaryContainerDark,
    onSecondaryContainer = OnParmisSecondaryContainerDark,
    tertiary = ParmisTertiaryDark,
    onTertiary = OnParmisTertiaryDark,
    tertiaryContainer = ParmisTertiaryContainerDark,
    onTertiaryContainer = OnParmisTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    surfaceContainer = Color(0xD6121C2E),
    surfaceContainerLow = Color(0xC20D1626),
    surfaceContainerHigh = Color(0xE01A2840),
    surfaceContainerHighest = SurfaceHighestDark,
    surfaceContainerLowest = SurfaceLowestDark,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainerDark,
    onErrorContainer = OnStatusErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = ParmisPrimaryLight,
    onPrimary = OnParmisPrimaryLight,
    primaryContainer = ParmisPrimaryContainerLight,
    onPrimaryContainer = OnParmisPrimaryContainerLight,
    secondary = ParmisSecondaryLight,
    onSecondary = OnParmisSecondaryLight,
    secondaryContainer = ParmisSecondaryContainerLight,
    onSecondaryContainer = OnParmisSecondaryContainerLight,
    tertiary = ParmisTertiaryLight,
    onTertiary = OnParmisTertiaryLight,
    tertiaryContainer = ParmisTertiaryContainerLight,
    onTertiaryContainer = OnParmisTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceContainer = Color(0xD9F6F9FE),
    surfaceContainerLow = Color(0xCCFFFFFF),
    surfaceContainerHigh = Color(0xE3ECF3FB),
    surfaceContainerHighest = OutlineLight,
    surfaceContainerLowest = Color(0xF5FFFFFF),
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainerLight,
    onErrorContainer = OnStatusErrorContainerLight
)

private fun applyAccentPalette(
    base: androidx.compose.material3.ColorScheme,
    palette: AccentPalette,
    darkTheme: Boolean
): androidx.compose.material3.ColorScheme = when (palette) {
    AccentPalette.AZURE -> base
    AccentPalette.AMBER -> if (darkTheme) {
        base.copy(
            primary = Color(0xFFFFA040),
            onPrimary = Color(0xFF331800),
            primaryContainer = Color(0xFF4E2A06),
            onPrimaryContainer = Color(0xFFFFE1C2),
            secondary = Color(0xFF7CE2FA),
            onSecondary = Color(0xFF00323F),
            secondaryContainer = Color(0xFF0B3F4F),
            onSecondaryContainer = Color(0xFFD0F5FF),
            tertiary = Color(0xFF4EE8DD),
            onTertiary = Color(0xFF00302E)
        )
    } else {
        base.copy(
            primary = Color(0xFFD96B0F),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFFE9D4),
            onPrimaryContainer = Color(0xFF472000),
            secondary = Color(0xFF0B7FA3),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFD2F1FB),
            onSecondaryContainer = Color(0xFF003142),
            tertiary = Color(0xFF00879E),
            onTertiary = Color(0xFFFFFFFF)
        )
    }
    AccentPalette.EMERALD -> if (darkTheme) {
        base.copy(
            primary = Color(0xFF4EE0A8),
            onPrimary = Color(0xFF003322),
            primaryContainer = Color(0xFF0A4B35),
            onPrimaryContainer = Color(0xFFC8FAE6),
            secondary = Color(0xFF7FD2FF),
            onSecondary = Color(0xFF003049),
            secondaryContainer = Color(0xFF0C3E5C),
            onSecondaryContainer = Color(0xFFD2F0FF)
        )
    } else {
        base.copy(
            primary = Color(0xFF0B8A5E),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFD1F6E7),
            onPrimaryContainer = Color(0xFF003824),
            secondary = Color(0xFF0277BD),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFD4ECFC),
            onSecondaryContainer = Color(0xFF002D4C)
        )
    }
}

private fun ParmisGlassColors.scaledFor(
    intensity: GlassIntensity,
    accentPrimary: Color,
    hasCustomBackground: Boolean = false
): ParmisGlassColors {
    val bgFactor = if (hasCustomBackground) 0.78f else 1.0f
    val effectiveFillFactor = intensity.fillAlphaFactor * bgFactor
    if (intensity == GlassIntensity.BALANCED && !hasCustomBackground) {
        return copy(
            activePillBg = accentPrimary.copy(alpha = if (isDark) 0.26f else 0.20f),
            activePillBorder = accentPrimary.copy(alpha = if (isDark) 0.62f else 0.52f)
        )
    }
    fun Color.scaleAlpha(factor: Float): Color = copy(alpha = (alpha * factor).coerceIn(0.18f, 0.98f))
    return copy(
        floatingFillTop = floatingFillTop.scaleAlpha(effectiveFillFactor),
        floatingFillBottom = floatingFillBottom.scaleAlpha(effectiveFillFactor),
        cardFillTop = cardFillTop.scaleAlpha(effectiveFillFactor),
        cardFillBottom = cardFillBottom.scaleAlpha(effectiveFillFactor),
        subtleFillTop = subtleFillTop.scaleAlpha(effectiveFillFactor),
        subtleFillBottom = subtleFillBottom.scaleAlpha(effectiveFillFactor),
        rimHighlight = rimHighlight.scaleAlpha(intensity.rimAlphaFactor),
        rimShadow = rimShadow.scaleAlpha(intensity.rimAlphaFactor),
        activePillBg = accentPrimary.copy(alpha = if (isDark) 0.26f else 0.20f),
        activePillBorder = accentPrimary.copy(alpha = if (isDark) 0.62f else 0.52f)
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    appearance: UiAppearanceSettings = UiAppearanceSettings.Default,
    content: @Composable () -> Unit,
) {
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val colorScheme = applyAccentPalette(baseScheme, appearance.accentPalette, darkTheme)
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors
    val baseGlass = if (darkTheme) DarkGlassColors else LightGlassColors
    val glassColors = baseGlass.scaledFor(
        intensity = appearance.glassIntensity,
        accentPrimary = colorScheme.primary,
        hasCustomBackground = appearance.hasCustomBackground
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * appearance.textScale.factor).coerceIn(0.85f, 1.35f)
    )

    CompositionLocalProvider(
        LocalStatusColors provides statusColors,
        LocalGlassColors provides glassColors,
        LocalUiAppearance provides appearance,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
