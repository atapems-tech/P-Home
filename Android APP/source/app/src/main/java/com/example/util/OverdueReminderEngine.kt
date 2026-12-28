package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.ExpenseEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.CommunityHubStore
import com.example.data.repository.DirectMessageItem
import com.example.data.repository.OverdueReminderRule
import com.example.data.repository.OverdueReminderStore
import com.example.data.repository.ReminderChannel
import com.example.data.repository.ReminderDispatchStatus
import com.example.data.repository.ReminderLogEntry
import com.example.data.repository.ReminderTriggerType
import com.example.data.repository.UnitDebtSplit
import com.example.data.security.BuildingFinancePolicy
import kotlin.math.absoluteValue

data class ReminderRecipient(
    val name: String,
    val phone: String,
    val roleLabel: String,
    val amountDue: Long
) {
    val sanitizedPhone: String
        get() = phone.filter { it.isDigit() || it == '+' }

    val hasValidPhone: Boolean
        get() = sanitizedPhone.length >= 7
}

data class OverdueExpenseHighlight(
    val title: String,
    val amount: Long,
    val date: String,
    val estimatedUnitShare: Long
)

data class OverdueReminderCandidate(
    val unit: UnitEntity,
    val baseDebt: Long,
    val lateFee: Long,
    val totalPayable: Long,
    val daysOverdue: Int,
    val isPastDueWindow: Boolean,
    val inCooldown: Boolean,
    val lastSentTimestamp: Long,
    val recipients: List<ReminderRecipient>,
    val expenseHighlights: List<OverdueExpenseHighlight>,
    val expensesTotal: Long,
    val estimatedExpenseShareTotal: Long,
    val messageText: String,
    val isEligibleForAuto: Boolean
) {
    val hasValidSmsPhone: Boolean
        get() = recipients.any { it.hasValidPhone }

    val hasSplitRecipients: Boolean
        get() = recipients.size > 1
}

data class ReminderDispatchResult(
    val inAppSentCount: Int = 0,
    val notificationSent: Boolean = false,
    val smsQueuedUnits: Int = 0,
    val skippedCooldownCount: Int = 0,
    val logsRecorded: Int = 0,
    val summaryMessage: String = ""
)

/**
 * اعلان‌های سیستمی اختصاصی برای یادآوری بدهی شارژ و هزینه‌های معوقه ساختمان
 */
object OverdueReminderNotificationHelper {

    const val CHANNEL_ID = "overdue_charge_reminders"
    private const val CHANNEL_NAME = "یادآور بدهی شارژ و هزینه‌های ساختمان"
    private const val CHANNEL_DESC = "اعلان خودکار برای واحدهای دارای معوقی شارژ ماهانه و سهم هزینه‌های ساختمان"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = CHANNEL_DESC
                        enableVibration(true)
                    }
                    manager.createNotificationChannel(channel)
                }
            } catch (_: Throwable) {
                // Safe guard in unit test / headless environments
            }
        }
    }

    fun showManagerAutoDispatchSummaryNotification(
        context: Context,
        buildingName: String,
        sentUnitsCount: Int,
        totalOverdueAmount: Long,
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
        notificationId: Int = "overdue_mgr_${buildingName}".hashCode().absoluteValue
    ): Boolean {
        if (sentUnitsCount <= 0) return false
        if (!AnnouncementNotificationHelper.hasNotificationPermission(context)) return false
        ensureChannel(context)
        return try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(ManagerNotificationHelper.EXTRA_OPEN_MANAGER_TAB, ManagerNotificationHelper.TAB_FINANCE)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val safeBuilding = buildingName.ifBlank { "مجتمع مسکونی" }
            val title = "یادآور خودکار معوقی‌ها ارسال شد (${PersianDateUtil.formatInt(sentUnitsCount)} واحد)"
            val body = "پیام درون‌برنامه‌ای برای ${PersianDateUtil.formatInt(sentUnitsCount)} واحد بدهکار در «$safeBuilding» ثبت شد. جمع معوقی: ${formatCurrency(totalOverdueAmount)}"
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_phome)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun showResidentOverdueNotification(
        context: Context,
        buildingName: String,
        unitNumber: Int,
        totalPayable: Long,
        daysOverdue: Int,
        includeExpensesHint: Boolean,
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
        notificationId: Int = "overdue_res_${unitNumber}".hashCode().absoluteValue
    ): Boolean {
        if (totalPayable <= 0L) return false
        if (!AnnouncementNotificationHelper.hasNotificationPermission(context)) return false
        ensureChannel(context)
        return try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AnnouncementNotificationHelper.EXTRA_OPEN_RESIDENT_TAB, AnnouncementNotificationHelper.TAB_MY_PAYMENTS)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val safeBuilding = buildingName.ifBlank { "مجتمع مسکونی" }
            val overdueNote = if (daysOverdue > 0) {
                "${PersianDateUtil.formatInt(daysOverdue)} روز از سررسید گذشته است."
            } else {
                "زمان پرداخت شارژ ماهانه فرا رسیده است."
            }
            val expNote = if (includeExpensesHint) " (شامل گزارش هزینه‌های جاری ساختمان)" else ""
            val title = "یادآوری معوقی شارژ واحد ${PersianDateUtil.formatInt(unitNumber)}"
            val body = "$overdueNote مبلغ قابل پرداخت: ${formatCurrency(totalPayable)}$expNote"
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_phome)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText("$safeBuilding\n$body"))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: Throwable) {
            false
        }
    }
}

/**
 * موتور ارزیابی، پیام‌سازی و ارسال خودکار یادآور پیامکی (smsto:) و درون‌برنامه‌ای معوقی شارژ و هزینه‌های ساختمان
 */
object OverdueReminderEngine {

    fun computeExpenseHighlights(
        expenses: List<ExpenseEntity>,
        totalUnitsCount: Int,
        maxItems: Int = 3
    ): List<OverdueExpenseHighlight> {
        if (expenses.isEmpty()) return emptyList()
        val divisor = totalUnitsCount.coerceAtLeast(1)
        val currentMonthKey = PersianDateUtil.currentJalaliMonthKey()
        val normalizedCurrent = currentMonthKey.replace("-", "/")
        val currentMonthItems = expenses.filter { exp ->
            val d = exp.date.trim().replace("-", "/")
            d.startsWith(normalizedCurrent)
        }
        val source = if (currentMonthItems.isNotEmpty()) currentMonthItems else expenses
        return source
            .sortedByDescending { it.createdTimestamp }
            .take(maxItems.coerceIn(1, 5))
            .map { exp ->
                OverdueExpenseHighlight(
                    title = exp.title.ifBlank { "هزینه ساختمان" },
                    amount = exp.amount.coerceAtLeast(0L),
                    date = exp.date,
                    estimatedUnitShare = (exp.amount.coerceAtLeast(0L) / divisor)
                )
            }
    }

    fun resolveRecipients(
        unit: UnitEntity,
        split: UnitDebtSplit?,
        targetSplitOwnerAndTenant: Boolean,
        baseDebt: Long
    ): List<ReminderRecipient> {
        if (targetSplitOwnerAndTenant && split != null) {
            val result = mutableListOf<ReminderRecipient>()
            if (split.ownerDebt > 0L || (split.ownerPhone.isNotBlank() && split.ownerDebt >= 0L && split.tenantDebt > 0L)) {
                val phone = split.ownerPhone.ifBlank { unit.residentPhone }
                result += ReminderRecipient(
                    name = split.ownerName.ifBlank { "مالک واحد ${PersianDateUtil.formatInt(unit.unitNumber)}" },
                    phone = phone,
                    roleLabel = "مالک",
                    amountDue = if (split.ownerDebt > 0L) split.ownerDebt else baseDebt
                )
            }
            if (split.tenantDebt > 0L) {
                val phone = split.tenantPhone.ifBlank { unit.residentPhone }
                result += ReminderRecipient(
                    name = split.tenantName.ifBlank { unit.residentName.ifBlank { "مستاجر واحد ${PersianDateUtil.formatInt(unit.unitNumber)}" } },
                    phone = phone,
                    roleLabel = "مستاجر",
                    amountDue = split.tenantDebt
                )
            }
            if (result.isNotEmpty()) {
                return result.distinctBy { "${it.roleLabel}|${it.sanitizedPhone}|${it.name}" }
            }
        }
        return listOf(
            ReminderRecipient(
                name = unit.residentName.ifBlank { "ساکن واحد ${PersianDateUtil.formatInt(unit.unitNumber)}" },
                phone = unit.residentPhone,
                roleLabel = "ساکن",
                amountDue = baseDebt
            )
        )
    }

    fun buildUnitReminderMessage(
        buildingName: String,
        unit: UnitEntity,
        baseDebt: Long,
        lateFee: Long,
        policy: BuildingFinancePolicy?,
        rule: OverdueReminderRule,
        expenseHighlights: List<OverdueExpenseHighlight>,
        recipientLabel: String = "",
        daysOverdue: Int = 0,
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) }
    ): String {
        val safeBuilding = buildingName.ifBlank { "مجتمع مسکونی" }
        val addressee = recipientLabel.ifBlank { unit.residentName.ifBlank { "همسایه گرامی" } }
        val totalPayable = baseDebt.coerceAtLeast(0L) + lateFee.coerceAtLeast(0L)

        return buildString {
            appendLine("$addressee عزیز، واحد ${PersianDateUtil.formatInt(unit.unitNumber)} ($safeBuilding)")
            if (daysOverdue > 0) {
                appendLine("یادآوری پرداخت معوقه شارژ (${PersianDateUtil.formatInt(daysOverdue)} روز پس از سررسید):")
            } else {
                appendLine("یادآوری پرداخت شارژ و هزینه‌های معوقه ساختمان:")
            }
            appendLine("• مانده بدهی شارژ: ${formatCurrency(baseDebt.coerceAtLeast(0L))}")
            if (rule.includeLateFeeEstimate && lateFee > 0L && policy != null) {
                val pctLabel = if (policy.lateFeePercent % 1.0 == 0.0) {
                    PersianDateUtil.formatInt(policy.lateFeePercent.toInt())
                } else {
                    PersianDateUtil.toPersianDigits(policy.lateFeePercent.toString())
                }
                appendLine("• برآورد جریمه دیرکرد ($pctLabel٪): ${formatCurrency(lateFee)}")
                appendLine("• جمع قابل پرداخت: ${formatCurrency(totalPayable)}")
            }
            if (rule.includeRecentBuildingExpenses && expenseHighlights.isNotEmpty()) {
                val expSum = expenseHighlights.sumOf { it.amount }
                val shareSum = expenseHighlights.sumOf { it.estimatedUnitShare }
                appendLine("— خلاصه هزینه‌های اخیر ساختمان —")
                expenseHighlights.forEach { exp ->
                    appendLine("  ▪ ${exp.title}: ${formatCurrency(exp.amount)} (سهم تقریبی: ${formatCurrency(exp.estimatedUnitShare)})")
                }
                appendLine("  جمع هزینه‌های شاخص: ${formatCurrency(expSum)} | سهم تقریبی واحد: ${formatCurrency(shareSum)}")
            }
            if (policy != null) {
                appendLine("• روز سررسید ماهانه: ${PersianDateUtil.formatInt(policy.paymentDueDayOfMonth)} هر ماه")
                if (rule.includeBankInfo && policy.hasBankInfo()) {
                    appendLine("— اطلاعات واریز —")
                    if (policy.bankName.isNotBlank()) appendLine("بانک: ${policy.bankName}")
                    if (policy.accountHolderName.isNotBlank()) appendLine("صاحب حساب: ${policy.accountHolderName}")
                    if (policy.cardNumber.isNotBlank()) appendLine("کارت: ${policy.formattedCardNumber()}")
                    if (policy.iban.isNotBlank()) appendLine("شبا: ${policy.formattedIban()}")
                }
            }
            if (rule.customNote.isNotBlank()) {
                appendLine("یادداشت مدیریت: ${rule.customNote}")
            }
            appendLine("لطفاً پس از واریز، رسید بانکی را در سامانه P-Home ثبت نمایید. با سپاس.")
        }.trim()
    }

    fun buildBulkReminderMessage(
        buildingName: String,
        candidates: List<OverdueReminderCandidate>,
        policy: BuildingFinancePolicy?,
        rule: OverdueReminderRule,
        expenses: List<ExpenseEntity>,
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) }
    ): String {
        val safeBuilding = buildingName.ifBlank { "مجتمع مسکونی" }
        val totalDebt = candidates.sumOf { it.baseDebt }
        val totalLateFees = if (rule.includeLateFeeEstimate) candidates.sumOf { it.lateFee } else 0L
        val recentExpensesTotal = if (rule.includeRecentBuildingExpenses) {
            computeExpenseHighlights(expenses, candidates.size.coerceAtLeast(1), 3).sumOf { it.amount }
        } else {
            0L
        }

        return buildString {
            appendLine("یادآوری معوقی شارژ و هزینه‌های ساختمان — $safeBuilding")
            appendLine("تعداد واحدهای مشمول: ${PersianDateUtil.formatInt(candidates.size)} | جمع بدهی: ${formatCurrency(totalDebt)}")
            if (totalLateFees > 0L) {
                appendLine("مجموع برآورد دیرکرد: ${formatCurrency(totalLateFees)}")
            }
            if (recentExpensesTotal > 0L) {
                appendLine("هزینه‌های شاخص اخیر ساختمان: ${formatCurrency(recentExpensesTotal)}")
            }
            if (policy != null) {
                appendLine("مهلت پرداخت ماهانه: روز ${PersianDateUtil.formatInt(policy.paymentDueDayOfMonth)}")
                if (rule.includeBankInfo && policy.hasBankInfo()) {
                    if (policy.cardNumber.isNotBlank()) appendLine("کارت: ${policy.formattedCardNumber()}")
                    if (policy.iban.isNotBlank()) appendLine("شبا: ${policy.formattedIban()}")
                }
            }
            if (rule.customNote.isNotBlank()) {
                appendLine("توضیح مدیریت: ${rule.customNote}")
            }
            appendLine("لطفاً پس از واریز، رسید را در سامانه P-Home ثبت کنید. با سپاس.")
        }.trim()
    }

    fun evaluateCandidates(
        buildingId: String,
        buildingName: String,
        units: List<UnitEntity>,
        expenses: List<ExpenseEntity>,
        policy: BuildingFinancePolicy?,
        rule: OverdueReminderRule,
        debtSplits: Map<String, UnitDebtSplit> = emptyMap(),
        store: OverdueReminderStore? = null,
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
        currentJalaliDay: Int = PersianDateUtil.currentJalaliDate().day,
        nowMs: Long = System.currentTimeMillis()
    ): List<OverdueReminderCandidate> {
        val cleanRule = rule.normalized()
        val dueDay = policy?.paymentDueDayOfMonth?.coerceIn(1, 29) ?: 10
        val triggerDay = (dueDay + cleanRule.startDaysAfterDue).coerceAtMost(30)
        val isPastDueWindow = currentJalaliDay >= triggerDay
        val daysOverdue = (currentJalaliDay - dueDay).coerceAtLeast(0)
        val expenseHighlights = if (cleanRule.includeRecentBuildingExpenses) {
            computeExpenseHighlights(expenses, units.size.coerceAtLeast(1), 3)
        } else {
            emptyList()
        }
        val expensesTotal = expenseHighlights.sumOf { it.amount }
        val expenseShareTotal = expenseHighlights.sumOf { it.estimatedUnitShare }

        return units
            .filter { it.currentDebt > 0L && it.currentDebt >= cleanRule.minDebtThreshold }
            .sortedByDescending { it.currentDebt }
            .map { unit ->
                val baseDebt = unit.currentDebt.coerceAtLeast(0L)
                val lateFee = if (cleanRule.includeLateFeeEstimate && policy != null) {
                    policy.calculateLateFee(baseDebt, currentJalaliDay)
                } else {
                    0L
                }
                val lastSent = store?.lastSentTimestampForUnit(buildingId, unit.id) ?: 0L
                val inCooldown = store?.isUnitInCooldown(buildingId, unit.id, cleanRule.repeatIntervalDays, nowMs) ?: false
                val recipients = resolveRecipients(
                    unit = unit,
                    split = debtSplits[unit.id],
                    targetSplitOwnerAndTenant = cleanRule.targetSplitOwnerAndTenant,
                    baseDebt = baseDebt
                )
                val recipientLabel = if (recipients.size == 1) recipients.first().name else unit.residentName
                val messageText = buildUnitReminderMessage(
                    buildingName = buildingName,
                    unit = unit,
                    baseDebt = baseDebt,
                    lateFee = lateFee,
                    policy = policy,
                    rule = cleanRule,
                    expenseHighlights = expenseHighlights,
                    recipientLabel = recipientLabel,
                    daysOverdue = daysOverdue,
                    formatCurrency = formatCurrency
                )
                val eligibleAuto = cleanRule.enabled &&
                    cleanRule.isAnyAutoChannelEnabled &&
                    isPastDueWindow &&
                    !inCooldown

                OverdueReminderCandidate(
                    unit = unit,
                    baseDebt = baseDebt,
                    lateFee = lateFee,
                    totalPayable = baseDebt + lateFee,
                    daysOverdue = daysOverdue,
                    isPastDueWindow = isPastDueWindow,
                    inCooldown = inCooldown,
                    lastSentTimestamp = lastSent,
                    recipients = recipients,
                    expenseHighlights = expenseHighlights,
                    expensesTotal = expensesTotal,
                    estimatedExpenseShareTotal = expenseShareTotal,
                    messageText = messageText,
                    isEligibleForAuto = eligibleAuto
                )
            }
    }

    fun dispatchReminders(
        context: Context,
        buildingId: String,
        buildingName: String,
        candidates: List<OverdueReminderCandidate>,
        rule: OverdueReminderRule,
        triggerType: ReminderTriggerType,
        store: OverdueReminderStore,
        communityHubStore: CommunityHubStore? = null,
        respectCooldown: Boolean = triggerType == ReminderTriggerType.AUTO,
        onDirectMessageSent: ((DirectMessageItem) -> Unit)? = null,
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
        nowMs: Long = System.currentTimeMillis()
    ): ReminderDispatchResult {
        if (candidates.isEmpty()) {
            return ReminderDispatchResult(summaryMessage = "واحدی با معوقی مشمول یادآور یافت نشد.")
        }
        val cleanRule = rule.normalized()
        var inAppSent = 0
        var skippedCooldown = 0
        val newLogs = mutableListOf<ReminderLogEntry>()
        val jalaliNow = PersianDateUtil.nowJalaliDateTime()
        var dispatchedDebtTotal = 0L

        val targets = if (respectCooldown) {
            candidates.filter { cand ->
                val cooldown = store.isUnitInCooldown(buildingId, cand.unit.id, cleanRule.repeatIntervalDays, nowMs)
                if (cooldown) skippedCooldown++
                !cooldown
            }
        } else {
            candidates
        }

        if (targets.isEmpty()) {
            return ReminderDispatchResult(
                skippedCooldownCount = skippedCooldown,
                summaryMessage = "همه واحدهای بدهکار اخیراً یادآور دریافت کرده‌اند (دوره انتظار ${PersianDateUtil.formatInt(cleanRule.repeatIntervalDays)} روزه)."
            )
        }

        targets.forEach { cand ->
            var sentForUnit = false
            if (cleanRule.sendInAppMessage && communityHubStore != null) {
                val msg = communityHubStore.sendMessage(
                    buildingId = buildingId,
                    unitId = cand.unit.id,
                    unitNumber = cand.unit.unitNumber,
                    residentName = cand.unit.residentName,
                    senderRole = "MANAGER",
                    body = cand.messageText
                )
                if (msg != null) {
                    inAppSent++
                    sentForUnit = true
                    onDirectMessageSent?.invoke(msg)
                    val recipient = cand.recipients.firstOrNull()
                    newLogs += ReminderLogEntry(
                        buildingId = buildingId,
                        unitId = cand.unit.id,
                        unitNumber = cand.unit.unitNumber,
                        recipientName = recipient?.name ?: cand.unit.residentName,
                        recipientPhone = recipient?.phone ?: cand.unit.residentPhone,
                        channel = ReminderChannel.IN_APP_MESSAGE,
                        amountDue = cand.baseDebt,
                        lateFeeAmount = cand.lateFee,
                        includedExpensesTotal = cand.expensesTotal,
                        messagePreview = cand.messageText,
                        triggerType = triggerType,
                        status = ReminderDispatchStatus.SENT,
                        jalaliDateTime = jalaliNow,
                        timestamp = nowMs
                    )
                }
            }
            if (sentForUnit) dispatchedDebtTotal += cand.totalPayable
        }

        var notificationSent = false
        if (cleanRule.sendLocalNotification && targets.isNotEmpty()) {
            val totalForNotif = if (dispatchedDebtTotal > 0L) dispatchedDebtTotal else targets.sumOf { it.totalPayable }
            notificationSent = OverdueReminderNotificationHelper.showManagerAutoDispatchSummaryNotification(
                context = context,
                buildingName = buildingName,
                sentUnitsCount = targets.size,
                totalOverdueAmount = totalForNotif,
                formatCurrency = formatCurrency
            )
            if (notificationSent) {
                targets.forEach { cand ->
                    newLogs += ReminderLogEntry(
                        buildingId = buildingId,
                        unitId = cand.unit.id,
                        unitNumber = cand.unit.unitNumber,
                        recipientName = cand.unit.residentName,
                        recipientPhone = cand.unit.residentPhone,
                        channel = ReminderChannel.LOCAL_NOTIFICATION,
                        amountDue = cand.baseDebt,
                        lateFeeAmount = cand.lateFee,
                        includedExpensesTotal = cand.expensesTotal,
                        messagePreview = "اعلان یادآور معوقی واحد ${PersianDateUtil.formatInt(cand.unit.unitNumber)}",
                        triggerType = triggerType,
                        status = ReminderDispatchStatus.SENT,
                        jalaliDateTime = jalaliNow,
                        timestamp = nowMs
                    )
                }
            }
        }

        if (newLogs.isNotEmpty()) {
            store.recordLogsBatch(buildingId, newLogs)
        }
        if (triggerType == ReminderTriggerType.AUTO && (inAppSent > 0 || notificationSent)) {
            store.markAutoRunCompleted(buildingId, nowMs)
        }

        val smsReadyCount = if (cleanRule.enableSmsQueue) targets.count { it.hasValidSmsPhone } else 0
        val summary = buildString {
            val prefix = if (triggerType == ReminderTriggerType.AUTO) "یادآور خودکار: " else ""
            append(prefix)
            when {
                inAppSent > 0 && notificationSent ->
                    append("پیام درون‌برنامه‌ای برای ${PersianDateUtil.formatInt(inAppSent)} واحد و اعلان خلاصه ارسال شد.")
                inAppSent > 0 ->
                    append("پیام درون‌برنامه‌ای برای ${PersianDateUtil.formatInt(inAppSent)} واحد ارسال شد.")
                notificationSent ->
                    append("اعلان یادآوری برای ${PersianDateUtil.formatInt(targets.size)} واحد ثبت شد.")
                else ->
                    append("ارسال درون‌برنامه‌ای انجام نشد؛ تنظیمات کانال‌ها را بررسی کنید.")
            }
            if (smsReadyCount > 0) {
                append(" (${PersianDateUtil.formatInt(smsReadyCount)} واحد آماده ارسال پیامک)")
            }
            if (skippedCooldown > 0) {
                append(" • ${PersianDateUtil.formatInt(skippedCooldown)} واحد در دوره انتظار بود.")
            }
        }

        return ReminderDispatchResult(
            inAppSentCount = inAppSent,
            notificationSent = notificationSent,
            smsQueuedUnits = smsReadyCount,
            skippedCooldownCount = skippedCooldown,
            logsRecorded = newLogs.size,
            summaryMessage = summary
        )
    }

    fun openSmsForCandidate(
        context: Context,
        buildingId: String,
        candidate: OverdueReminderCandidate,
        store: OverdueReminderStore,
        triggerType: ReminderTriggerType = ReminderTriggerType.MANUAL,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val phones = candidate.recipients
            .map { it.sanitizedPhone }
            .filter { it.length >= 7 }
            .distinct()
        val opened = if (phones.size > 1) {
            try {
                val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("smsto:${phones.joinToString(";")}")
                    putExtra("sms_body", candidate.messageText)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(smsIntent)
                true
            } catch (_: Throwable) {
                DebtReminderHelper.shareReminderText(context, candidate.messageText)
            }
        } else {
            DebtReminderHelper.openSmsReminder(
                context = context,
                phoneNumber = phones.firstOrNull().orEmpty(),
                message = candidate.messageText
            )
        }
        val jalaliNow = PersianDateUtil.nowJalaliDateTime()
        val logs = candidate.recipients.map { rec ->
            ReminderLogEntry(
                buildingId = buildingId,
                unitId = candidate.unit.id,
                unitNumber = candidate.unit.unitNumber,
                recipientName = rec.name,
                recipientPhone = rec.phone,
                channel = ReminderChannel.SMS_INTENT,
                amountDue = rec.amountDue,
                lateFeeAmount = candidate.lateFee,
                includedExpensesTotal = candidate.expensesTotal,
                messagePreview = candidate.messageText,
                triggerType = triggerType,
                status = if (opened) ReminderDispatchStatus.QUEUED_SMS else ReminderDispatchStatus.SKIPPED,
                jalaliDateTime = jalaliNow,
                timestamp = nowMs
            )
        }
        store.recordLogsBatch(buildingId, logs)
        return opened
    }

    fun openBulkSmsForCandidates(
        context: Context,
        buildingId: String,
        buildingName: String,
        candidates: List<OverdueReminderCandidate>,
        policy: BuildingFinancePolicy?,
        rule: OverdueReminderRule,
        expenses: List<ExpenseEntity>,
        store: OverdueReminderStore,
        formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (candidates.isEmpty()) return false
        val message = buildBulkReminderMessage(buildingName, candidates, policy, rule, expenses, formatCurrency)
        val uniquePhones = candidates
            .flatMap { cand -> cand.recipients.map { it.sanitizedPhone } }
            .filter { it.length >= 7 }
            .distinct()
        val opened = if (uniquePhones.isNotEmpty()) {
            try {
                val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("smsto:${uniquePhones.joinToString(";")}")
                    putExtra("sms_body", message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(smsIntent)
                true
            } catch (_: Throwable) {
                DebtReminderHelper.shareReminderText(context, message)
            }
        } else {
            DebtReminderHelper.shareReminderText(context, message)
        }
        val jalaliNow = PersianDateUtil.nowJalaliDateTime()
        val logs = candidates.map { cand ->
            ReminderLogEntry(
                buildingId = buildingId,
                unitId = cand.unit.id,
                unitNumber = cand.unit.unitNumber,
                recipientName = cand.unit.residentName,
                recipientPhone = cand.recipients.firstOrNull()?.phone ?: cand.unit.residentPhone,
                channel = ReminderChannel.BULK_SMS,
                amountDue = cand.baseDebt,
                lateFeeAmount = cand.lateFee,
                includedExpensesTotal = cand.expensesTotal,
                messagePreview = message,
                triggerType = ReminderTriggerType.MANUAL,
                status = if (opened) ReminderDispatchStatus.QUEUED_SMS else ReminderDispatchStatus.SKIPPED,
                jalaliDateTime = jalaliNow,
                timestamp = nowMs
            )
        }
        store.recordLogsBatch(buildingId, logs)
        return opened
    }
}
