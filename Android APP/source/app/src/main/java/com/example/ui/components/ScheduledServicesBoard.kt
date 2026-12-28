package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.data.repository.MaintenanceAutomationSettings
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusInfoContainer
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

@Composable
fun ScheduledServicesBoard(
    services: List<ScheduledServiceEntity>,
    isManagerMode: Boolean,
    formatCurrency: (Long) -> String,
    maintenanceSettings: MaintenanceAutomationSettings = MaintenanceAutomationSettings(),
    onOpenReminderSettings: (() -> Unit)? = null,
    onCheckAndSendReminders: (() -> Unit)? = null,
    onAddCustomServiceClick: () -> Unit = {},
    onAddPresetsClick: () -> Unit = {},
    onEditServiceClick: (ScheduledServiceEntity) -> Unit = {},
    onDeleteServiceClick: (ScheduledServiceEntity) -> Unit = {},
    onTriggerOrderClick: (ScheduledServiceEntity) -> Unit = {},
    onTriggerAllOverdueClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var filterKey by remember { mutableStateOf("ALL") }
    var categoryFilter by remember { mutableStateOf("ALL") }
    var showCalendar by remember { mutableStateOf(true) }
    val leadDays = maintenanceSettings.serviceReminderDaysBefore

    val enriched = remember(services, leadDays) {
        services.map { service ->
            service to TicketingIntelligenceEngine.evaluateScheduledServiceStatus(service, dueSoonDays = leadDays)
        }
    }

    val overdueCount = enriched.count { it.second == ScheduledServiceStatus.OVERDUE }
    val dueSoonCount = enriched.count { it.second == ScheduledServiceStatus.DUE_SOON }
    val healthyOrActiveCount = enriched.count {
        it.second == ScheduledServiceStatus.UP_TO_DATE || it.second == ScheduledServiceStatus.IN_ORDER
    }

    val filtered = remember(enriched, filterKey, categoryFilter) {
        enriched.filter { (service, status) ->
            val matchesStatus = when (filterKey) {
                "ACTION" -> status == ScheduledServiceStatus.OVERDUE || status == ScheduledServiceStatus.DUE_SOON
                "IN_ORDER" -> status == ScheduledServiceStatus.IN_ORDER
                "UP_TO_DATE" -> status == ScheduledServiceStatus.UP_TO_DATE
                else -> true
            }
            val matchesCategory = when (categoryFilter) {
                "ELEVATOR" -> service.serviceCategory.equals(RepairServiceCategory.ELEVATOR, true)
                "HVAC" -> service.serviceCategory.equals(RepairServiceCategory.HVAC, true)
                "FACILITIES" -> service.serviceCategory.uppercase() in setOf(
                    RepairServiceCategory.PLUMBING,
                    RepairServiceCategory.ELECTRICAL,
                    RepairServiceCategory.PARKING_GATE
                )
                else -> true
            }
            matchesStatus && matchesCategory
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RepairKpiCard("موعدگذشته", "${PersianDateUtil.formatInt(overdueCount)} مورد", StatusError, Modifier.weight(1f))
            RepairKpiCard("نزدیک موعد", "${PersianDateUtil.formatInt(dueSoonCount)} مورد", StatusWarning, Modifier.weight(1f))
            RepairKpiCard("به‌روز / فعال", "${PersianDateUtil.formatInt(healthyOrActiveCount)} مورد", StatusSuccess, Modifier.weight(1.1f))
        }

        if (isManagerMode) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddCustomServiceClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("add_scheduled_service_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("سرویس دلخواه", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onAddPresetsClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_preset_services_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("بسته استاندارد", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "ALL" to "همه (${PersianDateUtil.formatInt(services.size)})",
                "ACTION" to "نیازمند اقدام (${PersianDateUtil.formatInt(overdueCount + dueSoonCount)})",
                "IN_ORDER" to "در حال اجرا",
                "UP_TO_DATE" to "به‌روز"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = filterKey == key,
                    onClick = { filterKey = key },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            FilterChip(
                selected = categoryFilter == "ELEVATOR",
                onClick = { categoryFilter = if (categoryFilter == "ELEVATOR") "ALL" else "ELEVATOR" },
                label = { Text("آسانسور") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("services_filter_elevator")
            )
            FilterChip(
                selected = categoryFilter == "HVAC",
                onClick = { categoryFilter = if (categoryFilter == "HVAC") "ALL" else "HVAC" },
                label = { Text("موتورخانه") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("services_filter_hvac")
            )
            FilterChip(
                selected = categoryFilter == "FACILITIES",
                onClick = { categoryFilter = if (categoryFilter == "FACILITIES") "ALL" else "FACILITIES" },
                label = { Text("تأسیسات") },
                modifier = Modifier.heightIn(min = 48.dp).testTag("services_filter_facilities")
            )
            FilterChip(
                selected = showCalendar,
                onClick = { showCalendar = !showCalendar },
                leadingIcon = {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(if (showCalendar) "پنهان کردن تقویم" else "تقویم شمسی") },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("toggle_services_calendar_chip")
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isManagerMode && overdueCount > 0 && onTriggerAllOverdueClick != null) {
                item(key = "overdue_services_alert_banner") {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        tier = GlassTier.CARD,
                        accentTint = StatusError,
                        elevation = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("overdue_services_alert_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = StatusErrorContainer
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "هشدار سرویس موعدگذشته",
                                        tint = OnStatusErrorContainer,
                                        modifier = Modifier.padding(8.dp).size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${PersianDateUtil.formatInt(overdueCount)} سرویس دوره‌ای موعدگذشته نیاز به اقدام فوری دارد",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusError
                                    )
                                    Text(
                                        text = "با یک لمس، برای همه سرویس‌های معوق بدون سفارش فعال، دستور کار فوری صادر و به متخصصین ارسال می‌شود.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = onTriggerAllOverdueClick,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("trigger_all_overdue_services_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("صدور سفارش برای همه", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            if (isManagerMode && onOpenReminderSettings != null && onCheckAndSendReminders != null) {
                item(key = "maintenance_reminder_card") {
                    MaintenanceReminderAutomationCard(
                        services = services,
                        settings = maintenanceSettings,
                        onOpenSettings = onOpenReminderSettings,
                        onCheckAndSendNow = onCheckAndSendReminders,
                        onAddPresetsClick = onAddPresetsClick
                    )
                }
            }
            if (showCalendar) {
                item(key = "shamsi_calendar_card") {
                    ShamsiScheduledServicesCalendarCard(
                        services = services,
                        dueSoonDays = leadDays,
                        formatCurrency = formatCurrency,
                        onServiceSelected = { svc ->
                            if (isManagerMode) onEditServiceClick(svc)
                        },
                        onAddServiceClick = if (isManagerMode) onAddCustomServiceClick else null,
                        onOpenReminderSettings = if (isManagerMode) onOpenReminderSettings else null
                    )
                }
            }
            if (filtered.isEmpty()) {
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        tier = GlassTier.CARD,
                        elevation = 4.dp,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventRepeat,
                                contentDescription = "تقویم نگهداری پیشگیرانه",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = stringResource(R.string.empty_scheduled_services_message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isManagerMode) {
                                Button(
                                    onClick = onAddPresetsClick,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("انتخاب از سرویس‌های استاندارد آپارتمان", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                items(filtered, key = { it.first.id }) { (service, status) ->
                    ScheduledServiceItemCard(
                        service = service,
                        status = status,
                        isManagerMode = isManagerMode,
                        formatCurrency = formatCurrency,
                        onEditClick = { onEditServiceClick(service) },
                        onDeleteClick = { onDeleteServiceClick(service) },
                        onTriggerOrderClick = { onTriggerOrderClick(service) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduledServiceItemCard(
    service: ScheduledServiceEntity,
    status: ScheduledServiceStatus,
    isManagerMode: Boolean,
    formatCurrency: (Long) -> String,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onTriggerOrderClick: () -> Unit
) {
    val (badgeBg, badgeFg, statusLabel) = when (status) {
        ScheduledServiceStatus.OVERDUE -> Triple(StatusErrorContainer, OnStatusErrorContainer, "موعدگذشته")
        ScheduledServiceStatus.DUE_SOON -> Triple(StatusWarningContainer, OnStatusWarningContainer, "نزدیک موعد")
        ScheduledServiceStatus.IN_ORDER -> Triple(StatusInfoContainer, OnStatusInfoContainer, "سفارش فعال")
        ScheduledServiceStatus.UP_TO_DATE -> Triple(StatusSuccessContainer, OnStatusSuccessContainer, "به‌روز")
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = GlassTier.CARD,
        accentTint = badgeFg.takeIf { status == ScheduledServiceStatus.OVERDUE || status == ScheduledServiceStatus.DUE_SOON },
        elevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scheduled_service_card_${service.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = repairServiceCategoryIcon(service.serviceCategory),
                        contentDescription = RepairServiceCategory.persianLabel(service.serviceCategory),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = service.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                    Text(
                        text = statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "دوره تناوب: هر ${PersianDateUtil.formatInt(service.intervalDays)} روز • ${PersianDateUtil.toPersianDigits(TicketingIntelligenceEngine.formatRemainingOrOverdueLabel(service))}",
                style = MaterialTheme.typography.labelMedium,
                color = if (status == ScheduledServiceStatus.OVERDUE) StatusError else MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )

            if (service.vendorName.isNotBlank() || service.estimatedBudget > 0L) {
                val budgetPart = if (service.estimatedBudget > 0L) "برآورد: ${formatCurrency(service.estimatedBudget)}" else ""
                val vendorPart = if (service.vendorName.isNotBlank()) "پیمانکار: ${service.vendorName}" else ""
                Text(
                    text = listOf(vendorPart, budgetPart).filter { it.isNotBlank() }.joinToString(" | "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (service.lastCompletedOrderCode.isNotBlank()) {
                Text(
                    text = "آخرین سرویس انجام‌شده: ${service.lastCompletedOrderCode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusSuccess,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (service.notes.isNotBlank()) {
                Text(
                    text = service.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isManagerMode) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (service.activeOrderId.isNullOrBlank()) {
                        Button(
                            onClick = onTriggerOrderClick,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("trigger_scheduled_order_${service.id}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ثبت دستور کار سرویس", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusInfoContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Build, contentDescription = null, tint = StatusInfo, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "سفارش فعال در بخش سفارش‌ها باز است",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnStatusInfoContainer
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "ویرایش سرویس دوره‌ای")
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف سرویس دوره‌ای", tint = StatusError)
                    }
                }
            }
        }
    }
}
