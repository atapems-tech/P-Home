package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * سفارش رسمی تعمیر و خدمات نگهداری ساختمان (سامانه اوردرینگ تعمیرات)
 * چرخه عمر کامل: REQUESTED -> QUOTED -> APPROVED -> DISPATCHED -> IN_PROGRESS -> COMPLETED -> PAID (یا CANCELLED)
 */
@Entity(
    tableName = "repair_orders",
    indices = [Index(value = ["technicianId"])]
)
data class RepairOrderEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val orderCode: String = "ORD-${(1000..9999).random()}",
    val linkedTicketId: String? = null,
    val unitId: String,
    val unitNumber: Int,
    val requestedByName: String,
    val requestedByRole: String = "RESIDENT", // MANAGER, RESIDENT
    val scope: String = RepairOrderScope.COMMON_AREA, // COMMON_AREA, PRIVATE_UNIT
    val serviceCategory: String = RepairServiceCategory.GENERAL, // ELEVATOR, PLUMBING, ELECTRICAL, HVAC, PARKING_GATE, GENERAL
    val title: String,
    val description: String = "",
    val preferredTimeSlot: String = "صبح (۹ تا ۱۳)",
    val urgency: String = RepairUrgency.NORMAL, // NORMAL, HIGH, EMERGENCY
    val status: String = RepairOrderStatus.REQUESTED,
    val technicianId: String = "",
    val technicianName: String = "",
    val technicianPhone: String = "",
    val vendorCompany: String = "",
    val scheduledDate: String = "",
    val estimatedCost: Long = 0L,
    val finalCost: Long = 0L,
    val partsSummary: String = "",
    val managerNote: String = "",
    val residentRating: Int = 0, // 0 = ثبت نشده، 1 تا 5
    val residentFeedback: String = "",
    val expenseId: String? = null,
    val isPaidFromFund: Boolean = false,
    val createdTimestamp: Long = System.currentTimeMillis(),
    val updatedTimestamp: Long = System.currentTimeMillis(),
    val completedTimestamp: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)

object RepairOrderStatus {
    const val REQUESTED = "REQUESTED"
    const val QUOTED = "QUOTED"
    const val APPROVED = "APPROVED"
    const val DISPATCHED = "DISPATCHED"
    const val IN_PROGRESS = "IN_PROGRESS"
    const val COMPLETED = "COMPLETED"
    const val PAID = "PAID"
    const val CANCELLED = "CANCELLED"

    val ALL = listOf(
        REQUESTED, QUOTED, APPROVED, DISPATCHED, IN_PROGRESS, COMPLETED, PAID, CANCELLED
    )

    fun persianLabel(status: String): String = when (status.uppercase()) {
        REQUESTED -> "ثبت سفارش"
        QUOTED -> "اعلام برآورد هزینه"
        APPROVED -> "تأیید شده"
        DISPATCHED -> "اعزام تکنسین"
        IN_PROGRESS -> "در حال تعمیر"
        COMPLETED -> "تکمیل شده"
        PAID -> "تسویه در صندوق"
        CANCELLED -> "لغو شده"
        else -> status
    }

    fun stepIndex(status: String): Int = when (status.uppercase()) {
        REQUESTED -> 0
        QUOTED -> 1
        APPROVED -> 2
        DISPATCHED, IN_PROGRESS -> 3
        COMPLETED, PAID -> 4
        else -> -1
    }
}

object RepairOrderScope {
    const val COMMON_AREA = "COMMON_AREA"
    const val PRIVATE_UNIT = "PRIVATE_UNIT"

    fun persianLabel(scope: String): String = when (scope.uppercase()) {
        PRIVATE_UNIT -> "اختصاصی واحد"
        else -> "مشاعات ساختمان"
    }
}

object RepairServiceCategory {
    // ۶ دسته فنی و تأسیسات قبلی ساختمان (حفظ کامل سازگاری با داده‌های پیشین)
    const val ELEVATOR = "ELEVATOR"
    const val PLUMBING = "PLUMBING"
    const val ELECTRICAL = "ELECTRICAL"
    const val HVAC = "HVAC"
    const val PARKING_GATE = "PARKING_GATE"
    const val GENERAL = "GENERAL"

    // ۸ دسته جدید الهام‌گرفته از سوپراپ آچاره
    const val CLEANING = "CLEANING"
    const val APPLIANCES = "APPLIANCES"
    const val RENOVATION = "RENOVATION"
    const val MOVING = "MOVING"
    const val AUTO_CARE = "AUTO_CARE"
    const val HEALTH_BEAUTY = "HEALTH_BEAUTY"
    const val PET_CARE = "PET_CARE"
    const val TAILORING_EDU = "TAILORING_EDU"

    val OPTIONS = listOf(
        ELEVATOR to "آسانسور",
        PLUMBING to "تأسیسات و آب",
        ELECTRICAL to "برق و روشنایی",
        HVAC to "موتورخانه و تهویه",
        PARKING_GATE to "پارکینگ و جک",
        GENERAL to "تعمیرات عمومی",
        CLEANING to "نظافت و شستشو",
        APPLIANCES to "لوازم خانگی",
        RENOVATION to "بازسازی و دکوراسیون",
        MOVING to "اسباب‌کشی و حمل‌بار",
        AUTO_CARE to "خودرو و کارواش سیار",
        HEALTH_BEAUTY to "سلامت و زیبایی",
        PET_CARE to "حیوانات خانگی",
        TAILORING_EDU to "خیاطی و آموزش"
    )

    val GROUPS: List<Pair<String, List<String>>> = listOf(
        "فنی و تأسیسات ساختمان" to listOf(ELEVATOR, PLUMBING, ELECTRICAL, HVAC, PARKING_GATE, GENERAL),
        "نظافت و لوازم خانگی" to listOf(CLEANING, APPLIANCES),
        "بازسازی و حمل‌بار" to listOf(RENOVATION, MOVING),
        "خودرو و خدمات روزمره" to listOf(AUTO_CARE, HEALTH_BEAUTY, PET_CARE, TAILORING_EDU)
    )

    fun persianLabel(category: String): String =
        OPTIONS.firstOrNull { it.first == category.uppercase() }?.second ?: "تعمیرات عمومی"

    fun groupLabel(category: String): String {
        val code = category.uppercase()
        return GROUPS.firstOrNull { code in it.second }?.first ?: "فنی و تأسیسات ساختمان"
    }

    fun fromTicketCategory(ticketCategory: String): String = when (ticketCategory.uppercase()) {
        "ELEVATOR" -> ELEVATOR
        "LIGHTING" -> ELECTRICAL
        "PARKING" -> PARKING_GATE
        "FACILITIES", "PLUMBING" -> PLUMBING
        "CLEANING" -> CLEANING
        "APPLIANCES" -> APPLIANCES
        "RENOVATION" -> RENOVATION
        "MOVING" -> MOVING
        "AUTO_CARE" -> AUTO_CARE
        "HEALTH_BEAUTY" -> HEALTH_BEAUTY
        "PET_CARE" -> PET_CARE
        "TAILORING_EDU" -> TAILORING_EDU
        else -> GENERAL
    }

    fun toExpenseCategory(serviceCategory: String): String = when (serviceCategory.uppercase()) {
        ELEVATOR -> "ELEVATOR"
        CLEANING -> "CLEANING"
        PLUMBING, HVAC, ELECTRICAL, PARKING_GATE, RENOVATION, APPLIANCES -> "FACILITIES"
        else -> "OTHER"
    }
}

object RepairUrgency {
    const val NORMAL = "NORMAL"
    const val HIGH = "HIGH"
    const val EMERGENCY = "EMERGENCY"

    fun persianLabel(urgency: String): String = when (urgency.uppercase()) {
        EMERGENCY -> "اورژانسی"
        HIGH -> "فوری"
        else -> "عادی"
    }

    fun fromTicketPriority(priority: String): String = when (priority.uppercase()) {
        "EMERGENCY" -> EMERGENCY
        "HIGH" -> HIGH
        else -> NORMAL
    }
}
