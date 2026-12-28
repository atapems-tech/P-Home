package com.example.ui.viewmodel

import com.example.data.model.RepairServiceCategory
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.BuildingRepository
import com.example.data.repository.ServiceOfferBookingResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * دستیار عملیات آگهی‌های تخفیف‌دار سرویس‌کاران در ViewModel
 */
class ServiceOfferOperationsHelper(
    private val repository: BuildingRepository,
    private val scope: CoroutineScope,
    private val onMessage: (String) -> Unit
) {
    fun publishOrUpdateOffer(
        buildingId: String,
        existing: ServiceOfferEntity?,
        technician: TechnicianEntity?,
        userId: String,
        title: String,
        description: String,
        serviceCategory: String,
        originalPrice: Long,
        discountedPrice: Long,
        discountPercent: Int,
        promoCode: String,
        termsNote: String,
        maxRedemptions: Int,
        validDays: Int,
        fallbackAuthorName: String = "سرویس‌کار"
    ) {
        if (title.isBlank()) {
            onMessage("عنوان خدمت تخفیف‌دار الزامی است.")
            return
        }
        if (technician == null) {
            onMessage("ابتدا پروفایل سرویس‌کار خود را ثبت یا انتخاب کنید.")
            return
        }
        if (discountedPrice <= 0L) {
            onMessage("مبلغ پس از تخفیف باید بیشتر از صفر باشد.")
            return
        }
        scope.launch {
            val now = System.currentTimeMillis()
            val expiresAt = if (validDays > 0) now + validDays * 86_400_000L else (existing?.expiresAt ?: 0L)
            val offer = ServiceOfferEntity(
                id = existing?.id ?: "offer-${UUID.randomUUID().toString().take(8)}",
                buildingId = buildingId,
                technicianId = technician.id,
                userId = userId.ifBlank { technician.userId.ifBlank { existing?.userId.orEmpty() } },
                technicianName = technician.fullName.ifBlank { fallbackAuthorName },
                technicianPhone = technician.phoneNumber,
                companyName = technician.companyName,
                title = title.trim(),
                description = description.trim(),
                serviceCategory = serviceCategory.ifBlank {
                    technician.specialtiesList().firstOrNull() ?: RepairServiceCategory.GENERAL
                },
                originalPrice = originalPrice.coerceAtLeast(discountedPrice),
                discountedPrice = discountedPrice,
                discountPercent = discountPercent.coerceIn(1, 90),
                promoCode = promoCode.trim().uppercase(),
                termsNote = termsNote.trim(),
                maxRedemptions = maxRedemptions.coerceIn(1, 500),
                redemptionsCount = existing?.redemptionsCount ?: 0,
                claimedUnitsCsv = existing?.claimedUnitsCsv.orEmpty(),
                expiresAt = expiresAt,
                isActive = existing?.isActive ?: true,
                isFeaturedByManager = existing?.isFeaturedByManager ?: false,
                createdTimestamp = existing?.createdTimestamp ?: now,
                updatedAt = now
            )
            val saved = repository.saveServiceOffer(offer)
            onMessage("آگهی تخفیف‌دار «${saved.title}» (${saved.discountPercent}٪ تخفیف) منتشر شد.")
        }
    }

    fun toggleOfferActive(offerId: String, isActive: Boolean) {
        scope.launch {
            repository.toggleServiceOfferActive(offerId, isActive)
            onMessage(if (isActive) "آگهی تخفیف‌دار مجدداً فعال شد." else "آگهی تخفیف‌دار موقتاً متوقف گردید.")
        }
    }

    fun toggleOfferFeatured(offerId: String, featured: Boolean) {
        scope.launch {
            repository.toggleServiceOfferFeatured(offerId, featured)
            onMessage(if (featured) "آگهی به‌عنوان پیشنهاد ویژه ساختمان سنجاق شد." else "سنجاق پیشنهاد ویژه برداشته شد.")
        }
    }

    fun deleteOffer(offerId: String, performedBy: String) {
        scope.launch {
            repository.deleteServiceOffer(offerId, performedBy)
            onMessage("آگهی تخفیف‌دار از تابلو حذف شد.")
        }
    }

    fun bookOffer(
        offerId: String,
        buildingId: String,
        targetUnit: UnitEntity?,
        requesterName: String,
        requesterRole: String,
        preferredTimeSlot: String,
        note: String,
        onBooked: () -> Unit = {}
    ) {
        scope.launch {
            when (val res = repository.bookServiceOffer(offerId, buildingId, targetUnit, requesterName, requesterRole, preferredTimeSlot, note)) {
                is ServiceOfferBookingResult.Success -> {
                    onBooked()
                    onMessage("سفارش ${res.order.orderCode} با ${res.updatedOffer.discountPercent}٪ تخفیف ثبت و برای ${res.updatedOffer.technicianName} ارسال شد.")
                }
                is ServiceOfferBookingResult.Failed -> {
                    onMessage(res.reason)
                }
            }
        }
    }
}
