package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairServiceCategory
import com.example.ui.theme.OnStatusSolid
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessAction
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.util.CsvExcelExporter
import com.example.util.PersianDateUtil
import com.example.util.ShamsiDateRange
import androidx.compose.material.icons.filled.PictureAsPdf
import com.example.util.TechnicianEarningsAnalytics
import com.example.util.TechnicianSettlementPdfExporter
import com.example.util.TechnicianSettlementAnalytics
import com.example.util.TechnicianSettlementRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianSettlementStatementDialog(
    row: TechnicianSettlementRow,
    range: ShamsiDateRange,
    buildingName: String,
    formatCurrency: (Long) -> String,
    onDismiss: () -> Unit,
    onSettleSingleOrder: ((orderId: String, persianDate: String) -> Unit)? = null,
    onSettleAllPending: ((orderIds: List<String>, technicianName: String, persianDate: String) -> Unit)? = null,
    onFeedbackMessage: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    var settlementDate by remember { mutableStateOf(PersianDateUtil.todayJalali()) }
    var confirmBatchSettle by remember(row.key) { mutableStateOf(false) }
    val nonEmptyMonths = remember(row.monthlyBreakdown) { row.monthlyBreakdown.filter { it.jobsCount > 0 } }
    val pendingOrderIds = remember(row.pendingOrders) {
        row.pendingOrders
            .filter { TechnicianSettlementAnalytics.effectiveOrderAmount(it) > 0L }
            .map { it.id }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .heightIn(max = 760.dp)
                .testTag("tech_settlement_statement_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = "صورت‌حساب تسویه",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "صورت‌حساب ${row.displayName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = buildString {
                                    if (row.companyName.isNotBlank()) append(row.companyName).append(" • ")
                                    append(range.shortLabel())
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("btn_close_tech_statement_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "بستن صورت‌حساب"
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("tech_statement_dialog_list"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Spacer(modifier = Modifier.height(4.dp)) }

                    // KPI Grid
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatementMiniKpi(
                                    label = "جمع کل کارکرد",
                                    value = formatCurrency(row.totalAmount),
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatementMiniKpi(
                                    label = "میانگین هر سفارش",
                                    value = formatCurrency(row.averagePerJob),
                                    accentColor = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatementMiniKpi(
                                    label = "تسویه‌شده (${PersianDateUtil.formatInt(row.paidOrders.size)})",
                                    value = formatCurrency(row.paidAmount),
                                    accentColor = StatusSuccess,
                                    modifier = Modifier.weight(1f)
                                )
                                StatementMiniKpi(
                                    label = "مانده تسویه (${PersianDateUtil.formatInt(row.pendingOrders.size)})",
                                    value = formatCurrency(row.pendingAmount),
                                    accentColor = if (row.pendingAmount > 0L) StatusWarning else StatusSuccess,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Monthly Shamsi breakdown
                    if (nonEmptyMonths.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "تفکیک ماهانه (تاریخ شمسی)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    nonEmptyMonths.forEach { m ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${m.fullLabel} (${PersianDateUtil.formatInt(m.jobsCount)} کار)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatCurrency(m.totalAmount),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (m.pendingAmount > 0L) {
                                                    Text(
                                                        text = "مانده: ${formatCurrency(m.pendingAmount)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = StatusWarning
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Settlement Date Picker when unpaid orders exist
                    if (pendingOrderIds.isNotEmpty() && (onSettleSingleOrder != null || onSettleAllPending != null)) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = StatusWarning.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "تاریخ ثبت سند تسویه در دفتر هزینه‌ها",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    PersianDatePickerField(
                                        label = "تاریخ تسویه (شمسی)",
                                        value = settlementDate,
                                        onDateSelected = { settlementDate = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("tech_settlement_date_picker")
                                    )
                                }
                            }
                        }
                    }

                    // Itemized orders
                    item {
                        Text(
                            text = "ریز سفارش‌های تکمیل‌شده (${PersianDateUtil.formatInt(row.completedOrders.size)})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    items(row.completedOrders, key = { it.id }) { order ->
                        StatementOrderRow(
                            order = order,
                            formatCurrency = formatCurrency,
                            onSettle = if (!TechnicianSettlementAnalytics.isOrderSettled(order) &&
                                TechnicianSettlementAnalytics.effectiveOrderAmount(order) > 0L &&
                                onSettleSingleOrder != null
                            ) {
                                { onSettleSingleOrder(order.id, settlementDate) }
                            } else null
                        )
                    }

                    item { Spacer(modifier = Modifier.height(6.dp)) }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer actions
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (pendingOrderIds.isNotEmpty() && onSettleAllPending != null) {
                        if (confirmBatchSettle) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = StatusSuccessContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "آیا ${PersianDateUtil.formatInt(pendingOrderIds.size)} سفارش به مبلغ ${formatCurrency(row.pendingAmount)} با تاریخ ${PersianDateUtil.toPersianDigits(settlementDate)} در هزینه‌های صندوق ثبت و تسویه شود؟",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnStatusSuccessContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { confirmBatchSettle = false },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("انصراف", fontSize = 12.sp)
                                        }
                                        Button(
                                            onClick = {
                                                onSettleAllPending(pendingOrderIds, row.displayName, settlementDate)
                                                confirmBatchSettle = false
                                                onDismiss()
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StatusSuccessAction,
                                                contentColor = OnStatusSolid
                                            ),
                                            modifier = Modifier
                                                .weight(1.4f)
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_confirm_batch_settle_tech")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("تأیید و ثبت هزینه", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else {
                            Button(
                                onClick = { confirmBatchSettle = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StatusSuccessAction,
                                    contentColor = OnStatusSolid
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_batch_settle_tech_statement")
                            ) {
                                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "تسویه کل مانده (${formatCurrency(row.pendingAmount)})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val text = TechnicianSettlementAnalytics.buildTechnicianStatementText(
                                    row = row,
                                    range = range,
                                    buildingName = buildingName,
                                    formatCurrency = formatCurrency
                                )
                                TechnicianEarningsAnalytics.shareTextStatement(
                                    context = context,
                                    text = text,
                                    title = "صورت‌حساب تسویه ${row.displayName}"
                                ).onFailure {
                                    onFeedbackMessage?.invoke("خطا در اشتراک‌گذاری صورت‌حساب.")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_tech_statement_text")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("اشتراک متنی", fontSize = 12.sp, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val csv = TechnicianSettlementAnalytics.buildTechnicianStatementCsv(row, range)
                                CsvExcelExporter.exportAndShareCsv(
                                    context = context,
                                    fileNamePrefix = "settlement_${row.key}",
                                    title = "اکسل صورت‌حساب ${row.displayName}",
                                    csvContent = csv
                                ).onSuccess {
                                    onFeedbackMessage?.invoke("فایل اکسل/CSV صورت‌حساب ${row.displayName} آماده اشتراک‌گذاری است.")
                                }.onFailure {
                                    onFeedbackMessage?.invoke("خطا در تولید فایل CSV صورت‌حساب.")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_export_tech_statement_csv")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("خروجی اکسل", fontSize = 12.sp, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                TechnicianSettlementPdfExporter.shareSettlementRowPdf(
                                    context = context,
                                    row = row,
                                    range = range,
                                    buildingName = buildingName,
                                    formatCurrency = formatCurrency
                                ).onSuccess {
                                    onFeedbackMessage?.invoke("فایل PDF صورت‌حساب ${row.displayName} آماده اشتراک‌گذاری است.")
                                }.onFailure {
                                    onFeedbackMessage?.invoke("خطا در تولید فایل PDF صورت‌حساب.")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_export_tech_statement_pdf")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("خروجی PDF", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatementMiniKpi(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accentColor.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.2f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatementOrderRow(
    order: RepairOrderEntity,
    formatCurrency: (Long) -> String,
    onSettle: (() -> Unit)?
) {
    val isSettled = TechnicianSettlementAnalytics.isOrderSettled(order)
    val amount = TechnicianSettlementAnalytics.effectiveOrderAmount(order)
    val dateLabel = PersianDateUtil.toPersianDigits(
        PersianDateUtil.formatJalaliDate(TechnicianSettlementAnalytics.resolveOrderJalaliDate(order))
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tech_statement_order_${order.orderCode}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${order.orderCode} • ${order.title}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${RepairServiceCategory.persianLabel(order.serviceCategory)} • واحد ${PersianDateUtil.formatInt(order.unitNumber)} • $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatCurrency(amount),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSettled) StatusSuccess else StatusWarning
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isSettled) StatusSuccessContainer else StatusWarning.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (isSettled) "تسویه‌شده" else "در انتظار",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSettled) OnStatusSuccessContainer else StatusWarning,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (order.partsSummary.isNotBlank()) {
                Text(
                    text = "قطعات: ${order.partsSummary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onSettle != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onSettle,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_settle_single_order_${order.orderCode}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تسویه و ثبت هزینه", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
