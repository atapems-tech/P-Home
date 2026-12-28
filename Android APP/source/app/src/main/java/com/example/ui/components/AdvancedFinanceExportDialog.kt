package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.util.AdvancedExportOptions
import com.example.util.FinancialRangeAnalytics
import com.example.util.PersianDateUtil
import com.example.util.ShamsiDateRange
import com.example.util.ShamsiRangePreset

/**
 * دیالوگ پیشرفته صدور گزارش‌های مالی با انتخاب بازه زمانی شمسی، پیش‌نمایش آمار
 * و انتخاب بخش‌های گزارش برای PDF، اکسل/CSV یا خلاصه متنی.
 */
@Composable
fun AdvancedFinanceExportDialog(
    initialRange: ShamsiDateRange,
    expenses: List<ExpenseEntity>,
    payments: List<PaymentReceiptEntity>,
    units: List<UnitEntity>,
    monthlyExpectedChargeTotal: Long,
    formatCurrency: (Long) -> String,
    onExportPdf: (ShamsiDateRange, AdvancedExportOptions) -> Unit,
    onExportCsv: (ShamsiDateRange, AdvancedExportOptions) -> Unit,
    onShareText: (ShamsiDateRange, AdvancedExportOptions) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember { PersianDateUtil.currentJalaliDate() }
    var selectedRange by remember(initialRange) { mutableStateOf(initialRange) }
    var includeCharts by remember { mutableStateOf(true) }
    var includeExpenses by remember { mutableStateOf(true) }
    var includePayments by remember { mutableStateOf(true) }
    var includeUnits by remember { mutableStateOf(true) }

    val options = remember(includeCharts, includeExpenses, includePayments, includeUnits) {
        AdvancedExportOptions(
            includeChartsAndSummary = includeCharts,
            includeExpenses = includeExpenses,
            includePayments = includePayments,
            includeUnitsStatus = includeUnits
        )
    }

    val previewMetrics = remember(expenses, payments, units, selectedRange, monthlyExpectedChargeTotal) {
        FinancialRangeAnalytics.computeMetrics(
            allExpenses = expenses,
            allPayments = payments,
            units = units,
            range = selectedRange,
            monthlyExpectedChargeTotal = monthlyExpectedChargeTotal,
            today = today
        )
    }

    val startText = remember(selectedRange.startDate) {
        selectedRange.startDate?.let { PersianDateUtil.formatJalaliDate(it) }
            ?: PersianDateUtil.formatJalaliDate(PersianDateUtil.JalaliDate(today.year, today.month, 1))
    }
    val endText = remember(selectedRange.endDate) {
        selectedRange.endDate?.let { PersianDateUtil.formatJalaliDate(it) }
            ?: PersianDateUtil.formatJalaliDate(today)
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
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 760.dp)
                .testTag("advanced_finance_export_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Column {
                                Text(
                                    text = "صدور گزارش پیشرفته مالی",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "فیلتر بازه شمسی، نمودار برداری و خروجی چندبخشی",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "بستن پنجره",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Range Presets
                    Text(
                        text = "۱. انتخاب بازه زمانی شمسی",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ShamsiRangePreset.entries, key = { it.name }) { preset ->
                            val isSelected = selectedRange.preset == preset
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedRange = ShamsiDateRange.forPreset(
                                        preset = preset,
                                        today = today,
                                        customStart = selectedRange.startDate ?: PersianDateUtil.JalaliDate(today.year, today.month, 1),
                                        customEnd = selectedRange.endDate ?: today
                                    )
                                },
                                label = { Text(preset.label, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("export_range_preset_${preset.name.lowercase()}")
                            )
                        }
                    }

                    AnimatedVisibility(visible = selectedRange.preset == ShamsiRangePreset.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PersianDatePickerField(
                                label = "از تاریخ",
                                value = startText,
                                onDateSelected = { picked ->
                                    val s = PersianDateUtil.parseJalaliDate(picked) ?: return@PersianDatePickerField
                                    selectedRange = ShamsiDateRange.forPreset(
                                        ShamsiRangePreset.CUSTOM,
                                        today = today,
                                        customStart = s,
                                        customEnd = selectedRange.endDate ?: today
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            PersianDatePickerField(
                                label = "تا تاریخ",
                                value = endText,
                                onDateSelected = { picked ->
                                    val e = PersianDateUtil.parseJalaliDate(picked) ?: return@PersianDatePickerField
                                    selectedRange = ShamsiDateRange.forPreset(
                                        ShamsiRangePreset.CUSTOM,
                                        today = today,
                                        customStart = selectedRange.startDate ?: PersianDateUtil.JalaliDate(today.year, today.month, 1),
                                        customEnd = e
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Live Preview KPI strip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_live_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "پیش‌نمایش آمار: ${selectedRange.shortLabel()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "درآمد: ${formatCurrency(previewMetrics.approvedIncome)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusSuccess,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "هزینه: ${formatCurrency(previewMetrics.totalExpenses)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusError,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${PersianDateUtil.formatInt(previewMetrics.expenseCount)} هزینه • ${PersianDateUtil.formatInt(previewMetrics.approvedCount + previewMetrics.pendingCount)} فیش • ${PersianDateUtil.formatInt(units.size)} واحد",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "وصول: ${FinancialRangeAnalytics.formatPercentPersian(previewMetrics.collectionRatePercent)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Sections toggle
                    Text(
                        text = "۲. بخش‌های داخل گزارش",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            ExportSectionCheckboxRow(
                                label = "خلاصه شاخص‌ها و نمودار مقایسه‌ای",
                                checked = includeCharts,
                                testTag = "export_toggle_charts",
                                onCheckedChange = { includeCharts = it }
                            )
                            ExportSectionCheckboxRow(
                                label = "ریز هزینه‌ها (${PersianDateUtil.formatInt(previewMetrics.expenseCount)})",
                                checked = includeExpenses,
                                testTag = "export_toggle_expenses",
                                onCheckedChange = { includeExpenses = it }
                            )
                            ExportSectionCheckboxRow(
                                label = "ریز فیش‌های پرداختی (${PersianDateUtil.formatInt(previewMetrics.approvedCount + previewMetrics.pendingCount + previewMetrics.rejectedCount)})",
                                checked = includePayments,
                                testTag = "export_toggle_payments",
                                onCheckedChange = { includePayments = it }
                            )
                            ExportSectionCheckboxRow(
                                label = "وضعیت شارژ و بدهی واحدها (${PersianDateUtil.formatInt(units.size)})",
                                checked = includeUnits,
                                testTag = "export_toggle_units",
                                onCheckedChange = { includeUnits = it }
                            )
                        }
                    }

                    // Export formats
                    Text(
                        text = "۳. انتخاب فرمت خروجی",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    val anySelected = includeCharts || includeExpenses || includePayments || includeUnits
                    AdvancedExportFormatCard(
                        icon = Icons.Default.PictureAsPdf,
                        title = "گزارش PDF رسمی با نمودار مقایسه‌ای",
                        subtitle = "نمودار ستونی شارژ و هزینه، سهم دسته‌بندی‌ها و جداول فارسی آماده چاپ",
                        enabled = anySelected,
                        testTag = "btn_export_finance_pdf",
                        onClick = { onExportPdf(selectedRange, options) }
                    )
                    AdvancedExportFormatCard(
                        icon = Icons.Default.TableChart,
                        title = "فایل اکسل / CSV تحلیلی (UTF-8 فارسی)",
                        subtitle = "مقایسه ماهانه/هفتگی، اختلاف با دوره قبل و ریز تراکنش‌ها سازگار با Excel",
                        enabled = anySelected,
                        testTag = "btn_export_finance_csv",
                        onClick = { onExportCsv(selectedRange, options) }
                    )
                    AdvancedExportFormatCard(
                        icon = Icons.Default.Description,
                        title = "خلاصه مدیریتی متنی",
                        subtitle = "گزارش کوتاه با نرخ وصول شارژ و سرفصل‌های اصلی برای پیام‌رسان و پیامک",
                        enabled = true,
                        testTag = "btn_export_finance_text",
                        onClick = { onShareText(selectedRange, options) }
                    )
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("بستن")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportSectionCheckboxRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun AdvancedExportFormatCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.45f
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f * alpha),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f * alpha)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 60.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = alpha),
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = alpha),
                    modifier = Modifier.padding(9.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
                )
            }
        }
    }
}
