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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.PersianDateUtil
import com.example.util.PersianDateUtil.JalaliDate

/**
 * گزینه‌های میانبر انتخاب سریع تاریخ شمسی.
 */
data class ShamsiDatePreset(
    val label: String,
    val resolveDate: (today: JalaliDate) -> JalaliDate
)

object ShamsiDatePresets {
    val standard: List<ShamsiDatePreset> = listOf(
        ShamsiDatePreset("امروز") { it },
        ShamsiDatePreset("دیروز") { PersianDateUtil.addDaysToJalali(it, -1) },
        ShamsiDatePreset("اول ماه") { JalaliDate(it.year, it.month, 1) },
        ShamsiDatePreset("آخر ماه") {
            JalaliDate(it.year, it.month, PersianDateUtil.daysInJalaliMonth(it.year, it.month))
        }
    )

    val future: List<ShamsiDatePreset> = listOf(
        ShamsiDatePreset("امروز") { it },
        ShamsiDatePreset("فردا") { PersianDateUtil.addDaysToJalali(it, 1) },
        ShamsiDatePreset("۳ روز بعد") { PersianDateUtil.addDaysToJalali(it, 3) },
        ShamsiDatePreset("۷ روز بعد") { PersianDateUtil.addDaysToJalali(it, 7) },
        ShamsiDatePreset("۱۴ روز بعد") { PersianDateUtil.addDaysToJalali(it, 14) }
    )
}

/**
 * فیلد انتخابی تاریخ شمسی (بدون تایپ آزاد). با لمس، تقویم تعاملی شمسی باز می‌شود.
 */
@Composable
fun PersianDatePickerField(
    label: String,
    value: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "انتخاب تاریخ شمسی",
    presets: List<ShamsiDatePreset> = ShamsiDatePresets.standard,
    clearable: Boolean = false
) {
    var showPicker by remember { mutableStateOf(false) }
    val hasValue = value.isNotBlank()
    val displayText = if (hasValue) PersianDateUtil.toPersianDigits(value) else placeholder

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { showPicker = true },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (showPicker) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (hasValue) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (hasValue) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (clearable && hasValue) {
                IconButton(
                    onClick = { onDateSelected("") }
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "پاک کردن تاریخ",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "باز کردن تقویم شمسی",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showPicker) {
        PersianDatePickerDialog(
            title = label.removeSuffix("*").trim(),
            initialDate = PersianDateUtil.parseJalaliDate(value) ?: PersianDateUtil.currentJalaliDate(),
            presets = presets,
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                onDateSelected(PersianDateUtil.formatJalaliDate(picked))
                showPicker = false
            }
        )
    }
}

/**
 * دیالوگ تقویم انتخابی شمسی با نمایش روزهای هفته، انتخاب ماه و سال و میانبرهای سریع.
 */
@Composable
fun PersianDatePickerDialog(
    title: String,
    initialDate: JalaliDate = PersianDateUtil.currentJalaliDate(),
    presets: List<ShamsiDatePreset> = ShamsiDatePresets.standard,
    onDismiss: () -> Unit,
    onConfirm: (JalaliDate) -> Unit
) {
    val today = remember { PersianDateUtil.currentJalaliDate() }
    var selectedDate by remember { mutableStateOf(initialDate) }
    var displayYear by remember { mutableIntStateOf(initialDate.year) }
    var displayMonth by remember { mutableIntStateOf(initialDate.month) }
    var showMonthYearSelector by remember { mutableStateOf(false) }

    val yearRange = remember(today.year, initialDate.year) {
        val minY = minOf(today.year - 5, initialDate.year - 2)
        val maxY = maxOf(today.year + 5, initialDate.year + 2)
        (minY..maxY).toList()
    }

    val daysInMonth = remember(displayYear, displayMonth) {
        PersianDateUtil.daysInJalaliMonth(displayYear, displayMonth)
    }
    val startOffset = remember(displayYear, displayMonth) {
        PersianDateUtil.weekdayIndexSaturdayStart(JalaliDate(displayYear, displayMonth, 1))
    }

    fun selectAndFocus(date: JalaliDate) {
        selectedDate = date
        displayYear = date.year
        displayMonth = date.month
        showMonthYearSelector = false
    }

    fun shiftMonth(delta: Int) {
        var newMonth = displayMonth + delta
        var newYear = displayYear
        while (newMonth > 12) {
            newMonth -= 12
            newYear++
        }
        while (newMonth < 1) {
            newMonth += 12
            newYear--
        }
        displayYear = newYear
        displayMonth = newMonth
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 420.dp)
                .heightIn(max = 680.dp)
                .testTag("shamsi_date_picker_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Text(
                            text = title.ifBlank { "انتخاب تاریخ شمسی" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = PersianDateUtil.formatJalaliReadable(selectedDate),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("shamsi_selected_date_header")
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Quick presets
                    if (presets.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(presets, key = { it.label }) { preset ->
                                val presetDate = remember(today, preset) { preset.resolveDate(today) }
                                FilterChip(
                                    selected = selectedDate == presetDate,
                                    onClick = { selectAndFocus(presetDate) },
                                    label = { Text(preset.label, fontSize = 11.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("shamsi_preset_${preset.label}")
                                )
                            }
                        }
                    }

                    // Month / Year bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // In RTL, Right arrow goes to previous month visually on the start side
                        IconButton(
                            onClick = { shiftMonth(-1) },
                            modifier = Modifier.testTag("shamsi_prev_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "ماه قبل"
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showMonthYearSelector = !showMonthYearSelector }
                                .testTag("shamsi_month_year_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${PersianDateUtil.jalaliMonthName(displayMonth)} ${PersianDateUtil.formatInt(displayYear)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "تغییر ماه و سال"
                                )
                            }
                        }

                        IconButton(
                            onClick = { shiftMonth(1) },
                            modifier = Modifier.testTag("shamsi_next_month")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "ماه بعد"
                            )
                        }
                    }

                    if (showMonthYearSelector) {
                        Text(
                            text = "انتخاب سال",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(yearRange, key = { it }) { yr ->
                                FilterChip(
                                    selected = displayYear == yr,
                                    onClick = { displayYear = yr },
                                    label = { Text(PersianDateUtil.formatInt(yr), fontSize = 12.sp) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("shamsi_year_$yr")
                                )
                            }
                        }

                        Text(
                            text = "انتخاب ماه",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..12).chunked(3).forEach { rowMonths ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowMonths.forEach { m ->
                                        val isSelected = displayMonth == m
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    displayMonth = m
                                                    showMonthYearSelector = false
                                                }
                                                .testTag("shamsi_month_$m")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = PersianDateUtil.jalaliMonthName(m),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Weekday labels
                        Row(modifier = Modifier.fillMaxWidth()) {
                            PersianDateUtil.persianWeekdayShortNames.forEach { name ->
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Aligned day grid (48.dp minimum touch targets)
                        val totalCells = startOffset + daysInMonth
                        val rowsCount = (totalCells + 6) / 7
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            for (rowIndex in 0 until rowsCount) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    for (colIndex in 0 until 7) {
                                        val cellIndex = rowIndex * 7 + colIndex
                                        val dayNumber = cellIndex - startOffset + 1
                                        if (dayNumber in 1..daysInMonth) {
                                            val cellDate = JalaliDate(displayYear, displayMonth, dayNumber)
                                            val isSelected = selectedDate == cellDate
                                            val isToday = today == cellDate
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .heightIn(min = 48.dp)
                                                    .clip(CircleShape)
                                                    .clickable { selectedDate = cellDate }
                                                    .testTag("shamsi_day_$dayNumber")
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .then(
                                                            when {
                                                                isSelected -> Modifier.background(MaterialTheme.colorScheme.primary)
                                                                isToday -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                                else -> Modifier
                                                            }
                                                        )
                                                ) {
                                                    Text(
                                                        text = PersianDateUtil.formatInt(dayNumber),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                        color = when {
                                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                                            isToday -> MaterialTheme.colorScheme.primary
                                                            else -> MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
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
                        onClick = { onConfirm(selectedDate) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_confirm_shamsi_date")
                    ) {
                        Text("تأیید تاریخ")
                    }
                }
            }
        }
    }
}
