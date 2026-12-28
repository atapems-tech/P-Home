package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import com.example.data.model.RepairServiceCategory
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RepairOrderStatus
import com.example.data.model.ScheduledServiceEntity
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
import com.example.util.PersianDateUtil.JalaliDate
import com.example.util.ScheduledServiceStatus
import com.example.util.TicketingIntelligenceEngine

@Composable
fun ShamsiScheduledServicesCalendarCard(
    services: List<ScheduledServiceEntity>,
    dueSoonDays: Int = TicketingIntelligenceEngine.DUE_SOON_DAYS,
    formatCurrency: ((Long) -> String)? = null,
    onServiceSelected: (ScheduledServiceEntity) -> Unit = {},
    onAddServiceClick: (() -> Unit)? = null,
    onOpenReminderSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val today = remember { PersianDateUtil.currentJalaliDate() }
    var viewYear by remember { mutableIntStateOf(today.year) }
    var viewMonth by remember { mutableIntStateOf(today.month) }
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }
    var selectedDay by remember(viewYear, viewMonth) {
        mutableStateOf(if (viewYear == today.year && viewMonth == today.month) today.day else null)
    }

    val isViewingCurrentMonth = viewYear == today.year && viewMonth == today.month

    val filteredServices = remember(services, selectedCategoryFilter) {
        when (selectedCategoryFilter) {
            "ELEVATOR" -> services.filter { it.serviceCategory.equals(RepairServiceCategory.ELEVATOR, true) }
            "HVAC" -> services.filter { it.serviceCategory.equals(RepairServiceCategory.HVAC, true) }
            "FACILITIES" -> services.filter {
                it.serviceCategory.uppercase() in setOf(
                    RepairServiceCategory.PLUMBING,
                    RepairServiceCategory.ELECTRICAL,
                    RepairServiceCategory.PARKING_GATE
                )
            }
            "GENERAL" -> services.filter { it.serviceCategory.equals(RepairServiceCategory.GENERAL, true) }
            else -> services
        }
    }

    val occurrencesByDay = remember(filteredServices, viewYear, viewMonth, dueSoonDays) {
        TicketingIntelligenceEngine.projectServiceOccurrencesForJalaliMonth(
            services = filteredServices,
            targetYear = viewYear,
            targetMonth = viewMonth,
            dueSoonDays = dueSoonDays
        )
    }

    val elevatorCount = remember(services) {
        services.count { it.serviceCategory.equals(RepairServiceCategory.ELEVATOR, true) }
    }
    val hvacCount = remember(services) {
        services.count { it.serviceCategory.equals(RepairServiceCategory.HVAC, true) }
    }
    val facilitiesCount = remember(services) {
        services.count {
            it.serviceCategory.uppercase() in setOf(
                RepairServiceCategory.PLUMBING,
                RepairServiceCategory.ELECTRICAL,
                RepairServiceCategory.PARKING_GATE
            )
        }
    }
    val monthEventCount = remember(occurrencesByDay) {
        occurrencesByDay.values.sumOf { it.size }
    }

    val daysInMonth = remember(viewYear, viewMonth) { PersianDateUtil.daysInJalaliMonth(viewYear, viewMonth) }
    val firstDayOffset = remember(viewYear, viewMonth) {
        PersianDateUtil.weekdayIndexSaturdayStart(JalaliDate(viewYear, viewMonth, 1))
    }
    val totalCells = remember(firstDayOffset, daysInMonth) {
        ((firstDayOffset + daysInMonth + 6) / 7) * 7
    }
    val monthName = remember(viewMonth) { PersianDateUtil.jalaliMonthName(viewMonth) }
    val weekdays = remember { listOf("ش", "ی", "د", "س", "چ", "پ", "ج") }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("shamsi_services_calendar_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "تقویم شمسی سرویس‌ها",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "تقویم سرویس‌های $monthName ${PersianDateUtil.formatInt(viewYear)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${PersianDateUtil.formatInt(monthEventCount)} نوبت در این ماه • یادآوری ${PersianDateUtil.formatInt(dueSoonDays)} روز قبل",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isViewingCurrentMonth) {
                        IconButton(
                            onClick = {
                                viewYear = today.year
                                viewMonth = today.month
                                selectedDay = today.day
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("calendar_today_button")
                        ) {
                            Icon(Icons.Default.Today, contentDescription = "بازگشت به امروز", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (onOpenReminderSettings != null) {
                        IconButton(
                            onClick = onOpenReminderSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("calendar_reminder_settings_button")
                        ) {
                            Icon(
                                Icons.Default.NotificationsActive,
                                contentDescription = "تنظیمات یادآور خودکار نگهداری",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (viewMonth == 1) {
                                viewMonth = 12
                                viewYear--
                            } else viewMonth--
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("calendar_prev_month_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "ماه قبل")
                    }
                    IconButton(
                        onClick = {
                            if (viewMonth == 12) {
                                viewMonth = 1
                                viewYear++
                            } else viewMonth++
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("calendar_next_month_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "ماه بعد")
                    }
                }
            }

            // Category focus chips for elevator / boiler room / facilities
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple("ALL", "همه (${PersianDateUtil.formatInt(services.size)})", "calendar_cat_all"),
                    Triple("ELEVATOR", "آسانسور (${PersianDateUtil.formatInt(elevatorCount)})", "calendar_cat_elevator"),
                    Triple("HVAC", "موتورخانه (${PersianDateUtil.formatInt(hvacCount)})", "calendar_cat_hvac"),
                    Triple("FACILITIES", "تأسیسات (${PersianDateUtil.formatInt(facilitiesCount)})", "calendar_cat_facilities")
                ).forEach { (key, label, tag) ->
                    FilterChip(
                        selected = selectedCategoryFilter == key,
                        onClick = { selectedCategoryFilter = key },
                        label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(tag)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                weekdays.forEach { dayLabel ->
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            for (row in 0 until (totalCells / 7)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayNum = cellIndex - firstDayOffset + 1
                        if (dayNum < 1 || dayNum > daysInMonth) {
                            Spacer(modifier = Modifier.weight(1f).height(44.dp))
                        } else {
                            val entries = occurrencesByDay[dayNum].orEmpty()
                            val hasActual = entries.any { !it.isProjected }
                            val isToday = viewYear == today.year && viewMonth == today.month && dayNum == today.day
                            val isSelected = selectedDay == dayNum
                            val dotColor: Color? = when {
                                entries.any { !it.isProjected && it.status == ScheduledServiceStatus.OVERDUE } -> StatusError
                                entries.any { !it.isProjected && it.status == ScheduledServiceStatus.DUE_SOON } -> StatusWarning
                                entries.any { !it.isProjected && it.status == ScheduledServiceStatus.IN_ORDER } -> StatusInfo
                                hasActual -> StatusSuccess
                                entries.isNotEmpty() -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                else -> null
                            }
                            val cellBg = when {
                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                dotColor != null && hasActual -> dotColor.copy(alpha = 0.14f)
                                dotColor != null -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                else -> Color.Transparent
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cellBg)
                                    .then(
                                        if (isToday) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                                        else Modifier
                                    )
                                    .clickable { selectedDay = dayNum }
                                    .testTag("calendar_day_$dayNum"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = PersianDateUtil.formatInt(dayNum),
                                        fontSize = 11.sp,
                                        fontWeight = if (isToday || isSelected || entries.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (dotColor != null) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        if (hasActual) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor)
                                                )
                                                if (entries.size > 1) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                                                    )
                                                }
                                            }
                                        } else {
                                            // Subtle hollow dot indicates projected future cycle
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .border(1.5.dp, dotColor, CircleShape)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legend row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendDot("موعدگذشته", StatusError, isHollow = false)
                CalendarLegendDot("نزدیک موعد", StatusWarning, isHollow = false)
                CalendarLegendDot("در حال اجرا", StatusInfo, isHollow = false)
                CalendarLegendDot("به‌روز", StatusSuccess, isHollow = false)
                CalendarLegendDot("پیش‌بینی دور بعدی", MaterialTheme.colorScheme.primary, isHollow = true)
            }

            val dayEntries = selectedDay?.let { occurrencesByDay[it] }.orEmpty()
            if (selectedDay != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (dayEntries.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "در تاریخ ${PersianDateUtil.formatInt(selectedDay!!)} $monthName سرویسی برنامه‌ریزی نشده است.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (onAddServiceClick != null) {
                            TextButton(
                                onClick = onAddServiceClick,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("calendar_empty_day_add_service")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("افزودن", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Text(
                        text = "سرویس‌های ${PersianDateUtil.formatInt(selectedDay!!)} $monthName (${PersianDateUtil.formatInt(dayEntries.size)} مورد):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    dayEntries.forEach { occ ->
                        val svc = occ.service
                        val (bg, fg, label) = if (occ.isProjected) {
                            Triple(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.onPrimaryContainer,
                                "پیش‌بینی دور بعدی"
                            )
                        } else when (occ.status) {
                            ScheduledServiceStatus.OVERDUE -> Triple(StatusErrorContainer, OnStatusErrorContainer, "موعدگذشته")
                            ScheduledServiceStatus.DUE_SOON -> Triple(StatusWarningContainer, OnStatusWarningContainer, "نزدیک موعد")
                            ScheduledServiceStatus.IN_ORDER -> Triple(StatusInfoContainer, OnStatusInfoContainer, "سفارش فعال")
                            ScheduledServiceStatus.UP_TO_DATE -> Triple(StatusSuccessContainer, OnStatusSuccessContainer, "به‌روز")
                        }
                        val catLabel = RepairServiceCategory.persianLabel(svc.serviceCategory)
                        val budgetText = if (svc.estimatedBudget > 0L && formatCurrency != null) {
                            " • ${formatCurrency(svc.estimatedBudget)}"
                        } else ""
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = bg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onServiceSelected(svc) }
                                .testTag("calendar_occurrence_${svc.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = repairServiceCategoryIcon(svc.serviceCategory),
                                        contentDescription = catLabel,
                                        modifier = Modifier.size(18.dp),
                                        tint = fg
                                    )
                                    Column {
                                        Text(
                                            text = svc.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = fg,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$catLabel • هر ${PersianDateUtil.formatInt(svc.intervalDays)} روز$budgetText",
                                            fontSize = 10.sp,
                                            color = fg.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = fg.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        color = fg,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(label: String, color: Color, isHollow: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (isHollow) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).border(1.5.dp, color, CircleShape))
        } else {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        }
        Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun TicketStatusTimeline(
    status: String,
    modifier: Modifier = Modifier
) {
    val upper = status.uppercase()
    val currentStep = when {
        upper.contains("RESOLV") || upper.contains("DONE") || upper.contains("CLOSED") -> 3
        upper.contains("PROGRESS") || upper.contains("ASSIGN") -> 2
        upper.contains("REVIEW") || upper.contains("UNDER") -> 1
        else -> 0
    }
    val steps = remember { listOf("ثبت‌شده", "بررسی مدیر", "در حال انجام", "انجام‌شده") }
    CompactPersianTimeline(
        steps = steps,
        currentStep = currentStep,
        modifier = modifier.testTag("ticket_status_timeline")
    )
}

@Composable
fun RepairOrderStatusTimeline(
    status: String,
    modifier: Modifier = Modifier
) {
    val upper = status.uppercase()
    if (upper == RepairOrderStatus.CANCELLED) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = StatusErrorContainer,
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = "این سفارش تعمیر لغو شده است.",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = OnStatusErrorContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        return
    }
    val currentStep = when (upper) {
        RepairOrderStatus.PAID -> 4
        RepairOrderStatus.COMPLETED -> 3
        RepairOrderStatus.APPROVED, RepairOrderStatus.DISPATCHED, RepairOrderStatus.IN_PROGRESS -> 2
        RepairOrderStatus.QUOTED -> 1
        else -> 0
    }
    val steps = remember { listOf("درخواست", "پیش‌فاکتور", "در حال اجرا", "تکمیل‌شده", "تسویه") }
    CompactPersianTimeline(
        steps = steps,
        currentStep = currentStep,
        modifier = modifier.testTag("repair_order_status_timeline")
    )
}

@Composable
private fun CompactPersianTimeline(
    steps: List<String>,
    currentStep: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        steps.forEachIndexed { index, label ->
            val isCompleted = index < currentStep
            val isCurrent = index == currentStep
            val circleColor = when {
                isCompleted -> StatusSuccess
                isCurrent -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val contentColor = when {
                isCompleted -> Color.White
                isCurrent -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.dp)
                            .background(
                                if (index == 0) Color.Transparent
                                else if (index <= currentStep) StatusSuccess
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(circleColor),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCompleted) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = contentColor, modifier = Modifier.size(12.dp))
                        } else {
                            Text(
                                text = PersianDateUtil.formatInt(index + 1),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = contentColor
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.dp)
                            .background(
                                if (index == steps.lastIndex) Color.Transparent
                                else if (index < currentStep) StatusSuccess
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = label,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    fontWeight = if (isCurrent || isCompleted) FontWeight.Bold else FontWeight.Normal,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else if (isCompleted) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
