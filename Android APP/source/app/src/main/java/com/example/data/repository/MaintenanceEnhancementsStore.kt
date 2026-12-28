package com.example.data.repository

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.util.AnnouncementNotificationHelper
import com.example.util.ManagerNotificationHelper
import com.example.util.PersianDateUtil
import com.example.util.PersianDateUtil.JalaliDate
import com.example.util.ScheduledServiceStatus
import com.example.util.TicketingIntelligenceEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class WarrantyStatus(val persianLabel: String) {
    ACTIVE("فعال"),
    EXPIRING_SOON("نزدیک پایان"),
    EXPIRED("منقضی‌شده")
}

data class PartWarrantyRecord(
    val id: String = UUID.randomUUID().toString(),
    val buildingId: String = "",
    val repairOrderId: String = "",
    val repairOrderCode: String = "",
    val partName: String = "",
    val vendorOrTechName: String = "",
    val unitNumber: Int = 0, // 0 = مشاعات
    val startDateJalali: String = "",
    val expiryDateJalali: String = "",
    val durationMonths: Int = 12,
    val invoiceRef: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun daysUntilExpiry(today: JalaliDate = PersianDateUtil.currentJalaliDate()): Int {
        val expiry = PersianDateUtil.parseJalaliDate(expiryDateJalali) ?: return Int.MAX_VALUE
        val todayOrd = jalaliToApproxDays(today)
        val expiryOrd = jalaliToApproxDays(expiry)
        return expiryOrd - todayOrd
    }

    fun evaluateStatus(
        today: JalaliDate = PersianDateUtil.currentJalaliDate(),
        alertDaysBefore: Int = 30
    ): WarrantyStatus {
        val days = daysUntilExpiry(today)
        return when {
            days < 0 -> WarrantyStatus.EXPIRED
            days <= alertDaysBefore.coerceAtLeast(1) -> WarrantyStatus.EXPIRING_SOON
            else -> WarrantyStatus.ACTIVE
        }
    }

    fun remainingLabel(today: JalaliDate = PersianDateUtil.currentJalaliDate()): String {
        val days = daysUntilExpiry(today)
        if (days == Int.MAX_VALUE) return "تاریخ انقضا نامشخص"
        return when {
            days < 0 -> "${PersianDateUtil.formatInt(-days)} روز از انقضا گذشته"
            days == 0 -> "امروز پایان ضمانت است"
            days <= 30 -> "${PersianDateUtil.formatInt(days)} روز مانده"
            else -> "${PersianDateUtil.formatInt(days / 30)} ماه مانده"
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("buildingId", buildingId)
        put("repairOrderId", repairOrderId)
        put("repairOrderCode", repairOrderCode)
        put("partName", partName)
        put("vendorOrTechName", vendorOrTechName)
        put("unitNumber", unitNumber)
        put("startDateJalali", startDateJalali)
        put("expiryDateJalali", expiryDateJalali)
        put("durationMonths", durationMonths)
        put("invoiceRef", invoiceRef)
        put("notes", notes)
        put("createdAt", createdAt)
    }

    companion object {
        private fun jalaliToApproxDays(date: JalaliDate): Int {
            var total = 0
            val baseYear = 1390
            val y = date.year.coerceAtLeast(baseYear)
            for (yr in baseYear until y) {
                total += if (PersianDateUtil.isJalaliLeapYear(yr)) 366 else 365
            }
            for (m in 1 until date.month.coerceIn(1, 12)) {
                total += PersianDateUtil.daysInJalaliMonth(y, m)
            }
            return total + date.day.coerceIn(1, 31)
        }

        fun addMonthsToJalali(date: JalaliDate, months: Int): JalaliDate {
            val totalMonths = (date.month - 1) + months.coerceAtLeast(1)
            val newYear = date.year + (totalMonths / 12)
            val newMonth = (totalMonths % 12) + 1
            val maxDay = PersianDateUtil.daysInJalaliMonth(newYear, newMonth)
            return JalaliDate(newYear, newMonth, date.day.coerceAtMost(maxDay))
        }

        fun fromJson(obj: JSONObject): PartWarrantyRecord = PartWarrantyRecord(
            id = obj.optString("id", UUID.randomUUID().toString()),
            buildingId = obj.optString("buildingId"),
            repairOrderId = obj.optString("repairOrderId"),
            repairOrderCode = obj.optString("repairOrderCode"),
            partName = obj.optString("partName"),
            vendorOrTechName = obj.optString("vendorOrTechName"),
            unitNumber = obj.optInt("unitNumber", 0),
            startDateJalali = obj.optString("startDateJalali"),
            expiryDateJalali = obj.optString("expiryDateJalali"),
            durationMonths = obj.optInt("durationMonths", 12),
            invoiceRef = obj.optString("invoiceRef"),
            notes = obj.optString("notes"),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }
}

data class TechnicianReview(
    val id: String = UUID.randomUUID().toString(),
    val buildingId: String = "",
    val technicianId: String = "",
    val technicianName: String = "",
    val repairOrderId: String = "",
    val repairOrderCode: String = "",
    val unitNumber: Int = 0,
    val reviewerName: String = "",
    val reviewerRole: String = "RESIDENT",
    val rating: Int = 5,
    val comment: String = "",
    val tags: List<String> = emptyList(),
    val createdDateJalali: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("buildingId", buildingId)
        put("technicianId", technicianId)
        put("technicianName", technicianName)
        put("repairOrderId", repairOrderId)
        put("repairOrderCode", repairOrderCode)
        put("unitNumber", unitNumber)
        put("reviewerName", reviewerName)
        put("reviewerRole", reviewerRole)
        put("rating", rating.coerceIn(1, 5))
        put("comment", comment)
        put("tags", JSONArray(tags))
        put("createdDateJalali", createdDateJalali)
        put("timestamp", timestamp)
    }

    companion object {
        fun fromJson(obj: JSONObject): TechnicianReview {
            val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
            val tagsList = buildList {
                for (i in 0 until tagsArr.length()) {
                    val t = tagsArr.optString(i)
                    if (t.isNotBlank()) add(t)
                }
            }
            return TechnicianReview(
                id = obj.optString("id", UUID.randomUUID().toString()),
                buildingId = obj.optString("buildingId"),
                technicianId = obj.optString("technicianId"),
                technicianName = obj.optString("technicianName"),
                repairOrderId = obj.optString("repairOrderId"),
                repairOrderCode = obj.optString("repairOrderCode"),
                unitNumber = obj.optInt("unitNumber", 0),
                reviewerName = obj.optString("reviewerName"),
                reviewerRole = obj.optString("reviewerRole", "RESIDENT"),
                rating = obj.optInt("rating", 5).coerceIn(1, 5),
                comment = obj.optString("comment"),
                tags = tagsList,
                createdDateJalali = obj.optString("createdDateJalali"),
                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
            )
        }
    }
}

/**
 * رزومه تکمیلی و سابقه حرفه‌ای سرویس‌کار (مدارک فنی، سال‌های تجربه، ساعات کاری و تعهد گارانتی)
 */
data class TechnicianResumeProfile(
    val technicianId: String,
    val buildingId: String = "",
    val yearsOfExperience: Int = 0,
    val bio: String = "",
    val certifications: List<String> = emptyList(),
    val serviceHours: String = "۸ تا ۲۲",
    val baseFeeNote: String = "",
    val warrantyPolicy: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("technicianId", technicianId)
        put("buildingId", buildingId)
        put("yearsOfExperience", yearsOfExperience.coerceIn(0, 60))
        put("bio", bio)
        put("certifications", JSONArray(certifications))
        put("serviceHours", serviceHours)
        put("baseFeeNote", baseFeeNote)
        put("warrantyPolicy", warrantyPolicy)
        put("updatedAt", updatedAt)
    }

    companion object {
        fun fromJson(obj: JSONObject): TechnicianResumeProfile {
            val certsArr = obj.optJSONArray("certifications") ?: JSONArray()
            val certsList = buildList {
                for (i in 0 until certsArr.length()) {
                    val c = certsArr.optString(i).trim()
                    if (c.isNotBlank()) add(c)
                }
            }
            return TechnicianResumeProfile(
                technicianId = obj.optString("technicianId"),
                buildingId = obj.optString("buildingId"),
                yearsOfExperience = obj.optInt("yearsOfExperience", 0).coerceIn(0, 60),
                bio = obj.optString("bio"),
                certifications = certsList,
                serviceHours = obj.optString("serviceHours", "۸ تا ۲۲"),
                baseFeeNote = obj.optString("baseFeeNote"),
                warrantyPolicy = obj.optString("warrantyPolicy"),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }
}

/**
 * تصاویر قبل و بعد از انجام کار ثبت‌شده توسط سرویس‌کار برای هر سفارش تعمیر
 */
data class RepairJobPhotoSet(
    val orderId: String,
    val beforePhotoUri: String = "",
    val afterPhotoUri: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun hasAnyPhoto(): Boolean = beforePhotoUri.isNotBlank() || afterPhotoUri.isNotBlank()

    fun toJson(): JSONObject = JSONObject().apply {
        put("orderId", orderId)
        put("beforePhotoUri", beforePhotoUri)
        put("afterPhotoUri", afterPhotoUri)
        put("updatedAt", updatedAt)
    }

    companion object {
        fun fromJson(obj: JSONObject): RepairJobPhotoSet = RepairJobPhotoSet(
            orderId = obj.optString("orderId"),
            beforePhotoUri = obj.optString("beforePhotoUri"),
            afterPhotoUri = obj.optString("afterPhotoUri"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }
}

data class MaintenanceAutomationSettings(
    val autoPostRepairExpense: Boolean = true,
    val enableServiceDueNotifications: Boolean = true,
    val enableInAppMaintenanceBanner: Boolean = true,
    val serviceReminderDaysBefore: Int = 7,
    val enableWarrantyExpiryNotifications: Boolean = true,
    val warrantyAlertDaysBefore: Int = 30,
    val linkedExpenseOrderIds: Set<String> = emptySet(),
    val notifiedKeys: Set<String> = emptySet()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("autoPostRepairExpense", autoPostRepairExpense)
        put("enableServiceDueNotifications", enableServiceDueNotifications)
        put("enableInAppMaintenanceBanner", enableInAppMaintenanceBanner)
        put("serviceReminderDaysBefore", serviceReminderDaysBefore.coerceIn(1, 60))
        put("enableWarrantyExpiryNotifications", enableWarrantyExpiryNotifications)
        put("warrantyAlertDaysBefore", warrantyAlertDaysBefore.coerceIn(7, 90))
        put("linkedExpenseOrderIds", JSONArray(linkedExpenseOrderIds.toList()))
        put("notifiedKeys", JSONArray(notifiedKeys.take(200).toList()))
    }

    companion object {
        fun fromJson(obj: JSONObject): MaintenanceAutomationSettings {
            val linkedArr = obj.optJSONArray("linkedExpenseOrderIds") ?: JSONArray()
            val linked = buildSet {
                for (i in 0 until linkedArr.length()) {
                    val v = linkedArr.optString(i)
                    if (v.isNotBlank()) add(v)
                }
            }
            val notifArr = obj.optJSONArray("notifiedKeys") ?: JSONArray()
            val notif = buildSet {
                for (i in 0 until notifArr.length()) {
                    val v = notifArr.optString(i)
                    if (v.isNotBlank()) add(v)
                }
            }
            return MaintenanceAutomationSettings(
                autoPostRepairExpense = obj.optBoolean("autoPostRepairExpense", true),
                enableServiceDueNotifications = obj.optBoolean("enableServiceDueNotifications", true),
                enableInAppMaintenanceBanner = obj.optBoolean("enableInAppMaintenanceBanner", true),
                serviceReminderDaysBefore = obj.optInt("serviceReminderDaysBefore", 7).coerceIn(1, 60),
                enableWarrantyExpiryNotifications = obj.optBoolean("enableWarrantyExpiryNotifications", true),
                warrantyAlertDaysBefore = obj.optInt("warrantyAlertDaysBefore", 30).coerceIn(7, 90),
                linkedExpenseOrderIds = linked,
                notifiedKeys = notif
            )
        }
    }
}

class MaintenanceEnhancementsStore(context: Context) {
    private val prefs = context.getSharedPreferences("parmis_maintenance_enhancements", Context.MODE_PRIVATE)
    private var loadedBuildingId: String = ""

    private val _warranties = MutableStateFlow<List<PartWarrantyRecord>>(emptyList())
    val warranties: StateFlow<List<PartWarrantyRecord>> = _warranties.asStateFlow()

    private val _reviews = MutableStateFlow<List<TechnicianReview>>(emptyList())
    val reviews: StateFlow<List<TechnicianReview>> = _reviews.asStateFlow()

    private val _resumes = MutableStateFlow<Map<String, TechnicianResumeProfile>>(emptyMap())
    val resumes: StateFlow<Map<String, TechnicianResumeProfile>> = _resumes.asStateFlow()

    private val _jobPhotos = MutableStateFlow<Map<String, RepairJobPhotoSet>>(emptyMap())
    val jobPhotos: StateFlow<Map<String, RepairJobPhotoSet>> = _jobPhotos.asStateFlow()

    private val _settings = MutableStateFlow(MaintenanceAutomationSettings())
    val settings: StateFlow<MaintenanceAutomationSettings> = _settings.asStateFlow()

    fun loadForBuilding(buildingId: String) {
        if (buildingId.isBlank()) return
        loadedBuildingId = buildingId
        _warranties.value = readWarranties(buildingId)
        _reviews.value = readReviews(buildingId)
        _resumes.value = readResumes(buildingId)
        _jobPhotos.value = readJobPhotos(buildingId)
        _settings.value = readSettings(buildingId)
    }

    private fun warrantiesKey(buildingId: String) = "warranties_$buildingId"
    private fun reviewsKey(buildingId: String) = "reviews_$buildingId"
    private fun resumesKey(buildingId: String) = "tech_resumes_$buildingId"
    private fun jobPhotosKey(buildingId: String) = "job_photos_$buildingId"
    private fun settingsKey(buildingId: String) = "settings_$buildingId"

    private fun readWarranties(buildingId: String): List<PartWarrantyRecord> {
        val raw = prefs.getString(warrantiesKey(buildingId), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    add(PartWarrantyRecord.fromJson(arr.getJSONObject(i)))
                }
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    private fun persistWarranties(buildingId: String, list: List<PartWarrantyRecord>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(warrantiesKey(buildingId), arr.toString()).apply()
        if (loadedBuildingId == buildingId || loadedBuildingId.isBlank()) {
            _warranties.value = list
        }
    }

    fun addWarranty(buildingId: String, record: PartWarrantyRecord): PartWarrantyRecord {
        val current = if (loadedBuildingId == buildingId) _warranties.value else readWarranties(buildingId)
        val clean = record.copy(buildingId = buildingId, id = record.id.ifBlank { UUID.randomUUID().toString() })
        persistWarranties(buildingId, listOf(clean) + current.filterNot { it.id == clean.id })
        return clean
    }

    fun updateWarranty(buildingId: String, record: PartWarrantyRecord) {
        val current = if (loadedBuildingId == buildingId) _warranties.value else readWarranties(buildingId)
        val updated = current.map { if (it.id == record.id) record.copy(buildingId = buildingId) else it }
        persistWarranties(buildingId, updated)
    }

    fun deleteWarranty(buildingId: String, warrantyId: String) {
        val current = if (loadedBuildingId == buildingId) _warranties.value else readWarranties(buildingId)
        persistWarranties(buildingId, current.filterNot { it.id == warrantyId })
    }

    fun getExpiringOrExpiredWarranties(
        today: JalaliDate = PersianDateUtil.currentJalaliDate(),
        daysAhead: Int = _settings.value.warrantyAlertDaysBefore
    ): List<PartWarrantyRecord> {
        return _warranties.value.filter {
            it.evaluateStatus(today, daysAhead) != WarrantyStatus.ACTIVE
        }
    }

    private fun readReviews(buildingId: String): List<TechnicianReview> {
        val raw = prefs.getString(reviewsKey(buildingId), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    add(TechnicianReview.fromJson(arr.getJSONObject(i)))
                }
            }.sortedByDescending { it.timestamp }
        }.getOrDefault(emptyList())
    }

    private fun persistReviews(buildingId: String, list: List<TechnicianReview>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(reviewsKey(buildingId), arr.toString()).apply()
        if (loadedBuildingId == buildingId || loadedBuildingId.isBlank()) {
            _reviews.value = list
        }
    }

    fun addReview(buildingId: String, review: TechnicianReview): TechnicianReview {
        val current = if (loadedBuildingId == buildingId) _reviews.value else readReviews(buildingId)
        val clean = review.copy(
            buildingId = buildingId,
            rating = review.rating.coerceIn(1, 5),
            createdDateJalali = review.createdDateJalali.ifBlank { PersianDateUtil.todayJalali() }
        )
        // Deduplicate per order + reviewer role if linked to an order
        val filtered = current.filterNot {
            it.id == clean.id || (clean.repairOrderId.isNotBlank() && it.repairOrderId == clean.repairOrderId && it.reviewerRole == clean.reviewerRole && it.unitNumber == clean.unitNumber)
        }
        persistReviews(buildingId, listOf(clean) + filtered)
        return clean
    }

    fun reviewsForTechnician(techId: String, techName: String): List<TechnicianReview> {
        return _reviews.value.filter {
            (techId.isNotBlank() && it.technicianId == techId) ||
                (techName.isNotBlank() && it.technicianName.equals(techName, ignoreCase = true))
        }
    }

    fun averageRatingForTechnician(techId: String, techName: String, fallbackRating: Double = 0.0): Double {
        val list = reviewsForTechnician(techId, techName)
        return if (list.isEmpty()) fallbackRating else list.map { it.rating }.average()
    }

    fun deleteReview(buildingId: String, reviewId: String) {
        if (reviewId.isBlank()) return
        val current = if (loadedBuildingId == buildingId) _reviews.value else readReviews(buildingId)
        persistReviews(buildingId, current.filterNot { it.id == reviewId })
    }

    private fun readResumes(buildingId: String): Map<String, TechnicianResumeProfile> {
        val raw = prefs.getString(resumesKey(buildingId), null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val profile = TechnicianResumeProfile.fromJson(arr.getJSONObject(i))
                    if (profile.technicianId.isNotBlank()) {
                        put(profile.technicianId, profile)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun persistResumes(buildingId: String, map: Map<String, TechnicianResumeProfile>) {
        val arr = JSONArray()
        map.values.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(resumesKey(buildingId), arr.toString()).apply()
        if (loadedBuildingId == buildingId || loadedBuildingId.isBlank()) {
            _resumes.value = map
        }
    }

    fun saveResume(buildingId: String, profile: TechnicianResumeProfile): TechnicianResumeProfile {
        if (profile.technicianId.isBlank()) return profile
        val current = if (loadedBuildingId == buildingId) _resumes.value else readResumes(buildingId)
        val clean = profile.copy(buildingId = buildingId, updatedAt = System.currentTimeMillis())
        persistResumes(buildingId, current + (clean.technicianId to clean))
        return clean
    }

    fun getResume(technicianId: String): TechnicianResumeProfile? {
        return if (technicianId.isBlank()) null else _resumes.value[technicianId]
    }

    private fun readJobPhotos(buildingId: String): Map<String, RepairJobPhotoSet> {
        val raw = prefs.getString(jobPhotosKey(buildingId), null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val item = RepairJobPhotoSet.fromJson(arr.getJSONObject(i))
                    if (item.orderId.isNotBlank() && item.hasAnyPhoto()) {
                        put(item.orderId, item)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun persistJobPhotos(buildingId: String, map: Map<String, RepairJobPhotoSet>) {
        val arr = JSONArray()
        map.values.forEach { if (it.hasAnyPhoto()) arr.put(it.toJson()) }
        prefs.edit().putString(jobPhotosKey(buildingId), arr.toString()).apply()
        if (loadedBuildingId == buildingId || loadedBuildingId.isBlank()) {
            _jobPhotos.value = map
        }
    }

    fun saveJobPhoto(
        buildingId: String,
        orderId: String,
        isBefore: Boolean,
        uriString: String
    ): RepairJobPhotoSet {
        if (orderId.isBlank()) return RepairJobPhotoSet(orderId = "")
        val current = if (loadedBuildingId == buildingId) _jobPhotos.value else readJobPhotos(buildingId)
        val existing = current[orderId] ?: RepairJobPhotoSet(orderId = orderId)
        val updated = if (isBefore) {
            existing.copy(beforePhotoUri = uriString, updatedAt = System.currentTimeMillis())
        } else {
            existing.copy(afterPhotoUri = uriString, updatedAt = System.currentTimeMillis())
        }
        val nextMap = if (updated.hasAnyPhoto()) current + (orderId to updated) else current - orderId
        persistJobPhotos(buildingId, nextMap)
        return updated
    }

    fun getJobPhotos(orderId: String): RepairJobPhotoSet? {
        return if (orderId.isBlank()) null else _jobPhotos.value[orderId]
    }

    private fun readSettings(buildingId: String): MaintenanceAutomationSettings {
        val raw = prefs.getString(settingsKey(buildingId), null) ?: return MaintenanceAutomationSettings()
        return runCatching { MaintenanceAutomationSettings.fromJson(JSONObject(raw)) }
            .getOrDefault(MaintenanceAutomationSettings())
    }

    fun saveSettings(buildingId: String, settings: MaintenanceAutomationSettings) {
        prefs.edit().putString(settingsKey(buildingId), settings.toJson().toString()).apply()
        if (loadedBuildingId == buildingId || loadedBuildingId.isBlank()) {
            _settings.value = settings
        }
    }

    fun isOrderExpensePosted(orderId: String): Boolean {
        return orderId.isNotBlank() && orderId in _settings.value.linkedExpenseOrderIds
    }

    fun markOrderExpensePosted(buildingId: String, orderId: String) {
        if (orderId.isBlank()) return
        val current = if (loadedBuildingId == buildingId) _settings.value else readSettings(buildingId)
        if (orderId in current.linkedExpenseOrderIds) return
        saveSettings(buildingId, current.copy(linkedExpenseOrderIds = current.linkedExpenseOrderIds + orderId))
    }

    fun isAlertNotified(key: String): Boolean = key in _settings.value.notifiedKeys

    fun markAlertNotified(buildingId: String, key: String) {
        val current = if (loadedBuildingId == buildingId) _settings.value else readSettings(buildingId)
        if (key in current.notifiedKeys) return
        val updatedKeys = (current.notifiedKeys + key).toList().takeLast(200).toSet()
        saveSettings(buildingId, current.copy(notifiedKeys = updatedKeys))
    }
}

object MaintenanceNotificationHelper {
    private const val CHANNEL_ID = "maintenance_and_warranty_alerts"
    private const val CHANNEL_NAME = "یادآور سرویس‌های دوره‌ای و گارانتی قطعات"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "هشدار خودکار موعد سرویس‌های ساختمان و پایان ضمانت قطعات تعویضی"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun checkAndNotifyDueAlerts(
        context: Context,
        buildingId: String,
        buildingName: String,
        services: List<ScheduledServiceEntity>,
        store: MaintenanceEnhancementsStore,
        forceResend: Boolean = false
    ): Int {
        if (buildingId.isBlank()) return 0
        val settings = store.settings.value
        val today = PersianDateUtil.currentJalaliDate()
        val todayKey = PersianDateUtil.formatJalaliDate(today)
        val leadDays = settings.serviceReminderDaysBefore
        var sentCount = 0

        if (settings.enableServiceDueNotifications || forceResend) {
            val dueServices = services.filter {
                val st = TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = leadDays)
                st == ScheduledServiceStatus.OVERDUE || st == ScheduledServiceStatus.DUE_SOON
            }
            dueServices.take(5).forEach { service ->
                val notifKey = "svc_${service.id}_$todayKey"
                if (forceResend || !store.isAlertNotified(notifKey)) {
                    val status = TicketingIntelligenceEngine.evaluateScheduledServiceStatus(service, dueSoonDays = leadDays)
                    val isOverdue = status == ScheduledServiceStatus.OVERDUE
                    val categoryLabel = RepairServiceCategory.persianLabel(service.serviceCategory)
                    val title = if (isOverdue) {
                        "موعد گذشته ($categoryLabel): ${service.title}"
                    } else {
                        "یادآور سرویس $categoryLabel: ${service.title}"
                    }
                    val body = "${buildingName.ifBlank { "ساختمان" }} • ${TicketingIntelligenceEngine.formatRemainingOrOverdueLabel(service)}"
                    val notifId = if (forceResend) (notifKey + System.nanoTime()).hashCode() else notifKey.hashCode()
                    if (postNotification(context, title, body, notifId)) {
                        sentCount++
                    }
                    store.markAlertNotified(buildingId, notifKey)
                }
            }
        }

        if (settings.enableWarrantyExpiryNotifications) {
            val expiring = store.getExpiringOrExpiredWarranties(today, settings.warrantyAlertDaysBefore)
            expiring.take(3).forEach { w ->
                val notifKey = "war_${w.id}_$todayKey"
                if (!store.isAlertNotified(notifKey)) {
                    val status = w.evaluateStatus(today, settings.warrantyAlertDaysBefore)
                    val title = if (status == WarrantyStatus.EXPIRED) {
                        "پایان گارانتی قطعه: ${w.partName}"
                    } else {
                        "هشدار نزدیک شدن پایان گارانتی: ${w.partName}"
                    }
                    val unitPart = if (w.unitNumber > 0) "واحد ${PersianDateUtil.formatInt(w.unitNumber)}" else "مشاعات"
                    val body = "$unitPart • ${w.remainingLabel(today)}"
                    if (postNotification(context, title, body, notifKey.hashCode())) {
                        sentCount++
                    }
                    store.markAlertNotified(buildingId, notifKey)
                }
            }
        }

        return sentCount
    }

    private fun postNotification(context: Context, title: String, body: String, notificationId: Int): Boolean {
        if (!AnnouncementNotificationHelper.hasNotificationPermission(context)) return false
        return runCatching {
            ensureChannel(context)
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(ManagerNotificationHelper.EXTRA_OPEN_MANAGER_TAB, ManagerNotificationHelper.TAB_TICKETS)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_phome)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }
}
