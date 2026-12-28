package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.util.DeviceLocationTracker
import com.example.util.IranLocationsCatalog
import com.example.util.LocationFetchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLocationManager
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class IranLocationsAndGpsTest {

    private lateinit var app: Application
    private lateinit var locationManager: LocationManager
    private lateinit var shadowLocationManager: ShadowLocationManager

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        locationManager = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        shadowLocationManager = Shadows.shadowOf(locationManager)
    }

    @Test
    fun catalogContainsAll31IranProvincesWithValidCitiesAndCoordinates() {
        assertEquals(31, IranLocationsCatalog.provinces.size)
        val distinctNames = IranLocationsCatalog.provinces.map { it.name }.toSet()
        assertEquals(31, distinctNames.size)

        IranLocationsCatalog.provinces.forEach { province ->
            assertTrue("Province ${province.name} should have cities", province.cities.isNotEmpty())
            assertTrue(
                "Latitude out of Iran bounds for ${province.name}",
                province.centerLat in 24.5..40.5
            )
            assertTrue(
                "Longitude out of Iran bounds for ${province.name}",
                province.centerLng in 43.5..64.0
            )
        }

        val tehran = IranLocationsCatalog.findProvince("تهران")
        assertNotNull(tehran)
        assertTrue(tehran!!.cities.contains("تهران"))
        assertTrue(tehran.cities.contains("پردیس"))

        val fars = IranLocationsCatalog.findProvince("فارس")
        assertNotNull(fars)
        assertTrue(fars!!.cities.contains("شیراز"))
        assertTrue(fars.cities.contains("مرودشت"))
    }

    @Test
    fun persianSearchNormalizesArabicLettersAndDiacritics() {
        val shirazMatches = IranLocationsCatalog.searchCities(provinceName = "فارس", query = "شيراز")
        assertTrue(shirazMatches.any { it.city == "شیراز" })

        val azerbaijanMatches = IranLocationsCatalog.searchProvinces("اذربايجان")
        assertEquals(2, azerbaijanMatches.size)

        val kashanGlobal = IranLocationsCatalog.searchCities(provinceName = null, query = "كاشان")
        assertEquals(1, kashanGlobal.size)
        assertEquals("اصفهان", kashanGlobal.first().province.name)
        assertEquals("کاشان", kashanGlobal.first().city)

        val coords = IranLocationsCatalog.resolveCoordinates("اصفهان", "کاشان")
        assertNotNull(coords)
        assertEquals(33.9850, coords!!.first, 0.01)
        assertEquals(51.4100, coords.second, 0.01)
    }

    @Test
    fun addressFormattingAndParsingRoundTripsCleanly() {
        val formatted = IranLocationsCatalog.formatAddress(
            provinceName = "خراسان رضوی",
            cityName = "مشهد",
            detail = "بلوار وکیل‌آباد، پلاک ۲۴"
        )
        assertEquals("استان خراسان رضوی، شهر مشهد - بلوار وکیل‌آباد، پلاک ۲۴", formatted)

        val parsed = IranLocationsCatalog.parseAddress(formatted)
        assertEquals("خراسان رضوی", parsed.provinceName)
        assertEquals("مشهد", parsed.cityName)
        assertEquals("بلوار وکیل‌آباد، پلاک ۲۴", parsed.detail)

        val legacyParsed = IranLocationsCatalog.parseAddress("خیابان ولیعصر، کوچه دوم")
        assertEquals("", legacyParsed.provinceName)
        assertEquals("", legacyParsed.cityName)
        assertEquals("خیابان ولیعصر، کوچه دوم", legacyParsed.detail)
    }

    @Test
    fun deviceLocationTrackerSelectsRealNewestAccurateFixAndPreservesTimestamp() {
        assertFalse(DeviceLocationTracker.hasLocationPermission(app))
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        assertTrue(DeviceLocationTracker.hasLocationPermission(app))

        val olderGps = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 35.7000
            longitude = 51.4000
            accuracy = 18f
            time = 1_700_000_000_000L
        }
        val newerNetwork = Location(LocationManager.NETWORK_PROVIDER).apply {
            latitude = 29.5918
            longitude = 52.5837
            accuracy = 12f
            time = 1_700_000_120_000L
        }
        val nullIsland = Location(LocationManager.PASSIVE_PROVIDER).apply {
            latitude = 0.0
            longitude = 0.0
            accuracy = 1f
            time = 1_800_000_000_000L
        }

        shadowLocationManager.setLastKnownLocation(LocationManager.GPS_PROVIDER, olderGps)
        shadowLocationManager.setLastKnownLocation(LocationManager.NETWORK_PROVIDER, newerNetwork)
        shadowLocationManager.setLastKnownLocation(LocationManager.PASSIVE_PROVIDER, nullIsland)

        val picked = DeviceLocationTracker.readLastKnownLocation(app)
        assertNotNull(picked)
        assertEquals(29.5918, picked!!.latitude, 0.0001)
        assertEquals(52.5837, picked.longitude, 0.0001)
        assertEquals("network", picked.provider)
        assertEquals(1_700_000_120_000L, picked.timestamp)
    }

    @Test
    fun requestCurrentLocationDetectsDisabledOsLocationAndReceivesLiveFix() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)

        Settings.Secure.putInt(
            app.contentResolver,
            Settings.Secure.LOCATION_MODE,
            Settings.Secure.LOCATION_MODE_OFF
        )
        shadowLocationManager.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        shadowLocationManager.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)

        var disabledResult: LocationFetchResult? = null
        DeviceLocationTracker.requestCurrentLocation(app) { disabledResult = it }
        ShadowLooper.idleMainLooper()
        assertTrue(disabledResult is LocationFetchResult.LocationServicesDisabled)

        Settings.Secure.putInt(
            app.contentResolver,
            Settings.Secure.LOCATION_MODE,
            Settings.Secure.LOCATION_MODE_HIGH_ACCURACY
        )
        shadowLocationManager.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        shadowLocationManager.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)

        var liveResult: LocationFetchResult? = null
        DeviceLocationTracker.requestCurrentLocation(app) { liveResult = it }

        val freshFix = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 36.2605
            longitude = 59.6168
            accuracy = 6f
            time = System.currentTimeMillis()
        }
        shadowLocationManager.simulateLocation(freshFix)
        ShadowLooper.idleMainLooper()

        assertTrue(liveResult is LocationFetchResult.Success)
        val success = liveResult as LocationFetchResult.Success
        assertTrue(success.isFreshFix)
        assertEquals(36.2605, success.point.latitude, 0.0001)
        assertEquals(59.6168, success.point.longitude, 0.0001)
        assertEquals("GPS ماهواره‌ای", DeviceLocationTracker.providerLabelPersian(success.point.provider))
    }
}
