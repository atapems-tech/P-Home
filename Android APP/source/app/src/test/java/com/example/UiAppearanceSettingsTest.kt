package com.example

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.security.AuthPreferences
import com.example.ui.components.SecuritySettingsDialog
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.GlassIntensity
import com.example.ui.theme.LocalBackgroundImageStorage
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TextScalePreset
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.UiAppearanceSettings
import com.example.ui.viewmodel.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class UiAppearanceSettingsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun authPreferencesPersistsAndSyncsUiAppearanceSettings() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefs = AuthPreferences(context)

        assertEquals(UiAppearanceSettings.Default, prefs.getUiAppearanceSettings())

        val custom = UiAppearanceSettings(
            themeMode = ThemeMode.DARK,
            accentPalette = AccentPalette.AZURE,
            glassIntensity = GlassIntensity.VIVID,
            textScale = TextScalePreset.LARGE,
            animationsEnabled = false
        )
        prefs.saveUiAppearanceSettings(custom)

        assertEquals(custom, prefs.getUiAppearanceSettings())
        assertTrue(prefs.isDarkThemeEnabled())

        prefs.setDarkThemeEnabled(false)
        assertEquals(ThemeMode.LIGHT, prefs.getUiAppearanceSettings().themeMode)
        assertFalse(prefs.isDarkThemeEnabled())
    }

    @Test
    fun localBackgroundPathAndBlurPersistLocallyAndValidateFileExistence() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefs = AuthPreferences(context)

        val dir = LocalBackgroundImageStorage.storageDir(context).apply { mkdirs() }
        val tempBg = File(dir, "custom_bg_test.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        prefs.saveUiAppearanceSettings(
            UiAppearanceSettings(
                backgroundImagePath = tempBg.absolutePath,
                backgroundBlurDp = 99f
            )
        )
        val loaded = prefs.getUiAppearanceSettings()
        assertEquals(tempBg.absolutePath, loaded.backgroundImagePath)
        assertEquals(UiAppearanceSettings.MAX_BACKGROUND_BLUR_DP, loaded.backgroundBlurDp, 0.01f)

        // Delete outside managed dir must be ignored
        val outside = File(context.cacheDir, "unrelated_file.jpg").apply { writeBytes(byteArrayOf(9)) }
        LocalBackgroundImageStorage.deleteBackgroundImage(context, outside.absolutePath)
        assertTrue(outside.exists())
        outside.delete()

        // Delete inside managed dir succeeds and preferences drop missing file cleanly
        LocalBackgroundImageStorage.deleteBackgroundImage(context, tempBg.absolutePath)
        assertFalse(tempBg.exists())

        val afterDelete = prefs.getUiAppearanceSettings()
        assertNull(afterDelete.backgroundImagePath)
        assertEquals(UiAppearanceSettings.DEFAULT_BACKGROUND_BLUR_DP, afterDelete.backgroundBlurDp, 0.01f)
    }

    @Test
    fun enumFromStoredFallsBackSafelyOnUnknownValues() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStored("UNKNOWN"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("system"))
        assertEquals(AccentPalette.AMBER, AccentPalette.fromStored(null))
        assertEquals(AccentPalette.EMERALD, AccentPalette.fromStored("EMERALD"))
        assertEquals(GlassIntensity.BALANCED, GlassIntensity.fromStored("INVALID"))
        assertEquals(TextScalePreset.NORMAL, TextScalePreset.fromStored(""))
    }

    @Test
    fun securitySettingsDialogExposesUiAppearanceControlsAndReset() {
        var latestAppearance = UiAppearanceSettings.Default
        var resetCalled = false

        composeTestRule.setContent {
            var appearance by remember { mutableStateOf(UiAppearanceSettings.Default) }
            MyApplicationTheme(
                darkTheme = appearance.themeMode == ThemeMode.DARK,
                appearance = appearance
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SecuritySettingsDialog(
                        currentRole = UserRole.MANAGER,
                        accountName = "مدیر تست",
                        isBiometricEnabled = true,
                        isDarkTheme = appearance.themeMode == ThemeMode.DARK,
                        uiAppearance = appearance,
                        onUpdateUiAppearance = {
                            appearance = it
                            latestAppearance = it
                        },
                        onResetUiAppearance = {
                            resetCalled = true
                            appearance = UiAppearanceSettings.Default
                            latestAppearance = UiAppearanceSettings.Default
                        },
                        onToggleBiometrics = {},
                        onChangePassword = { _, _, _ -> true },
                        onLogout = {},
                        onDismiss = {},
                        onShowMessage = {}
                    )
                }
            }
        }

        // Blur slider must stay hidden when no custom background photo is uploaded
        composeTestRule.onNodeWithTag("ui_bg_pick_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("ui_bg_blur_slider").assertDoesNotExist()
        composeTestRule.onNodeWithTag("ui_bg_remove_button").assertDoesNotExist()

        composeTestRule.onNodeWithTag("ui_theme_mode_dark").performScrollTo().performClick()
        assertEquals(ThemeMode.DARK, latestAppearance.themeMode)

        composeTestRule.onNodeWithTag("ui_accent_azure").performScrollTo().performClick()
        assertEquals(AccentPalette.AZURE, latestAppearance.accentPalette)

        composeTestRule.onNodeWithTag("ui_glass_vivid").performScrollTo().performClick()
        assertEquals(GlassIntensity.VIVID, latestAppearance.glassIntensity)

        composeTestRule.onNodeWithTag("ui_text_scale_large").performScrollTo().performClick()
        assertEquals(TextScalePreset.LARGE, latestAppearance.textScale)

        composeTestRule.onNodeWithTag("ui_animations_switch").performScrollTo().performClick()
        assertFalse(latestAppearance.animationsEnabled)

        composeTestRule.onNodeWithTag("ui_reset_appearance_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertTrue(resetCalled)
        assertEquals(UiAppearanceSettings.Default, latestAppearance)
    }

    @Test
    fun blurSliderAndRemoveButtonAppearOnlyWhenCustomBackgroundIsSet() {
        var latestAppearance = UiAppearanceSettings(
            backgroundImagePath = "/tmp/fake_local_bg.jpg",
            backgroundBlurDp = 14f
        )

        composeTestRule.setContent {
            var appearance by remember { mutableStateOf(latestAppearance) }
            MyApplicationTheme(appearance = appearance) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SecuritySettingsDialog(
                        currentRole = UserRole.RESIDENT,
                        accountName = "ساکن تست",
                        isBiometricEnabled = false,
                        uiAppearance = appearance,
                        onUpdateUiAppearance = {
                            appearance = it
                            latestAppearance = it
                        },
                        onResetUiAppearance = {
                            appearance = UiAppearanceSettings.Default
                            latestAppearance = UiAppearanceSettings.Default
                        },
                        onToggleBiometrics = {},
                        onChangePassword = { _, _, _ -> true },
                        onLogout = {},
                        onDismiss = {},
                        onShowMessage = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("ui_bg_blur_slider").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("ui_bg_remove_button").performScrollTo().assertIsDisplayed().performClick()

        assertNull(latestAppearance.backgroundImagePath)
        assertEquals(UiAppearanceSettings.DEFAULT_BACKGROUND_BLUR_DP, latestAppearance.backgroundBlurDp, 0.01f)
        composeTestRule.onNodeWithTag("ui_bg_blur_slider").assertDoesNotExist()
    }
}
