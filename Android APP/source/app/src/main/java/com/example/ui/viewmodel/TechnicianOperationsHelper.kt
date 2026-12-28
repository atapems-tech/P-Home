package com.example.ui.viewmodel

import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairServiceCategory
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.repository.BuildingRepository
import com.example.util.RepairNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * دستیار عملیات شبکه تعمیرکاران، ثبت‌نام تخصصی و پذیرش سفارش اسنپ‌مانند
 */
class TechnicianOperationsHelper(
    private val repository: BuildingRepository,
    private val scope: CoroutineScope,
    private val onSelectTechnicianId: (String) -> Unit,
    private val onMessage: (String) -> Unit
) {
    fun registerOrUpdateTechnician(
        buildingId: String,
        existingId: String?,
        userId: String,
        fullName: String,
        phoneNumber: String,
        companyName: String,
        specialties: List<String>,
        isOnline: Boolean = true,
        onRegistered: (TechnicianEntity) -> Unit = {}
    ) {
        if (fullName.isBlank() || phoneNumber.isBlank()) {
            onMessage("نام تعمیرکار و شماره تماس الزامی است.")
            return
        }
        val cleanSpecialties = specialties.map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .ifEmpty { listOf(RepairServiceCategory.GENERAL) }

        scope.launch {
            val existing = existingId?.let { repository.getTechnicianById(it) }
            val now = System.currentTimeMillis()
            val tech = TechnicianEntity(
                id = existing?.id ?: "tech-${UUID.randomUUID().toString().take(8)}",
                buildingId = buildingId,
                userId = userId.ifBlank { existing?.userId.orEmpty() },
                fullName = fullName.trim(),
                phoneNumber = phoneNumber.trim(),
                companyName = companyName.trim(),
                specialtiesCsv = cleanSpecialties.joinToString(","),
                isOnline = isOnline,
                isVerified = existing?.isVerified ?: true,
                ratingAverage = existing?.ratingAverage ?: 5.0,
                completedJobsCount = existing?.completedJobsCount ?: 0,
                createdTimestamp = existing?.createdTimestamp ?: now,
                updatedTimestamp = now
            )
            val (saved, backfilled) = repository.registerOrUpdateTechnician(tech)
            repository.authPreferences.setLoggedInTechnicianId(saved.id)
            onSelectTechnicianId(saved.id)
            onRegistered(saved)
            val offersHint = if (backfilled.isNotEmpty()) {
                " (${backfilled.size} پیشنهاد تعمیر متناسب با تخصص شما ارسال شد)"
            } else {
                ""
            }
            onMessage("پروفایل سرویس‌کار «${saved.fullName}» در حیطه ${saved.specialtiesPersianLabel()} ثبت شد$offersHint.")
        }
    }

    fun toggleOnline(techId: String, isOnline: Boolean) {
        scope.launch {
            val backfilled = repository.toggleTechnicianOnline(techId, isOnline)
            if (isOnline) {
                val hint = if (backfilled.isNotEmpty()) {
                    " — ${backfilled.size} سفارش جدید مطابق تخصص شما یافت شد."
                } else {
                    " — آماده دریافت اعلان سفارش‌های جدید."
                }
                onMessage("وضعیت شما به آنلاین تغییر یافت$hint")
            } else {
                onMessage("وضعیت شما به آفلاین تغییر یافت و اعلان جدیدی ارسال نمی‌شود.")
            }
        }
    }

    fun acceptOffer(offer: TechnicianNotificationEntity, technicianId: String, etaSlot: String) {
        scope.launch {
            val claimed = repository.acceptRepairOffer(offer.id, technicianId, etaSlot)
            if (claimed) {
                onMessage("سفارش ${offer.orderCode} با موفقیت توسط شما پذیرفته شد! لطفاً در زمان مقرر مراجعه نمایید.")
            } else {
                onMessage("متأسفانه این سفارش پیش‌تر توسط تعمیرکار دیگری پذیرفته یا بسته شده است.")
            }
        }
    }

    fun declineOffer(offerId: String, technicianId: String) {
        scope.launch {
            repository.declineRepairOffer(offerId, technicianId)
            onMessage("پیشنهاد کار رد شد.")
        }
    }

    fun completeAssignedOrder(
        orderId: String,
        technicianId: String,
        finalCost: Long,
        partsSummary: String,
        note: String
    ) {
        scope.launch {
            repository.markOrderCompletedByTechnician(
                orderId = orderId,
                technicianId = technicianId,
                finalCost = finalCost,
                partsSummary = partsSummary,
                note = note
            )
            onMessage("عملیات تعمیر ثبت و جهت تسویه مالی به مدیر ارسال شد.")
        }
    }

    fun reBroadcastOrder(order: RepairOrderEntity) {
        scope.launch {
            val sent = repository.reBroadcastOpenOrder(order.id)
            if (sent.isNotEmpty()) {
                RepairNotificationHelper.showRepairOffersBatch(
                    repository.authPreferences.context,
                    order,
                    sent
                )
                onMessage("اعلان سفارش ${order.orderCode} برای ${sent.size} متخصص حیطه «${RepairServiceCategory.persianLabel(order.serviceCategory)}» ارسال شد.")
            } else {
                onMessage("در حال حاضر تعمیرکار آنلاین تاییدشده‌ای در حیطه «${RepairServiceCategory.persianLabel(order.serviceCategory)}» یافت نشد.")
            }
        }
    }

    fun verifyTechnician(techId: String, verified: Boolean) {
        scope.launch {
            repository.verifyTechnician(techId, verified)
            onMessage(if (verified) "تعمیرکار تأیید صلاحیت شد." else "فعالیت تعمیرکار موقتاً معلق شد.")
        }
    }

    fun sendTestNotification(order: RepairOrderEntity, tech: TechnicianEntity) {
        val posted = RepairNotificationHelper.showRepairOfferNotification(
            context = repository.authPreferences.context,
            order = order,
            technician = tech
        )
        onMessage(
            if (posted) "اعلان نمونه سفارش ${order.orderCode} در نوار اعلان گوشی نمایش داده شد."
            else "برای نمایش اعلان سیستمی، لطفاً مجوز ارسال نوتیفیکیشن را فعال کنید."
        )
    }
}
