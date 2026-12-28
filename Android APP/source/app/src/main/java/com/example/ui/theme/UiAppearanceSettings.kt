package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * حالت پوسته برنامه (روشن، تاریک یا هماهنگ با سیستم عامل)
 */
enum class ThemeMode(val labelFa: String) {
    LIGHT("روشن"),
    DARK("تاریک"),
    SYSTEM("سیستم");

    companion object {
        fun fromStored(name: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: LIGHT
    }
}

/**
 * پالت رنگ شاخص برنامه (هماهنگ با هویت بصری و لوگوی جدید P-Home)
 */
enum class AccentPalette(val labelFa: String) {
    AZURE("آبی یخی"),
    AMBER("برند P-Home"),
    EMERALD("زمردی");

    companion object {
        fun fromStored(name: String?): AccentPalette =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: AMBER
    }
}

/**
 * میزان شفافیت و شدت افکت شیشه‌ای کارت‌ها و نوارهای شناور
 */
enum class GlassIntensity(val labelFa: String, val fillAlphaFactor: Float, val rimAlphaFactor: Float) {
    SOFT("ملایم", 1.12f, 0.72f),
    BALANCED("استاندارد", 1.0f, 1.0f),
    VIVID("برجسته", 0.86f, 1.25f);

    companion object {
        fun fromStored(name: String?): GlassIntensity =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BALANCED
    }
}

/**
 * اندازه نسبی نوشتار در کل اپلیکیشن
 */
enum class TextScalePreset(val labelFa: String, val factor: Float) {
    COMPACT("فشرده", 0.92f),
    NORMAL("استاندارد", 1.0f),
    LARGE("خوانا", 1.10f);

    companion object {
        fun fromStored(name: String?): TextScalePreset =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NORMAL
    }
}

/**
 * تنظیمات یکپارچه نمای کاربری برنامه (پوسته، رنگ شاخص، شدت شیشه، اندازه متن و انیمیشن‌ها)
 */
@Immutable
data class UiAppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val accentPalette: AccentPalette = AccentPalette.AMBER,
    val glassIntensity: GlassIntensity = GlassIntensity.BALANCED,
    val textScale: TextScalePreset = TextScalePreset.NORMAL,
    val animationsEnabled: Boolean = true,
    /** مسیر فایل تصویر پس‌زمینه سفارشی در حافظه داخلی گوشی (فقط محلی، بدون همگام‌سازی ابری) */
    val backgroundImagePath: String? = null,
    /** میزان بلور تصویر پس‌زمینه آپلودشده بر حسب dp (بازه ۰ تا ۲۸) */
    val backgroundBlurDp: Float = DEFAULT_BACKGROUND_BLUR_DP
) {
    val hasCustomBackground: Boolean
        get() = !backgroundImagePath.isNullOrBlank()

    companion object {
        const val MIN_BACKGROUND_BLUR_DP = 0f
        const val MAX_BACKGROUND_BLUR_DP = 28f
        const val DEFAULT_BACKGROUND_BLUR_DP = 0f

        val Default = UiAppearanceSettings()
    }
}

val LocalUiAppearance = staticCompositionLocalOf { UiAppearanceSettings.Default }
