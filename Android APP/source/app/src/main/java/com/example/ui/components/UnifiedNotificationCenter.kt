package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AnnouncementEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.PartWarrantyRecord
import com.example.data.repository.WarrantyStatus
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.ui.viewmodel.UserRole
import com.example.util.PersianDateUtil
import com.example.util.ScheduledServiceStatus
import com.example.util.TicketingIntelligenceEngine

enum class NotificationCategory(val label: String) {
    FINANCE("مالی"),
    MAINTENANCE("تعمیرات"),
    COMMUNITY("اطلاعیه و واحدها")
}

enum class NotificationSeverity(val label: String) {
    HIGH("فوری"),
    MEDIUM("مهم"),
    INFO("اطلاع")
}

enum class NotificationTargetAction {
    OPEN_FINANCE,
    OPEN_OVERDUE_REMINDERS,
    OPEN_UNITS,
    OPEN_TICKETS,
    OPEN_REPAIR_ORDERS,
    OPEN_SCHEDULED_SERVICES,
    OPEN_WARRANTIES,
    OPEN_ANNOUNCEMENTS,
    OPEN_POLLS,
    OPEN_MESSAGES
}

data class UnifiedNotificationItem(
    val id: String,
    val category: NotificationCategory,
    val title: String,
    val subtitle: String,
    val severity: NotificationSeverity,
    val actionLabel: String,
    val targetAction: NotificationTargetAction,
    val timeLabel: String = "",
    val fingerprint: String = "$id|$title|$subtitle"
)

fun UnifiedNotificationItem.isReadIn(readFingerprints: Map<String, String>): Boolean {
    return readFingerprints[id] == fingerprint
}

object UnifiedNotificationAggregator {
    fun buildItems(
        role: UserRole,
        pendingUnits: List<UnitEntity>,
        pendingPayments: List<PaymentReceiptEntity>,
        debtorUnitsCount: Int,
        residentUnitDebt: Long,
        tickets: List<MaintenanceTicketEntity>,
        repairOrders: List<RepairOrderEntity>,
        scheduledServices: List<ScheduledServiceEntity>,
        warranties: List<PartWarrantyRecord>,
        announcements: List<AnnouncementEntity>,
        activePollsCount: Int,
        unreadMessagesCount: Int,
        formatCurrency: (Long) -> String,
        serviceReminderDaysBefore: Int = 7,
        warrantyAlertDaysBefore: Int = 30,
        unreadAnnouncementsCount: Int = 0,
        unreadOrderChatCount: Int = 0
    ): List<UnifiedNotificationItem> {
        val items = mutableListOf<UnifiedNotificationItem>()
        val today = PersianDateUtil.currentJalaliDate()
        val todayLabel = PersianDateUtil.toPersianDigits(PersianDateUtil.todayJalali())

        if (role == UserRole.MANAGER) {
            if (pendingUnits.isNotEmpty()) {
                val unitNumbers = pendingUnits.take(3).joinToString("، ") { PersianDateUtil.formatInt(it.unitNumber) }
                items += UnifiedNotificationItem(
                    id = "pending_units",
                    category = NotificationCategory.COMMUNITY,
                    title = "${PersianDateUtil.formatInt(pendingUnits.size)} درخواست عضویت واحد در انتظار تأیید",
                    subtitle = "واحدهای در صف بررسی: $unitNumbers${if (pendingUnits.size > 3) " و سایر واحدها" else ""}",
                    severity = NotificationSeverity.HIGH,
                    actionLabel = "بررسی واحدها",
                    targetAction = NotificationTargetAction.OPEN_UNITS,
                    timeLabel = todayLabel
                )
            }
            if (pendingPayments.isNotEmpty()) {
                items += UnifiedNotificationItem(
                    id = "pending_payments",
                    category = NotificationCategory.FINANCE,
                    title = "${PersianDateUtil.formatInt(pendingPayments.size)} فیش پرداختی منتظر تأیید",
                    subtitle = "مجموع در انتظار بررسی: ${formatCurrency(pendingPayments.sumOf { it.amount })}",
                    severity = NotificationSeverity.HIGH,
                    actionLabel = "تأیید فیش‌ها",
                    targetAction = NotificationTargetAction.OPEN_FINANCE,
                    timeLabel = pendingPayments.firstOrNull()?.dateTime?.take(10)?.let(PersianDateUtil::toPersianDigits).orEmpty()
                )
            }
            if (debtorUnitsCount > 0) {
                items += UnifiedNotificationItem(
                    id = "overdue_debtors",
                    category = NotificationCategory.FINANCE,
                    title = "${PersianDateUtil.formatInt(debtorUnitsCount)} واحد دارای بدهی شارژ",
                    subtitle = "می‌توانید یادآور پیامکی یا درون‌برنامه‌ای ارسال کنید.",
                    severity = NotificationSeverity.MEDIUM,
                    actionLabel = "ارسال یادآور",
                    targetAction = NotificationTargetAction.OPEN_OVERDUE_REMINDERS,
                    timeLabel = todayLabel
                )
            }
        } else if (role == UserRole.RESIDENT) {
            if (residentUnitDebt > 0L) {
                items += UnifiedNotificationItem(
                    id = "resident_debt",
                    category = NotificationCategory.FINANCE,
                    title = "مانده بدهی شارژ واحد: ${formatCurrency(residentUnitDebt)}",
                    subtitle = "لطفاً برای جلوگیری از دیرکرد، فیش پرداختی خود را ثبت کنید.",
                    severity = NotificationSeverity.HIGH,
                    actionLabel = "پرداخت شارژ",
                    targetAction = NotificationTargetAction.OPEN_FINANCE,
                    timeLabel = todayLabel
                )
            }
            if (pendingPayments.isNotEmpty()) {
                items += UnifiedNotificationItem(
                    id = "resident_pending_payments",
                    category = NotificationCategory.FINANCE,
                    title = "${PersianDateUtil.formatInt(pendingPayments.size)} فیش شما در انتظار بررسی مدیر است",
                    subtitle = "پس از تأیید، موجودی بدهی واحد به‌روزرسانی می‌شود.",
                    severity = NotificationSeverity.INFO,
                    actionLabel = "مشاهده پرداخت‌ها",
                    targetAction = NotificationTargetAction.OPEN_FINANCE,
                    timeLabel = pendingPayments.firstOrNull()?.dateTime?.take(10)?.let(PersianDateUtil::toPersianDigits).orEmpty()
                )
            }
        }

        val urgentTickets = tickets.count {
            val st = it.status.uppercase()
            !st.contains("RESOLV") && !st.contains("CLOSED") && it.priority.uppercase() in listOf("HIGH", "URGENT", "CRITICAL")
        }
        val openTickets = tickets.count {
            val st = it.status.uppercase()
            !st.contains("RESOLV") && !st.contains("CLOSED")
        }
        if (openTickets > 0) {
            val latestTicketDate = tickets.firstOrNull {
                val st = it.status.uppercase()
                !st.contains("RESOLV") && !st.contains("CLOSED")
            }?.createdDate?.let(PersianDateUtil::toPersianDigits).orEmpty()
            items += UnifiedNotificationItem(
                id = "open_tickets",
                category = NotificationCategory.MAINTENANCE,
                title = "${PersianDateUtil.formatInt(openTickets)} گزارش خرابی باز" +
                    if (urgentTickets > 0) " (${PersianDateUtil.formatInt(urgentTickets)} فوری)" else "",
                subtitle = "وضعیت و مراحل پیگیری تیکت‌ها را بررسی کنید.",
                severity = if (urgentTickets > 0) NotificationSeverity.HIGH else NotificationSeverity.MEDIUM,
                actionLabel = "مشاهده گزارش‌ها",
                targetAction = NotificationTargetAction.OPEN_TICKETS,
                timeLabel = latestTicketDate
            )
        }

        val quotedOrders = repairOrders.count { it.status == RepairOrderStatus.QUOTED }
        if (quotedOrders > 0) {
            items += UnifiedNotificationItem(
                id = "quoted_orders",
                category = NotificationCategory.MAINTENANCE,
                title = "${PersianDateUtil.formatInt(quotedOrders)} سفارش تعمیر منتظر تأیید پیش‌فاکتور",
                subtitle = "هزینه برآوردی جهت شروع عملیات نیاز به تأیید دارد.",
                severity = NotificationSeverity.MEDIUM,
                actionLabel = "بررسی سفارش",
                targetAction = NotificationTargetAction.OPEN_REPAIR_ORDERS,
                timeLabel = todayLabel
            )
        }

        val overdueServices = scheduledServices.count {
            TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = serviceReminderDaysBefore) == ScheduledServiceStatus.OVERDUE
        }
        val dueSoonServices = scheduledServices.count {
            TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = serviceReminderDaysBefore) == ScheduledServiceStatus.DUE_SOON
        }
        val dueServices = overdueServices + dueSoonServices
        if (dueServices > 0) {
            val detailText = when {
                overdueServices > 0 && dueSoonServices > 0 ->
                    "${PersianDateUtil.formatInt(overdueServices)} موعدگذشته و ${PersianDateUtil.formatInt(dueSoonServices)} در آستانه موعد (${PersianDateUtil.formatInt(serviceReminderDaysBefore)} روزه)"
                overdueServices > 0 ->
                    "${PersianDateUtil.formatInt(overdueServices)} سرویس از موعد گذشته و نیاز به پیگیری فوری دارد."
                else ->
                    "موعد این سرویس‌ها طی ${PersianDateUtil.formatInt(serviceReminderDaysBefore)} روز آینده می‌رسد."
            }
            items += UnifiedNotificationItem(
                id = "due_services",
                category = NotificationCategory.MAINTENANCE,
                title = "${PersianDateUtil.formatInt(dueServices)} سرویس دوره‌ای نیازمند توجه",
                subtitle = detailText,
                severity = if (overdueServices > 0) NotificationSeverity.HIGH else NotificationSeverity.MEDIUM,
                actionLabel = "تقویم سرویس‌ها",
                targetAction = NotificationTargetAction.OPEN_SCHEDULED_SERVICES,
                timeLabel = todayLabel
            )
        }

        val expiringWarranties = warranties.count {
            it.evaluateStatus(today, warrantyAlertDaysBefore) != WarrantyStatus.ACTIVE
        }
        if (expiringWarranties > 0) {
            items += UnifiedNotificationItem(
                id = "expiring_warranties",
                category = NotificationCategory.MAINTENANCE,
                title = "${PersianDateUtil.formatInt(expiringWarranties)} قطعه با گارانتی نزدیک پایان یا منقضی",
                subtitle = "بازه هشدار گارانتی: ${PersianDateUtil.formatInt(warrantyAlertDaysBefore)} روز مانده به انقضا",
                severity = NotificationSeverity.MEDIUM,
                actionLabel = "گارانتی قطعات",
                targetAction = NotificationTargetAction.OPEN_WARRANTIES,
                timeLabel = todayLabel
            )
        }

        if (unreadOrderChatCount > 0) {
            items += UnifiedNotificationItem(
                id = "unread_order_chat",
                category = NotificationCategory.MAINTENANCE,
                title = "${PersianDateUtil.formatInt(unreadOrderChatCount)} پیام جدید در گفتگوی سفارش‌ها",
                subtitle = "پیام‌های خوانده‌نشده مربوط به هماهنگی تعمیرات را بررسی و پاسخ دهید.",
                severity = NotificationSeverity.MEDIUM,
                actionLabel = "مشاهده سفارش‌ها",
                targetAction = NotificationTargetAction.OPEN_REPAIR_ORDERS,
                timeLabel = todayLabel
            )
        }

        if (unreadMessagesCount > 0) {
            items += UnifiedNotificationItem(
                id = "unread_messages",
                category = NotificationCategory.COMMUNITY,
                title = "${PersianDateUtil.formatInt(unreadMessagesCount)} پیام خوانده‌نشده در گفتگوی مستقیم",
                subtitle = "پیام‌های جدید ساکنین و مدیریت را پاسخ دهید.",
                severity = NotificationSeverity.MEDIUM,
                actionLabel = "باز کردن گفتگو",
                targetAction = NotificationTargetAction.OPEN_MESSAGES,
                timeLabel = todayLabel
            )
        }

        if (activePollsCount > 0) {
            items += UnifiedNotificationItem(
                id = "active_polls",
                category = NotificationCategory.COMMUNITY,
                title = "${PersianDateUtil.formatInt(activePollsCount)} نظرسنجی فعال در ساختمان",
                subtitle = "در تصمیم‌گیری و مصوبات ساختمان مشارکت کنید.",
                severity = NotificationSeverity.INFO,
                actionLabel = "مشاهده نظرسنجی",
                targetAction = NotificationTargetAction.OPEN_POLLS
            )
        }

        if (role == UserRole.RESIDENT && unreadAnnouncementsCount > 0) {
            items += UnifiedNotificationItem(
                id = "unread_announcements",
                category = NotificationCategory.COMMUNITY,
                title = "${PersianDateUtil.formatInt(unreadAnnouncementsCount)} اطلاعیه خوانده‌نشده",
                subtitle = announcements.firstOrNull()?.title?.let { "جدیدترین: $it" } ?: "اطلاعیه‌های جدید ساختمان را مطالعه کنید.",
                severity = NotificationSeverity.MEDIUM,
                actionLabel = "مشاهده اطلاعیه‌ها",
                targetAction = NotificationTargetAction.OPEN_ANNOUNCEMENTS,
                timeLabel = announcements.firstOrNull()?.publishDate?.let(PersianDateUtil::toPersianDigits).orEmpty()
            )
        } else {
            announcements.firstOrNull()?.let { latest ->
                items += UnifiedNotificationItem(
                    id = "latest_announcement_${latest.id}",
                    category = NotificationCategory.COMMUNITY,
                    title = "آخرین اطلاعیه: ${latest.title}",
                    subtitle = latest.content.take(90),
                    severity = NotificationSeverity.INFO,
                    actionLabel = "تابلو اعلانات",
                    targetAction = NotificationTargetAction.OPEN_ANNOUNCEMENTS,
                    timeLabel = PersianDateUtil.toPersianDigits(latest.publishDate)
                )
            }
        }

        return items.sortedBy { it.severity.ordinal }
    }
}

@Composable
fun UnifiedNotificationCenterDialog(
    items: List<UnifiedNotificationItem>,
    onActionClick: (NotificationTargetAction) -> Unit,
    onDismiss: () -> Unit,
    readFingerprints: Map<String, String> = emptyMap(),
    onMarkRead: ((UnifiedNotificationItem) -> Unit)? = null,
    onMarkAllRead: ((List<UnifiedNotificationItem>) -> Unit)? = null,
    onResetReadState: (() -> Unit)? = null,
    roleLabel: String = "",
    buildingName: String = ""
) {
    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, UNREAD, FINANCE, MAINTENANCE, COMMUNITY
    var severityFilter by remember { mutableStateOf<NotificationSeverity?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val unreadItems = remember(items, readFingerprints) {
        items.filterNot { it.isReadIn(readFingerprints) }
    }
    val highCount = remember(unreadItems) { unreadItems.count { it.severity == NotificationSeverity.HIGH } }
    val mediumCount = remember(unreadItems) { unreadItems.count { it.severity == NotificationSeverity.MEDIUM } }
    val infoCount = remember(unreadItems) { unreadItems.count { it.severity == NotificationSeverity.INFO } }

    val filtered = remember(items, readFingerprints, selectedFilter, severityFilter, searchQuery) {
        val q = searchQuery.trim()
        items.filter { item ->
            val matchesCategory = when (selectedFilter) {
                "UNREAD" -> !item.isReadIn(readFingerprints)
                "FINANCE" -> item.category == NotificationCategory.FINANCE
                "MAINTENANCE" -> item.category == NotificationCategory.MAINTENANCE
                "COMMUNITY" -> item.category == NotificationCategory.COMMUNITY
                else -> true
            }
            val matchesSeverity = severityFilter == null || item.severity == severityFilter
            val matchesSearch = q.isBlank() ||
                item.title.contains(q, ignoreCase = true) ||
                item.subtitle.contains(q, ignoreCase = true) ||
                item.actionLabel.contains(q, ignoreCase = true)
            matchesCategory && matchesSeverity && matchesSearch
        }.sortedWith(
            compareBy<UnifiedNotificationItem> { if (it.isReadIn(readFingerprints)) 1 else 0 }
                .thenBy { it.severity.ordinal }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 540.dp)
                .heightIn(max = 760.dp)
                .testTag("unified_notification_center_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (unreadItems.isNotEmpty()) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "مرکز اعلان‌ها و هشدارها",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitleParts = buildList {
                                    if (buildingName.isNotBlank()) add(buildingName)
                                    if (roleLabel.isNotBlank()) add(roleLabel)
                                    add(
                                        if (unreadItems.isNotEmpty()) "${PersianDateUtil.formatInt(unreadItems.size)} خوانده‌نشده از ${PersianDateUtil.formatInt(items.size)}"
                                        else "همه اعلان‌ها خوانده شده‌اند"
                                    )
                                }
                                Text(
                                    text = subtitleParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (onMarkAllRead != null && unreadItems.isNotEmpty()) {
                            IconButton(
                                onClick = { onMarkAllRead(items) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("notif_mark_all_read_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DoneAll,
                                    contentDescription = "علامت‌گذاری همه به‌عنوان خوانده‌شده",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("notif_center_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "بستن مرکز اعلان‌ها",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Severity Summary Quick-Filter Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SeveritySummaryPill(
                            label = "فوری",
                            count = highCount,
                            container = StatusErrorContainer,
                            content = OnStatusErrorContainer,
                            accent = StatusError,
                            selected = severityFilter == NotificationSeverity.HIGH,
                            onClick = {
                                severityFilter = if (severityFilter == NotificationSeverity.HIGH) null else NotificationSeverity.HIGH
                            },
                            testTag = "notif_severity_high",
                            modifier = Modifier.weight(1f)
                        )
                        SeveritySummaryPill(
                            label = "مهم",
                            count = mediumCount,
                            container = StatusWarningContainer,
                            content = OnStatusWarningContainer,
                            accent = StatusWarning,
                            selected = severityFilter == NotificationSeverity.MEDIUM,
                            onClick = {
                                severityFilter = if (severityFilter == NotificationSeverity.MEDIUM) null else NotificationSeverity.MEDIUM
                            },
                            testTag = "notif_severity_medium",
                            modifier = Modifier.weight(1f)
                        )
                        SeveritySummaryPill(
                            label = "اطلاع",
                            count = infoCount,
                            container = StatusInfoContainer,
                            content = OnStatusInfoContainer,
                            accent = StatusInfo,
                            selected = severityFilter == NotificationSeverity.INFO,
                            onClick = {
                                severityFilter = if (severityFilter == NotificationSeverity.INFO) null else NotificationSeverity.INFO
                            },
                            testTag = "notif_severity_info",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Search
                    if (items.size >= 2 || searchQuery.isNotBlank()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("جستجو در اعلان‌ها و هشدارها...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = if (searchQuery.isNotBlank()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "پاک کردن جستجو")
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notification_search_input")
                        )
                    }

                    // Category Filters
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val chips = listOf(
                            "ALL" to "همه (${PersianDateUtil.formatInt(items.size)})",
                            "UNREAD" to "خوانده‌نشده (${PersianDateUtil.formatInt(unreadItems.size)})",
                            "FINANCE" to "مالی",
                            "MAINTENANCE" to "تعمیرات",
                            "COMMUNITY" to "اطلاعیه و واحدها"
                        )
                        chips.forEach { (key, label) ->
                            FilterChip(
                                selected = selectedFilter == key,
                                onClick = { selectedFilter = key },
                                label = { Text(label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("notif_filter_$key")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (items.isNotEmpty() && selectedFilter == "UNREAD") Icons.Default.CheckCircle else Icons.Default.NotificationsNone,
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp),
                                    tint = if (items.isNotEmpty() && selectedFilter == "UNREAD") StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = when {
                                        items.isEmpty() -> "در حال حاضر هیچ هشدار یا اعلان فعالی ندارید."
                                        selectedFilter == "UNREAD" -> "همه اعلان‌های شما بررسی شده‌اند."
                                        searchQuery.isNotBlank() -> "موردی مطابق عبارت جستجو یافت نشد."
                                        else -> "در این دسته‌بندی اعلان فعالی وجود ندارد."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f, fill = false),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                val isRead = item.isReadIn(readFingerprints)
                                NotificationAlertCard(
                                    item = item,
                                    isRead = isRead,
                                    onOpen = {
                                        onMarkRead?.invoke(item)
                                        onDismiss()
                                        onActionClick(item.targetAction)
                                    },
                                    onMarkRead = if (onMarkRead != null && !isRead) {
                                        { onMarkRead(item) }
                                    } else null
                                )
                            }
                        }
                    }
                }

                // Pinned Footer
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onResetReadState != null && readFingerprints.isNotEmpty()) {
                        TextButton(
                            onClick = onResetReadState,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("notif_reset_read_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("نمایش همه جدید", fontSize = 12.sp)
                        }
                    } else {
                        Text(
                            text = if (unreadItems.isNotEmpty()) "${PersianDateUtil.formatInt(unreadItems.size)} مورد نیازمند بررسی" else "همه موارد بررسی شد",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("بستن", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SeveritySummaryPill(
    label: String,
    count: Int,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    accent: androidx.compose.ui.graphics.Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) container else container.copy(alpha = 0.45f),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else accent.copy(alpha = 0.25f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = PersianDateUtil.formatInt(count),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = content
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = content.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NotificationAlertCard(
    item: UnifiedNotificationItem,
    isRead: Boolean,
    onOpen: () -> Unit,
    onMarkRead: (() -> Unit)?
) {
    val (bg, fg, accent) = when (item.severity) {
        NotificationSeverity.HIGH -> Triple(StatusErrorContainer, OnStatusErrorContainer, StatusError)
        NotificationSeverity.MEDIUM -> Triple(StatusWarningContainer, OnStatusWarningContainer, StatusWarning)
        NotificationSeverity.INFO -> Triple(StatusInfoContainer, OnStatusInfoContainer, StatusInfo)
    }
    val icon: ImageVector = when (item.targetAction) {
        NotificationTargetAction.OPEN_FINANCE, NotificationTargetAction.OPEN_OVERDUE_REMINDERS -> Icons.Default.Payments
        NotificationTargetAction.OPEN_UNITS -> Icons.Default.Apartment
        NotificationTargetAction.OPEN_SCHEDULED_SERVICES -> Icons.Default.EventRepeat
        NotificationTargetAction.OPEN_WARRANTIES -> Icons.Default.VerifiedUser
        NotificationTargetAction.OPEN_TICKETS, NotificationTargetAction.OPEN_REPAIR_ORDERS -> Icons.Default.Build
        NotificationTargetAction.OPEN_POLLS -> Icons.Default.HowToVote
        NotificationTargetAction.OPEN_MESSAGES -> Icons.Default.Forum
        NotificationTargetAction.OPEN_ANNOUNCEMENTS -> Icons.Default.Campaign
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isRead) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f) else bg.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (isRead) 1.dp else 1.2.dp,
            color = if (isRead) MaterialTheme.colorScheme.outlineVariant else accent.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("notif_item_${item.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isRead) MaterialTheme.colorScheme.surfaceVariant else bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = item.category.label,
                    tint = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant else fg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!isRead) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isRead) MaterialTheme.colorScheme.surfaceVariant else accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = item.severity.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant else accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        Text(
                            text = item.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (item.timeLabel.isNotBlank()) {
                        Text(
                            text = item.timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isRead) FontWeight.Medium else FontWeight.Bold,
                    color = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.actionLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (isRead) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = StatusSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "دیده‌شده",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (onMarkRead != null) {
                IconButton(
                    onClick = onMarkRead,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("notif_mark_read_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MarkEmailRead,
                        contentDescription = "علامت‌گذاری به‌عنوان خوانده‌شده",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
