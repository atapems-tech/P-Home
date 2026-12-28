package com.example.data.repository

import com.example.data.dao.BuildingDao
import com.example.data.model.AuditLogEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.model.TechnicianOfferStatus
import com.example.data.model.UnitEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

sealed interface ServiceOfferBookingResult {
    data class Success(val order: RepairOrderEntity, val updatedOffer: ServiceOfferEntity) : ServiceOfferBookingResult
    data class Failed(val reason: String) : ServiceOfferBookingResult
}

/**
 * دستیار مخزن تابلو اعلانات خدمات تخفیف‌دار سرویس‌کاران و تبدیل مستقیم به سفارش تعمیر
 */
class ServiceOfferDelegate(
    private val dao: BuildingDao,
    private val onOfferChanged: suspend (ServiceOfferEntity) -> Unit = {}
) {
    val allServiceOffers: Flow<List<ServiceOfferEntity>> = dao.getAllServiceOffersFlow()

    suspend fun saveServiceOffer(offer: ServiceOfferEntity): ServiceOfferEntity {
        val now = System.currentTimeMillis()
        val orig = offer.originalPrice.coerceAtLeast(0L)
        val disc = offer.discountedPrice.coerceAtLeast(0L).let { d ->
            if (orig in 1..<d) orig else d
        }
        val computedPct = if (orig > 0L && disc in 0L until orig) {
            (((orig - disc).toDouble() / orig.toDouble()) * 100.0).toInt().coerceIn(1, 90)
        } else {
            offer.discountPercent.coerceIn(1, 90)
        }
        val normalized = offer.copy(
            title = offer.title.trim(),
            description = offer.description.trim(),
            technicianName = offer.technicianName.trim(),
            technicianPhone = offer.technicianPhone.trim(),
            companyName = offer.companyName.trim(),
            promoCode = offer.promoCode.trim().uppercase(),
            termsNote = offer.termsNote.trim(),
            originalPrice = orig,
            discountedPrice = disc,
            discountPercent = computedPct,
            maxRedemptions = offer.maxRedemptions.coerceIn(1, 500),
            updatedAt = now,
            syncStatus = "PENDING_SYNC"
        )
        dao.insertServiceOffer(normalized)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = normalized.buildingId,
                actionType = "SERVICE_OFFER_SAVED",
                description = "آگهی تخفیف‌دار «${normalized.title}» (${normalized.discountPercent}٪ تخفیف) توسط ${normalized.technicianName} در تابلو اعلانات ثبت شد.",
                performedBy = normalized.technicianName,
                details = "رشته: ${RepairServiceCategory.persianLabel(normalized.serviceCategory)} | مبلغ با تخفیف: ${normalized.discountedPrice} تومان"
            )
        )
        onOfferChanged(normalized)
        return normalized
    }

    suspend fun toggleServiceOfferActive(offerId: String, isActive: Boolean) {
        val existing = dao.getServiceOfferById(offerId) ?: return
        val updated = existing.copy(isActive = isActive, updatedAt = System.currentTimeMillis(), syncStatus = "PENDING_SYNC")
        dao.insertServiceOffer(updated)
        onOfferChanged(updated)
    }

    suspend fun toggleServiceOfferFeatured(offerId: String, featured: Boolean) {
        val existing = dao.getServiceOfferById(offerId) ?: return
        val updated = existing.copy(isFeaturedByManager = featured, updatedAt = System.currentTimeMillis(), syncStatus = "PENDING_SYNC")
        dao.insertServiceOffer(updated)
        onOfferChanged(updated)
    }

    suspend fun deleteServiceOffer(offerId: String, performedBy: String) {
        val existing = dao.getServiceOfferById(offerId) ?: return
        dao.deleteServiceOffer(offerId)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "SERVICE_OFFER_DELETED",
                description = "آگهی تخفیف‌دار «${existing.title}» از تابلو سرویس‌کاران حذف شد.",
                performedBy = performedBy
            )
        )
    }

    suspend fun bookServiceOffer(
        offerId: String,
        buildingId: String,
        targetUnit: UnitEntity?,
        requesterName: String,
        requesterRole: String,
        preferredTimeSlot: String,
        note: String = ""
    ): ServiceOfferBookingResult {
        val now = System.currentTimeMillis()
        val offer = dao.getServiceOfferById(offerId)
            ?: return ServiceOfferBookingResult.Failed("این آگهی تخفیف‌دار یافت نشد یا حذف شده است.")
        if (!offer.isActive) {
            return ServiceOfferBookingResult.Failed("این پیشنهاد تخفیف‌دار در حال حاضر متوقف شده است.")
        }
        if (offer.isExpired(now)) {
            return ServiceOfferBookingResult.Failed("مهلت استفاده از این آگهی تخفیف‌دار به پایان رسیده است.")
        }
        if (offer.isSoldOut()) {
            return ServiceOfferBookingResult.Failed("ظرفیت رزرو این آگهی تخفیف‌دار تکمیل شده است.")
        }
        val unitNumber = targetUnit?.unitNumber ?: 1
        val scope = if (requesterRole == "MANAGER" && targetUnit == null) {
            RepairOrderScope.COMMON_AREA
        } else {
            RepairOrderScope.PRIVATE_UNIT
        }
        if (scope == RepairOrderScope.PRIVATE_UNIT && offer.hasUnitClaimed(unitNumber)) {
            return ServiceOfferBookingResult.Failed("واحد $unitNumber قبلاً از این کد تخفیف استفاده کرده است.")
        }

        val resolvedBuildingId = buildingId.ifBlank { offer.buildingId }
        val promoSuffix = if (offer.promoCode.isNotBlank()) " • کد تخفیف: ${offer.promoCode}" else ""
        val extraNote = if (note.isNotBlank()) " | توضیح متقاضی: ${note.trim()}" else ""
        val order = RepairOrderEntity(
            id = UUID.randomUUID().toString(),
            buildingId = resolvedBuildingId,
            orderCode = "OFF-${(1000..9999).random()}",
            unitId = targetUnit?.id ?: "common-area",
            unitNumber = unitNumber,
            requestedByName = requesterName.ifBlank { targetUnit?.residentName ?: "متقاضی" },
            requestedByRole = if (requesterRole == "MANAGER") "MANAGER" else "RESIDENT",
            scope = scope,
            serviceCategory = offer.serviceCategory,
            title = "${offer.title} (${offer.discountPercent}٪ تخفیف)",
            description = buildString {
                append(offer.description.ifBlank { offer.title })
                if (offer.termsNote.isNotBlank()) append("\nشرایط: ${offer.termsNote}")
                append("\nمبلغ پایه: ${offer.originalPrice} تومان -> با تخفیف: ${offer.discountedPrice} تومان")
            },
            preferredTimeSlot = preferredTimeSlot.ifBlank { "صبح (۹ تا ۱۳)" },
            urgency = RepairUrgency.NORMAL,
            status = RepairOrderStatus.QUOTED,
            technicianId = offer.technicianId,
            technicianName = offer.technicianName,
            technicianPhone = offer.technicianPhone,
            vendorCompany = offer.companyName,
            estimatedCost = offer.discountedPrice,
            managerNote = "رزرو از تابلو تخفیف سرویس‌کاران (${offer.discountPercent}٪ تخفیف$promoSuffix)$extraNote",
            createdTimestamp = now,
            updatedTimestamp = now,
            updatedAt = now,
            syncStatus = "PENDING_SYNC"
        )
        dao.insertRepairOrder(order)

        if (offer.technicianId.isNotBlank()) {
            dao.insertTechnicianNotification(
                TechnicianNotificationEntity(
                    id = UUID.randomUUID().toString(),
                    buildingId = resolvedBuildingId,
                    technicianId = offer.technicianId,
                    orderId = order.id,
                    orderCode = order.orderCode,
                    orderTitle = order.title,
                    serviceCategory = offer.serviceCategory,
                    urgency = RepairUrgency.NORMAL,
                    scope = scope,
                    unitNumber = unitNumber,
                    estimatedCost = offer.discountedPrice,
                    preferredTimeSlot = order.preferredTimeSlot,
                    status = TechnicianOfferStatus.PENDING,
                    isRead = false,
                    createdTimestamp = now,
                    updatedAt = now,
                    syncStatus = "PENDING_SYNC"
                )
            )
        }

        val updatedUnitsCsv = (offer.claimedUnitNumbers() + unitNumber).distinct().joinToString(",")
        val updatedOffer = offer.copy(
            redemptionsCount = offer.redemptionsCount + 1,
            claimedUnitsCsv = updatedUnitsCsv,
            updatedAt = now,
            syncStatus = "PENDING_SYNC"
        )
        dao.insertServiceOffer(updatedOffer)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = resolvedBuildingId,
                actionType = "SERVICE_OFFER_BOOKED",
                description = "ثبت سفارش ${order.orderCode} از آگهی تخفیف‌دار «${offer.title}» (${offer.discountPercent}٪ تخفیف) برای واحد $unitNumber",
                performedBy = order.requestedByName,
                details = "سرویس‌کار: ${offer.technicianName} | هزینه با تخفیف: ${offer.discountedPrice} تومان"
            )
        )
        onOfferChanged(updatedOffer)
        return ServiceOfferBookingResult.Success(order, updatedOffer)
    }
}
