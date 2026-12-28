package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// P-Home — Precision Liquid Glass Palette
// Harmonized with Pantone Color of the Year 2026: Cloud Dancer (#F0EEE9)

// Light Theme: Cloud Dancer Alabaster, Glacial Azure & Deep Slate Glass
val ParmisPrimaryLight = Color(0xFF006BE0) // Luminous Glacial Azure
val BrandPrimary = ParmisPrimaryLight
val OnParmisPrimaryLight = Color(0xFFFFFFFF)
val ParmisPrimaryContainerLight = Color(0xFFD6E9FF)
val OnParmisPrimaryContainerLight = Color(0xFF002B5C)

val ParmisSecondaryLight = Color(0xFF4F46E5) // Twilight Indigo Refraction
val BrandSecondary = ParmisSecondaryLight
val OnParmisSecondaryLight = Color(0xFFFFFFFF)
val ParmisSecondaryContainerLight = Color(0xFFE2E6FF)
val OnParmisSecondaryContainerLight = Color(0xFF1A1858)

val ParmisTertiaryLight = Color(0xFF0090B0) // Arctic Aqua Caustic
val OnParmisTertiaryLight = Color(0xFFFFFFFF)
val ParmisTertiaryContainerLight = Color(0xFFCFF2FA)
val OnParmisTertiaryContainerLight = Color(0xFF003645)

val BackgroundLight = Color(0xFFF0EEE9) // Cloud Dancer 2026 base
val OnBackgroundLight = Color(0xFF101828)
val SurfaceLight = Color(0xC2FFFFFF) // Translucent frosted crystal
val OnSurfaceLight = Color(0xFF101828)
val SurfaceVariantLight = Color(0xFFE1E8F3)
val OnSurfaceVariantLight = Color(0xFF445269)
val OutlineLight = Color(0xFFBACAE0)
val OutlineVariantLight = Color(0xFFD4DFEE)

// Dark Theme: Abyssal Obsidian Glass with Luminous Sky-Cyan & Indigo Optics
val ParmisPrimaryDark = Color(0xFF66D9FF) // Crisp Refractive Sky Cyan
val OnParmisPrimaryDark = Color(0xFF002536)
val ParmisPrimaryContainerDark = Color(0xFF0A3958)
val OnParmisPrimaryContainerDark = Color(0xFFD4F3FF)

val ParmisSecondaryDark = Color(0xFFA2A6FF) // Luminous Periwinkle
val OnParmisSecondaryDark = Color(0xFF161754)
val ParmisSecondaryContainerDark = Color(0xFF22245C)
val OnParmisSecondaryContainerDark = Color(0xFFE2E4FF)

val ParmisTertiaryDark = Color(0xFF4EE8DD) // Arctic Mint Caustic
val OnParmisTertiaryDark = Color(0xFF00302E)
val ParmisTertiaryContainerDark = Color(0xFF0B3F3D)
val OnParmisTertiaryContainerDark = Color(0xFFC5FBF7)

val BackgroundDark = Color(0xFF050912) // Deep Obsidian Navy
val OnBackgroundDark = Color(0xFFF2F6FC)
val SurfaceDark = Color(0x9E121D33) // Rich smoky obsidian glass
val SurfaceLowestDark = Color(0xFF03060C)
val SurfaceHighestDark = Color(0xFF1F2E4A)
val OnSurfaceDark = Color(0xFFF6F9FE)
val SurfaceVariantDark = Color(0xFF16243D)
val OnSurfaceVariantDark = Color(0xFF9EADC6)
val OutlineDark = Color(0xFF2F4363)
val OutlineVariantDark = Color(0xFF1F2F4A)

// Semantic Status Colors (Base Accents)
val StatusSuccess = Color(0xFF10B981) // Emerald 500
val StatusSuccessAction = Color(0xFF047857) // Emerald 700 — WCAG AA contrast with white text
val OnStatusSolid = Color(0xFFFFFFFF)
val StatusWarning = Color(0xFFF59E0B) // Amber 500
val StatusError = Color(0xFFEF4444) // Red 500
val StatusInfo = Color(0xFF0EA5E9) // Sky 500

// UI Appearance Accent Swatch Tokens
val AccentSwatchAzure = Color(0xFF006BE0)
val AccentSwatchAmber = Color(0xFFF28327)
val AccentSwatchEmerald = Color(0xFF0B8A5E)

// Light Status Container Tokens
val StatusSuccessContainerLight = Color(0xFFD4F7E8)
val OnStatusSuccessContainerLight = Color(0xFF065F46)
val StatusWarningContainerLight = Color(0xFFFEF1C7)
val OnStatusWarningContainerLight = Color(0xFF8A3A09)
val StatusErrorContainerLight = Color(0xFFFEE2E5)
val OnStatusErrorContainerLight = Color(0xFF991B1B)
val StatusInfoContainerLight = Color(0xFFD6ECFF)
val OnStatusInfoContainerLight = Color(0xFF063E73)

// Dark Status Container Tokens
val StatusSuccessContainerDark = Color(0xFF073D2E)
val OnStatusSuccessContainerDark = Color(0xFFA7F3D0)
val StatusWarningContainerDark = Color(0xFF421D05)
val OnStatusWarningContainerDark = Color(0xFFFDE68A)
val StatusErrorContainerDark = Color(0xFF470E16)
val OnStatusErrorContainerDark = Color(0xFFFECACA)
val StatusInfoContainerDark = Color(0xFF0B2E4D)
val OnStatusInfoContainerDark = Color(0xFFBAE6FD)

// Role-separated atmospheric hero gradient tokens (Light & Dark)
val ManagerHeroStartLight = Color(0xFFCDE4FF)
val ManagerHeroEndLight = Color(0xFFE2E6FF)
val ManagerHeroStartDark = Color(0xFF0D2E54)
val ManagerHeroEndDark = Color(0xFF191F4A)

val ResidentClearedStartLight = Color(0xFFCFF7E8)
val ResidentClearedEndLight = Color(0xFFCCE8FF)
val ResidentClearedStartDark = Color(0xFF073B2E)
val ResidentClearedEndDark = Color(0xFF0B2B47)

val ResidentDueStartLight = Color(0xFFFFE5EA)
val ResidentDueEndLight = Color(0xFFFFF0CF)
val ResidentDueStartDark = Color(0xFF45121E)
val ResidentDueEndDark = Color(0xFF3E220D)

@Immutable
data class ParmisStatusColors(
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val managerHeroStart: Color,
    val managerHeroEnd: Color,
    val residentClearedStart: Color,
    val residentClearedEnd: Color,
    val residentDueStart: Color,
    val residentDueEnd: Color
)

@Immutable
data class ParmisGlassColors(
    val isDark: Boolean,
    val backdropBase: Color,
    val backdropMid: Color,
    val backdropEnd: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val orbQuaternary: Color,
    val floatingFillTop: Color,
    val floatingFillBottom: Color,
    val cardFillTop: Color,
    val cardFillBottom: Color,
    val denseFillTop: Color,
    val denseFillBottom: Color,
    val subtleFillTop: Color,
    val subtleFillBottom: Color,
    val specularSheenTop: Color,
    val causticGlowBottom: Color,
    val rimHighlight: Color,
    val rimMid: Color,
    val rimShadow: Color,
    val bevelInner: Color,
    val activePillBg: Color,
    val activePillTopSheen: Color,
    val activePillBorder: Color,
    val dockScrim: Color,
    val inputBg: Color
)

val LightGlassColors = ParmisGlassColors(
    isDark = false,
    // Cloud Dancer (#F0EEE9) fused with cool glacial ice silk so glass refracts visibly
    backdropBase = Color(0xFFF0EEE9),
    backdropMid = Color(0xFFDCE7F7),
    backdropEnd = Color(0xFFE5ECFB),
    orbPrimary = Color(0x885EB4FF),      // Vivid sky-azure refraction orb
    orbSecondary = Color(0x6E8A98FF),    // Rich twilight indigo orb
    orbTertiary = Color(0x705AE0EB),     // Luminous arctic aqua orb
    orbQuaternary = Color(0x5CEAD5BE),   // Warm Cloud Dancer champagne glow
    // Noticeably translucent floating lens glass (lets colorful aurora pass right through)
    floatingFillTop = Color(0xA8FFFFFF),
    floatingFillBottom = Color(0x78E5EFFB),
    // Crisp layered card glass
    cardFillTop = Color(0xB8FFFFFF),
    cardFillBottom = Color(0x8CEAF2FD),
    // Denser frosted milk-glass for financial figures & Persian tables (crystal-clear legibility)
    denseFillTop = Color(0xE6FFFFFF),
    denseFillBottom = Color(0xD4F2F6FC),
    // Nested glass pills & icon wells
    subtleFillTop = Color(0x7DFFFFFF),
    subtleFillBottom = Color(0x4DE0ECFA),
    // Internal lens optics
    specularSheenTop = Color(0xBDFFFFFF),
    causticGlowBottom = Color(0x5282D7FF),
    rimHighlight = Color(0xFFFFFFFF),    // Razor-sharp white top-left specular edge
    rimMid = Color(0x59FFFFFF),
    rimShadow = Color(0x666E96C8),       // Refracted slate-blue lower edge
    bevelInner = Color(0x3D1D2D48),      // Whisper-thin recessed depth hairline
    activePillBg = Color(0x38006BE0),
    activePillTopSheen = Color(0xB8FFFFFF),
    activePillBorder = Color(0x88006BE0),
    dockScrim = Color(0xD4E7ECF5),
    inputBg = Color(0xB8FFFFFF)
)

val DarkGlassColors = ParmisGlassColors(
    isDark = true,
    // Deep abyssal slate-navy aurora backdrop so smoky glass shines with electric rim optics
    backdropBase = Color(0xFF040812),
    backdropMid = Color(0xFF0A162B),
    backdropEnd = Color(0xFF101330),
    orbPrimary = Color(0x6E0A84FF),      // Radiant sapphire spotlight
    orbSecondary = Color(0x61635BFF),    // Electric violet-indigo aura
    orbTertiary = Color(0x5900D4DF),     // Arctic cyan glow
    orbQuaternary = Color(0x38F0EEE9),   // Subtle Cloud Dancer pearl halo
    // Translucent smoked crystal floating dock & headers
    floatingFillTop = Color(0x9E1E2E4A),
    floatingFillBottom = Color(0x7A0C1526),
    // Layered dark optical cards
    cardFillTop = Color(0x9C192740),
    cardFillBottom = Color(0x7D0C1424),
    // Denser smoky obsidian glass for financial tables & Persian numbers
    denseFillTop = Color(0xE0142036),
    denseFillBottom = Color(0xD10B1424),
    // Nested glass bubbles
    subtleFillTop = Color(0x6E243654),
    subtleFillBottom = Color(0x47101A2C),
    // Internal lens optics
    specularSheenTop = Color(0x42D8EEFF),
    causticGlowBottom = Color(0x3366D9FF),
    rimHighlight = Color(0x8AE6F4FF),    // Bright icy specular top-left rim
    rimMid = Color(0x33FFFFFF),
    rimShadow = Color(0x4D66D9FF),       // Cyan chromatic bottom-right edge
    bevelInner = Color(0x4D000000),      // Crisp obsidian depth hairline
    activePillBg = Color(0x4266D9FF),
    activePillTopSheen = Color(0x5CE6F7FF),
    activePillBorder = Color(0x9E66D9FF),
    dockScrim = Color(0xC9060C18),
    inputBg = Color(0x9E111C30)
)

val LocalGlassColors = staticCompositionLocalOf { LightGlassColors }

val LightStatusColors = ParmisStatusColors(
    successContainer = StatusSuccessContainerLight,
    onSuccessContainer = OnStatusSuccessContainerLight,
    warningContainer = StatusWarningContainerLight,
    onWarningContainer = OnStatusWarningContainerLight,
    errorContainer = StatusErrorContainerLight,
    onErrorContainer = OnStatusErrorContainerLight,
    infoContainer = StatusInfoContainerLight,
    onInfoContainer = OnStatusInfoContainerLight,
    managerHeroStart = ManagerHeroStartLight,
    managerHeroEnd = ManagerHeroEndLight,
    residentClearedStart = ResidentClearedStartLight,
    residentClearedEnd = ResidentClearedEndLight,
    residentDueStart = ResidentDueStartLight,
    residentDueEnd = ResidentDueEndLight
)

val DarkStatusColors = ParmisStatusColors(
    successContainer = StatusSuccessContainerDark,
    onSuccessContainer = OnStatusSuccessContainerDark,
    warningContainer = StatusWarningContainerDark,
    onWarningContainer = OnStatusWarningContainerDark,
    errorContainer = StatusErrorContainerDark,
    onErrorContainer = OnStatusErrorContainerDark,
    infoContainer = StatusInfoContainerDark,
    onInfoContainer = OnStatusInfoContainerDark,
    managerHeroStart = ManagerHeroStartDark,
    managerHeroEnd = ManagerHeroEndDark,
    residentClearedStart = ResidentClearedStartDark,
    residentClearedEnd = ResidentClearedEndDark,
    residentDueStart = ResidentDueStartDark,
    residentDueEnd = ResidentDueEndDark
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

val StatusSuccessContainer: Color
    @Composable
    get() = LocalStatusColors.current.successContainer

val OnStatusSuccessContainer: Color
    @Composable
    get() = LocalStatusColors.current.onSuccessContainer

val StatusWarningContainer: Color
    @Composable
    get() = LocalStatusColors.current.warningContainer

val OnStatusWarningContainer: Color
    @Composable
    get() = LocalStatusColors.current.onWarningContainer

val StatusErrorContainer: Color
    @Composable
    get() = LocalStatusColors.current.errorContainer

val OnStatusErrorContainer: Color
    @Composable
    get() = LocalStatusColors.current.onErrorContainer

val StatusInfoContainer: Color
    @Composable
    get() = LocalStatusColors.current.infoContainer

val OnStatusInfoContainer: Color
    @Composable
    get() = LocalStatusColors.current.onInfoContainer
