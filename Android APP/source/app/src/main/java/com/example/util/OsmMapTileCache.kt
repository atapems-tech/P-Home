package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

enum class MapTileLayer(
    val persianLabel: String,
    val description: String,
    val attribution: String,
    val isDark: Boolean
) {
    SIMPLE(
        persianLabel = "ساده",
        description = "نمای روشن و خلوت برای دید بهتر پین‌ها",
        attribution = "© OSM • CARTO",
        isDark = false
    ),
    STANDARD(
        persianLabel = "خیابانی",
        description = "جزئیات کامل خیابان‌ها، معابر و اماکن",
        attribution = "© OpenStreetMap",
        isDark = false
    ),
    DARK(
        persianLabel = "حالت شب",
        description = "نمای تاریک کم‌نور مناسب استفاده در شب",
        attribution = "© OSM • CARTO Dark",
        isDark = true
    );

    fun providerUrls(z: Int, x: Int, y: Int): List<String> = when (this) {
        SIMPLE -> listOf(
            "https://a.basemaps.cartocdn.com/light_all/$z/$x/$y.png",
            "https://b.basemaps.cartocdn.com/light_all/$z/$x/$y.png",
            "https://c.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png"
        )
        STANDARD -> listOf(
            "https://a.tile.openstreetmap.org/$z/$x/$y.png",
            "https://b.tile.openstreetmap.org/$z/$x/$y.png",
            "https://a.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png"
        )
        DARK -> listOf(
            "https://a.basemaps.cartocdn.com/dark_all/$z/$x/$y.png",
            "https://b.basemaps.cartocdn.com/dark_all/$z/$x/$y.png",
            "https://c.basemaps.cartocdn.com/dark_all/$z/$x/$y.png"
        )
    }
}

data class MapTileCoord(
    val z: Int,
    val x: Int,
    val y: Int,
    val layer: MapTileLayer = MapTileLayer.STANDARD
) {
    val cacheKey: String get() = "${layer.name.lowercase()}_${z}_${x}_${y}"
}

enum class MapTileLoadOutcome {
    LOADED,
    FAILED_NETWORK,
    OFFLINE
}

object WebMercatorProjection {
    fun lngToTileX(lng: Double, zoom: Int): Double {
        val n = (1 shl zoom).toDouble()
        return ((lng + 180.0) / 360.0) * n
    }

    fun latToTileY(lat: Double, zoom: Int): Double {
        val clampedLat = lat.coerceIn(-85.0511, 85.0511)
        val latRad = Math.toRadians(clampedLat)
        val n = (1 shl zoom).toDouble()
        return (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / Math.PI) / 2.0 * n
    }

    fun tileXToLng(tileX: Double, zoom: Int): Double {
        val n = (1 shl zoom).toDouble()
        return (tileX / n * 360.0 - 180.0).coerceIn(-180.0, 180.0)
    }

    fun tileYToLat(tileY: Double, zoom: Int): Double {
        val n = (1 shl zoom).toDouble()
        val rad = atan(sinh(PI * (1.0 - 2.0 * tileY / n)))
        return Math.toDegrees(rad).coerceIn(-85.0511, 85.0511)
    }
}

class OsmMapTileCache(context: Context) {

    private val appContext = context.applicationContext
    private val tileRootDir = File(appContext.cacheDir, "osm_tiles").apply {
        if (!exists()) mkdirs()
    }
    private val memoryCache = LruCache<String, ImageBitmap>(180)
    private val inFlightKeys = ConcurrentHashMap.newKeySet<String>()
    private val downloadSemaphore = Semaphore(8)

    private fun diskFileFor(coord: MapTileCoord): File {
        val layerDir = if (coord.layer == MapTileLayer.STANDARD) {
            tileRootDir
        } else {
            File(tileRootDir, coord.layer.name.lowercase()).apply {
                if (!exists()) mkdirs()
            }
        }
        return File(layerDir, "${coord.z}_${coord.x}_${coord.y}.png")
    }

    fun getCachedBitmap(coord: MapTileCoord): ImageBitmap? = memoryCache.get(coord.cacheKey)

    fun isInFlight(coord: MapTileCoord): Boolean = inFlightKeys.contains(coord.cacheKey)

    fun isNetworkAvailable(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) {
            true
        }
    }

    suspend fun fetchTile(coord: MapTileCoord): Pair<ImageBitmap?, MapTileLoadOutcome> {
        memoryCache.get(coord.cacheKey)?.let { cached ->
            return cached to MapTileLoadOutcome.LOADED
        }
        if (!inFlightKeys.add(coord.cacheKey)) {
            return null to MapTileLoadOutcome.LOADED
        }
        return try {
            withContext(Dispatchers.IO) {
                val diskFile = diskFileFor(coord)
                if (diskFile.exists() && diskFile.length() > 100L) {
                    val diskBytes = runCatching { diskFile.readBytes() }.getOrNull()
                    if (diskBytes != null) {
                        val decoded = decodeImageBitmap(diskBytes)
                        if (decoded != null) {
                            memoryCache.put(coord.cacheKey, decoded)
                            return@withContext decoded to MapTileLoadOutcome.LOADED
                        } else {
                            runCatching { diskFile.delete() }
                        }
                    }
                }

                if (!isNetworkAvailable()) {
                    return@withContext null to MapTileLoadOutcome.OFFLINE
                }

                downloadSemaphore.withPermit {
                    val providers = coord.layer.providerUrls(coord.z, coord.x, coord.y)
                    for (urlString in providers) {
                        val bytes = downloadTileBytes(urlString)
                        if (bytes != null) {
                            val decoded = decodeImageBitmap(bytes)
                            if (decoded != null) {
                                memoryCache.put(coord.cacheKey, decoded)
                                runCatching { diskFile.writeBytes(bytes) }
                                return@withPermit decoded to MapTileLoadOutcome.LOADED
                            }
                        }
                    }
                    null to MapTileLoadOutcome.FAILED_NETWORK
                }
            }
        } catch (_: Throwable) {
            null to MapTileLoadOutcome.FAILED_NETWORK
        } finally {
            inFlightKeys.remove(coord.cacheKey)
        }
    }

    private fun downloadTileBytes(urlString: String): ByteArray? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as? HttpURLConnection)?.apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 3500
                readTimeout = 4500
                useCaches = true
                setRequestProperty("User-Agent", "ParmisHomeBuildingManager/1.0 (Android)")
                setRequestProperty("Accept", "image/png,image/*;q=0.8")
            } ?: return null

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val bytes = connection.inputStream.use { it.readBytes() }
                if (bytes.size > 100) bytes else null
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    private fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? {
        return try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Throwable) {
            null
        }
    }
}
