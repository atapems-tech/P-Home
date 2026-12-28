package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.OverdueReminderRule
import com.example.data.repository.ReserveFundSettings
import com.example.data.repository.UnitDebtSplit
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.components.CategoryExpenseComparisonCard
import com.example.ui.components.ChargeCollectionProgressCard
import com.example.ui.components.ComparativeChargeExpenseChartCard
import com.example.ui.components.LiquidGlassFilterChip
import com.example.ui.components.LiquidGlassScrollableTabBar
import com.example.ui.components.LiquidGlassTabItem
import com.example.ui.components.LocalFloatingChromeInsets
import com.example.ui.components.FundCompositionPieChartCard
import com.example.ui.components.IncomeExpenseMonthlyBarChartCard
import com.example.ui.components.ManagerFundAnalyticsSection
import com.example.ui.components.ManagerTechnicianSettlementTabPane
import com.example.ui.components.RangeKpiComparisonGrid
import com.example.ui.components.ShamsiDateRangeFilterBar
import com.example.ui.components.TicketAttachmentThumbnail
import com.example.ui.components.liquidTabTransitionSpec
import com.example.ui.theme.LocalUiAppearance
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.FinancialRangeAnalytics
import com.example.util.OverdueReminderCandidate
import com.example.util.PaymentMethodOption
import com.example.util.PersianDateUtil
import com.example.util.ShamsiDateRange
import com.example.util.ShamsiRangePreset
import com.example.util.TechnicianSettlementAnalytics

@Composable
fun ManagerFinanceScreen(
    expenses: List<ExpenseEntity>,
    payments: List<PaymentReceiptEntity>,
    onAddExpenseClick: () -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    onApprovePayment: (String) -> Unit,
    onReviewPayment: (PaymentReceiptEntity) -> Unit,
    formatCurrency: (Long) -> String,
    summary: FinancialSummary? = null,
    currentPeriod: FinancialPeriodEntity? = null,
    activeUnitsCount: Int = 0,
    estimatedCycleChargeTotal: Long = 0L,
    onIssueCycleCharges: (String) -> Unit = {},
    onOpenPeriodSettings: () -> Unit = {},
    onShareReport: () -> Unit = {},
    units: List<UnitEntity> = emptyList(),
    calculateMonthlyCharge: (UnitEntity) -> Long = { 0L },
    onSubmitBankReceiptForUnit: (String?) -> Unit = {},
    financePolicy: BuildingFinancePolicy? = null,
    onEditFinancePolicy: () -> Unit = {},
    onSendSmsReminder: ((UnitEntity, Long) -> Unit)? = null,
    onShareReminder: ((UnitEntity, Long) -> Unit)? = null,
    onOpenRecurringExpenses: (() -> Unit)? = null,
    debtSplits: Map<String, UnitDebtSplit> = emptyMap(),
    onOpenUnitStatement: ((UnitEntity) -> Unit)? = null,
    onEditDebtSplit: ((UnitEntity) -> Unit)? = null,
    reserveFund: ReserveFundSettings? = null,
    onEditReserveFund: (() -> Unit)? = null,
    onApplyLateFees: (() -> Unit)? = null,
    onSendBulkSms: (() -> Unit)? = null,
    onExportUnitsCsv: (() -> Unit)? = null,
    onExportExpensesCsv: (() -> Unit)? = null,
    onExportPaymentsCsv: (() -> Unit)? = null,
    onShareReportWithRange: ((ShamsiDateRange) -> Unit)? = null,
    overdueReminderRule: OverdueReminderRule? = null,
    overdueReminderCandidates: List<OverdueReminderCandidate> = emptyList(),
    overdueReminderLogsCount: Int = 0,
    onOpenReminderSettings: (() -> Unit)? = null,
    onOpenReminderDispatch: (() -> Unit)? = null,
    onOpenReminderHistory: (() -> Unit)? = null,
    repairOrders: List<RepairOrderEntity> = emptyList(),
    technicians: List<TechnicianEntity> = emptyList(),
    buildingName: String = "",
    onSettleRepairOrder: ((orderId: String, persianDate: String) -> Unit)? = null,
    onSettleTechnicianOrders: ((orderIds: List<String>, technicianName: String, persianDate: String) -> Unit)? = null,
    onFeedbackMessage: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    var selectedTab by remember { mutableIntStateOf(0) }
    var wideMode by remember { mutableIntStateOf(0) }
    var paymentFilter by remember { mutableStateOf("ALL") }
    var selectedRange by remember { mutableStateOf(ShamsiDateRange.forPreset(ShamsiRangePreset.ALL)) }

    val effectiveSummary = remember(summary, expenses, payments) {
        if (summary != null) {
            summary
        } else {
            val approvedIncome = payments.filter { it.status.uppercase().contains("APPROV") }.sumOf { it.amount }
            val totalExp = expenses.sumOf { it.amount }
            FinancialSummary(
                totalApprovedIncome = approvedIncome,
                totalExpenses = totalExp,
                totalBalance = approvedIncome - totalExp,
                totalOutstandingDebt = 0L,
                pendingPaymentsCount = payments.count { it.status.uppercase().contains("PENDING") }
            )
        }
    }

    val filteredPayments = when (paymentFilter) {
        "PENDING" -> payments.filter { it.status.uppercase().contains("PENDING") }
        "APPROVED" -> payments.filter { it.status.uppercase().contains("APPROV") }
        "REJECTED" -> payments.filter { it.status.uppercase().contains("REJECT") }
        else -> payments
    }

    Column(modifier = modifier.fillMaxSize()) {
        ManagerFinanceSummaryHeader(
            summary = effectiveSummary,
            currentPeriod = currentPeriod,
            activeUnitsCount = activeUnitsCount,
            estimatedCycleChargeTotal = estimatedCycleChargeTotal,
            formatCurrency = formatCurrency,
            onIssueCycleCharges = onIssueCycleCharges,
            onShareReport = onShareReport
        )

        val currentMonthKey = remember { PersianDateUtil.currentJalaliMonthKey() }
        val debtorUnits = remember(units) { units.filter { it.currentDebt > 0L } }
        val needsMonthlyCharge = reserveFund?.needsMonthlyCharge(currentMonthKey) == true && activeUnitsCount > 0
        val eligibleLateFeeUnits = remember(debtorUnits, financePolicy, reserveFund, currentMonthKey) {
            if (financePolicy == null || !financePolicy.lateFeeEnabled || (reserveFund != null && !reserveFund.needsMonthlyLateFee(currentMonthKey))) {
                emptyList()
            } else {
                debtorUnits.filter { financePolicy.calculateLateFee(it.currentDebt) > 0L }
            }
        }
        val estimatedLateFeeTotal = remember(eligibleLateFeeUnits, financePolicy) {
            eligibleLateFeeUnits.sumOf { financePolicy?.calculateLateFee(it.currentDebt) ?: 0L }
        }
        val bulkSmsDebtorCount = if (onSendBulkSms != null) debtorUnits.size else 0
        val pendingAutomationCount = (if (needsMonthlyCharge) 1 else 0) +
            (if (eligibleLateFeeUnits.isNotEmpty() && estimatedLateFeeTotal > 0L) 1 else 0) +
            (if (bulkSmsDebtorCount > 0) 1 else 0)
        val pendingTechSettlementCount = remember(repairOrders) {
            repairOrders.count {
                it.status == RepairOrderStatus.COMPLETED &&
                    !TechnicianSettlementAnalytics.isOrderSettled(it)
            }
        }
        val monthlyExpectedChargeTotal = remember(units, calculateMonthlyCharge) {
            units.sumOf { calculateMonthlyCharge(it).coerceAtLeast(0L) }
        }
        val rangeExpenses = remember(expenses, selectedRange) {
            FinancialRangeAnalytics.filterExpenses(expenses, selectedRange)
        }
        val rangePayments = remember(payments, selectedRange) {
            FinancialRangeAnalytics.filterPayments(payments, selectedRange)
        }
        val rangeMetrics = remember(expenses, payments, units, selectedRange, monthlyExpectedChargeTotal) {
            FinancialRangeAnalytics.computeMetrics(
                allExpenses = expenses,
                allPayments = payments,
                units = units,
                range = selectedRange,
                monthlyExpectedChargeTotal = monthlyExpectedChargeTotal
            )
        }
        val comparativeBuckets = remember(expenses, payments, selectedRange, monthlyExpectedChargeTotal) {
            FinancialRangeAnalytics.buildComparativeBuckets(
                allExpenses = expenses,
                allPayments = payments,
                range = selectedRange,
                monthlyExpectedChargeTotal = monthlyExpectedChargeTotal
            )
        }
        val categoryComparisons = remember(expenses, selectedRange) {
            FinancialRangeAnalytics.buildCategoryComparisons(expenses, selectedRange)
        }
        val hasPreviousComparison = remember(selectedRange) {
            FinancialRangeAnalytics.previousEquivalentRange(selectedRange) != null
        }
        val rangeSummary = remember(selectedRange, effectiveSummary, rangeMetrics) {
            if (selectedRange.isUnbounded) {
                effectiveSummary
            } else {
                FinancialSummary(
                    totalApprovedIncome = rangeMetrics.approvedIncome,
                    totalExpenses = rangeMetrics.totalExpenses,
                    totalBalance = rangeMetrics.netBalance,
                    totalOutstandingDebt = effectiveSummary.totalOutstandingDebt,
                    pendingPaymentsCount = rangeMetrics.pendingCount
                )
            }
        }
        val openExportWithRange: () -> Unit = {
            if (onShareReportWithRange != null) {
                onShareReportWithRange(selectedRange)
            } else {
                onShareReport()
            }
        }
        val categoryTotals = remember(rangeExpenses) {
            rangeExpenses.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amount } }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 720.dp

            Box(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassFilterChip(
                                selected = wideMode == 0,
                                onClick = { wideMode = 0 },
                                modifier = Modifier.testTag("wide_mode_ledger")
                            ) {
                                Text("هزینه‌ها و فیش‌ها", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            LiquidGlassFilterChip(
                                selected = wideMode == 1,
                                onClick = { wideMode = 1 },
                                modifier = Modifier.testTag("wide_mode_charge_tracking")
                            ) {
                                Text("وضعیت شارژ واحدها (${units.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            LiquidGlassFilterChip(
                                selected = wideMode == 2,
                                onClick = { wideMode = 2 },
                                modifier = Modifier.testTag("wide_mode_charts")
                            ) {
                                Text("نمودارها", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            LiquidGlassFilterChip(
                                selected = wideMode == 3,
                                onClick = { wideMode = 3 },
                                modifier = Modifier.testTag("wide_mode_automation")
                            ) {
                                Text(
                                    if (pendingAutomationCount > 0) "اتوماسیون (${PersianDateUtil.formatInt(pendingAutomationCount)})"
                                    else "اتوماسیون و یادآوری",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            LiquidGlassFilterChip(
                                selected = wideMode == 4,
                                onClick = { wideMode = 4 },
                                modifier = Modifier.testTag("wide_mode_tech_settlement")
                            ) {
                                Text(
                                    if (pendingTechSettlementCount > 0) "تسویه فنی (${PersianDateUtil.formatInt(pendingTechSettlementCount)})"
                                    else "تسویه تکنسین‌ها",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        when (wideMode) {
                            0 -> Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                ExpensesListPane(
                                    expenses = expenses,
                                    formatCurrency = formatCurrency,
                                    onDeleteExpense = onDeleteExpense,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                PaymentsListPane(
                                    filteredPayments = filteredPayments,
                                    paymentFilter = paymentFilter,
                                    onPaymentFilterChange = { paymentFilter = it },
                                    formatCurrency = formatCurrency,
                                    onApprovePayment = onApprovePayment,
                                    onReviewPayment = onReviewPayment,
                                    onNewReceiptClick = { onSubmitBankReceiptForUnit(null) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                            1 -> ManagerMonthlyChargeTrackingPane(
                                units = units,
                                payments = payments,
                                calculateMonthlyCharge = calculateMonthlyCharge,
                                formatCurrency = formatCurrency,
                                onRecordReceiptForUnit = onSubmitBankReceiptForUnit,
                                onReviewPayment = onReviewPayment,
                                financePolicy = financePolicy,
                                onSendSmsReminder = onSendSmsReminder,
                                onShareReminder = onShareReminder,
                                debtSplits = debtSplits,
                                onOpenUnitStatement = onOpenUnitStatement,
                                onEditDebtSplit = onEditDebtSplit,
                                modifier = Modifier.fillMaxSize()
                            )
                            2 -> LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("manager_charts_tab_list"),
                                contentPadding = PaddingValues(top = 12.dp, bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(88.dp)),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                item {
                                    ShamsiDateRangeFilterBar(
                                        selectedRange = selectedRange,
                                        matchingExpensesCount = rangeExpenses.size,
                                        matchingPaymentsCount = rangePayments.size,
                                        onRangeChange = { selectedRange = it },
                                        onOpenExportDialog = openExportWithRange
                                    )
                                }
                                item {
                                    RangeKpiComparisonGrid(
                                        metrics = rangeMetrics,
                                        formatCurrency = formatCurrency
                                    )
                                }
                                item {
                                    ComparativeChargeExpenseChartCard(
                                        buckets = comparativeBuckets,
                                        rangeLabel = selectedRange.shortLabel(),
                                        formatCurrency = formatCurrency
                                    )
                                }
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        ChargeCollectionProgressCard(
                                            metrics = rangeMetrics,
                                            formatCurrency = formatCurrency,
                                            modifier = Modifier.weight(1f)
                                        )
                                        CategoryExpenseComparisonCard(
                                            comparisons = categoryComparisons,
                                            hasPreviousComparison = hasPreviousComparison,
                                            formatCurrency = formatCurrency,
                                            modifier = Modifier.weight(1.1f)
                                        )
                                    }
                                }
                                item {
                                    ManagerFundAnalyticsSection(
                                        summary = rangeSummary,
                                        payments = rangePayments,
                                        expenses = rangeExpenses,
                                        formatCurrency = formatCurrency
                                    )
                                }
                            }
                            3 -> ManagerFinanceAutomationTabPane(
                                totalBalance = effectiveSummary.totalBalance,
                                needsMonthlyCharge = needsMonthlyCharge,
                                eligibleLateFeeCount = eligibleLateFeeUnits.size,
                                estimatedLateFeeTotal = estimatedLateFeeTotal,
                                debtorUnitsCount = bulkSmsDebtorCount,
                                formatCurrency = formatCurrency,
                                onIssueMonthlyCharge = {
                                    val label = currentPeriod?.periodName ?: "دوره $currentMonthKey"
                                    onIssueCycleCharges(label)
                                },
                                onApplyLateFees = { onApplyLateFees?.invoke() },
                                onSendBulkSms = { onSendBulkSms?.invoke() },
                                reserveFund = reserveFund,
                                onEditReserveFund = onEditReserveFund,
                                onOpenRecurringExpenses = onOpenRecurringExpenses,
                                onOpenPeriodSettings = onOpenPeriodSettings,
                                onEditFinancePolicy = onEditFinancePolicy,
                                onExportUnitsCsv = onExportUnitsCsv,
                                onExportExpensesCsv = onExportExpensesCsv,
                                onExportPaymentsCsv = onExportPaymentsCsv,
                                onOpenAdvancedReport = openExportWithRange,
                                overdueReminderRule = overdueReminderRule,
                                overdueReminderCandidates = overdueReminderCandidates,
                                overdueReminderLogsCount = overdueReminderLogsCount,
                                onOpenReminderSettings = onOpenReminderSettings,
                                onOpenReminderDispatch = onOpenReminderDispatch,
                                onOpenReminderHistory = onOpenReminderHistory,
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> ManagerTechnicianSettlementTabPane(
                                technicians = technicians,
                                repairOrders = repairOrders,
                                buildingName = buildingName,
                                formatCurrency = formatCurrency,
                                onSettleSingleOrder = onSettleRepairOrder,
                                onSettleTechnicianOrders = onSettleTechnicianOrders,
                                onFeedbackMessage = onFeedbackMessage,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        val financeTabs = remember(
                            expenses.size,
                            payments.size,
                            units.size,
                            pendingAutomationCount,
                            pendingTechSettlementCount
                        ) {
                            listOf(
                                LiquidGlassTabItem(
                                    label = "هزینه‌ها",
                                    testTag = "tab_manager_expenses",
                                    badgeText = PersianDateUtil.formatInt(expenses.size)
                                ),
                                LiquidGlassTabItem(
                                    label = "فیش‌ها",
                                    testTag = "tab_manager_payments",
                                    badgeText = PersianDateUtil.formatInt(payments.size)
                                ),
                                LiquidGlassTabItem(
                                    label = "شارژ",
                                    testTag = "tab_manager_charge_tracking",
                                    badgeText = PersianDateUtil.formatInt(units.size)
                                ),
                                LiquidGlassTabItem(
                                    label = "نمودارها",
                                    testTag = "tab_manager_charts"
                                ),
                                LiquidGlassTabItem(
                                    label = "اتوماسیون",
                                    testTag = "tab_manager_automation",
                                    badgeText = if (pendingAutomationCount > 0) PersianDateUtil.formatInt(pendingAutomationCount) else null
                                ),
                                LiquidGlassTabItem(
                                    label = "تسویه فنی",
                                    testTag = "tab_manager_tech_settlement",
                                    badgeText = if (pendingTechSettlementCount > 0) PersianDateUtil.formatInt(pendingTechSettlementCount) else null
                                )
                            )
                        }
                        LiquidGlassScrollableTabBar(
                            items = financeTabs,
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )

                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = { liquidTabTransitionSpec(isRtl, animationsEnabled) },
                            label = "manager_finance_tab_transition",
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) { activeTab ->
                        when (activeTab) {
                            0 -> ExpensesListPane(
                                expenses = expenses,
                                formatCurrency = formatCurrency,
                                onDeleteExpense = onDeleteExpense,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp)
                            )
                            1 -> PaymentsListPane(
                                filteredPayments = filteredPayments,
                                paymentFilter = paymentFilter,
                                onPaymentFilterChange = { paymentFilter = it },
                                formatCurrency = formatCurrency,
                                onApprovePayment = onApprovePayment,
                                onReviewPayment = onReviewPayment,
                                onNewReceiptClick = { onSubmitBankReceiptForUnit(null) },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp)
                            )
                            2 -> ManagerMonthlyChargeTrackingPane(
                                units = units,
                                payments = payments,
                                calculateMonthlyCharge = calculateMonthlyCharge,
                                formatCurrency = formatCurrency,
                                onRecordReceiptForUnit = onSubmitBankReceiptForUnit,
                                onReviewPayment = onReviewPayment,
                                financePolicy = financePolicy,
                                onSendSmsReminder = onSendSmsReminder,
                                onShareReminder = onShareReminder,
                                debtSplits = debtSplits,
                                onOpenUnitStatement = onOpenUnitStatement,
                                onEditDebtSplit = onEditDebtSplit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp)
                            )
                            3 -> LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp)
                                    .testTag("manager_charts_tab_list"),
                                contentPadding = PaddingValues(top = 12.dp, bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(88.dp)),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                item {
                                    ShamsiDateRangeFilterBar(
                                        selectedRange = selectedRange,
                                        matchingExpensesCount = rangeExpenses.size,
                                        matchingPaymentsCount = rangePayments.size,
                                        onRangeChange = { selectedRange = it },
                                        onOpenExportDialog = openExportWithRange
                                    )
                                }
                                item {
                                    FundCompositionPieChartCard(
                                        summary = rangeSummary,
                                        payments = rangePayments,
                                        expenses = rangeExpenses,
                                        formatCurrency = formatCurrency
                                    )
                                }
                                item {
                                    RangeKpiComparisonGrid(
                                        metrics = rangeMetrics,
                                        formatCurrency = formatCurrency
                                    )
                                }
                                item {
                                    ComparativeChargeExpenseChartCard(
                                        buckets = comparativeBuckets,
                                        rangeLabel = selectedRange.shortLabel(),
                                        formatCurrency = formatCurrency
                                    )
                                }
                                item {
                                    ChargeCollectionProgressCard(
                                        metrics = rangeMetrics,
                                        formatCurrency = formatCurrency
                                    )
                                }
                                item {
                                    CategoryExpenseComparisonCard(
                                        comparisons = categoryComparisons,
                                        hasPreviousComparison = hasPreviousComparison,
                                        formatCurrency = formatCurrency
                                    )
                                }
                                item {
                                    IncomeExpenseMonthlyBarChartCard(
                                        payments = rangePayments,
                                        expenses = rangeExpenses,
                                        formatCurrency = formatCurrency
                                    )
                                }
                                if (categoryTotals.isNotEmpty()) {
                                    item {
                                        ExpenseCategoryBreakdownStrip(categoryTotals = categoryTotals, formatCurrency = formatCurrency)
                                    }
                                }
                            }
                            4 -> ManagerFinanceAutomationTabPane(
                                totalBalance = effectiveSummary.totalBalance,
                                needsMonthlyCharge = needsMonthlyCharge,
                                eligibleLateFeeCount = eligibleLateFeeUnits.size,
                                estimatedLateFeeTotal = estimatedLateFeeTotal,
                                debtorUnitsCount = bulkSmsDebtorCount,
                                formatCurrency = formatCurrency,
                                onIssueMonthlyCharge = {
                                    val label = currentPeriod?.periodName ?: "دوره $currentMonthKey"
                                    onIssueCycleCharges(label)
                                },
                                onApplyLateFees = { onApplyLateFees?.invoke() },
                                onSendBulkSms = { onSendBulkSms?.invoke() },
                                reserveFund = reserveFund,
                                onEditReserveFund = onEditReserveFund,
                                onOpenRecurringExpenses = onOpenRecurringExpenses,
                                onOpenPeriodSettings = onOpenPeriodSettings,
                                onEditFinancePolicy = onEditFinancePolicy,
                                onExportUnitsCsv = onExportUnitsCsv,
                                onExportExpensesCsv = onExportExpensesCsv,
                                onExportPaymentsCsv = onExportPaymentsCsv,
                                onOpenAdvancedReport = openExportWithRange,
                                overdueReminderRule = overdueReminderRule,
                                overdueReminderCandidates = overdueReminderCandidates,
                                overdueReminderLogsCount = overdueReminderLogsCount,
                                onOpenReminderSettings = onOpenReminderSettings,
                                onOpenReminderDispatch = onOpenReminderDispatch,
                                onOpenReminderHistory = onOpenReminderHistory,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp)
                            )
                            else -> ManagerTechnicianSettlementTabPane(
                                technicians = technicians,
                                repairOrders = repairOrders,
                                buildingName = buildingName,
                                formatCurrency = formatCurrency,
                                onSettleSingleOrder = onSettleRepairOrder,
                                onSettleTechnicianOrders = onSettleTechnicianOrders,
                                onFeedbackMessage = onFeedbackMessage,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp)
                            )
                        }
                        }
                    }
                }

                if ((isWide && wideMode == 0) || (!isWide && selectedTab == 0)) {
                    FloatingActionButton(
                        onClick = onAddExpenseClick,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = (LocalFloatingChromeInsets.current.bottomPadding + 12.dp).coerceAtLeast(24.dp), end = 20.dp)
                            .testTag("add_expense_fab")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "ثبت هزینه")
                    }
                }
            }
        }
    }
}

private const val FINANCE_PAGE_SIZE = 25

@Composable
private fun ExpensesListPane(
    expenses: List<ExpenseEntity>,
    formatCurrency: (Long) -> String,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var visibleCount by remember { mutableIntStateOf(FINANCE_PAGE_SIZE) }
    val displayedExpenses = remember(expenses, visibleCount) { expenses.take(visibleCount) }
    val remainingCount = (expenses.size - displayedExpenses.size).coerceAtLeast(0)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = 12.dp, bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(80.dp)),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "مجموع کل هزینه‌ها:", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = formatCurrency(expenses.sumOf { it.amount }),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        if (expenses.isEmpty()) {
            item {
                Text(
                    text = "هنوز هزینه‌ای ثبت نشده است.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 20.dp)
                )
            }
        } else {
            items(displayedExpenses, key = { it.id }) { expense ->
                ExpenseItemCard(
                    expense = expense,
                    formatCurrency = formatCurrency,
                    onDelete = { onDeleteExpense(expense) }
                )
            }
            if (remainingCount > 0) {
                item(key = "manager_expenses_load_more") {
                    OutlinedButton(
                        onClick = { visibleCount += FINANCE_PAGE_SIZE },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("manager_expenses_load_more_button")
                    ) {
                        Text(
                            text = "نمایش بیشتر (${PersianDateUtil.formatInt(remainingCount)} هزینه دیگر)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentsListPane(
    filteredPayments: List<PaymentReceiptEntity>,
    paymentFilter: String,
    onPaymentFilterChange: (String) -> Unit,
    formatCurrency: (Long) -> String,
    onApprovePayment: (String) -> Unit,
    onReviewPayment: (PaymentReceiptEntity) -> Unit,
    onNewReceiptClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Button(
            onClick = onNewReceiptClick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .minimumInteractiveComponentSize()
                .testTag("btn_payments_pane_new_receipt")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("ثبت رسید بانکی جدید", fontWeight = FontWeight.Bold)
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LiquidGlassFilterChip(
                selected = paymentFilter == "ALL",
                onClick = { onPaymentFilterChange("ALL") },
                modifier = Modifier.testTag("filter_payments_all")
            ) {
                Text("همه", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            LiquidGlassFilterChip(
                selected = paymentFilter == "PENDING",
                onClick = { onPaymentFilterChange("PENDING") },
                modifier = Modifier.testTag("filter_payments_pending")
            ) {
                Text("در انتظار", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            LiquidGlassFilterChip(
                selected = paymentFilter == "APPROVED",
                onClick = { onPaymentFilterChange("APPROVED") },
                modifier = Modifier.testTag("filter_payments_approved")
            ) {
                Text("تأیید شده", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            LiquidGlassFilterChip(
                selected = paymentFilter == "REJECTED",
                onClick = { onPaymentFilterChange("REJECTED") },
                modifier = Modifier.testTag("filter_payments_rejected")
            ) {
                Text("رد شده", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }

        var visibleCount by remember(paymentFilter) { mutableIntStateOf(FINANCE_PAGE_SIZE) }
        val displayedPayments = remember(filteredPayments, visibleCount) { filteredPayments.take(visibleCount) }
        val remainingCount = (filteredPayments.size - displayedPayments.size).coerceAtLeast(0)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(80.dp)),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredPayments.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.empty_payments_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 20.dp)
                    )
                }
            } else {
                items(displayedPayments, key = { it.id }) { payment ->
                    PaymentReceiptItemCard(
                        payment = payment,
                        formatCurrency = formatCurrency,
                        onApprove = { onApprovePayment(payment.id) },
                        onReview = { onReviewPayment(payment) }
                    )
                }
                if (remainingCount > 0) {
                    item(key = "manager_payments_load_more") {
                        OutlinedButton(
                            onClick = { visibleCount += FINANCE_PAGE_SIZE },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("manager_payments_load_more_button")
                        ) {
                            Text(
                                text = "نمایش بیشتر (${PersianDateUtil.formatInt(remainingCount)} فیش دیگر)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseItemCard(
    expense: ExpenseEntity,
    formatCurrency: (Long) -> String,
    onDelete: () -> Unit
) {
    com.example.ui.components.LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = com.example.ui.components.GlassTier.DENSE,
        accentTint = StatusWarning,
        elevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(
                            StatusWarning.copy(alpha = 0.08f),
                            androidx.compose.ui.graphics.Color.Transparent
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = expense.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "تاریخ: ${expense.date} | فاکتور: ${expense.receiptNumber.ifBlank { "ندارد" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = formatCurrency(expense.amount),
                    fontWeight = FontWeight.Bold,
                    color = StatusWarning,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }

            if (expense.vendorName.isNotBlank() || expense.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                if (expense.vendorName.isNotBlank()) {
                    Text(
                        text = "دریافت‌کننده وجه: ${expense.vendorName}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                if (expense.description.isNotBlank()) {
                    Text(
                        text = expense.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp).testTag("btn_delete_expense_${expense.id}")) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "حذف هزینه", tint = StatusError.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
fun PaymentReceiptItemCard(
    payment: PaymentReceiptEntity,
    formatCurrency: (Long) -> String,
    onApprove: () -> Unit,
    onReview: () -> Unit,
    showManagerActions: Boolean = true
) {
    val receiptAccent = when {
        payment.status.uppercase().contains("APPROV") -> StatusSuccess
        payment.status.uppercase().contains("PENDING") -> StatusWarning
        payment.status.uppercase().contains("REJECT") -> StatusError
        else -> MaterialTheme.colorScheme.primary
    }
    com.example.ui.components.LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = com.example.ui.components.GlassTier.DENSE,
        accentTint = receiptAccent,
        elevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(
                            receiptAccent.copy(alpha = 0.09f),
                            androidx.compose.ui.graphics.Color.Transparent
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "واحد ${payment.unitNumber} (${payment.residentName})",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        text = "کد پیگیری: ${payment.trackingNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                PaymentStatusBadge(payment.status)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تاریخ: ${payment.paymentDate} | ${PaymentMethodOption.labelFor(payment.paymentMethod)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatCurrency(payment.amount),
                    fontWeight = FontWeight.Bold,
                    color = StatusSuccess,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            if (payment.receiptImageUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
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
                        text = "تصویر رسید بانکی ضمیمه شده است",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                TicketAttachmentThumbnail(uriString = payment.receiptImageUrl)
            }
            if (payment.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "یادداشت: ${payment.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            val reviewNote = payment.managerNote?.takeIf { it.isNotBlank() } ?: payment.rejectionReason?.takeIf { it.isNotBlank() }
            if (reviewNote != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "نتیجه بررسی مدیر: $reviewNote",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            if (showManagerActions) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = onReview, modifier = Modifier.heightIn(min = 48.dp).testTag("btn_review_payment_${payment.id}")) {
                        Icon(imageVector = Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("بررسی", fontSize = 12.sp, maxLines = 1)
                    }
                    if (payment.status.uppercase().contains("PENDING")) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusSuccessContainer,
                            modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable { onApprove() }.testTag("btn_approve_payment_${payment.id}")
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = OnStatusSuccessContainer, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "تأیید فوری", color = OnStatusSuccessContainer, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentStatusBadge(status: String) {
    val statusUpper = status.uppercase()
    val (label, bg, fg) = when {
        statusUpper.contains("PENDING") -> Triple("در انتظار تأیید", StatusWarning.copy(alpha = 0.14f), StatusWarning)
        statusUpper.contains("APPROV") -> Triple("تأیید شده", StatusSuccess.copy(alpha = 0.14f), StatusSuccess)
        statusUpper.contains("REJECT") -> Triple("رد شده", StatusError.copy(alpha = 0.14f), StatusError)
        else -> Triple(status, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg
    ) {
        Text(
            text = label,
            color = fg,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseCategoryBreakdownStrip(
    categoryTotals: Map<String, Long>,
    formatCurrency: (Long) -> String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "تفکیک هزینه‌ها بر اساس دسته‌بندی",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categoryTotals.forEach { (cat, amt) ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = StatusWarning.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${financeExpenseCategoryLabel(cat)}: ${formatCurrency(amt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
