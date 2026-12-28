package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.data.repository.MaintenanceAutomationSettings
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil
import com.example.util.ScheduledServiceStatus
import com.example.util.TicketingIntelligenceEngine

private val REMINDER_LEAD_DAY_OPTIONS = listOf(3, 5, 7, 14, 30)

/**
 * کارت مدیریت یادآور خودکار نگهداری پیشگیرانه در بالای تقویم شمسی سرویس‌های دوره‌ای
 */
@Composable
fun MaintenanceReminderAutomationCard(
    services: List<ScheduledServiceEntity>,
    settings: MaintenanceAutomationSettings,
    onOpenSettings: () -> Unit,
    onCheckAndSendNow: () -> Unit,
    onAddPresetsClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val leadDays = settings.serviceReminderDaysBefore
    val statuses = remember(services, leadDays) {
        services.map { it to TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = leadDays) }
    }
    val dueTotal = statuses.count {
        it.second == ScheduledServiceStatus.OVERDUE || it.second == ScheduledServiceStatus.DUE_SOON
    }
    val isActive = settings.enableServiceDueNotifications || settings.enableInAppMaintenanceBanner

    val accentColor = when {
        dueTotal > 0 -> StatusWarning
        isActive -> StatusSuccess
        else -> MaterialTheme.colorScheme.outline
    }
    val badgeBg = when {
        dueTotal > 0 -> StatusWarningContainer
        isActive -> StatusSuccessContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeFg = when {
        dueTotal > 0 -> OnStatusWarningContainer
        isActive -> OnStatusSuccessContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("maintenance_reminder_automation_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isActive) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                            contentDescription = "وضعیت یادآور خودکار نگهداری",
                            tint = badgeFg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "یادآور خودکار نگهداری دوره‌ای",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isActive) {
                                "ارسال هشدار ${PersianDateUtil.formatInt(leadDays)} روز قبل از موعد"
                            } else {
                                "یادآور خودکار غیرفعال است"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Text(
                        text = if (dueTotal > 0) "${PersianDateUtil.formatInt(dueTotal)} مورد در نوبت"
                        else if (isActive) "فعال" else "خاموش",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_maintenance_reminder_settings")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تنظیم یادآور", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Button(
                    onClick = onCheckAndSendNow,
                    shape = RoundedCornerShape(10.dp),
                    enabled = services.isNotEmpty(),
                    modifier = Modifier
                        .weight(1.1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_check_send_maintenance_reminder")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("بررسی و ارسال اعلان", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (services.isEmpty() && onAddPresetsClick != null) {
                TextButton(
                    onClick = onAddPresetsClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_reminder_card_add_presets")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("افزودن سریع برنامه آسانسور، موتورخانه و تأسیسات", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * کارت دسترسی سریع تقویم شمسی نگهداری دوره‌ای در داشبورد مدیر (خلاصه و عملیات)
 */
@Composable
fun ManagerMaintenanceCalendarQuickCard(
    services: List<ScheduledServiceEntity>,
    settings: MaintenanceAutomationSettings,
    onOpenCalendar: () -> Unit,
    onOpenReminderSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val leadDays = settings.serviceReminderDaysBefore
    val todayJalali = remember { PersianDateUtil.currentJalaliDate() }
    val monthName = remember(todayJalali.month) { PersianDateUtil.jalaliMonthName(todayJalali.month) }

    val overdueCount = remember(services, leadDays) {
        services.count {
            TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = leadDays) == ScheduledServiceStatus.OVERDUE
        }
    }
    val dueSoonCount = remember(services, leadDays) {
        services.count {
            TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = leadDays) == ScheduledServiceStatus.DUE_SOON
        }
    }

    val elevatorNext = remember(services) {
        services.filter { it.serviceCategory.equals(RepairServiceCategory.ELEVATOR, true) }
            .minByOrNull { it.nextDueTimestamp }
    }
    val hvacNext = remember(services) {
        services.filter { it.serviceCategory.equals(RepairServiceCategory.HVAC, true) }
            .minByOrNull { it.nextDueTimestamp }
    }
    val facilitiesNext = remember(services) {
        services.filter {
            it.serviceCategory.uppercase() in setOf(
                RepairServiceCategory.PLUMBING,
                RepairServiceCategory.ELECTRICAL,
                RepairServiceCategory.PARKING_GATE
            )
        }.minByOrNull { it.nextDueTimestamp }
    }

    val headerBadgeColor = when {
        overdueCount > 0 -> StatusErrorContainer to OnStatusErrorContainer
        dueSoonCount > 0 -> StatusWarningContainer to OnStatusWarningContainer
        services.isNotEmpty() -> StatusSuccessContainer to OnStatusSuccessContainer
        else -> StatusInfoContainer to StatusInfo
    }
    val headerBadgeText = when {
        overdueCount > 0 -> "${PersianDateUtil.formatInt(overdueCount)} موعدگذشته"
        dueSoonCount > 0 -> "${PersianDateUtil.formatInt(dueSoonCount)} نزدیک موعد"
        services.isNotEmpty() -> "همه به‌روز"
        else -> "تنظیم‌نشده"
    }

    val accentColor = when {
        overdueCount > 0 -> StatusError
        dueSoonCount > 0 -> StatusWarning
        services.isNotEmpty() -> StatusSuccess
        else -> MaterialTheme.colorScheme.primary
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.CARD,
        accentTint = accentColor,
        elevation = 5.dp,
        pressScale = 0.975f,
        onClick = onOpenCalendar,
        modifier = modifier
            .fillMaxWidth()
            .testTag("manager_maintenance_calendar_quick_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            accentColor.copy(alpha = 0.08f),
                            Color.Transparent,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.04f)
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            .size(40.dp)
                            .glassInnerWell(
                                shape = RoundedCornerShape(12.dp),
                                accentTint = accentColor
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "تقویم شمسی نگهداری دوره‌ای",
                            tint = accentColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تقویم شمسی سرویس‌های دوره‌ای",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$monthName ${PersianDateUtil.formatInt(todayJalali.year)} • یادآوری ${PersianDateUtil.formatInt(leadDays)} روز قبل",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(shape = RoundedCornerShape(10.dp), color = headerBadgeColor.first.copy(alpha = 0.90f)) {
                    Text(
                        text = headerBadgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = headerBadgeColor.second,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryCountdownMiniTile(
                    category = RepairServiceCategory.ELEVATOR,
                    label = "آسانسور",
                    service = elevatorNext,
                    dueSoonDays = leadDays,
                    modifier = Modifier.weight(1f)
                )
                CategoryCountdownMiniTile(
                    category = RepairServiceCategory.HVAC,
                    label = "موتورخانه",
                    service = hvacNext,
                    dueSoonDays = leadDays,
                    modifier = Modifier.weight(1f)
                )
                CategoryCountdownMiniTile(
                    category = RepairServiceCategory.PLUMBING,
                    label = "تأسیسات",
                    service = facilitiesNext,
                    dueSoonDays = leadDays,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenCalendar,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_shamsi_maintenance_calendar")
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "باز کردن تقویم شمسی",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenReminderSettings,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_dashboard_reminder_settings")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "یادآور خودکار",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryCountdownMiniTile(
    category: String,
    label: String,
    service: ScheduledServiceEntity?,
    dueSoonDays: Int,
    modifier: Modifier = Modifier
) {
    val status = service?.let {
        TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = dueSoonDays)
    }
    val accentTint = when (status) {
        ScheduledServiceStatus.OVERDUE -> StatusError
        ScheduledServiceStatus.DUE_SOON -> StatusWarning
        ScheduledServiceStatus.IN_ORDER -> StatusInfo
        ScheduledServiceStatus.UP_TO_DATE -> StatusSuccess
        null -> null
    }
    val fg = when (status) {
        ScheduledServiceStatus.OVERDUE -> StatusError
        ScheduledServiceStatus.DUE_SOON -> StatusWarning
        ScheduledServiceStatus.IN_ORDER -> StatusInfo
        ScheduledServiceStatus.UP_TO_DATE -> StatusSuccess
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val subText = if (service == null) {
        "ثبت‌نشده"
    } else {
        val diffDays = ((service.nextDueTimestamp - System.currentTimeMillis()) / TicketingIntelligenceEngine.ONE_DAY_MILLIS).toInt()
        when {
            !service.activeOrderId.isNullOrBlank() -> "در حال اجرا"
            diffDays < 0 -> "${PersianDateUtil.formatInt(-diffDays)} روز تأخیر"
            diffDays == 0 -> "امروز"
            else -> "${PersianDateUtil.formatInt(diffDays)} روز دیگر"
        }
    }

    Box(
        modifier = modifier.glassInnerWell(
            shape = RoundedCornerShape(14.dp),
            accentTint = accentTint
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = repairServiceCategoryIcon(category),
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subText,
                fontSize = 10.sp,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * پنجره تنظیمات یادآور خودکار نگهداری دوره‌ای (اعلان گوشی، بنر داشبورد و بازه پیش‌هشدار)
 */
@Composable
fun MaintenanceReminderSettingsDialog(
    currentSettings: MaintenanceAutomationSettings,
    services: List<ScheduledServiceEntity>,
    onSave: (MaintenanceAutomationSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var enablePush by remember(currentSettings) { mutableStateOf(currentSettings.enableServiceDueNotifications) }
    var enableBanner by remember(currentSettings) { mutableStateOf(currentSettings.enableInAppMaintenanceBanner) }
    var leadDays by remember(currentSettings) { mutableIntStateOf(currentSettings.serviceReminderDaysBefore) }

    val matchingServices = remember(services, leadDays) {
        services.filter {
            val st = TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = leadDays)
            st == ScheduledServiceStatus.OVERDUE || st == ScheduledServiceStatus.DUE_SOON
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 540.dp)
                .heightIn(max = 760.dp)
                .testTag("maintenance_reminder_settings_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "تنظیمات یادآور خودکار نگهداری",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "زمان‌بندی هشدار سرویس‌های آسانسور، موتورخانه و تأسیسات",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "اعلان خودکار گوشی",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ارسال نوتیفیکیشن هنگام نزدیک‌شدن یا گذشتن موعد سرویس",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = enablePush,
                                onCheckedChange = { enablePush = it },
                                modifier = Modifier.testTag("switch_service_push_reminder")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "بنر یادآور در داشبورد مدیر",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "نمایش کارت خلاصه سرویس‌های نزدیک به موعد در صفحه اصلی",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = enableBanner,
                                onCheckedChange = { enableBanner = it },
                                modifier = Modifier.testTag("switch_service_banner_reminder")
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "یادآوری چند روز قبل از موعد؟",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            REMINDER_LEAD_DAY_OPTIONS.forEach { days ->
                                FilterChip(
                                    selected = leadDays == days,
                                    onClick = { leadDays = days },
                                    label = {
                                        Text(
                                            text = "${PersianDateUtil.formatInt(days)} روز قبل",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("reminder_lead_days_$days")
                                )
                            }
                        }
                    }

                    // Live preview
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (matchingServices.isNotEmpty()) StatusWarningContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "پیش‌نمایش هشدارهای فعال با بازه ${PersianDateUtil.formatInt(leadDays)} روزه (${PersianDateUtil.formatInt(matchingServices.size)} مورد):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (matchingServices.isNotEmpty()) OnStatusWarningContainer else MaterialTheme.colorScheme.onSurface
                            )
                            if (matchingServices.isEmpty()) {
                                Text(
                                    text = "در حال حاضر هیچ سرویسی در این بازه زمانی نیاز به یادآوری ندارد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                matchingServices.take(5).forEach { svc ->
                                    Text(
                                        text = "• ${RepairServiceCategory.persianLabel(svc.serviceCategory)}: ${svc.title} (${TicketingIntelligenceEngine.formatRemainingOrOverdueLabel(svc)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnStatusWarningContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Pinned Footer
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = {
                            onSave(
                                currentSettings.copy(
                                    enableServiceDueNotifications = enablePush,
                                    enableInAppMaintenanceBanner = enableBanner,
                                    serviceReminderDaysBefore = leadDays
                                )
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("save_maintenance_reminder_settings_button")
                    ) {
                        Text("ذخیره تنظیمات", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
