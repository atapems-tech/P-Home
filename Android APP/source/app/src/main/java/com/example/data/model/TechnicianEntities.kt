package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * پروفایل تعمیرکار / سرویس‌کار متخصص ثبت‌نام‌شده در سامانه
 * تخصص‌ها به‌صورت کدهای حیطه کاری (ELEVATOR, PLUMBING, ELECTRICAL, HVAC, PARKING_GATE, GENERAL) ذخیره می‌شوند.
 */
@Entity(
    tableName = "technicians",
    indices = [Index(value = ["isOnline", "isVerified"])]
)
data class TechnicianEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val userId: String = "",
    val fullName: String,
    val phoneNumber: String,
    val companyName: String = "",
    val specialtiesCsv: String = RepairServiceCategory.GENERAL,
    val isOnline: Boolean = true,
    val isVerified: Boolean = true,
    val ratingAverage: Double = 5.0,
    val completedJobsCount: Int = 0,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val currentZone: String = "",
    val locationUpdatedAt: Long = 0L,
    val createdTimestamp: Long = System.currentTimeMillis(),
    val updatedTimestamp: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
) {
    fun specialtiesList(): List<String> = specialtiesCsv
        .split(",")
        .map { it.trim().uppercase() }
        .filter { it.isNotBlank() }
        .distinct()

    fun matchesCategory(category: String): Boolean {
        val target = category.trim().uppercase()
        val list = specialtiesList()
        return target in list
    }

    fun specialtiesPersianLabel(): String = specialtiesList()
        .joinToString(" • ") { RepairServiceCategory.persianLabel(it) }
        .ifBlank { RepairServiceCategory.persianLabel(RepairServiceCategory.GENERAL) }

    fun withLiveLocation(live: TechnicianLiveLocationEntity?): TechnicianEntity =
        if (live == null) this
        else copy(
            latitude = live.latitude ?: latitude,
            longitude = live.longitude ?: longitude,
            currentZone = live.currentZone.ifBlank { currentZone },
            locationUpdatedAt = maxOf(locationUpdatedAt, live.updatedAt)
        )
}

/**
 * موقعیت مکانی زنده تعمیرکار، جدا شده از سند پروفایل اصلی برای جلوگیری از بازنویسی مکرر پروفایل در ارسال‌های GPS
 */
@Entity(
    tableName = "technician_live_locations",
    indices = [Index(value = ["buildingId"])]
)
data class TechnicianLiveLocationEntity(
    @PrimaryKey val technicianId: String,
    val buildingId: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val currentZone: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)

/**
 * وضعیت پیشنهاد / اعلان سفارش تعمیر ارسالی به تعمیرکار (الهام از مدل اعلان راننده در اسنپ)
 */
object TechnicianOfferStatus {
    const val PENDING = "PENDING"
    const val ACCEPTED = "ACCEPTED"
    const val DECLINED = "DECLINED"
    const val EXPIRED = "EXPIRED"

    fun persianLabel(status: String): String = when (status.uppercase()) {
        PENDING -> "در انتظار پذیرش"
        ACCEPTED -> "پذیرفته‌شده توسط شما"
        DECLINED -> "رد شده"
        EXPIRED -> "تکمیل‌شده توسط همکار دیگر"
        else -> status
    }
}

/**
 * اعلان سفارش تعمیر اختصاص‌یافته به یک تعمیرکار بر اساس حیطه کاری
 */
@Entity(tableName = "technician_notifications")
data class TechnicianNotificationEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val technicianId: String,
    val orderId: String,
    val orderCode: String,
    val orderTitle: String,
    val serviceCategory: String,
    val urgency: String,
    val scope: String,
    val unitNumber: Int,
    val estimatedCost: Long = 0L,
    val preferredTimeSlot: String = "صبح (۹ تا ۱۳)",
    val status: String = TechnicianOfferStatus.PENDING,
    val isRead: Boolean = false,
    val createdTimestamp: Long = System.currentTimeMillis(),
    val respondedTimestamp: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)
