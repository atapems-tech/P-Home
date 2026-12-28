package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.UnitDebtSplit
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.ResidentManagerBankInfoCard
import com.example.ui.components.TicketAttachmentThumbnail
import com.example.ui.components.glassInnerWell
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.MonthlyChargePaymentTracker
import com.example.util.PaymentMethodOption
import com.example.util.PersianDateUtil
import com.example.util.UnitChargePaymentStatus
import com.example.util.UnitMonthlyPaymentSummary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManagerMonthlyChargeTrackingPane(
    units: List<UnitEntity>,
    payments: List<PaymentReceiptEntity>,
    calculateMonthlyCharge: (UnitEntity) -> Long,
    formatCurrency: (Long) -> String,
    onRecordReceiptForUnit: (String?) -> Unit,
    onReviewPayment: (PaymentReceiptEntity) -> Unit,
    financePolicy: BuildingFinancePolicy? = null,
    onSendSmsReminder: ((UnitEntity, Long) -> Unit)? = null,
    onShareReminder: ((UnitEntity, Long) -> Unit)? = null,
    debtSplits: Map<String, UnitDebtSplit> = emptyMap(),
    onOpenUnitStatement: ((UnitEntity) -> Unit)? = null,
    onEditDebtSplit: ((UnitEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var statusFilter by remember { mutableStateOf("ALL") }

    val summaries = remember(units, payments, financePolicy) {
        MonthlyChargePaymentTracker.buildUnitPaymentSummaries(
            units = units,
            payments = payments,
            monthlyChargeCalculator = calculateMonthlyCharge,
            financePolicy = financePolicy
        )
    }
    val overview = remember(summaries) {
        MonthlyChargePaymentTracker.buildOverview(summaries)
    }

    val pendingReceiptByUnitId = remember(payments) {
        payments
            .filter { it.status.uppercase().contains("PENDING") }
            .sortedByDescending { it.createdTimestamp }
            .groupBy { it.unitId }
            .mapValues { it.value.firstOrNull() }
    }

    val filteredSummaries = remember(summaries, statusFilter) {
        when (statusFilter) {
            "OVERDUE" -> summaries.filter { it.status == UnitChargePaymentStatus.OVERDUE }
            "PENDING_VERIFICATION" -> summaries.filter { it.status == UnitChargePaymentStatus.PENDING_VERIFICATION }
            "SETTLED" -> summaries.filter { it.status == UnitChargePaymentStatus.SETTLED }
            else -> summaries
        }
    }

    val statusColors = LocalStatusColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("manager_charge_tracking_list"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                tier = GlassTier.DENSE,
                accentTint = MaterialTheme.colorScheme.primary,
                elevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manager_charge_collection_overview_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                                    StatusSuccess.copy(alpha = 0.06f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "وضعیت وصول شارژ ماهانه",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = "${PersianDateUtil.formatInt(overview.settledUnitsCount)} از ${PersianDateUtil.formatInt(overview.totalActiveUnits)} تسویه",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { overview.collectionProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChargeKpiBadge(
                            label = "تسویه‌شده: ${PersianDateUtil.formatInt(overview.settledUnitsCount)}",
                            containerColor = StatusSuccessContainer.copy(alpha = 0.85f),
                            contentColor = OnStatusSuccessContainer
                        )
                        ChargeKpiBadge(
                            label = "در انتظار تأیید: ${PersianDateUtil.formatInt(overview.pendingReviewUnitsCount)}",
                            containerColor = StatusWarningContainer.copy(alpha = 0.85f),
                            contentColor = OnStatusWarningContainer
                        )
                        ChargeKpiBadge(
                            label = "بدهکار: ${PersianDateUtil.formatInt(overview.unpaidUnitsCount)}",
                            containerColor = StatusErrorContainer.copy(alpha = 0.85f),
                            contentColor = OnStatusErrorContainer
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassInnerWell(shape = RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "وصولی تأییدشده",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatCurrency(overview.totalApprovedCollected),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = StatusSuccess,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(
                                text = "مانده بدهی واحدها",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatCurrency(overview.totalOutstandingDebt),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (overview.totalOutstandingDebt > 0L) StatusError else StatusSuccess,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = { onRecordReceiptForUnit(null) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_manager_submit_bank_receipt")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ثبت رسید بانکی برای واحد", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = statusFilter == "ALL",
                    onClick = { statusFilter = "ALL" },
                    label = { Text("همه (${summaries.size})") },
                    modifier = Modifier.testTag("filter_charge_tracking_all")
                )
                FilterChip(
                    selected = statusFilter == "OVERDUE",
                    onClick = { statusFilter = "OVERDUE" },
                    label = { Text("بدهکار (${summaries.count { it.status == UnitChargePaymentStatus.OVERDUE }})") },
                    modifier = Modifier.testTag("filter_charge_tracking_overdue")
                )
                FilterChip(
                    selected = statusFilter == "PENDING_VERIFICATION",
                    onClick = { statusFilter = "PENDING_VERIFICATION" },
                    label = { Text("در انتظار تأیید (${summaries.count { it.status == UnitChargePaymentStatus.PENDING_VERIFICATION }})") },
                    modifier = Modifier.testTag("filter_charge_tracking_pending")
                )
                FilterChip(
                    selected = statusFilter == "SETTLED",
                    onClick = { statusFilter = "SETTLED" },
                    label = { Text("تسویه شده (${summaries.count { it.status == UnitChargePaymentStatus.SETTLED }})") },
                    modifier = Modifier.testTag("filter_charge_tracking_settled")
                )
            }
        }

        if (filteredSummaries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (units.isEmpty()) {
                            "هنوز واحدی در ساختمان ثبت نشده است."
                        } else {
                            "واحدی با این فیلتر وضعیت یافت نشد."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filteredSummaries, key = { it.unit.id }) { summary ->
                val pendingReceipt = pendingReceiptByUnitId[summary.unit.id]
                    ?: summary.latestPayment?.takeIf { it.status.uppercase().contains("PENDING") }
                UnitChargeStatusCard(
                    summary = summary,
                    formatCurrency = formatCurrency,
                    pendingReceipt = pendingReceipt,
                    debtSplit = debtSplits[summary.unit.id],
                    onRecordReceiptClick = { onRecordReceiptForUnit(summary.unit.id) },
                    onReviewPendingReceiptClick = { pending -> onReviewPayment(pending) },
                    onSendSmsReminder = onSendSmsReminder?.let { cb -> { cb(summary.unit, summary.lateFeeAmount) } },
                    onShareReminder = onShareReminder?.let { cb -> { cb(summary.unit, summary.lateFeeAmount) } },
                    onOpenStatement = onOpenUnitStatement?.let { cb -> { cb(summary.unit) } },
                    onEditDebtSplit = onEditDebtSplit?.let { cb -> { cb(summary.unit) } }
                )
            }
        }
    }
}

@Composable
private fun ChargeKpiBadge(
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun UnitChargeStatusCard(
    summary: UnitMonthlyPaymentSummary,
    formatCurrency: (Long) -> String,
    pendingReceipt: PaymentReceiptEntity?,
    debtSplit: UnitDebtSplit? = null,
    onRecordReceiptClick: () -> Unit,
    onReviewPendingReceiptClick: (PaymentReceiptEntity) -> Unit,
    onSendSmsReminder: (() -> Unit)? = null,
    onShareReminder: (() -> Unit)? = null,
    onOpenStatement: (() -> Unit)? = null,
    onEditDebtSplit: (() -> Unit)? = null
) {
    val unit = summary.unit
    val (statusBg, statusFg, statusIcon) = when (summary.status) {
        UnitChargePaymentStatus.SETTLED -> Triple(StatusSuccessContainer, OnStatusSuccessContainer, Icons.Default.CheckCircle)
        UnitChargePaymentStatus.PENDING_VERIFICATION -> Triple(StatusWarningContainer, OnStatusWarningContainer, Icons.Default.HourglassTop)
        UnitChargePaymentStatus.OVERDUE -> Triple(StatusErrorContainer, OnStatusErrorContainer, Icons.Default.WarningAmber)
    }

    val unitAccent = when (summary.status) {
        UnitChargePaymentStatus.SETTLED -> StatusSuccess
        UnitChargePaymentStatus.PENDING_VERIFICATION -> StatusWarning
        UnitChargePaymentStatus.OVERDUE -> StatusError
    }
    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = GlassTier.DENSE,
        accentTint = unitAccent,
        elevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("unit_charge_status_card_${unit.unitNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(unitAccent.copy(alpha = 0.09f), Color.Transparent)
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "واحد ${unit.unitNumber} • طبقه ${unit.floorNumber}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = unit.residentName.ifBlank { "بدون ساکن ثبت‌شده" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(shape = RoundedCornerShape(10.dp), color = statusBg.copy(alpha = 0.88f)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusFg,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = summary.status.persianLabel,
                            color = statusFg,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassInnerWell(shape = RoundedCornerShape(14.dp), accentTint = unitAccent)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "شارژ ماهانه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatCurrency(summary.monthlyChargeAmount),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "واریز تأییدشده",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatCurrency(summary.approvedTotal)} (${summary.approvedCount})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = StatusSuccess,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = "مانده حساب",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val balanceText = when {
                        unit.currentDebt > 0L -> "بدهی ${formatCurrency(unit.currentDebt)}"
                        unit.currentDebt < 0L -> "بستانکار ${formatCurrency(-unit.currentDebt)}"
                        else -> "تسویه کامل"
                    }
                    val balanceColor = if (unit.currentDebt > 0L) StatusError else StatusSuccess
                    Text(
                        text = balanceText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = balanceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (summary.lateFeeAmount > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(shape = RoundedCornerShape(10.dp), accentTint = StatusError)
                        .testTag("unit_late_fee_pill_${unit.unitNumber}")
                ) {
                    Text(
                        text = "جریمه دیرکرد: ${formatCurrency(summary.lateFeeAmount)} • قابل پرداخت: ${formatCurrency(summary.totalPayableWithLateFee)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnStatusErrorContainer,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            if (summary.pendingCount > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(shape = RoundedCornerShape(10.dp), accentTint = StatusWarning)
                ) {
                    Text(
                        text = "فیش در انتظار بررسی: ${formatCurrency(summary.pendingTotal)} (${summary.pendingCount} فیش)",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnStatusWarningContainer,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            summary.latestPayment?.let { latest ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(shape = RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "آخرین رسید: ${PaymentMethodOption.labelFor(latest.paymentMethod)} • ${latest.paymentDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            PaymentStatusBadge(latest.status)
                        }
                        Text(
                            text = "مبلغ ${formatCurrency(latest.amount)} | پیگیری: ${latest.trackingNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (latest.receiptImageUrl.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "دارای تصویر رسید بانکی پیوست",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (debtSplit != null && debtSplit.hasSplit()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(shape = RoundedCornerShape(10.dp), accentTint = MaterialTheme.colorScheme.secondary)
                        .testTag("unit_split_badge_${unit.unitNumber}")
                ) {
                    Text(
                        text = "مالک: ${formatCurrency(debtSplit.ownerDebt)} | مستاجر: ${formatCurrency(debtSplit.tenantDebt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            if (onOpenStatement != null || onEditDebtSplit != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onOpenStatement != null) {
                        OutlinedButton(
                            onClick = onOpenStatement,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_unit_statement_${unit.unitNumber}")
                        ) {
                            Text("صورت‌حساب", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (onEditDebtSplit != null) {
                        OutlinedButton(
                            onClick = onEditDebtSplit,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_unit_debt_split_${unit.unitNumber}")
                        ) {
                            Text("تفکیک مالک/مستاجر", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (unit.currentDebt > 0L && (onSendSmsReminder != null || onShareReminder != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onSendSmsReminder != null) {
                        OutlinedButton(
                            onClick = onSendSmsReminder,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_sms_reminder_${unit.unitNumber}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sms,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("یادآوری پیامک", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (onShareReminder != null) {
                        OutlinedButton(
                            onClick = onShareReminder,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_share_reminder_${unit.unitNumber}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("اشتراک اخطار", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pendingReceipt != null) {
                    OutlinedButton(
                        onClick = { onReviewPendingReceiptClick(pendingReceipt) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_unit_review_receipt_${unit.unitNumber}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("بررسی فیش", fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Button(
                    onClick = onRecordReceiptClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_unit_record_receipt_${unit.unitNumber}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ثبت رسید بانکی", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun ResidentMonthlyChargeTrackerCard(
    unit: UnitEntity,
    monthlyChargeAmount: Long,
    payments: List<PaymentReceiptEntity>,
    formatCurrency: (Long) -> String,
    onSubmitBankReceiptClick: () -> Unit,
    isRestricted: Boolean = false,
    financePolicy: BuildingFinancePolicy? = null,
    onCopiedFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val summary = remember(unit, payments, monthlyChargeAmount, financePolicy) {
        MonthlyChargePaymentTracker.buildUnitPaymentSummaries(
            units = listOf(unit),
            payments = payments,
            monthlyChargeCalculator = { monthlyChargeAmount },
            financePolicy = financePolicy
        ).first()
    }
    val statusColors = LocalStatusColors.current
    val isDue = unit.currentDebt > 0L

    val (badgeBg, badgeFg) = when (summary.status) {
        UnitChargePaymentStatus.SETTLED -> StatusSuccessContainer to OnStatusSuccessContainer
        UnitChargePaymentStatus.PENDING_VERIFICATION -> StatusWarningContainer to OnStatusWarningContainer
        UnitChargePaymentStatus.OVERDUE -> StatusErrorContainer to OnStatusErrorContainer
    }

    val trackerAccent = if (isDue) StatusError else StatusSuccess
    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        tier = GlassTier.DENSE,
        accentTint = trackerAccent,
        elevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("resident_monthly_charge_tracker_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            trackerAccent.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.04f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "وضعیت شارژ ماهانه واحد ${unit.unitNumber}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(shape = RoundedCornerShape(10.dp), color = badgeBg.copy(alpha = 0.88f)) {
                    Text(
                        text = summary.status.persianLabel,
                        color = badgeFg,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassInnerWell(shape = RoundedCornerShape(14.dp), accentTint = trackerAccent)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "شارژ مصوب ماهانه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatCurrency(monthlyChargeAmount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = "بدهی / مانده حساب",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val debtText = when {
                        unit.currentDebt > 0L -> formatCurrency(unit.currentDebt)
                        unit.currentDebt < 0L -> "بستانکار ${formatCurrency(-unit.currentDebt)}"
                        else -> "تسویه کامل"
                    }
                    Text(
                        text = debtText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (unit.currentDebt > 0L) StatusError else StatusSuccess,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "پرداخت‌های تأییدشده: ${formatCurrency(summary.approvedTotal)} (${summary.approvedCount})",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusSuccess,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (summary.pendingCount > 0) {
                    Text(
                        text = "در انتظار: ${summary.pendingCount} فیش",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusWarning,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            summary.latestPayment?.let { latest ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(shape = RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "آخرین فیش: ${PaymentMethodOption.labelFor(latest.paymentMethod)} • ${latest.paymentDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            PaymentStatusBadge(latest.status)
                        }
                        Text(
                            text = "${formatCurrency(latest.amount)} | پیگیری: ${latest.trackingNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (latest.receiptImageUrl.isNotBlank()) {
                            TicketAttachmentThumbnail(uriString = latest.receiptImageUrl)
                        }
                    }
                }
            }

            if (summary.lateFeeAmount > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(shape = RoundedCornerShape(10.dp), accentTint = StatusError)
                ) {
                    Text(
                        text = "جریمه دیرکرد: ${formatCurrency(summary.lateFeeAmount)} • مبلغ نهایی: ${formatCurrency(summary.totalPayableWithLateFee)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnStatusErrorContainer,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            if (financePolicy != null && financePolicy.hasBankInfo()) {
                ResidentManagerBankInfoCard(
                    policy = financePolicy,
                    onCopiedFeedback = onCopiedFeedback
                )
            }

            Button(
                onClick = onSubmitBankReceiptClick,
                enabled = !isRestricted,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("btn_resident_submit_bank_receipt")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("ثبت رسید بانکی جدید", fontWeight = FontWeight.Bold)
            }
        }
    }
}
