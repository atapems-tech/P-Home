package com.example.util

import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class SlaEvaluation(
    val targetHours: Int,
    val elapsedHours: Int,
    val remainingHours: Int,
    val isBreached: Boolean,
    val isResolved: Boolean,
    val badgeLabel: String
)

data class SmartTicketSuggestion(
    val suggestedCategory: String,
    val suggestedPriority: String,
    val safetyAlert: String?
)

enum class ScheduledServiceStatus {
    OVERDUE,
    DUE_SOON,
    UP_TO_DATE,
    IN_ORDER
}

data class ScheduledServicePreset(
    val key: String,
    val title: String,
    val serviceCategory: String,
    val intervalDays: Int,
    val estimatedBudget: Long,
    val notes: String
)

/**
 * موتور هوشمند تیکتینگ و نگهداری پیشگیرانه ساختمان:
 * ۱. محاسبه مهلت تعهد خدمت (SLA) برای تیکت‌ها و سفارش‌های تعمیر
 * ۲. دسته‌بندی و اولویت‌بندی خودکار بر اساس کلیدواژه‌های فارسی + هشدار ایمنی اضطراری
 * ۳. شناسایی تیکت‌های مشابه مشاعات برای جلوگیری از ثبت تکراری و تسهیل هم‌رأیی همسایگان
 * ۴. الگوی استاندارد سرویس‌های دوره‌ای آپارتمان (کاربردی و بدون داده نمایشی خودکار)
 */
object TicketingIntelligenceEngine {

    const val ONE_DAY_MILLIS = 86_400_000L
    const val DUE_SOON_DAYS = 7

    val PRESET_TEMPLATES: List<ScheduledServicePreset> = listOf(
        ScheduledServicePreset(
            key = "ELEVATOR_MONTHLY",
            title = "سرویس و بازبینی ماهانه آسانسور",
            serviceCategory = RepairServiceCategory.ELEVATOR,
            intervalDays = 30,
            estimatedBudget = 2_500_000L,
            notes = "بازبینی سیم‌بکسل، تابلو فرمان، ترمز اضطراری و روغن‌کاری ریل‌ها"
        ),
        ScheduledServicePreset(
            key = "HVAC_SEASONAL",
            title = "سرویس فصلی موتورخانه، مشعل و پمپ‌ها",
            serviceCategory = RepairServiceCategory.HVAC,
            intervalDays = 90,
            estimatedBudget = 4_200_000L,
            notes = "تنظیم مشعل، هواگیری مدار گرمایش/سرمایش و تست سختی‌گیر آب"
        ),
        ScheduledServicePreset(
            key = "PARKING_GATE_QUARTERLY",
            title = "سرویس دوره‌ای جک پارکینگ و سنسور ایمنی",
            serviceCategory = RepairServiceCategory.PARKING_GATE,
            intervalDays = 90,
            estimatedBudget = 1_500_000L,
            notes = "تنظیم فشار هیدرولیک جک، چک کردن چشمی مانع و باتری بکاپ"
        ),
        ScheduledServicePreset(
            key = "WATER_TANK_SEMIANNUAL",
            title = "شست‌وشو و گندزدایی مخزن آب و بوسترپمپ",
            serviceCategory = RepairServiceCategory.PLUMBING,
            intervalDays = 180,
            estimatedBudget = 3_000_000L,
            notes = "رسوب‌زدایی منبع ذخیره، کنترل کلرزنی و چک‌والو پمپ آب"
        ),
        ScheduledServicePreset(
            key = "FIRE_EXTINGUISHER_ANNUAL",
            title = "شارژ و تست سالانه کپسول‌های آتش‌نشانی",
            serviceCategory = RepairServiceCategory.GENERAL,
            intervalDays = 365,
            estimatedBudget = 3_500_000L,
            notes = "بازبینی فشارسنج کپسول‌های طبقات و جعبه هوزریل پارکینگ"
        ),
        ScheduledServicePreset(
            key = "ELECTRICAL_PANEL_CHECK",
            title = "آچارکشی تابلو برق و تست چاه ارت مشاعات",
            serviceCategory = RepairServiceCategory.ELECTRICAL,
            intervalDays = 180,
            estimatedBudget = 1_800_000L,
            notes = "بررسی کلیدهای محافظ جان، روشنایی اضطراری و ترمینال‌های کنتور"
        )
    )

    fun targetSlaHoursForPriority(priorityOrUrgency: String): Int = when (priorityOrUrgency.trim().uppercase()) {
        "EMERGENCY" -> 3
        "HIGH" -> 12
        else -> 48
    }

    fun evaluateTicketSla(
        ticket: MaintenanceTicketEntity,
        now: Long = System.currentTimeMillis()
    ): SlaEvaluation {
        val statusUpper = ticket.status.trim().uppercase()
        val isResolved = statusUpper in setOf("RESOLVED", "CLOSED", "REJECTED")
        val targetHours = targetSlaHoursForPriority(ticket.priority)
        val anchorTs = if (ticket.createdTimestamp > 0L) ticket.createdTimestamp else ticket.updatedAt
        val elapsedHours = ((now - anchorTs).coerceAtLeast(0L) / TimeUnit.HOURS.toMillis(1)).toInt()
        val remainingHours = targetHours - elapsedHours
        val isBreached = !isResolved && remainingHours < 0

        val badgeLabel = when {
            isResolved -> "بسته‌شده در چرخه SLA"
            isBreached -> "تأخیر SLA (${abs(remainingHours)} ساعت)"
            remainingHours == 0 -> "کمتر از ۱ ساعت مهلت SLA"
            else -> "مهلت SLA: $remainingHours ساعت"
        }
        return SlaEvaluation(
            targetHours = targetHours,
            elapsedHours = elapsedHours,
            remainingHours = remainingHours,
            isBreached = isBreached,
            isResolved = isResolved,
            badgeLabel = badgeLabel
        )
    }

    fun evaluateRepairOrderSla(
        order: RepairOrderEntity,
        now: Long = System.currentTimeMillis()
    ): SlaEvaluation {
        val isResolved = order.status in setOf(
            RepairOrderStatus.COMPLETED,
            RepairOrderStatus.PAID,
            RepairOrderStatus.CANCELLED
        )
        val targetHours = targetSlaHoursForPriority(order.urgency)
        val anchorTs = if (order.createdTimestamp > 0L) order.createdTimestamp else order.updatedTimestamp
        val elapsedHours = ((now - anchorTs).coerceAtLeast(0L) / TimeUnit.HOURS.toMillis(1)).toInt()
        val remainingHours = targetHours - elapsedHours
        val isBreached = !isResolved && remainingHours < 0

        val badgeLabel = when {
            isResolved -> "تکمیل‌شده"
            isBreached -> "تأخیر SLA (${abs(remainingHours)} ساعت)"
            remainingHours == 0 -> "فوری (کمتر از ۱ ساعت)"
            else -> "SLA: $remainingHours ساعت"
        }
        return SlaEvaluation(
            targetHours = targetHours,
            elapsedHours = elapsedHours,
            remainingHours = remainingHours,
            isBreached = isBreached,
            isResolved = isResolved,
            badgeLabel = badgeLabel
        )
    }

    fun analyzeFaultText(title: String, description: String): SmartTicketSuggestion {
        val text = "$title $description".lowercase()
        val hasEmergencyGasOrFire = listOf("گاز", "دود", "آتش", "حریق", "جرقه", "اتصالی", "گیر افتاد", "حبس").any { it in text }
        val hasFloodOrBurst = listOf("ترکید", "سیل", "نشتی شدید", "فوران", "آبگرفتگی").any { it in text }

        val category = when {
            listOf("آسانسور", "کابین", "بالابر", "شستی").any { it in text } -> "ELEVATOR"
            listOf("جک", "ریموت", "پارکینگ", "درب برقی", "کرکره").any { it in text } -> "PARKING"
            listOf("برق", "روشنایی", "لامپ", "آیفون", "فیوز", "کلید", "پریز", "تلفن").any { it in text } -> "LIGHTING"
            listOf("لوله", "آب", "فاضلاب", "پمپ", "شوفاژ", "موتورخانه", "پکیج", "کولر", "نشت", "نم").any { it in text } -> "PLUMBING"
            listOf("نظافت", "زباله", "راه‌پله", "راه پله", "لابی", "شستشو").any { it in text } -> "CLEANING"
            else -> "OTHER"
        }

        val priority = when {
            hasEmergencyGasOrFire || hasFloodOrBurst -> "EMERGENCY"
            category == "ELEVATOR" && listOf("توقف", "خراب", "لرزش", "صدا", "باز نمیشه", "باز نمی‌شود").any { it in text } -> "HIGH"
            listOf("قطع", "فوری", "اضطراری", "خطر", "سریع").any { it in text } -> "HIGH"
            else -> "NORMAL"
        }

        val safetyAlert = when {
            listOf("گاز", "دود", "آتش", "حریق").any { it in text } ->
                "هشدار ایمنی: در صورت بوی گاز یا دود، فوراً شیر اصلی گاز را ببندید، از زدن کلید برق خودداری کنید و به شماره ۱۲۵ اطلاع دهید."
            listOf("حبس", "گیر افتاد", "گیر کرده").any { it in text } && category == "ELEVATOR" ->
                "هشدار ایمنی آسانسور: از باز کردن اجباری درب کابین خودداری کنید و بلافاصله با تکنسین آسانسور یا ۱۲۵ تماس بگیرید."
            listOf("برق", "جرقه", "اتصالی").any { it in text } && hasEmergencyGasOrFire ->
                "هشدار برق: فیوز اصلی تابلو مشاعات را قطع کرده و از تماس با بدنه فلزی خودداری نمایید."
            else -> null
        }

        return SmartTicketSuggestion(
            suggestedCategory = category,
            suggestedPriority = priority,
            safetyAlert = safetyAlert
        )
    }

    fun findSimilarOpenTickets(
        title: String,
        description: String,
        category: String,
        existingTickets: List<MaintenanceTicketEntity>
    ): List<MaintenanceTicketEntity> {
        val normalizedTokens = extractSearchTokens("$title $description")
        if (normalizedTokens.isEmpty()) return emptyList()

        return existingTickets.filter { ticket ->
            val statusUpper = ticket.status.trim().uppercase()
            val isOpen = statusUpper in setOf("SUBMITTED", "INPROGRESS", "IN_PROGRESS", "REGISTERED")
            if (!isOpen) return@filter false
            val ticketTokens = extractSearchTokens("${ticket.title} ${ticket.description}")
            val overlap = normalizedTokens.intersect(ticketTokens).size
            val sameCategory = ticket.category.equals(category, ignoreCase = true)
            (sameCategory && overlap >= 1) || overlap >= 2
        }.sortedByDescending { it.supporterCount }.take(3)
    }

    private fun extractSearchTokens(raw: String): Set<String> {
        val stopWords = setOf(
            "در", "به", "از", "با", "برای", "و", "یا", "که", "این", "آن", "یک", "شد", "است", "دارد",
            "طبقه", "واحد", "ساختمان", "مشاعات", "خرابی", "لطفا", "لطفاً", "نیاز", "تعمیر"
        )
        return raw.lowercase()
            .replace("ي", "ی")
            .replace("ك", "ک")
            .split(Regex("[\\s،,.!؟?;:()\\[\\]\\-]+"))
            .map { it.trim() }
            .filter { it.length >= 2 && it !in stopWords }
            .toSet()
    }

    fun evaluateScheduledServiceStatus(
        service: ScheduledServiceEntity,
        now: Long = System.currentTimeMillis(),
        dueSoonDays: Int = DUE_SOON_DAYS
    ): ScheduledServiceStatus {
        if (!service.activeOrderId.isNullOrBlank()) return ScheduledServiceStatus.IN_ORDER
        val diff = service.nextDueTimestamp - now
        val leadDays = dueSoonDays.coerceIn(1, 90)
        return when {
            diff <= 0L -> ScheduledServiceStatus.OVERDUE
            diff <= leadDays * ONE_DAY_MILLIS -> ScheduledServiceStatus.DUE_SOON
            else -> ScheduledServiceStatus.UP_TO_DATE
        }
    }

    fun formatRemainingOrOverdueLabel(
        service: ScheduledServiceEntity,
        now: Long = System.currentTimeMillis()
    ): String {
        if (!service.activeOrderId.isNullOrBlank()) {
            return "سفارش فعال در حال اجرا"
        }
        val diffDays = ((service.nextDueTimestamp - now) / ONE_DAY_MILLIS).toInt()
        return when {
            diffDays < 0 -> "${PersianDateUtil.formatInt(abs(diffDays))} روز تأخیر از موعد"
            diffDays == 0 -> "موعد اجرا امروز است"
            diffDays == 1 -> "۱ روز تا موعد سرویس"
            else -> "${PersianDateUtil.formatInt(diffDays)} روز تا موعد بعدی"
        }
    }

    data class ScheduledCalendarOccurrence(
        val service: ScheduledServiceEntity,
        val jalaliDate: PersianDateUtil.JalaliDate,
        val status: ScheduledServiceStatus,
        val isProjected: Boolean
    )

    /**
     * Projects both the exact next due date and recurring future cycles of scheduled services
     * onto the requested Jalali (Shamsi) year & month so managers can plan elevator, boiler room,
     * and facilities maintenance ahead of time.
     */
    fun projectServiceOccurrencesForJalaliMonth(
        services: List<ScheduledServiceEntity>,
        targetYear: Int,
        targetMonth: Int,
        dueSoonDays: Int = DUE_SOON_DAYS,
        now: Long = System.currentTimeMillis(),
        maxCyclesPerService: Int = 24
    ): Map<Int, List<ScheduledCalendarOccurrence>> {
        val result = mutableMapOf<Int, MutableList<ScheduledCalendarOccurrence>>()
        services.forEach { service ->
            val primaryDate = PersianDateUtil.currentJalaliDate(service.nextDueTimestamp)
            val status = evaluateScheduledServiceStatus(service, now, dueSoonDays)
            if (primaryDate.year == targetYear && primaryDate.month == targetMonth) {
                result.getOrPut(primaryDate.day) { mutableListOf() }.add(
                    ScheduledCalendarOccurrence(
                        service = service,
                        jalaliDate = primaryDate,
                        status = status,
                        isProjected = false
                    )
                )
            }
            val interval = service.intervalDays.coerceAtLeast(0)
            if (interval > 0) {
                var cycleDate = primaryDate
                var cycles = 0
                while (cycles < maxCyclesPerService) {
                    cycleDate = PersianDateUtil.addDaysToJalali(cycleDate, interval)
                    cycles++
                    if (cycleDate.year > targetYear || (cycleDate.year == targetYear && cycleDate.month > targetMonth)) {
                        break
                    }
                    if (cycleDate.year == targetYear && cycleDate.month == targetMonth) {
                        val existing = result[cycleDate.day].orEmpty()
                        if (existing.none { it.service.id == service.id }) {
                            result.getOrPut(cycleDate.day) { mutableListOf() }.add(
                                ScheduledCalendarOccurrence(
                                    service = service,
                                    jalaliDate = cycleDate,
                                    status = ScheduledServiceStatus.UP_TO_DATE,
                                    isProjected = true
                                )
                            )
                        }
                    }
                }
            }
        }
        return result
    }
}
