package com.example.ui.viewmodel

import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.UnitEntity
import com.example.data.repository.BuildingRepository
import com.example.util.PersianDateUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * دستیار عملیات سامانه سفارش‌دهی و دستور کار تعمیرات ساختمان
 */
class RepairOrderOperationsHelper(
    private val repository: BuildingRepository,
    private val scope: CoroutineScope,
    private val onMessage: (String) -> Unit
) {
    fun createRepairOrder(
        buildingId: String,
        role: UserRole,
        selectedUnit: UnitEntity?,
        allUnits: List<UnitEntity>,
        targetUnitId: String?,
        orderScope: String,
        serviceCategory: String,
        title: String,
        description: String,
        preferredTimeSlot: String,
        urgency: String,
        estimatedCost: Long = 0L
    ) {
        scope.launch {
            val resolvedUnit = when {
                !targetUnitId.isNullOrBlank() -> allUnits.find { it.id == targetUnitId }
                selectedUnit != null -> selectedUnit
                else -> allUnits.firstOrNull()
            }
            val now = System.currentTimeMillis()
            val requesterName = if (role == UserRole.MANAGER) {
                "مدیر ساختمان"
            } else {
                resolvedUnit?.residentName ?: "ساکن واحد"
            }
            val order = RepairOrderEntity(
                buildingId = buildingId,
                orderCode = "ORD-${(1000..9999).random()}",
                unitId = resolvedUnit?.id ?: "common-area",
                unitNumber = resolvedUnit?.unitNumber ?: 1,
                requestedByName = requesterName,
                requestedByRole = if (role == UserRole.MANAGER) "MANAGER" else "RESIDENT",
                scope = orderScope,
                serviceCategory = serviceCategory,
                title = title.trim(),
                description = description.trim(),
                preferredTimeSlot = preferredTimeSlot,
                urgency = urgency,
                status = RepairOrderStatus.REQUESTED,
                estimatedCost = estimatedCost.coerceAtLeast(0L),
                createdTimestamp = now,
                updatedTimestamp = now
            )
            repository.createRepairOrder(order)
            onMessage("سفارش ${order.orderCode} («${order.title}») ثبت شد و اعلان هوشمند برای متخصصین حیطه ارسال گردید.")
        }
    }

    fun convertTicketToOrder(
        ticket: MaintenanceTicketEntity,
        orderScope: String = RepairOrderScope.COMMON_AREA,
        preferredTimeSlot: String = "صبح (۹ تا ۱۳)"
    ) {
        scope.launch {
            val order = repository.convertTicketToRepairOrder(
                ticket = ticket,
                scope = orderScope,
                preferredTimeSlot = preferredTimeSlot
            )
            onMessage("تیکت به سفارش ${order.orderCode} تبدیل و به تعمیرکاران متخصص حیطه اطلاع‌رسانی شد.")
        }
    }

    fun submitQuote(
        orderId: String,
        estimatedCost: Long,
        vendorCompany: String,
        managerNote: String
    ) {
        scope.launch {
            repository.updateRepairOrderQuote(orderId, estimatedCost, vendorCompany, managerNote)
            onMessage("برآورد هزینه برای سفارش ثبت و جهت تأیید ارسال شد.")
        }
    }

    fun approveQuote(orderId: String, approvedBy: String) {
        scope.launch {
            repository.approveRepairOrderQuote(orderId, approvedBy)
            onMessage("سفارش تعمیر تأیید شد و اعلان آماده اعزام به متخصصین آنلاین ارسال گردید.")
        }
    }

    fun dispatchTechnician(
        orderId: String,
        technicianName: String,
        technicianPhone: String,
        vendorCompany: String,
        scheduledDate: String,
        managerNote: String,
        technicianId: String = ""
    ) {
        scope.launch {
            repository.dispatchRepairTechnician(
                orderId = orderId,
                technicianName = technicianName,
                technicianPhone = technicianPhone,
                vendorCompany = vendorCompany,
                scheduledDate = scheduledDate,
                managerNote = managerNote,
                technicianId = technicianId
            )
            onMessage("تکنسین «$technicianName» برای زمان «$scheduledDate» اعزام شد.")
        }
    }

    fun updateProgress(
        orderId: String,
        status: String,
        finalCost: Long,
        partsSummary: String,
        managerNote: String
    ) {
        scope.launch {
            repository.updateRepairOrderProgress(orderId, status, finalCost, partsSummary, managerNote)
            onMessage("وضعیت سفارش به «${RepairOrderStatus.persianLabel(status)}» تغییر یافت.")
        }
    }

    fun settleToExpense(orderId: String, persianDate: String = PersianDateUtil.todayJalali()) {
        scope.launch {
            val safeDate = PersianDateUtil.parseJalaliDate(persianDate)
                ?.let { PersianDateUtil.formatJalaliDate(it) }
                ?: PersianDateUtil.todayJalali()
            val settled = repository.settleRepairOrderAsExpense(orderId, safeDate)
            onMessage(
                if (settled) {
                    "سفارش تعمیر در تاریخ ${PersianDateUtil.toPersianDigits(safeDate)} تسویه و سند هزینه آن در امور مالی صندوق ثبت شد."
                } else {
                    "برای تسویه، ابتدا مبلغ برآورد یا هزینه نهایی معتبر ثبت کنید (یا قبلاً تسویه شده است)."
                }
            )
        }
    }

    fun settleTechnicianOrders(
        orderIds: List<String>,
        technicianName: String,
        persianDate: String = PersianDateUtil.todayJalali()
    ) {
        if (orderIds.isEmpty()) {
            onMessage("سفارش در انتظار تسویه‌ای برای $technicianName وجود ندارد.")
            return
        }
        scope.launch {
            val safeDate = PersianDateUtil.parseJalaliDate(persianDate)
                ?.let { PersianDateUtil.formatJalaliDate(it) }
                ?: PersianDateUtil.todayJalali()
            var settledCount = 0
            orderIds.distinct().forEach { orderId ->
                if (repository.settleRepairOrderAsExpense(orderId, safeDate)) {
                    settledCount++
                }
            }
            onMessage(
                if (settledCount > 0) {
                    "${PersianDateUtil.formatInt(settledCount)} سفارش برای «$technicianName» در تاریخ ${PersianDateUtil.toPersianDigits(safeDate)} تسویه و در دفتر هزینه‌های صندوق ثبت شد."
                } else {
                    "هیچ سفارش جدیدی برای تسویه «$technicianName» ثبت نشد (مبلغ نامعتبر یا قبلاً تسویه شده)."
                }
            )
        }
    }

    fun submitFeedback(orderId: String, rating: Int, feedback: String) {
        scope.launch {
            repository.submitRepairOrderFeedback(orderId, rating, feedback)
            onMessage("امتیاز و نظر شما برای این سفارش تعمیر ثبت شد.")
        }
    }

    fun cancelOrder(orderId: String, reason: String, performedBy: String) {
        scope.launch {
            repository.cancelRepairOrder(orderId, reason, performedBy)
            onMessage("سفارش تعمیر لغو شد.")
        }
    }
}
