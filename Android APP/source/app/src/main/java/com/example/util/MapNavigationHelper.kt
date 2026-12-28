package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * دستیار مسیریابی، محاسبه جهت (قطب‌نما) و اشتراک‌گذاری موقعیت ساختمان
 * بدون نیاز به هیچ مجوز اضافی (استفاده از Intentهای استاندارد geo/navigation).
 */
object MapNavigationHelper {

    fun computeBearingDegrees(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double
    ): Double {
        val phi1 = Math.toRadians(fromLat)
        val phi2 = Math.toRadians(toLat)
        val deltaLambda = Math.toRadians(toLng - fromLng)
        val y = sin(deltaLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
        val theta = Math.toDegrees(atan2(y, x))
        return (theta + 360.0) % 360.0
    }

    fun bearingToPersianDirection(bearingDegrees: Double): String {
        val normalized = ((bearingDegrees % 360.0) + 360.0) % 360.0
        return when {
            normalized >= 337.5 || normalized < 22.5 -> "شمال"
            normalized < 67.5 -> "شمال‌شرق"
            normalized < 112.5 -> "شرق"
            normalized < 157.5 -> "جنوب‌شرق"
            normalized < 202.5 -> "جنوب"
            normalized < 247.5 -> "جنوب‌غرب"
            normalized < 292.5 -> "غرب"
            else -> "شمال‌غرب"
        }
    }

    fun estimateDrivingEtaMinutes(meters: Double): Int {
        if (meters <= 60.0) return 0
        // Average urban speed ~28 km/h (~467 m/min)
        return (meters / 467.0).roundToInt().coerceAtLeast(1)
    }

    fun estimateWalkingEtaMinutes(meters: Double): Int {
        if (meters <= 40.0) return 0
        // Average walking speed ~4.8 km/h (~80 m/min)
        return (meters / 80.0).roundToInt().coerceAtLeast(1)
    }

    fun buildGuidanceSummary(
        from: DeviceGeoPoint?,
        toLat: Double,
        toLng: Double
    ): String {
        if (from == null) return "برای محاسبه فاصله، جهت و زمان رسیدن، GPS گوشی را روشن کنید."
        val meters = DeviceLocationTracker.haversineDistanceMeters(from.latitude, from.longitude, toLat, toLng)
        if (meters <= 35.0) return "شما اکنون در محوطه یا ورودی ساختمان هستید."
        val distText = DeviceLocationTracker.formatDistancePersian(meters)
        val bearing = computeBearingDegrees(from.latitude, from.longitude, toLat, toLng)
        val dir = bearingToPersianDirection(bearing)
        val driveMin = estimateDrivingEtaMinutes(meters)
        val walkMin = estimateWalkingEtaMinutes(meters)
        return if (meters <= 1500.0) {
            "فاصله: $distText به سمت $dir • پیاده ~${PersianDateUtil.formatInt(walkMin)} دقیقه • خودرو ~${PersianDateUtil.formatInt(driveMin)} دقیقه"
        } else {
            "فاصله: $distText به سمت $dir • با خودرو ~${PersianDateUtil.formatInt(driveMin)} دقیقه"
        }
    }

    fun buildGoogleMapsUrl(lat: Double, lng: Double): String =
        String.format(Locale.US, "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f", lat, lng)

    fun buildNeshanUrl(lat: Double, lng: Double): String =
        String.format(Locale.US, "https://neshan.org/maps/@%.6f,%.6f,16z", lat, lng)

    fun openGoogleMapsNavigation(context: Context, lat: Double, lng: Double, label: String = ""): Boolean {
        val navUri = Uri.parse(String.format(Locale.US, "google.navigation:q=%.6f,%.6f", lat, lng))
        if (tryStartUri(context, navUri, "com.google.android.apps.maps")) return true
        if (tryStartUri(context, navUri)) return true
        val webUri = Uri.parse(buildGoogleMapsUrl(lat, lng))
        return tryStartUri(context, webUri)
    }

    fun openNeshanNavigation(context: Context, lat: Double, lng: Double): Boolean {
        val neshanUri = Uri.parse(String.format(Locale.US, "nshn:%.6f,%.6f", lat, lng))
        if (tryStartUri(context, neshanUri)) return true
        val geoUri = Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f", lat, lng, lat, lng))
        if (tryStartUri(context, geoUri, "org.rajman.neshan.traffic.tehran.navigator")) return true
        return tryStartUri(context, Uri.parse(buildNeshanUrl(lat, lng)))
    }

    fun openBaladNavigation(context: Context, lat: Double, lng: Double): Boolean {
        val baladUri = Uri.parse(String.format(Locale.US, "balad://showLocation?location=%.6f,%.6f", lat, lng))
        if (tryStartUri(context, baladUri)) return true
        val geoUri = Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f", lat, lng, lat, lng))
        if (tryStartUri(context, geoUri, "ir.balad")) return true
        return openSystemMapChooser(context, lat, lng, "ساختمان")
    }

    fun openWazeNavigation(context: Context, lat: Double, lng: Double): Boolean {
        val wazeUri = Uri.parse(String.format(Locale.US, "waze://?ll=%.6f,%.6f&navigate=yes", lat, lng))
        if (tryStartUri(context, wazeUri)) return true
        val webUri = Uri.parse(String.format(Locale.US, "https://waze.com/ul?ll=%.6f,%.6f&navigate=yes", lat, lng))
        return tryStartUri(context, webUri)
    }

    fun openSystemMapChooser(context: Context, lat: Double, lng: Double, label: String): Boolean {
        val encodedLabel = Uri.encode(label.ifBlank { "مقصد" })
        val geoUri = Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", lat, lng, lat, lng, encodedLabel))
        return try {
            val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, "انتخاب برنامه مسیریاب").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (_: Throwable) {
            tryStartUri(context, Uri.parse(buildGoogleMapsUrl(lat, lng)))
        }
    }

    fun buildLocationShareMessage(
        buildingName: String,
        address: String,
        lat: Double,
        lng: Double
    ): String {
        val safeName = buildingName.ifBlank { "ساختمان" }
        return buildString {
            appendLine("موقعیت مکانی $safeName:")
            if (address.isNotBlank()) appendLine("نشانی: $address")
            appendLine(String.format(Locale.US, "مختصات: %.5f, %.5f", lat, lng))
            appendLine("مسیریابی با گوگل مپس: ${buildGoogleMapsUrl(lat, lng)}")
            appendLine("مشاهده روی نشان: ${buildNeshanUrl(lat, lng)}")
        }.trim()
    }

    fun shareLocation(
        context: Context,
        buildingName: String,
        address: String,
        lat: Double,
        lng: Double
    ): Boolean {
        val text = buildLocationShareMessage(buildingName, address, lat, lng)
        return try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(
                Intent.createChooser(shareIntent, "ارسال موقعیت مکانی ساختمان").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun tryStartUri(context: Context, uri: Uri, packageName: String? = null): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (!packageName.isNullOrBlank()) setPackage(packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
