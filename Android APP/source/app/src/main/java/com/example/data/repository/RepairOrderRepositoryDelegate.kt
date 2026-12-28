package com.example.data.repository

import android.content.Context
import com.example.data.dao.BuildingDao
import com.example.data.model.AuditLogEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.util.PersianDateUtil
import com.example.util.RepairNotificationHelper
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * دستیار مخزن سامانه سفارش‌دهی و دستور کار تعمیرات ساختمان
 */
class RepairOrderRepositoryDelegate(
    private val dao: BuildingDao,
    private val context: Context,
    private val technicianDelegate: TechnicianRepositoryDelegate,
    private val onOrderTerminal: suspend (orderId: String, orderCode: String, finalCost: Long, completedAt: Long) -> Unit = { _, _, _, _ -> },
    private val onOrderCancelled: suspend (orderId: String) -> Unit = {}
) {
    val allRepairOrders: Flow<List<RepairOrderEntity>> = dao.getAllRepairOrdersFlow()

    fun getRepairOrdersForUnit(unitId: String): Flow<List<RepairOrderEntity>> =
        dao.getRepairOrdersByUnitFlow(unitId)

    suspend fun getRepairOrderById(orderId: String): RepairOrderEntity? =
        dao.getRepairOrderById(orderId)

    suspend fun createRepairOrder(order: RepairOrderEntity): RepairOrderEntity {
        dao.insertRepairOrder(order)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = order.buildingId,
                actionType = "REPAIR_ORDER_CREATED",
                description = "ثبت سفارش تعمیر ${order.orderCode} («${order.title}») توسط ${order.requestedByName}",
                performedBy = order.requestedByName,
                details = "دسته: ${order.serviceCategory} | فوریت: ${order.urgency} | محدوده: ${order.scope}"
            )
        )
        val dispatched = technicianDelegate.dispatchSpecialtyNotificationsForOrder(order)
        if (dispatched.isNotEmpty()) {
            RepairNotificationHelper.showRepairOffersBatch(context, order, dispatched)
        }
        return order
    }

    suspend fun convertTicketToRepairOrder(
        ticket: MaintenanceTicketEntity,
        scope: String = RepairOrderScope.COMMON_AREA,
        preferredTimeSlot: String = "صبح (۹ تا ۱۳)",
        performedBy: String = "مدیر ساختمان"
    ): RepairOrderEntity {
        val existing = dao.getRepairOrderByTicketId(ticket.id)
        if (existing != null) return existing

        val now = System.currentTimeMillis()
        val order = RepairOrderEntity(
            buildingId = ticket.buildingId,
            orderCode = "ORD-${(1000..9999).random()}",
            linkedTicketId = ticket.id,
            unitId = ticket.unitId,
            unitNumber = ticket.unitNumber,
            requestedByName = ticket.residentName,
            requestedByRole = "RESIDENT",
            scope = scope,
            serviceCategory = RepairServiceCategory.fromTicketCategory(ticket.category),
            title = ticket.title,
            description = ticket.description,
            preferredTimeSlot = preferredTimeSlot,
            urgency = RepairUrgency.fromTicketPriority(ticket.priority),
            status = RepairOrderStatus.REQUESTED,
            createdTimestamp = now,
            updatedTimestamp = now
        )
        dao.insertRepairOrder(order)
        dao.updateTicketStatus(
            id = ticket.id,
            status = "InProgress",
            response = "سفارش تعمیر ${order.orderCode} برای این گزارش ثبت گردید.",
            resolvedDate = null
        )
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = ticket.buildingId,
                actionType = "REPAIR_ORDER_FROM_TICKET",
                description = "تبدیل تیکت واحد ${ticket.unitNumber} به سفارش تعمیر ${order.orderCode} («${order.title}»)",
                performedBy = performedBy,
                details = "تیکت: ${ticket.id} | سفارش: ${order.id}"
            )
        )
        val dispatched = technicianDelegate.dispatchSpecialtyNotificationsForOrder(order)
        if (dispatched.isNotEmpty()) {
            RepairNotificationHelper.showRepairOffersBatch(context, order, dispatched)
        }
        return order
    }

    suspend fun updateRepairOrderQuote(
        orderId: String,
        estimatedCost: Long,
        vendorCompany: String,
        managerNote: String
    ) {
        val existing = dao.getRepairOrderById(orderId) ?: return
        dao.insertRepairOrder(
            existing.copy(
                status = RepairOrderStatus.QUOTED,
                estimatedCost = estimatedCost.coerceAtLeast(0L),
                vendorCompany = vendorCompany.trim(),
                managerNote = managerNote.trim(),
                updatedTimestamp = System.currentTimeMillis()
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "REPAIR_ORDER_QUOTED",
                description = "اعلام برآورد هزینه $estimatedCost تومان برای سفارش ${existing.orderCode}",
                performedBy = "مدیر ساختمان",
                details = "پیمانکار: $vendorCompany"
            )
        )
    }

    suspend fun approveRepairOrderQuote(orderId: String, approvedBy: String = "ساکن/مدیر") {
        val existing = dao.getRepairOrderById(orderId) ?: return
        if (existing.status != RepairOrderStatus.QUOTED && existing.status != RepairOrderStatus.REQUESTED) return
        val updatedOrder = existing.copy(
            status = RepairOrderStatus.APPROVED,
            updatedTimestamp = System.currentTimeMillis()
        )
        dao.insertRepairOrder(updatedOrder)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "REPAIR_ORDER_APPROVED",
                description = "تأیید برآورد هزینه و اجرای سفارش تعمیر ${existing.orderCode}",
                performedBy = approvedBy,
                details = "مبلغ برآورد: ${existing.estimatedCost}"
            )
        )
        val dispatched = technicianDelegate.dispatchSpecialtyNotificationsForOrder(updatedOrder)
        if (dispatched.isNotEmpty()) {
            RepairNotificationHelper.showRepairOffersBatch(context, updatedOrder, dispatched)
        }
    }

    suspend fun dispatchRepairTechnician(
        orderId: String,
        technicianName: String,
        technicianPhone: String,
        vendorCompany: String,
        scheduledDate: String,
        managerNote: String,
        technicianId: String = ""
    ) {
        val existing = dao.getRepairOrderById(orderId) ?: return
        dao.insertRepairOrder(
            existing.copy(
                status = RepairOrderStatus.DISPATCHED,
                technicianId = technicianId.trim(),
                technicianName = technicianName.trim(),
                technicianPhone = technicianPhone.trim(),
                vendorCompany = vendorCompany.trim().ifBlank { existing.vendorCompany },
                scheduledDate = scheduledDate.trim(),
                managerNote = managerNote.trim().ifBlank { existing.managerNote },
                updatedTimestamp = System.currentTimeMillis()
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "REPAIR_ORDER_DISPATCHED",
                description = "اعزام تکنسین «$technicianName» برای سفارش ${existing.orderCode} در زمان «$scheduledDate»",
                performedBy = "مدیر ساختمان",
                details = "تلفن: $technicianPhone | شرکت: $vendorCompany"
            )
        )
    }

    suspend fun updateRepairOrderProgress(
        orderId: String,
        status: String,
        finalCost: Long,
        partsSummary: String,
        managerNote: String
    ) {
        val existing = dao.getRepairOrderById(orderId) ?: return
        val now = System.currentTimeMillis()
        val completedAt = if (status == RepairOrderStatus.COMPLETED) (existing.completedTimestamp ?: now) else existing.completedTimestamp
        dao.insertRepairOrder(
            existing.copy(
                status = status,
                finalCost = finalCost.coerceAtLeast(0L),
                partsSummary = partsSummary.trim(),
                managerNote = managerNote.trim(),
                updatedTimestamp = now,
                completedTimestamp = completedAt
            )
        )
        if (status == RepairOrderStatus.COMPLETED && !existing.linkedTicketId.isNullOrBlank()) {
            dao.updateTicketStatus(
                id = existing.linkedTicketId,
                status = "Resolved",
                response = "سفارش تعمیر ${existing.orderCode} تکمیل شد.",
                resolvedDate = PersianDateUtil.todayJalali()
            )
        }
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "REPAIR_ORDER_STATUS_UPDATED",
                description = "تغییر وضعیت سفارش ${existing.orderCode} به $status (هزینه نهایی: $finalCost تومان)",
                performedBy = "مدیر ساختمان",
                details = partsSummary
            )
        )
        if (status == RepairOrderStatus.COMPLETED || status == RepairOrderStatus.PAID) {
            onOrderTerminal(existing.id, existing.orderCode, finalCost.coerceAtLeast(0L), completedAt ?: now)
        }
    }

    suspend fun settleRepairOrderAsExpense(
        orderId: String,
        persianDate: String = PersianDateUtil.todayJalali()
    ): Boolean {
        val existing = dao.getRepairOrderById(orderId) ?: return false
        val effectiveCost = if (existing.finalCost > 0L) existing.finalCost else existing.estimatedCost
        if (effectiveCost <= 0L) return false

        val expense = ExpenseEntity(
            id = UUID.randomUUID().toString(),
            buildingId = existing.buildingId,
            title = "سفارش تعمیر ${existing.orderCode}: ${existing.title}",
            category = RepairServiceCategory.toExpenseCategory(existing.serviceCategory),
            amount = effectiveCost,
            date = persianDate,
            invoiceAttachment = existing.orderCode,
            recordedBy = "مدیر ساختمان",
            description = buildString {
                append(existing.description)
                if (existing.partsSummary.isNotBlank()) append(" | قطعات: ${existing.partsSummary}")
                if (existing.technicianName.isNotBlank()) append(" | تکنسین: ${existing.technicianName}")
            }.trim(),
            vendorName = existing.vendorCompany.ifBlank { existing.technicianName },
            receiptNumber = existing.orderCode,
            isPublicToResidents = existing.scope == RepairOrderScope.COMMON_AREA
        )
        val settled = dao.settleRepairOrderToExpenseTransaction(orderId, expense)
        if (settled) {
            onOrderTerminal(existing.id, existing.orderCode, effectiveCost, System.currentTimeMillis())
        }
        return settled
    }

    suspend fun submitRepairOrderFeedback(orderId: String, rating: Int, feedback: String) {
        val existing = dao.getRepairOrderById(orderId) ?: return
        val clampedRating = rating.coerceIn(1, 5)
        dao.insertRepairOrder(
            existing.copy(
                residentRating = clampedRating,
                residentFeedback = feedback.trim(),
                updatedTimestamp = System.currentTimeMillis()
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "REPAIR_ORDER_RATED",
                description = "ثبت امتیاز $clampedRating از ۵ برای سفارش تعمیر ${existing.orderCode}",
                performedBy = existing.requestedByName,
                details = feedback.trim()
            )
        )
    }

    suspend fun cancelOrder(orderId: String, reason: String = "", performedBy: String = "کاربر") {
        val existing = dao.getRepairOrderById(orderId) ?: return
        if (existing.status == RepairOrderStatus.PAID || existing.isPaidFromFund) return
        dao.insertRepairOrder(
            existing.copy(
                status = RepairOrderStatus.CANCELLED,
                managerNote = reason.trim().ifBlank { existing.managerNote },
                updatedTimestamp = System.currentTimeMillis()
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "REPAIR_ORDER_CANCELLED",
                description = "لغو سفارش تعمیر ${existing.orderCode}",
                performedBy = performedBy,
                details = reason
            )
        )
        onOrderCancelled(existing.id)
    }
}
