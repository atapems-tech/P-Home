package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * آگهی خدمات تخفیف‌دار در تابلو اعلانات سرویس‌کاران
 * توسط تعمیرکاران متخصص منتشر می‌شود و ساکنان یا مدیر می‌توانند مستقیماً با کد تخفیف سفارش ثبت کنند.
 */
@Entity(
    tableName = "service_offers",
    indices = [Index("buildingId"), Index("technicianId")]
)
data class ServiceOfferEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val technicianId: String,
    val userId: String = "",
    val technicianName: String,
    val technicianPhone: String = "",
    val companyName: String = "",
    val title: String,
    val description: String = "",
    val serviceCategory: String = RepairServiceCategory.GENERAL,
    val originalPrice: Long = 0L,
    val discountedPrice: Long = 0L,
    val discountPercent: Int = 15,
    val promoCode: String = "",
    val termsNote: String = "",
    val maxRedemptions: Int = 20,
    val redemptionsCount: Int = 0,
    val claimedUnitsCsv: String = "",
    val expiresAt: Long = 0L,
    val isActive: Boolean = true,
    val isFeaturedByManager: Boolean = false,
    val createdTimestamp: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
) {
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean =
        expiresAt > 0L && now > expiresAt

    fun isSoldOut(): Boolean =
        maxRedemptions > 0 && redemptionsCount >= maxRedemptions

    fun isAvailable(now: Long = System.currentTimeMillis()): Boolean =
        isActive && !isExpired(now) && !isSoldOut()

    fun remainingQuota(): Int =
        if (maxRedemptions <= 0) Int.MAX_VALUE else (maxRedemptions - redemptionsCount).coerceAtLeast(0)

    fun claimedUnitNumbers(): List<Int> = claimedUnitsCsv
        .split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .distinct()

    fun hasUnitClaimed(unitNumber: Int): Boolean =
        unitNumber > 0 && unitNumber in claimedUnitNumbers()
}
