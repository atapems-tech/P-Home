package com.example.ui.viewmodel

import android.content.Context
import com.example.data.model.BuildingEntity
import com.example.data.model.TechnicianEntity
import com.example.data.repository.BuildingRepository
import com.example.data.sync.FirestoreSyncSummary
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker
import com.example.util.LocationFetchResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * دستیار موقعیت‌یابی زنده نقشه و اجرای همگام‌سازی ابری/رله
 */
class BuildingLocationCoordinator(
    private val repository: BuildingRepository,
    private val scope: CoroutineScope,
    private val onMessage: (String) -> Unit
) {
    fun refreshDeviceLocation(
        context: Context,
        building: BuildingEntity?,
        currentTechnician: TechnicianEntity?,
        pinCurrentTechnicianToGps: Boolean,
        onDeviceLocation: (DeviceGeoPoint) -> Unit
    ) {
        if (!DeviceLocationTracker.hasLocationPermission(context)) {
            onMessage("دسترسی موقعیت مکانی به برنامه داده نشده است.")
            return
        }
        DeviceLocationTracker.readLastKnownLocation(context)?.let(onDeviceLocation)
        DeviceLocationTracker.requestCurrentLocation(context) { result ->
            when (result) {
                is LocationFetchResult.Success -> {
                    val point = result.point
                    onDeviceLocation(point)
                    if (pinCurrentTechnicianToGps && currentTechnician != null) {
                        pinTechnician(currentTechnician.id, point, building)
                    } else if (pinCurrentTechnicianToGps) {
                        onMessage("موقعیت واقعی GPS به‌روزرسانی شد.")
                    }
                }
                is LocationFetchResult.Unavailable -> {
                    val cached = result.lastKnown
                    if (cached != null) {
                        onDeviceLocation(cached)
                        if (pinCurrentTechnicianToGps && currentTechnician != null) {
                            pinTechnician(currentTechnician.id, cached, building)
                        } else {
                            onMessage("سیگنال جدید دریافت نشد؛ آخرین موقعیت ثبت‌شده دستگاه نمایش داده شد.")
                        }
                    } else {
                        onMessage("دریافت سیگنال GPS ممکن نشد. لطفاً در فضای باز یا با اینترنت روشن دوباره تلاش کنید.")
                    }
                }
                LocationFetchResult.LocationServicesDisabled -> {
                    onMessage("سرویس مکان‌یابی (Location) گوشی خاموش است. لطفاً آن را روشن کنید.")
                }
                LocationFetchResult.PermissionDenied -> {
                    onMessage("دسترسی موقعیت مکانی مجاز نیست.")
                }
            }
        }
    }

    private fun pinTechnician(
        techId: String,
        point: DeviceGeoPoint,
        building: BuildingEntity?
    ) {
        val bLat = building?.latitude ?: PresenceMapStateBuilder.DEFAULT_LAT
        val bLng = building?.longitude ?: PresenceMapStateBuilder.DEFAULT_LNG
        val dist = DeviceLocationTracker.haversineDistanceMeters(
            point.latitude,
            point.longitude,
            bLat,
            bLng
        )
        val zone = DeviceLocationTracker.formatDistancePersian(dist)
        updateTechnicianZone(
            techId = techId,
            zoneLabel = zone,
            latitude = point.latitude,
            longitude = point.longitude,
            building = building
        )
    }

    private var lastLivePushAtMs: Long = 0L
    private var lastLivePushPoint: DeviceGeoPoint? = null

    fun pushLiveLocationIfNeeded(
        point: DeviceGeoPoint,
        building: BuildingEntity?,
        currentTechnician: TechnicianEntity?,
        isSharingEnabled: Boolean,
        missionOnlyGps: Boolean = false,
        hasActiveMission: Boolean = true
    ) {
        if (!isSharingEnabled || currentTechnician == null || !currentTechnician.isOnline) return
        if (missionOnlyGps && !hasActiveMission) return
        val now = System.currentTimeMillis()
        val prev = lastLivePushPoint
        val elapsed = now - lastLivePushAtMs
        val movedMeters = if (prev != null) {
            DeviceLocationTracker.haversineDistanceMeters(
                prev.latitude, prev.longitude, point.latitude, point.longitude
            )
        } else {
            Double.MAX_VALUE
        }
        if (elapsed < 12_000L && movedMeters < 20.0) return
        lastLivePushAtMs = now
        lastLivePushPoint = point

        val bLat = building?.latitude ?: PresenceMapStateBuilder.DEFAULT_LAT
        val bLng = building?.longitude ?: PresenceMapStateBuilder.DEFAULT_LNG
        val dist = DeviceLocationTracker.haversineDistanceMeters(point.latitude, point.longitude, bLat, bLng)
        val zoneLabel = DeviceLocationTracker.formatDistancePersian(dist)
        scope.launch {
            repository.updateTechnicianLocation(
                techId = currentTechnician.id,
                latitude = point.latitude,
                longitude = point.longitude,
                currentZone = zoneLabel
            )
        }
    }

    fun updateTechnicianZone(
        techId: String,
        zoneLabel: String,
        latitude: Double? = null,
        longitude: Double? = null,
        building: BuildingEntity? = null
    ) {
        scope.launch {
            val bLat = building?.latitude ?: PresenceMapStateBuilder.DEFAULT_LAT
            val bLng = building?.longitude ?: PresenceMapStateBuilder.DEFAULT_LNG
            val existing = repository.getTechnicianById(techId)
            val existingLive = repository.getLiveLocationByTechId(techId)
            val resolvedLat = latitude ?: existingLive?.latitude ?: existing?.latitude ?: bLat
            val resolvedLng = longitude ?: existingLive?.longitude ?: existing?.longitude ?: bLng
            repository.updateTechnicianLocation(
                techId = techId,
                latitude = resolvedLat,
                longitude = resolvedLng,
                currentZone = zoneLabel
            )
            onMessage("موقعیت مکانی روی نقشه به‌روزرسانی شد ($zoneLabel).")
        }
    }

    fun triggerFirestoreSync(
        buildingId: String,
        isSyncingState: MutableStateFlow<Boolean>,
        summaryState: MutableStateFlow<FirestoreSyncSummary?>
    ) {
        if (isSyncingState.value) return
        if (buildingId.isBlank()) {
            onMessage("ابتدا اطلاعات ساختمان را ثبت کنید.")
            return
        }
        if (repository.firebaseAuthManager.currentUser == null) {
            onMessage("برنامه در حالت آفلاین/محلی است. برای همگام‌سازی ابری از بخش تنظیمات حساب گوگل را متصل کنید.")
            return
        }
        isSyncingState.value = true
        scope.launch {
            try {
                val summary = repository.performFirestoreSync(buildingId)
                summaryState.value = summary
                onMessage(
                    if (summary.errors.isEmpty()) {
                        "همگام‌سازی ابری انجام شد (ارسال: ${summary.uploadedCount}، دریافت: ${summary.downloadedCount})."
                    } else {
                        summary.errors.firstOrNull() ?: "همگام‌سازی ابری با هشدار تکمیل شد."
                    }
                )
            } catch (e: Exception) {
                onMessage("خطا در همگام‌سازی ابری: ${e.message}")
            } finally {
                isSyncingState.value = false
            }
        }
    }
}
