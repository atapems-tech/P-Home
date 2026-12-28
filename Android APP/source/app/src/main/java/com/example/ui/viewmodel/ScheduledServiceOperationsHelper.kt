package com.example.ui.viewmodel

import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.BuildingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * دستیار عملیات سرویس‌های دوره‌ای ساختمان و هم‌رأیی ساکنان در تیکت‌های مشاعات
 */
class ScheduledServiceOperationsHelper(
    private val repository: BuildingRepository,
    private val scope: CoroutineScope,
    private val onMessage: (String) -> Unit
) {
    fun saveScheduledService(
        buildingId: String,
        existing: ScheduledServiceEntity?,
        title: String,
        serviceCategory: String,
        intervalDays: Int,
        vendorName: String,
        vendorPhone: String,
        estimatedBudget: Long,
        notes: String,
        dueImmediately: Boolean
    ) {
        if (buildingId.isBlank() || title.isBlank()) return
        scope.launch {
            val now = System.currentTimeMillis()
            val safeDays = intervalDays.coerceIn(1, 730)
            val nextDue = existing?.nextDueTimestamp ?: if (dueImmediately) {
                now
            } else {
                now + safeDays * 86_400_000L
            }
            val entity = (existing ?: ScheduledServiceEntity(
                id = UUID.randomUUID().toString(),
                buildingId = buildingId,
                title = title.trim(),
                nextDueTimestamp = nextDue
            )).copy(
                buildingId = buildingId,
                title = title.trim(),
                serviceCategory = serviceCategory,
                intervalDays = safeDays,
                vendorName = vendorName.trim(),
                vendorPhone = vendorPhone.trim(),
                estimatedBudget = estimatedBudget.coerceAtLeast(0L),
                notes = notes.trim(),
                nextDueTimestamp = nextDue
            )
            repository.saveScheduledService(entity)
            onMessage("برنامه سرویس دوره‌ای «${entity.title}» ذخیره شد.")
        }
    }

    fun addPresetServices(buildingId: String, presetKeys: Set<String>, dueImmediately: Boolean = false) {
        if (buildingId.isBlank() || presetKeys.isEmpty()) return
        scope.launch {
            val added = repository.addPresetScheduledServices(buildingId, presetKeys, dueImmediately)
            onMessage(
                if (added > 0) "$added سرویس دوره‌ای استاندارد به تقویم نگهداری ساختمان اضافه شد."
                else "سرویس‌های انتخاب‌شده از قبل در تقویم وجود دارند."
            )
        }
    }

    fun deleteScheduledService(service: ScheduledServiceEntity) {
        scope.launch {
            repository.deleteScheduledService(service.id)
            onMessage("سرویس دوره‌ای «${service.title}» حذف شد.")
        }
    }

    fun triggerScheduledServiceOrder(service: ScheduledServiceEntity) {
        scope.launch {
            val order = repository.triggerScheduledServiceOrder(service.id)
            if (order != null) {
                onMessage("دستور کار ${order.orderCode} برای «${service.title}» صادر و به متخصصین ارسال شد.")
            } else {
                onMessage("امکان صدور دستور کار برای این سرویس وجود ندارد.")
            }
        }
    }

    fun triggerAllOverdueScheduledServices(dueSoonAsWell: Boolean = false) {
        scope.launch {
            val created = repository.triggerAllOverdueScheduledServices(dueSoonAsWell = dueSoonAsWell)
            if (created.isNotEmpty()) {
                onMessage("${created.size} دستور کار برای سرویس‌های معوق صادر و به متخصصین ارسال شد.")
            } else {
                onMessage("سرویس موعدگذشته بدون سفارش فعال وجود ندارد.")
            }
        }
    }

    fun endorseTicket(ticketId: String, unit: UnitEntity?) {
        val targetUnit = unit ?: return
        scope.launch {
            val endorsed = repository.endorseTicket(ticketId, targetUnit.unitNumber, targetUnit.residentName)
            onMessage(
                if (endorsed) "تأیید و همراهی واحد ${targetUnit.unitNumber} ثبت شد و اولویت پیگیری افزایش یافت."
                else "شما قبلاً با این گزارش خرابی همراهی کرده‌اید یا گزارش بسته شده است."
            )
        }
    }
}
