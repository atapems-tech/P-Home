package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.PersianDateUtil
import com.example.util.ShamsiDateRange
import com.example.util.ShamsiRangePreset

/**
 * نوار انتخاب بازه زمانی شمسی (میانبرهای سریع + انتخاب تقویمی دلخواه از/تا)
 * به همراه دکمه خروجی گزارش اختصاصی برای بازه انتخاب‌شده.
 */
@Composable
fun ShamsiDateRangeFilterBar(
    selectedRange: ShamsiDateRange,
    matchingExpensesCount: Int,
    matchingPaymentsCount: Int,
    onRangeChange: (ShamsiDateRange) -> Unit,
    onOpenExportDialog: (() -> Unit)? = null,
    summaryCountsText: String? = null,
    exportButtonLabel: String = "خروجی گزارش",
    modifier: Modifier = Modifier
) {
    val today = remember { PersianDateUtil.currentJalaliDate() }
    var customExpanded by remember(selectedRange.preset) {
        mutableStateOf(selectedRange.preset == ShamsiRangePreset.CUSTOM)
    }

    val startText = remember(selectedRange.startDate) {
        selectedRange.startDate?.let { PersianDateUtil.formatJalaliDate(it) }
            ?: PersianDateUtil.formatJalaliDate(PersianDateUtil.JalaliDate(today.year, today.month, 1))
    }
    val endText = remember(selectedRange.endDate) {
        selectedRange.endDate?.let { PersianDateUtil.formatJalaliDate(it) }
            ?: PersianDateUtil.formatJalaliDate(today)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("shamsi_range_filter_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "فیلتر بازه زمانی شمسی",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "فیلتر بازه زمانی شمسی",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = selectedRange.shortLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("shamsi_range_active_label")
                        )
                    }
                }

                if (onOpenExportDialog != null) {
                    FilledTonalButton(
                        onClick = onOpenExportDialog,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_open_advanced_export_from_charts")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "خروجی گزارش بازه",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(exportButtonLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ShamsiRangePreset.entries, key = { it.name }) { preset ->
                    val isSelected = selectedRange.preset == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (preset == ShamsiRangePreset.CUSTOM) {
                                customExpanded = !customExpanded || !isSelected
                                onRangeChange(
                                    ShamsiDateRange.forPreset(
                                        preset = ShamsiRangePreset.CUSTOM,
                                        today = today,
                                        customStart = selectedRange.startDate ?: PersianDateUtil.JalaliDate(today.year, today.month, 1),
                                        customEnd = selectedRange.endDate ?: today
                                    )
                                )
                            } else {
                                customExpanded = false
                                onRangeChange(ShamsiDateRange.forPreset(preset, today))
                            }
                        },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = preset.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                                if (preset == ShamsiRangePreset.CUSTOM) {
                                    Icon(
                                        imageVector = if (customExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("range_preset_${preset.name.lowercase()}")
                    )
                }
            }

            AnimatedVisibility(visible = customExpanded || selectedRange.preset == ShamsiRangePreset.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PersianDatePickerField(
                        label = "از تاریخ (شمسی)",
                        value = startText,
                        onDateSelected = { pickedStr ->
                            val parsedStart = PersianDateUtil.parseJalaliDate(pickedStr) ?: return@PersianDatePickerField
                            val currentEnd = selectedRange.endDate ?: today
                            onRangeChange(
                                ShamsiDateRange.forPreset(
                                    preset = ShamsiRangePreset.CUSTOM,
                                    today = today,
                                    customStart = parsedStart,
                                    customEnd = currentEnd
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("range_custom_start_picker")
                    )
                    PersianDatePickerField(
                        label = "تا تاریخ (شمسی)",
                        value = endText,
                        onDateSelected = { pickedStr ->
                            val parsedEnd = PersianDateUtil.parseJalaliDate(pickedStr) ?: return@PersianDatePickerField
                            val currentStart = selectedRange.startDate ?: PersianDateUtil.JalaliDate(today.year, today.month, 1)
                            onRangeChange(
                                ShamsiDateRange.forPreset(
                                    preset = ShamsiRangePreset.CUSTOM,
                                    today = today,
                                    customStart = currentStart,
                                    customEnd = parsedEnd
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("range_custom_end_picker")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "رکوردهای منطبق با بازه:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = summaryCountsText
                            ?: "${PersianDateUtil.formatInt(matchingExpensesCount)} هزینه  •  ${PersianDateUtil.formatInt(matchingPaymentsCount)} فیش پرداختی",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("shamsi_range_counts_label")
                    )
                }
            }
        }
    }
}
