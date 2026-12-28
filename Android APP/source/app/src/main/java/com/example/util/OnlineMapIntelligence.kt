package com.example.util

import com.example.ui.viewmodel.PresencePin
import com.example.ui.viewmodel.PresencePinCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class MapRouteResult(
    val points: List<Pair<Double, Double>>,
    val distanceMeters: Double,
    val etaMinutes: Int,
    val isRoadRoute: Boolean
)

data class MapSearchPlace(
    val id: String,
    val title: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val isOfflineCatalog: Boolean = false
)

sealed class MapClusterRenderItem {
    data class Single(val pin: PresencePin, val screenX: Float, val screenY: Float) : MapClusterRenderItem()
    data class Cluster(
        val id: String,
        val pins: List<PresencePin>,
        val centerLat: Double,
        val centerLng: Double,
        val screenX: Float,
        val screenY: Float
    ) : MapClusterRenderItem()
}

object OnlineMapIntelligence {

    private val routeCache = ConcurrentHashMap<String, MapRouteResult>()

    private fun routeCacheKey(fromLat: Double, fromLng: Double, toLat: Double, toLng: Double): String {
        return String.format(Locale.US, "%.4f,%.4f->%.4f,%.4f", fromLat, fromLng, toLat, toLng)
    }

    /**
     * ساخت مسیر جایگزین منحنی (در زمان آفلاین یا خطای شبکه) بر اساس مختصات مبدا و مقصد
     */
    fun buildFallbackCurveRoute(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double
    ): MapRouteResult {
        val dist = DeviceLocationTracker.haversineDistanceMeters(fromLat, fromLng, toLat, toLng)
        val eta = MapNavigationHelper.estimateDrivingEtaMinutes(dist)
        val steps = 16
        val dLat = toLat - fromLat
        val dLng = toLng - fromLng
        val ctrlLat = (fromLat + toLat) / 2.0 - dLng * 0.14
        val ctrlLng = (fromLng + toLng) / 2.0 + dLat * 0.14

        val pts = (0..steps).map { i ->
            val t = i.toDouble() / steps
            val omt = 1.0 - t
            val lat = omt * omt * fromLat + 2.0 * omt * t * ctrlLat + t * t * toLat
            val lng = omt * omt * fromLng + 2.0 * omt * t * ctrlLng + t * t * toLng
            lat to lng
        }
        return MapRouteResult(
            points = pts,
            distanceMeters = dist,
            etaMinutes = eta,
            isRoadRoute = false
        )
    }

    /**
     * دریافت خط مسیر واقعی و ETA از سرویس عمومی OSRM (با کش داخلی و fallback سریع آفلاین)
     */
    suspend fun fetchRoadRoute(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double
    ): MapRouteResult {
        val fallback = buildFallbackCurveRoute(fromLat, fromLng, toLat, toLng)
        if (fallback.distanceMeters < 35.0) return fallback
        val key = routeCacheKey(fromLat, fromLng, toLat, toLng)
        routeCache[key]?.let { return it }

        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val urlStr = String.format(
                    Locale.US,
                    "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
                    fromLng, fromLat, toLng, toLat
                )
                connection = (URL(urlStr).openConnection() as? HttpURLConnection)?.apply {
                    requestMethod = "GET"
                    connectTimeout = 3500
                    readTimeout = 4500
                    setRequestProperty("User-Agent", "ParmisHomeBuildingManager/1.0 (Android)")
                } ?: return@withContext fallback

                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val routes = json.optJSONArray("routes")
                    if (routes != null && routes.length() > 0) {
                        val first = routes.getJSONObject(0)
                        val dist = first.optDouble("distance", fallback.distanceMeters)
                        val durSec = first.optDouble("duration", fallback.etaMinutes * 60.0)
                        val etaMin = (durSec / 60.0).roundToInt().coerceAtLeast(1)
                        val coords = first.optJSONObject("geometry")?.optJSONArray("coordinates")
                        val points = buildList {
                            if (coords != null) {
                                for (i in 0 until coords.length()) {
                                    val pair = coords.optJSONArray(i) ?: continue
                                    val lng = pair.optDouble(0, Double.NaN)
                                    val lat = pair.optDouble(1, Double.NaN)
                                    if (!lat.isNaN() && !lng.isNaN()) {
                                        add(lat to lng)
                                    }
                                }
                            }
                        }
                        if (points.size >= 2) {
                            val result = MapRouteResult(
                                points = points,
                                distanceMeters = dist,
                                etaMinutes = etaMin,
                                isRoadRoute = true
                            )
                            routeCache[key] = result
                            return@withContext result
                        }
                    }
                }
                fallback
            } catch (_: Throwable) {
                fallback
            } finally {
                runCatching { connection?.disconnect() }
            }
        }
    }

    /**
     * جستجوی آدرس و محله با استفاده از Nominatim (همراه با جستجوی آفلاین در شهرهای ایران)
     */
    suspend fun searchPlaces(query: String): List<MapSearchPlace> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()

        val offlineHits = buildOfflineIranMatches(clean)

        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val urlStr = "https://nominatim.openstreetmap.org/search?format=json&limit=8&countrycodes=ir&accept-language=fa&q=$encoded"
                connection = (URL(urlStr).openConnection() as? HttpURLConnection)?.apply {
                    requestMethod = "GET"
                    connectTimeout = 3500
                    readTimeout = 4500
                    setRequestProperty("User-Agent", "ParmisHomeBuildingManager/1.0 (Android)")
                } ?: return@withContext offlineHits

                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val arr = JSONArray(body)
                    val remoteHits = buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val lat = item.optString("lat").toDoubleOrNull() ?: continue
                            val lng = item.optString("lon").toDoubleOrNull() ?: continue
                            val displayName = item.optString("display_name").trim()
                            if (displayName.isBlank()) continue
                            val parts = displayName.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            val title = parts.firstOrNull().orEmpty().ifBlank { displayName }
                            val subtitle = parts.drop(1).take(3).joinToString("، ")
                            add(
                                MapSearchPlace(
                                    id = "osm_${item.optString("place_id", i.toString())}",
                                    title = title,
                                    subtitle = subtitle,
                                    latitude = lat,
                                    longitude = lng,
                                    isOfflineCatalog = false
                                )
                            )
                        }
                    }
                    if (remoteHits.isNotEmpty()) {
                        return@withContext (remoteHits + offlineHits.filter { off ->
                            remoteHits.none { r -> abs(r.latitude - off.latitude) < 0.01 && abs(r.longitude - off.longitude) < 0.01 }
                        }).take(10)
                    }
                }
                offlineHits
            } catch (_: Throwable) {
                offlineHits
            } finally {
                runCatching { connection?.disconnect() }
            }
        }
    }

    private fun buildOfflineIranMatches(query: String): List<MapSearchPlace> {
        val norm = IranLocationsCatalog.normalizePersianSearch(query)
        val results = mutableListOf<MapSearchPlace>()
        IranLocationsCatalog.searchProvinces(query).take(4).forEach { prov ->
            results.add(
                MapSearchPlace(
                    id = "ir_prov_${prov.name}",
                    title = prov.name,
                    subtitle = "استان ${prov.name} (بانک آفلاین)",
                    latitude = prov.centerLat,
                    longitude = prov.centerLng,
                    isOfflineCatalog = true
                )
            )
        }
        if (results.size < 8) {
            IranLocationsCatalog.allCityEntries.forEach { entry ->
                if (results.size >= 8) return@forEach
                val cityNorm = IranLocationsCatalog.normalizePersianSearch(entry.city)
                val provNorm = IranLocationsCatalog.normalizePersianSearch(entry.province.name)
                if (cityNorm.contains(norm) || provNorm.contains(norm)) {
                    val coords = IranLocationsCatalog.resolveCoordinates(entry.province.name, entry.city)
                    val id = "ir_city_${entry.province.name}_${entry.city}"
                    if (coords != null && results.none { it.id == id }) {
                        results.add(
                            MapSearchPlace(
                                id = id,
                                title = entry.city,
                                subtitle = "استان ${entry.province.name} (بانک آفلاین)",
                                latitude = coords.first,
                                longitude = coords.second,
                                isOfflineCatalog = true
                            )
                        )
                    }
                }
            }
        }
        return results.take(8)
    }

    /**
     * کلاستر کردن هوشمند پین‌های نزدیک روی صفحه نمایش برای جلوگیری از هم‌پوشانی.
     * پین‌های ساختمان، موقعیت من و پین انتخاب‌شده همیشه جدا نمایش داده می‌شوند.
     */
    fun clusterPins(
        projectedPins: List<Triple<PresencePin, Float, Float>>,
        selectedPinId: String?,
        zoomLevel: Float,
        clusterRadiusPx: Float
    ): List<MapClusterRenderItem> {
        if (zoomLevel >= 17.6f || clusterRadiusPx <= 1f) {
            return projectedPins.map { (pin, sx, sy) -> MapClusterRenderItem.Single(pin, sx, sy) }
        }

        val output = mutableListOf<MapClusterRenderItem>()
        val clusterable = mutableListOf<Triple<PresencePin, Float, Float>>()

        projectedPins.forEach { item ->
            val (pin, sx, sy) = item
            val isPinnedSolo = pin.category == PresencePinCategory.BUILDING_ANCHOR ||
                pin.category == PresencePinCategory.MY_GPS ||
                pin.id == selectedPinId
            if (isPinnedSolo) {
                output.add(MapClusterRenderItem.Single(pin, sx, sy))
            } else {
                clusterable.add(item)
            }
        }

        val used = BooleanArray(clusterable.size)
        for (i in clusterable.indices) {
            if (used[i]) continue
            used[i] = true
            val seed = clusterable[i]
            val group = mutableListOf(seed)
            for (j in i + 1 until clusterable.size) {
                if (used[j]) continue
                val candidate = clusterable[j]
                val dx = candidate.second - seed.second
                val dy = candidate.third - seed.third
                val dist = sqrt(dx * dx + dy * dy)
                if (dist <= clusterRadiusPx) {
                    used[j] = true
                    group.add(candidate)
                }
            }

            if (group.size == 1) {
                output.add(MapClusterRenderItem.Single(seed.first, seed.second, seed.third))
            } else {
                val avgX = group.map { it.second }.average().toFloat()
                val avgY = group.map { it.third }.average().toFloat()
                val avgLat = group.mapNotNull { it.first.latitude }.average().takeIf { !it.isNaN() }
                    ?: seed.first.latitude ?: 0.0
                val avgLng = group.mapNotNull { it.first.longitude }.average().takeIf { !it.isNaN() }
                    ?: seed.first.longitude ?: 0.0
                output.add(
                    MapClusterRenderItem.Cluster(
                        id = "cluster_${group.joinToString("_") { it.first.id }.hashCode()}",
                        pins = group.map { it.first },
                        centerLat = avgLat,
                        centerLng = avgLng,
                        screenX = avgX,
                        screenY = avgY
                    )
                )
            }
        }
        return output
    }
}
