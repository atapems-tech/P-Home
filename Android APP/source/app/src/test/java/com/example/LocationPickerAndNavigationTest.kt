package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.ui.components.BuildingLocationPickerDialog
import com.example.ui.components.BuildingNavigationGuidanceCard
import com.example.ui.components.ManualGpsCoordinateEditor
import com.example.ui.components.NavigationAppsChooserDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker
import com.example.util.MapNavigationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocationPickerAndNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bearingCalculationsMatchCardinalDirections() {
        val north = MapNavigationHelper.computeBearingDegrees(35.70, 51.40, 35.80, 51.40)
        assertEquals(0.0, north, 1.0)
        assertEquals("شمال", MapNavigationHelper.bearingToPersianDirection(north))

        val east = MapNavigationHelper.computeBearingDegrees(35.70, 51.40, 35.70, 51.50)
        assertEquals(90.0, east, 1.5)
        assertEquals("شرق", MapNavigationHelper.bearingToPersianDirection(east))

        val south = MapNavigationHelper.computeBearingDegrees(35.80, 51.40, 35.70, 51.40)
        assertEquals(180.0, south, 1.0)
        assertEquals("جنوب", MapNavigationHelper.bearingToPersianDirection(south))

        val west = MapNavigationHelper.computeBearingDegrees(35.70, 51.50, 35.70, 51.40)
        assertEquals(270.0, west, 1.5)
        assertEquals("غرب", MapNavigationHelper.bearingToPersianDirection(west))
    }

    @Test
    fun etaAndGuidanceSummaryUsePersianDigitsAndDirection() {
        assertEquals(0, MapNavigationHelper.estimateDrivingEtaMinutes(30.0))
        assertEquals(0, MapNavigationHelper.estimateWalkingEtaMinutes(20.0))
        assertTrue(MapNavigationHelper.estimateDrivingEtaMinutes(2500.0) in 4..7)
        assertTrue(MapNavigationHelper.estimateWalkingEtaMinutes(800.0) in 8..12)

        val noGps = MapNavigationHelper.buildGuidanceSummary(null, 35.7575, 51.4380)
        assertTrue(noGps.contains("GPS"))

        val arrived = MapNavigationHelper.buildGuidanceSummary(
            from = DeviceGeoPoint(35.7575, 51.4380, 5f, "gps", System.currentTimeMillis()),
            toLat = 35.75755,
            toLng = 51.43805
        )
        assertTrue(arrived.contains("محوطه"))

        val northPoint = DeviceGeoPoint(35.7500, 51.4380, 5f, "gps", System.currentTimeMillis())
        val summary = MapNavigationHelper.buildGuidanceSummary(northPoint, 35.7575, 51.4380)
        assertTrue(summary.contains("شمال"))
        assertTrue(summary.contains("متر"))
        assertTrue(summary.contains("دقیقه"))

        val share = MapNavigationHelper.buildLocationShareMessage(
            buildingName = "برج رز",
            address = "تهران، ونک",
            lat = 35.7575,
            lng = 51.4380
        )
        assertTrue(share.contains("برج رز"))
        assertTrue(share.contains("تهران، ونک"))
        assertTrue(share.contains("google.com/maps"))
        assertTrue(share.contains("neshan.org"))

        val distFormatted = DeviceLocationTracker.formatDistancePersian(240.0)
        assertTrue(distFormatted.contains("۲۴۰"))
        assertTrue(distFormatted.contains("متر"))
    }

    @Test
    fun buildingNavigationGuidanceCardShowsSummaryAndTriggersChooser() {
        var opened = false
        val devicePoint = DeviceGeoPoint(35.7500, 51.4380, 5f, "gps", System.currentTimeMillis())

        composeRule.setContent {
            MyApplicationTheme {
                BuildingNavigationGuidanceCard(
                    buildingName = "مجتمع آفتاب",
                    buildingLat = 35.7575,
                    buildingLng = 51.4380,
                    deviceLocation = devicePoint,
                    onOpenNavigationChooser = { opened = true }
                )
            }
        }

        composeRule.onNodeWithTag("building_navigation_guidance_card").assertIsDisplayed()
        composeRule.onNodeWithText("راهنمایی مسیر تا مجتمع آفتاب").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_open_navigation_chooser").performClick()
        assertTrue(opened)
    }

    @Test
    fun navigationAppsChooserDialogDisplaysIranianAndGlobalApps() {
        composeRule.setContent {
            MyApplicationTheme {
                NavigationAppsChooserDialog(
                    destinationTitle = "مجتمع پارمیس",
                    destinationAddress = "تهران، جردن",
                    destinationLat = 35.7575,
                    destinationLng = 51.4380,
                    deviceLocation = DeviceGeoPoint(35.7510, 51.4380, 6f, "gps", System.currentTimeMillis()),
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("nav_app_neshan").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_app_balad").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_app_google_maps").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_app_waze").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("nav_app_system").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("nav_share_location").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun buildingLocationPickerDialogConfirmsSelectedCoordinates() {
        var confirmedLat: Double? = null
        var confirmedLng: Double? = null

        composeRule.setContent {
            MyApplicationTheme {
                BuildingLocationPickerDialog(
                    initialLatitude = 35.7575,
                    initialLongitude = 51.4380,
                    onConfirm = { lat, lng ->
                        confirmedLat = lat
                        confirmedLng = lng
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("location_picker_coords_label").assertIsDisplayed()
        composeRule.onNodeWithTag("picker_zoom_in").assertIsDisplayed()
        composeRule.onNodeWithTag("picker_zoom_out").assertIsDisplayed()
        composeRule.onNodeWithTag("picker_my_gps").assertIsDisplayed()
        composeRule.onNodeWithTag("location_picker_confirm_button").performClick()

        assertEquals(35.7575, confirmedLat ?: 0.0, 0.0005)
        assertEquals(51.4380, confirmedLng ?: 0.0, 0.0005)
    }

    @Test
    fun manualGpsEditorOpensMapPickerDialog() {
        composeRule.setContent {
            MyApplicationTheme {
                ManualGpsCoordinateEditor(
                    latitude = 35.7575,
                    longitude = 51.4380,
                    isFetchingGps = false,
                    onCoordinatesChange = { _, _ -> },
                    onCaptureGps = {},
                    testTagPrefix = "test_bld"
                )
            }
        }

        composeRule.onNodeWithTag("test_bld_pick_on_map_button").performClick()
        composeRule.onNodeWithTag("location_picker_confirm_button").assertIsDisplayed()
    }
}
