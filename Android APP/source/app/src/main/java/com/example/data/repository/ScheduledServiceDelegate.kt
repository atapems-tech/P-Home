package com.example.data.repository

import com.example.data.dao.BuildingDao
import com.example.data.model.AuditLogEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.ScheduledServiceEntity
import com.example.util.ScheduledServiceStatus
import com.example.util.TicketingIntelligenceEngine
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * دستیار مخزن سرویس‌های دوره‌ای (نگهداری پیشگیرانه) و هم‌رأیی همسایگان روی تیکت‌های مشاعات
 */
class ScheduledServiceDelegate(
    private val dao: BuildingDao,
    private val repairOrderDelegate: RepairOrderRepositoryDelegate
) {
    val allScheduledServices: Flow<List<ScheduledServiceEntity>> = dao.getAllScheduledServicesFlow()

    suspend fun saveScheduledService(service: ScheduledServiceEntity): ScheduledServiceEntity {
        val now = System.currentTimeMillis()
        val sanitized = service.copy(
            title = service.title.trim(),
            intervalDays = service.intervalDays.coerceIn(1, 730),
            estimatedBudget = service.estimatedBudget.coerceAtLeast(0L),
            vendorName = service.vendorName.trim(),
            vendorPhone = service.vendorPhone.trim(),
            notes = service.notes.trim(),
            updatedAt = now,
            syncStatus = "PENDING_SYNC"
        )
        dao.insertScheduledService(sanitized)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = sanitized.buildingId,
                actionType = "SCHEDULED_SERVICE_SAVED",
                description = "برنامه سرویس دوره‌ای «${sanitized.title}» هر ${sanitized.intervalDays} روز ثبت/به‌روزرسانی شد.",
                performedBy = "مدیر ساختمان",
                details = "دسته: ${RepairServiceCategory.persianLabel(sanitized.serviceCategory)} | بودجه: ${sanitized.estimatedBudget}"
            )
        )
        return sanitized
    }

    suspend fun addPresetScheduledServices(
        buildingId: String,
        presetKeys: Set<String>,
        dueImmediately: Boolean = false
    ): Int {
        if (buildingId.isBlank() || presetKeys.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val existingTitles = dao.getAllScheduledServices().map { it.title.trim() }.toSet()
        val toInsert = TicketingIntelligenceEngine.PRESET_TEMPLATES
            .filter { it.key in presetKeys && it.title.trim() !in existingTitles }
            .map { preset ->
                val dueOffset = if (dueImmediately) 0L else preset.intervalDays * TicketingIntelligenceEngine.ONE_DAY_MILLIS
                ScheduledServiceEntity(
                    id = UUID.randomUUID().toString(),
                    buildingId = buildingId,
                    title = preset.title,
                    serviceCategory = preset.serviceCategory,
                    intervalDays = preset.intervalDays,
                    lastCompletedTimestamp = 0L,
                    nextDueTimestamp = now + dueOffset,
                    estimatedBudget = preset.estimatedBudget,
                    notes = preset.notes,
                    isActive = true,
                    updatedAt = now,
                    syncStatus = "PENDING_SYNC"
                )
            }
        if (toInsert.isNotEmpty()) {
            dao.insertScheduledServices(toInsert)
            dao.insertAuditLog(
                AuditLogEntity(
                    buildingId = buildingId,
                    actionType = "SCHEDULED_PRESETS_ADDED",
                    description = "افزودن ${toInsert.size} سرویس دوره‌ای استاندارد آپارتمان به تقویم نگهداری ساختمان.",
                    performedBy = "مدیر ساختمان",
                    details = toInsert.joinToString("، ") { it.title }
                )
            )
        }
        return toInsert.size
    }

    suspend fun deleteScheduledService(serviceId: String) {
        val existing = dao.getScheduledServiceById(serviceId) ?: return
        dao.deleteScheduledServiceById(serviceId)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "SCHEDULED_SERVICE_DELETED",
                description = "حذف برنامه سرویس دوره‌ای «${existing.title}»",
                performedBy = "مدیر ساختمان"
            )
        )
    }

    suspend fun triggerScheduledServiceOrder(
        serviceId: String,
        performedBy: String = "مدیر ساختمان"
    ): RepairOrderEntity? {
        val service = dao.getScheduledServiceById(serviceId) ?: return null
        if (!service.activeOrderId.isNullOrBlank()) {
            val active = dao.getRepairOrderById(service.activeOrderId)
            if (active != null && active.status !in setOf(
                    RepairOrderStatus.COMPLETED,
                    RepairOrderStatus.PAID,
                    RepairOrderStatus.CANCELLED
                )
            ) {
                return active
            }
        }

        val now = System.currentTimeMillis()
        val evalStatus = TicketingIntelligenceEngine.evaluateScheduledServiceStatus(service, now)
        val urgency = if (evalStatus == ScheduledServiceStatus.OVERDUE) RepairUrgency.HIGH else RepairUrgency.NORMAL
        val order = RepairOrderEntity(
            buildingId = service.buildingId,
            orderCode = "PM-${(1000..9999).random()}",
            unitId = "common-area",
            unitNumber = 1,
            requestedByName = performedBy,
            requestedByRole = "MANAGER",
            scope = RepairOrderScope.COMMON_AREA,
            serviceCategory = service.serviceCategory,
            title = "سرویس دوره‌ای: ${service.title}",
            description = buildString {
                append("اجرای دوره ${service.intervalDays} روزه نگهداری پیشگیرانه.")
                if (service.notes.isNotBlank()) append("\nشرح چک‌لیست: ${service.notes}")
            },
            preferredTimeSlot = "صبح (۹ تا ۱۳)",
            urgency = urgency,
            status = RepairOrderStatus.REQUESTED,
            vendorCompany = service.vendorName,
            estimatedCost = service.estimatedBudget,
            createdTimestamp = now,
            updatedTimestamp = now,
            updatedAt = now
        )
        val created = repairOrderDelegate.createRepairOrder(order)
        dao.insertScheduledService(
            service.copy(
                activeOrderId = created.id,
                updatedAt = now,
                syncStatus = "PENDING_SYNC"
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = service.buildingId,
                actionType = "SCHEDULED_ORDER_TRIGGERED",
                description = "صدور دستور کار سرویس دوره‌ای «${service.title}» با کد ${created.orderCode}",
                performedBy = performedBy,
                details = "سفارش: ${created.id}"
            )
        )
        return created
    }

    suspend fun triggerAllOverdueScheduledServices(
        performedBy: String = "مدیر ساختمان",
        dueSoonAsWell: Boolean = false
    ): List<RepairOrderEntity> {
        val now = System.currentTimeMillis()
        val terminalStatuses = setOf(
            RepairOrderStatus.COMPLETED,
            RepairOrderStatus.PAID,
            RepairOrderStatus.CANCELLED
        )
        val candidates = dao.getAllScheduledServices().filter { service ->
            if (!service.isActive) return@filter false
            val hasOpenOrder = if (!service.activeOrderId.isNullOrBlank()) {
                val active = dao.getRepairOrderById(service.activeOrderId)
                active != null && active.status !in terminalStatuses
            } else {
                false
            }
            if (hasOpenOrder) return@filter false
            val status = TicketingIntelligenceEngine.evaluateScheduledServiceStatus(service, now)
            status == ScheduledServiceStatus.OVERDUE || (dueSoonAsWell && status == ScheduledServiceStatus.DUE_SOON)
        }
        val createdOrders = mutableListOf<RepairOrderEntity>()
        candidates.forEach { service ->
            val created = triggerScheduledServiceOrder(service.id, performedBy)
            if (created != null) {
                createdOrders.add(created)
            }
        }
        if (createdOrders.isNotEmpty()) {
            dao.insertAuditLog(
                AuditLogEntity(
                    buildingId = createdOrders.first().buildingId,
                    actionType = "SCHEDULED_OVERDUE_BATCH_TRIGGERED",
                    description = "صدور خودکار ${createdOrders.size} دستور کار برای سرویس‌های دوره‌ای معوق.",
                    performedBy = performedBy,
                    details = createdOrders.joinToString("، ") { it.orderCode }
                )
            )
        }
        return createdOrders
    }

    suspend fun onLinkedOrderCompleted(
        orderId: String,
        orderCode: String,
        finalCost: Long,
        completedAt: Long = System.currentTimeMillis()
    ) {
        val service = dao.getScheduledServiceByActiveOrderId(orderId) ?: return
        val intervalMillis = service.intervalDays.coerceAtLeast(1) * TicketingIntelligenceEngine.ONE_DAY_MILLIS
        val nextDue = completedAt + intervalMillis
        dao.insertScheduledService(
            service.copy(
                lastCompletedTimestamp = completedAt,
                nextDueTimestamp = nextDue,
                activeOrderId = null,
                lastCompletedOrderCode = orderCode,
                estimatedBudget = if (finalCost > 0L) finalCost else service.estimatedBudget,
                updatedAt = completedAt,
                syncStatus = "PENDING_SYNC"
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = service.buildingId,
                actionType = "SCHEDULED_SERVICE_COMPLETED",
                description = "تکمیل سرویس دوره‌ای «${service.title}» (${orderCode}) و تنظیم خودکار موعد بعدی برای ${service.intervalDays} روز آینده",
                performedBy = "سامانه نگهداری پیشگیرانه"
            )
        )
    }

    suspend fun onLinkedOrderCancelled(orderId: String) {
        val service = dao.getScheduledServiceByActiveOrderId(orderId) ?: return
        dao.insertScheduledService(
            service.copy(
                activeOrderId = null,
                updatedAt = System.currentTimeMillis(),
                syncStatus = "PENDING_SYNC"
            )
        )
    }

    suspend fun endorseTicket(
        ticketId: String,
        unitNumber: Int,
        residentName: String
    ): Boolean {
        val existing = dao.getTicketById(ticketId) ?: return false
        val statusUpper = existing.status.trim().uppercase()
        if (statusUpper !in setOf("SUBMITTED", "INPROGRESS", "IN_PROGRESS", "REGISTERED")) {
            return false
        }
        if (existing.hasUnitEndorsed(unitNumber)) {
            return false
        }
        val supporters = (existing.supporterUnitNumbers() + unitNumber).distinct().sorted()
        val now = System.currentTimeMillis()
        dao.insertTicket(
            existing.copy(
                supporterUnitsCsv = supporters.joinToString(","),
                supporterCount = supporters.size,
                updatedAt = now,
                syncStatus = "PENDING_SYNC"
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "TICKET_ENDORSED",
                description = "تأیید و همراهی واحد $unitNumber ($residentName) با گزارش خرابی «${existing.title}» (مجموع ${supporters.size} واحد)",
                performedBy = "واحد $unitNumber",
                details = "واحدهای هم‌رأی: ${supporters.joinToString("، ")}"
            )
        )
        return true
    }
}
