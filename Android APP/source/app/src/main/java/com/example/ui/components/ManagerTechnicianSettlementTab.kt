package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RepairOrderEntity
import com.example.data.model.TechnicianEntity
import com.example.ui.theme.OnStatusSolid
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessAction
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.util.CsvExcelExporter
import com.example.util.PersianDateUtil
import com.example.util.ShamsiDateRange
import com.example.util.ShamsiRangePreset
import com.example.util.TechnicianEarningsAnalytics
import com.example.util.TechnicianMonthlyPoint
import com.example.util.TechnicianSettlementAnalytics
import com.example.util.TechnicianSettlementFilter
import com.example.util.TechnicianSettlementReport
import com.example.util.TechnicianSettlementRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManagerTechnicianSettlementTabPane(
    technicians: List<TechnicianEntity>,
    repairOrders: List<RepairOrderEntity>,
    buildingName: String,
    formatCurrency: (Long) -> String,
    onSettleSingleOrder: ((orderId: String, persianDate: String) -> Unit)? = null,
    onSettleTechnicianOrders: ((orderIds: List<String>, technicianName: String, persianDate: String) -> Unit)? = null,
    onFeedbackMessage: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedRange by remember { mutableStateOf(ShamsiDateRange.forPreset(ShamsiRangePreset.THIS_MONTH)) }
    var statusFilter by remember { mutableStateOf(TechnicianSettlementFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var activeStatementKey by remember { mutableStateOf<String?>(null) }

    val report = remember(technicians, repairOrders, selectedRange, statusFilter, searchQuery) {
        TechnicianSettlementAnalytics.buildReport(
            technicians = technicians,
            allOrders = repairOrders,
            range = selectedRange,
            filter = statusFilter,
            searchQuery = searchQuery
        )
    }

    val activeStatementRow = remember(report.rows, activeStatementKey) {
        activeStatementKey?.let { key -> report.rows.firstOrNull { it.key == key } }
    }

    val shareOverallReport: () -> Unit = {
        val text = TechnicianSettlementAnalytics.buildOverallReportText(
            report = report,
            buildingName = buildingName,
            formatCurrency = formatCurrency
        )
        TechnicianEarningsAnalytics.shareTextStatement(
            context = context,
            text = text,
            title = "گزارش درآمد و تسویه سرویس‌کاران"
        ).onFailure {
            onFeedbackMessage?.invoke("خطا در اشتراک‌گذاری گزارش.")
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("manager_tech_settlement_list"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ShamsiDateRangeFilterBar(
                selectedRange = selectedRange,
                matchingExpensesCount = 0,
                matchingPaymentsCount = 0,
                onRangeChange = { selectedRange = it },
                onOpenExportDialog = shareOverallReport,
                summaryCountsText = "${PersianDateUtil.formatInt(report.rows.size)} سرویس‌کار  •  ${PersianDateUtil.formatInt(report.totalJobsCount)} سفارش تکمیل‌شده",
                exportButtonLabel = "گزارش متنی"
            )
        }

        item {
            SettlementHeroSummaryCard(
                report = report,
                formatCurrency = formatCurrency
            )
        }

        item {
            SettlementExportActionsCard(
                hasRows = report.rows.isNotEmpty(),
                onExportSummaryCsv = {
                    val csv = TechnicianSettlementAnalytics.buildSummaryCsv(report, buildingName)
                    CsvExcelExporter.exportAndShareCsv(
                        context = context,
                        fileNamePrefix = "technician_settlement_summary",
                        title = "خروجی اکسل خلاصه تسویه تکنسین‌ها",
                        csvContent = csv
                    ).onSuccess {
                        onFeedbackMessage?.invoke("فایل اکسل خلاصه تسویه تکنسین‌ها آماده اشتراک‌گذاری است.")
                    }.onFailure {
                        onFeedbackMessage?.invoke("خطا در تولید فایل CSV خلاصه.")
                    }
                },
                onExportDetailedCsv = {
                    val csv = TechnicianSettlementAnalytics.buildDetailedOrdersCsv(report, buildingName)
                    CsvExcelExporter.exportAndShareCsv(
                        context = context,
                        fileNamePrefix = "technician_settlement_orders",
                        title = "خروجی اکسل ریز سفارش‌های سرویس‌کاران",
                        csvContent = csv
                    ).onSuccess {
                        onFeedbackMessage?.invoke("فایل اکسل ریز سفارش‌های سرویس‌کاران آماده اشتراک‌گذاری است.")
                    }.onFailure {
                        onFeedbackMessage?.invoke("خطا در تولید فایل CSV ریز سفارش‌ها.")
                    }
                },
                onShareText = shareOverallReport
            )
        }

        if (report.monthlySeries.isNotEmpty()) {
            item {
                TechnicianMonthlySettlementChartCard(
                    points = report.monthlySeries,
                    formatCurrency = formatCurrency
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("جستجو: نام تکنسین، شرکت، تلفن یا کد سفارش") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tech_settlement_search_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TechnicianSettlementFilter.entries.forEach { filterOption ->
                        val selected = statusFilter == filterOption
                        FilterChip(
                            selected = selected,
                            onClick = { statusFilter = filterOption },
                            label = {
                                Text(
                                    text = filterOption.persianLabel,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tech_settlement_filter_${filterOption.name}")
                        )
                    }
                }
            }
        }

        if (report.rows.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tech_settlement_empty_state")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Engineering,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "سفارش تکمیل‌شده‌ای در این بازه شمسی یافت نشد",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "برای مشاهده سوابق قبلی، بازه زمانی را روی «۳ ماه اخیر» یا «همه» تنظیم کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(report.rows, key = { it.key }) { row ->
                TechnicianSettlementRowCard(
                    row = row,
                    formatCurrency = formatCurrency,
                    onOpenStatement = { activeStatementKey = row.key }
                )
            }
        }
    }

    if (activeStatementRow != null) {
        TechnicianSettlementStatementDialog(
            row = activeStatementRow,
            range = selectedRange,
            buildingName = buildingName,
            formatCurrency = formatCurrency,
            onDismiss = { activeStatementKey = null },
            onSettleSingleOrder = onSettleSingleOrder,
            onSettleAllPending = onSettleTechnicianOrders,
            onFeedbackMessage = onFeedbackMessage
        )
    }
}

@Composable
private fun SettlementHeroSummaryCard(
    report: TechnicianSettlementReport,
    formatCurrency: (Long) -> String
) {
    val progress = (report.settlementRatePercent / 100f).coerceIn(0f, 1f)
    val allSettled = report.pendingOrdersCount == 0 && report.totalJobsCount > 0
    val heroAccent = if (allSettled) StatusSuccess else MaterialTheme.colorScheme.primary

    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        tier = GlassTier.DENSE,
        accentTint = heroAccent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tech_settlement_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            heroAccent.copy(alpha = 0.13f),
                            StatusSuccess.copy(alpha = 0.04f),
                            Color.Transparent
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .glassInnerWell(RoundedCornerShape(12.dp), accentTint = heroAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = heroAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "جمع کارکرد تکنسین‌ها و سرویس‌کاران",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = report.range.displayLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (allSettled) StatusSuccessContainer else StatusWarning.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${PersianDateUtil.formatInt(report.settlementRatePercent.toInt())}٪ تسویه",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (allSettled) OnStatusSuccessContainer else StatusWarning,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = formatCurrency(report.totalAmount),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            LinearProgressIndicator(
                progress = { progress },
                color = StatusSuccess,
                trackColor = StatusWarning.copy(alpha = 0.22f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .glassInnerWell(RoundedCornerShape(14.dp), accentTint = StatusSuccess)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "تسویه‌شده",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatCurrency(report.totalPaidAmount),
                        fontWeight = FontWeight.Bold,
                        color = StatusSuccess,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val pendingAccent = if (report.totalPendingAmount > 0L) StatusWarning else StatusSuccess
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .glassInnerWell(RoundedCornerShape(14.dp), accentTint = pendingAccent)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "مانده (${PersianDateUtil.formatInt(report.pendingOrdersCount)} سفارش)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatCurrency(report.totalPendingAmount),
                        fontWeight = FontWeight.Bold,
                        color = pendingAccent,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            report.topEarner?.let { top ->
                Text(
                    text = "بیشترین کارکرد در بازه: ${top.displayName} (${formatCurrency(top.totalAmount)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettlementExportActionsCard(
    hasRows: Boolean,
    onExportSummaryCsv: () -> Unit,
    onExportDetailedCsv: () -> Unit,
    onShareText: () -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = GlassTier.DENSE,
        modifier = Modifier.fillMaxWidth()
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExportSummaryCsv,
                enabled = hasRows,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_export_tech_settlement_summary_csv")
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("اکسل خلاصه", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onExportDetailedCsv,
                enabled = hasRows,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_export_tech_settlement_detailed_csv")
            ) {
                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("اکسل ریز سفارش‌ها", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onShareText,
                enabled = hasRows,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_share_tech_settlement_report")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("اشتراک متنی", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun TechnicianMonthlySettlementChartCard(
    points: List<TechnicianMonthlyPoint>,
    formatCurrency: (Long) -> String
) {
    val maxTotal = remember(points) { points.maxOfOrNull { it.totalAmount }?.coerceAtLeast(1L) ?: 1L }
    val paidColor = StatusSuccess
    val pendingColor = StatusWarning
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tech_settlement_monthly_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                            StatusSuccess.copy(alpha = 0.03f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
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
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .glassInnerWell(RoundedCornerShape(10.dp), accentTint = MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "نمودار ماهانه کارکرد و تسویه (شمسی)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = paidColor, label = "تسویه‌شده")
                LegendDot(color = pendingColor, label = "در انتظار تسویه")
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val count = points.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.52f).coerceIn(10f, 52f)
                val bottomPadding = 6f
                val usableHeight = (size.height - bottomPadding).coerceAtLeast(10f)

                points.forEachIndexed { index, point ->
                    val centerX = slotWidth * index + slotWidth / 2f
                    val left = centerX - barWidth / 2f

                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, usableHeight),
                        cornerRadius = CornerRadius(10f, 10f)
                    )

                    val paidHeight = (point.paidAmount.toFloat() / maxTotal.toFloat()) * usableHeight
                    val pendingHeight = (point.pendingAmount.toFloat() / maxTotal.toFloat()) * usableHeight

                    if (paidHeight > 0f) {
                        drawRoundRect(
                            color = paidColor,
                            topLeft = Offset(left, usableHeight - paidHeight),
                            size = Size(barWidth, paidHeight),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                    if (pendingHeight > 0f) {
                        val topY = (usableHeight - paidHeight - pendingHeight).coerceAtLeast(0f)
                        drawRoundRect(
                            color = pendingColor,
                            topLeft = Offset(left, topY),
                            size = Size(barWidth, pendingHeight),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                points.forEach { point ->
                    Text(
                        text = point.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val peak = points.maxByOrNull { it.totalAmount }
            if (peak != null && peak.totalAmount > 0L) {
                Text(
                    text = "بیشترین کارکرد ماهانه: ${peak.fullLabel} (${formatCurrency(peak.totalAmount)} • ${PersianDateUtil.formatInt(peak.jobsCount)} سفارش)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = color,
            modifier = Modifier.size(9.dp)
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TechnicianSettlementRowCard(
    row: TechnicianSettlementRow,
    formatCurrency: (Long) -> String,
    onOpenStatement: () -> Unit
) {
    val isSettled = row.isFullySettled
    val isPartial = !isSettled && row.paidAmount > 0L
    val statusBg = when {
        isSettled -> StatusSuccessContainer
        isPartial -> MaterialTheme.colorScheme.tertiaryContainer
        else -> StatusWarning.copy(alpha = 0.16f)
    }
    val statusFg = when {
        isSettled -> OnStatusSuccessContainer
        isPartial -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> StatusWarning
    }
    val statusLabel = when {
        isSettled -> "تسویه‌شده"
        isPartial -> "تسویه جزئی"
        else -> "در انتظار تسویه"
    }

    val rowAccent = when {
        isSettled -> StatusSuccess
        isPartial -> MaterialTheme.colorScheme.tertiary
        else -> StatusWarning
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = GlassTier.DENSE,
        accentTint = rowAccent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tech_settlement_card_${row.key}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            rowAccent.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (row.companyName.isNotBlank()) append(row.companyName).append(" • ")
                        append("${PersianDateUtil.formatInt(row.completedOrders.size)} کار")
                        if (row.lastJobDateJalali.isNotBlank()) {
                            append(" • آخرین: ${PersianDateUtil.toPersianDigits(row.lastJobDateJalali)}")
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(shape = RoundedCornerShape(10.dp), color = statusBg) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isSettled) Icons.Default.CheckCircle else Icons.Default.Schedule,
                            contentDescription = null,
                            tint = statusFg,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (row.categoryBreakdown.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row.categoryBreakdown.forEach { cat ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Text(
                                text = "${cat.label} (${PersianDateUtil.formatInt(cat.count)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (row.settlementRatePercent / 100f).coerceIn(0f, 1f) },
                color = StatusSuccess,
                trackColor = StatusWarning.copy(alpha = 0.22f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassInnerWell(RoundedCornerShape(12.dp), accentTint = rowAccent)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("جمع کل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatCurrency(row.totalAmount), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("تسویه‌شده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatCurrency(row.paidAmount), fontWeight = FontWeight.Bold, color = StatusSuccess, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text("مانده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = formatCurrency(row.pendingAmount),
                        fontWeight = FontWeight.Bold,
                        color = if (row.pendingAmount > 0L) StatusWarning else StatusSuccess,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenStatement,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_tech_statement_${row.key}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("صورت‌حساب و جزئیات", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                if (row.pendingAmount > 0L) {
                    Button(
                        onClick = onOpenStatement,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusSuccessAction,
                            contentColor = OnStatusSolid
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_settle_tech_card_${row.key}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("تسویه مانده", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
