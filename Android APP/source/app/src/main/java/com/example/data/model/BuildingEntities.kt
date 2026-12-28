package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.util.PersianDateUtil
import java.util.UUID

typealias BuildingUnit = UnitEntity

/**
 * مشخصات ساختمان/مجتمع مسکونی
 * شامل شناسه، نام مجتمع، آدرس، تعداد واحد، متراژ کل، شماره تماس مدیر، قوانین، شناسه یکتای رله.
 */
@Entity(tableName = "buildings")
data class BuildingEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val address: String,
    val totalUnits: Int,
    val totalAreaSqm: Double = 0.0, // متراژ کل مشاعات و واحدها
    val managerPhone: String,
    val rules: String = "",
    val relaySyncToken: String = UUID.randomUUID().toString().take(12),
    val totalFloors: Int = 1,
    val managerName: String = "",
    val baseCharge: Long = 0L, // مبلغ پایه شارژ به تومان
    val chargeCalculationType: String = "BY_AREA", // FIXED, BY_AREA, BY_PERSON_COUNT, COMPOSITE
    val ratePerSqm: Long = 0L, // نرخ شارژ هر متر مربع به تومان
    val ratePerPerson: Long = 0L, // نرخ شارژ به ازای هر نفر
    val periodStartDate: String = "",
    val periodEndDate: String = "",
    val lastSyncTimestamp: Long = System.currentTimeMillis(),
    val activeQrPayload: String? = null,
    val qrGeneratedAt: Long = 0L,
    val qrExpiresAt: Long = 0L,
    val qrRelayToken: String = "",
    val qrDescription: String = "",
    val latitude: Double = 35.7575,
    val longitude: Double = 51.4380,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)

/**
 * مشخصات واحد مسکونی
 * شامل شناسه، شماره واحد، نام ساکن/مالک، شماره تماس، متراژ، تعداد نفرات، وضعیت عضویت (Pending, Active, Suspended).
 */
@Entity(
    tableName = "units",
    indices = [
        Index(value = ["buildingId"]),
        Index(value = ["buildingId", "unitNumber"])
    ]
)
data class UnitEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val unitNumber: Int,
    val residentName: String,
    val residentPhone: String,
    val areaSqm: Double,
    val personCount: Int = 1,
    val membershipStatus: String = "Active", // Pending, Active, Suspended
    val floorNumber: Int = (unitNumber + 1) / 2,
    val currentDebt: Long = 0L, // مثبت یعنی بدهکار، منفی یعنی بستانکار
    val secretAccessKey: String = UUID.randomUUID().toString().take(8),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)

/**
 * فرمول و قواعد محاسبه شارژ ساختمان
 * شامل فرمول محاسبه شارژ (ثابت، متراژی، نفری، ترکیبی)، مبلغ پایه، دوره صدور.
 */
@Entity(tableName = "charge_rules")
data class ChargeRuleEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val calculationFormula: String = "BY_AREA", // FIXED (ثابت), BY_AREA (متراژی), BY_PERSON_COUNT (نفری), COMPOSITE (ترکیبی)
    val baseAmount: Long = 0L, // مبلغ پایه به تومان
    val ratePerSqm: Long = 0L, // نرخ هر متر مربع به تومان
    val ratePerPerson: Long = 0L, // نرخ هر نفر به تومان
    val billingCycle: String = "ماهانه", // ماهانه، فصلی، سالانه
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)

/**
 * دوره‌های مالی ساختمان
 * شامل دوره مالی جاری، تاریخ شروع، تاریخ پایان، وضعیت (Open/Closed).
 */
@Entity(tableName = "financial_periods")
data class FinancialPeriodEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val periodName: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val status: String = "Open", // Open, Closed
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)

/**
 * هزینه‌های مشاعات ساختمان
 * شامل شناسه، عنوان هزینه (موتورخانه، نظافت، برق مشاعات)، دسته‌بندی، مبلغ، تاریخ، پیوست فاکتور، شناسه ثبت‌کننده.
 */
@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val title: String, // عنوان هزینه (موتورخانه، نظافت، برق مشاعات)
    val category: String, // FACILITIES, CLEANING, UTILITIES, ELEVATOR, SECURITY, OTHER
    val amount: Long, // به تومان
    val date: String,
    val invoiceAttachment: String = "", // پیوست فاکتور (نام فایل، لینک یا شماره رسید)
    val recordedBy: String = "مدیر ساختمان", // شناسه یا نام ثبت‌کننده
    val description: String = "",
    val vendorName: String = "",
    val receiptNumber: String = invoiceAttachment,
    val isPublicToResidents: Boolean = true,
    val createdTimestamp: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)

/**
 * رسیدهای پرداختی شارژ توسط ساکنان
 * شامل شناسه تراکنش، شناسه واحد، مبلغ، کد پیگیری بانکی، تاریخ و ساعت، تصویر رسید، وضعیت (Pending, Approved, Rejected)، یادداشت مدیر.
 */
@Entity(tableName = "payment_receipts")
data class PaymentReceiptEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(), // شناسه تراکنش
    val buildingId: String,
    val unitId: String, // شناسه واحد
    val unitNumber: Int,
    val residentName: String,
    val amount: Long, // به تومان
    val trackingNumber: String, // کد پیگیری بانکی
    val dateTime: String = PersianDateUtil.nowJalaliDateTime(), // تاریخ و ساعت
    val receiptImageUrl: String = "", // تصویر رسید
    val status: String = "Pending", // Pending, Approved, Rejected
    val managerNote: String? = null, // یادداشت مدیر
    val paymentDate: String = dateTime,
    val rejectionReason: String? = managerNote,
    val note: String = "",
    val paymentMethod: String = "CARD_TO_CARD",
    val idempotencyKey: String = UUID.randomUUID().toString(),
    val createdTimestamp: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)

/**
 * درخواست و گزارش خرابی مشاعات (تیکت)
 * شامل عنوان خرابی، دسته‌بندی (آسانسور، پارکینگ، روشنایی، تأسیسات)، شرح، تصویر، واحد، اولویت، وضعیت (Submitted, InProgress, Resolved).
 */
@Entity(tableName = "maintenance_tickets")
data class MaintenanceTicketEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val title: String, // عنوان خرابی
    val category: String, // ELEVATOR (آسانسور), PARKING (پارکینگ), LIGHTING (روشنایی), FACILITIES (تأسیسات/موتورخانه), OTHER
    val description: String, // شرح
    val attachmentImageUrl: String = "", // تصویر پیوست
    val unitId: String, // شناسه واحد
    val unitNumber: Int, // شماره واحد
    val residentName: String,
    val priority: String = "Normal", // Normal, High, Emergency
    val status: String = "Submitted", // Submitted, InProgress, Resolved, Rejected
    val managerResponse: String = "",
    val createdDate: String,
    val resolvedDate: String? = null,
    val supporterUnitsCsv: String = "",
    val supporterCount: Int = 1,
    val createdTimestamp: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
) {
    fun supporterUnitNumbers(): List<Int> {
        val parsed = supporterUnitsCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .distinct()
        return if (parsed.isEmpty()) listOf(unitNumber) else parsed
    }

    fun hasUnitEndorsed(targetUnitNumber: Int): Boolean =
        targetUnitNumber == unitNumber || targetUnitNumber in supporterUnitNumbers()
}

/**
 * اطلاعیه‌های عمومی ساختمان
 * شامل عنوان، متن، درجه اهمیت (عادی، فوری)، تاریخ انتشار، بازه نمایش.
 */
@Entity(tableName = "announcements")
data class AnnouncementEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val title: String, // عنوان
    val content: String, // متن
    val priority: String = "Normal", // Normal (عادی), Urgent (فوری / مهم)
    val publishDate: String, // تاریخ انتشار
    val displayRange: String = "", // بازه نمایش
    val targetScope: String = "ALL",
    val createdTimestamp: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)

/**
 * لاگ امنیتی و ردپای تغییرات مالی و سیستمی
 * ثبت سابقه تمامی تغییرات مالی و امنیتی جهت ردیابی کامل و عدم امکان حذف پنهانی سوابق.
 */
@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val actionType: String, // نوع رویداد مالی، امنیتی یا مدیریتی
    val description: String, // شرح کامل تغییرات
    val performedBy: String, // کاربر یا نقش انجام‌دهنده
    val timestamp: Long = System.currentTimeMillis(),
    val details: String = "", // متاداده تکمیلی
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)
