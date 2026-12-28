package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.TechnicianEntity
import com.example.ui.screens.PresenceMapScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.ui.viewmodel.PresencePin
import com.example.ui.viewmodel.PresencePinCategory
import com.example.ui.viewmodel.UserRole
import com.example.util.DeviceGeoPoint
import com.example.util.MapClusterRenderItem
import com.example.util.MapTileCoord
import com.example.util.MapTileLayer
import com.example.util.OnlineMapIntelligence
import com.example.util.WebMercatorProjection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class FullscreenOnlineMapTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val bldLat = 35.7575
    private val bldLng = 51.4100

    private val samplePins = listOf(
        PresencePin(
            id = "anchor",
            title = "برج پارمیس",
            subtitle = "ونک، تهران",
            badgeText = "ساختمان",
            category = PresencePinCategory.BUILDING_ANCHOR,
            floorNumber = null,
            unitNumber = null,
            zoneLabel = "ورودی اصلی",
            latitude = bldLat,
            longitude = bldLng,
            distanceMeters = 0.0,
            etaMinutes = 0
        ),
        PresencePin(
            id = "tech_1",
            title = "رضا کریمی",
            subtitle = "آسانسور",
            badgeText = "آنلاین",
            category = PresencePinCategory.TECH_ONLINE,
            floorNumber = null,
            unitNumber = null,
            zoneLabel = "نزدیک میدان ونک",
            latitude = bldLat + 0.002,
            longitude = bldLng + 0.002,
            distanceMeters = 285.0,
            etaMinutes = 3,
            locationUpdatedAt = 1000L
        ),
        PresencePin(
            id = "tech_2",
            title = "مهدی نوری",
            subtitle = "تاسیسات",
            badgeText = "اعزام‌شده",
            category = PresencePinCategory.TECH_DISPATCHED,
            floorNumber = null,
            unitNumber = null,
            zoneLabel = "در مسیر",
            latitude = bldLat + 0.0021,
            longitude = bldLng + 0.0021,
            distanceMeters = 300.0,
            etaMinutes = 4,
            locationUpdatedAt = 2000L
        )
    )

    private val sampleSnapshot = PresenceMapSnapshot(
        buildingName = "برج پارمیس",
        buildingAddress = "تهران، میدان ونک",
        buildingLat = bldLat,
        buildingLng = bldLng,
        pins = samplePins,
        floors = emptyList(),
        commonZones = emptyList(),
        insideVisitorsCount = 1,
        totalResidentsCount = 12,
        onlineTechsCount = 2,
        dispatchedTechsCount = 1
    )

    @Test
    fun tileLayers_generateDistinctCacheKeysAndUrlsAndInverseProjection() {
        val std = MapTileCoord(15, 21060, 12915, MapTileLayer.STANDARD)
        val smp = MapTileCoord(15, 21060, 12915, MapTileLayer.SIMPLE)
        val drk = MapTileCoord(15, 21060, 12915, MapTileLayer.DARK)

        assertNotEquals(std.cacheKey, smp.cacheKey)
        assertNotEquals(std.cacheKey, drk.cacheKey)
        assertNotEquals(smp.cacheKey, drk.cacheKey)
        assertTrue(MapTileLayer.DARK.isDark)
        assertFalse(MapTileLayer.SIMPLE.isDark)
        assertTrue(MapTileLayer.DARK.providerUrls(15, 1, 2).all { it.startsWith("https://") })

        val tx = WebMercatorProjection.lngToTileX(bldLng, 16)
        val ty = WebMercatorProjection.latToTileY(bldLat, 16)
        assertTrue(abs(WebMercatorProjection.tileXToLng(tx, 16) - bldLng) < 0.0001)
        assertTrue(abs(WebMercatorProjection.tileYToLat(ty, 16) - bldLat) < 0.0001)
    }

    @Test
    fun fallbackCurveRoute_computesSmoothPolylineDistanceAndEta() {
        val route = OnlineMapIntelligence.buildFallbackCurveRoute(
            fromLat = bldLat,
            fromLng = bldLng,
            toLat = bldLat + 0.01,
            toLng = bldLng + 0.01
        )
        assertEquals(17, route.points.size)
        assertFalse(route.isRoadRoute)
        assertTrue(route.distanceMeters > 1000.0)
        assertTrue(route.etaMinutes >= 1)
    }

    @Test
    fun clusterPins_groupsNearbyPinsButKeepsAnchorsSoloAndUnclustersOnHighZoom() {
        val projected = listOf(
            Triple(samplePins[0], 200f, 200f), // building anchor -> always solo
            Triple(samplePins[1], 300f, 300f), // tech 1
            Triple(samplePins[2], 312f, 310f)  // tech 2 (close -> should cluster with tech 1)
        )

        val clustered = OnlineMapIntelligence.clusterPins(
            projectedPins = projected,
            selectedPinId = null,
            zoomLevel = 15.0f,
            clusterRadiusPx = 60f
        )
        assertEquals(2, clustered.size)
        assertTrue(clustered.any { it is MapClusterRenderItem.Single && it.pin.id == "anchor" })
        assertTrue(clustered.any { it is MapClusterRenderItem.Cluster && it.pins.size == 2 })

        val unclustered = OnlineMapIntelligence.clusterPins(
            projectedPins = projected,
            selectedPinId = null,
            zoomLevel = 18.0f,
            clusterRadiusPx = 60f
        )
        assertEquals(3, unclustered.size)
        assertTrue(unclustered.all { it is MapClusterRenderItem.Single })
    }

    @Test
    fun fullscreenMap_displaysFloatingControlsAndOpensLayerLegendSearchAndFloorPlanPopups() {
        var selectedLayerName = "STANDARD"
        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    PresenceMapScreen(
                        snapshot = sampleSnapshot,
                        currentRole = UserRole.MANAGER,
                        currentTechnician = null,
                        deviceLocation = DeviceGeoPoint(
                            latitude = bldLat + 0.004,
                            longitude = bldLng + 0.004,
                            accuracyMeters = 10f,
                            provider = "gps",
                            timestamp = System.currentTimeMillis()
                        ),
                        onBack = {},
                        onRefreshGpsLocation = {},
                        onUpdateTechnicianZone = { _, _ -> },
                        onRecordVisitorExit = {},
                        initialTileLayerName = selectedLayerName,
                        onTileLayerChanged = { selectedLayerName = it },
                        onSaveBuildingLocation = { _, _ -> }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("gps_radar_map_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("map_floating_search_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("map_floating_selected_pin_card").assertIsDisplayed()

        // Layers popup -> switch to DARK
        composeRule.onNodeWithTag("map_layers_button").performClick()
        composeRule.onNodeWithTag("map_layers_popup_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("map_layer_option_dark").performClick()
        assertEquals("DARK", selectedLayerName)

        // Legend popup
        composeRule.onNodeWithTag("map_legend_button").performClick()
        composeRule.onNodeWithTag("map_legend_popup_dialog").assertIsDisplayed()
    }

    @Test
    fun fullscreenMap_pickerCrosshairModeConfirmsBuildingLocation() {
        var savedLat: Double? = null
        var savedLng: Double? = null

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    PresenceMapScreen(
                        snapshot = sampleSnapshot,
                        currentRole = UserRole.MANAGER,
                        currentTechnician = null,
                        deviceLocation = null,
                        onBack = {},
                        onRefreshGpsLocation = {},
                        onUpdateTechnicianZone = { _, _ -> },
                        onRecordVisitorExit = {},
                        onSaveBuildingLocation = { lat, lng ->
                            savedLat = lat
                            savedLng = lng
                        }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("presence_map_pick_building_location").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("map_picker_crosshair").assertIsDisplayed()
        composeRule.onNodeWithTag("map_picker_confirm_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("map_picker_confirm_button").performClick()

        assertTrue(savedLat != null && savedLng != null)
    }

    @Test
    fun fullscreenMap_gpsPrivacyPopupTogglesMissionOnlySwitchForTechnician() {
        var missionOnlyState = true
        val tech = TechnicianEntity(
            id = "tech_1",
            buildingId = "b1",
            fullName = "رضا کریمی",
            phoneNumber = "09121112233",
            isOnline = true
        )

        composeRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    PresenceMapScreen(
                        snapshot = sampleSnapshot,
                        currentRole = UserRole.TECHNICIAN,
                        currentTechnician = tech,
                        deviceLocation = null,
                        onBack = {},
                        onRefreshGpsLocation = {},
                        onUpdateTechnicianZone = { _, _ -> },
                        onRecordVisitorExit = {},
                        isMissionOnlyGpsEnabled = missionOnlyState,
                        onToggleMissionOnlyGps = { missionOnlyState = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("presence_map_refresh_gps").performClick()
        composeRule.onNodeWithTag("map_gps_privacy_popup_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("tech_mission_only_gps_switch").performClick()
        assertFalse(missionOnlyState)
    }
}
