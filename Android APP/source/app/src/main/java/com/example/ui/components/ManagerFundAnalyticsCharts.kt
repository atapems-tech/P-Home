package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExpenseEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.PersianDateUtil
import kotlin.math.roundToInt

@Composable
fun ManagerFundAnalyticsSection(
    summary: FinancialSummary,
    payments: List<PaymentReceiptEntity>,
    expenses: List<ExpenseEntity>,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("manager_fund_analytics_section")
    ) {
        val isWide = maxWidth >= 720.dp
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                FundCompositionPieChartCard(
                    summary = summary,
                    payments = payments,
                    expenses = expenses,
                    formatCurrency = formatCurrency,
                    modifier = Modifier.weight(1f)
                )
                IncomeExpenseMonthlyBarChartCard(
                    payments = payments,
                    expenses = expenses,
                    formatCurrency = formatCurrency,
                    modifier = Modifier.weight(1.15f)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FundCompositionPieChartCard(
                    summary = summary,
                    payments = payments,
                    expenses = expenses,
                    formatCurrency = formatCurrency
                )
                IncomeExpenseMonthlyBarChartCard(
                    payments = payments,
                    expenses = expenses,
                    formatCurrency = formatCurrency
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FundCompositionPieChartCard(
    summary: FinancialSummary,
    payments: List<PaymentReceiptEntity>,
    expenses: List<ExpenseEntity>,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier
) {
    var chartMode by remember { mutableStateOf("CASHFLOW") }
    var selectedSliceKey by remember(chartMode) { mutableStateOf<String?>(null) }

    val cashflowSlices = remember(summary, payments) {
        FundAnalyticsAggregator.buildCashflowPieSlices(summary, payments)
    }
    val categorySlices = remember(expenses) {
        FundAnalyticsAggregator.buildExpenseCategoryPieSlices(expenses)
    }
    val activeSlices = if (chartMode == "CASHFLOW") cashflowSlices else categorySlices
    val activeSlice = activeSlices.firstOrNull { it.key == selectedSliceKey } ?: activeSlices.firstOrNull()

    var animationTriggered by remember(chartMode) { mutableStateOf(false) }
    LaunchedEffect(chartMode) { animationTriggered = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (animationTriggered) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "fund_pie_sweep"
    )

    val emptyRingColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("manager_fund_pie_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PieChart,
                                contentDescription = "نمودار دایره‌ای صندوق",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "نمودار دایره‌ای وضعیت صندوق",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "سهم درآمد، هزینه‌ها و مانده جریان مالی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = chartMode == "CASHFLOW",
                    onClick = { chartMode = "CASHFLOW" },
                    label = { Text("درآمد و هزینه", fontSize = 12.sp) },
                    modifier = Modifier.testTag("pie_mode_cashflow")
                )
                FilterChip(
                    selected = chartMode == "CATEGORIES",
                    onClick = { chartMode = "CATEGORIES" },
                    label = { Text("تفکیک هزینه‌ها (${expenses.size})", fontSize = 12.sp) },
                    modifier = Modifier.testTag("pie_mode_expense_categories")
                )
            }

            if (activeSlices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(136.dp)) {
                        drawArc(
                            color = emptyRingColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 20.dp.toPx())
                        )
                    }
                    Text(
                        text = if (chartMode == "CASHFLOW") "داده‌ای برای نمایش وجود ندارد" else "هزینه‌ای ثبت نشده است",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            } else {
                val sliceColors = activeSlices.map { resolvePieSliceColor(it.colorToken) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier.size(184.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .semantics {
                                    contentDescription = "نمودار دایره‌ای وضعیت درآمد و هزینه‌های صندوق"
                                }
                                .testTag("fund_pie_chart_canvas")
                        ) {
                            val totalGap = if (activeSlices.size > 1) activeSlices.size * 2.5f else 0f
                            val availableAngle = (360f - totalGap) * sweepProgress
                            var startAngle = -90f
                            val baseStrokePx = 22.dp.toPx()
                            val selectedStrokePx = 28.dp.toPx()
                            val inset = selectedStrokePx / 2f + 2.dp.toPx()
                            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)

                            activeSlices.forEachIndexed { idx, slice ->
                                val sweep = (slice.percentage / 100f) * availableAngle
                                val isSelected = activeSlice?.key == slice.key
                                drawArc(
                                    color = sliceColors[idx],
                                    startAngle = startAngle,
                                    sweepAngle = sweep.coerceAtLeast(0.8f),
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(
                                        width = if (isSelected) selectedStrokePx else baseStrokePx,
                                        cap = StrokeCap.Butt
                                    )
                                )
                                startAngle += sweep + if (activeSlices.size > 1) 2.5f else 0f
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 28.dp)
                        ) {
                            Text(
                                text = if (chartMode == "CASHFLOW") "مانده خالص صندوق" else "جمع هزینه‌ها",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            val centerValue = if (chartMode == "CASHFLOW") summary.totalBalance else summary.totalExpenses
                            Text(
                                text = formatCurrency(centerValue),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (chartMode == "CASHFLOW" && centerValue < 0L) StatusError else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("fund_pie_legend")
                ) {
                    activeSlices.forEachIndexed { idx, slice ->
                        val color = sliceColors[idx]
                        val isSelected = activeSlice?.key == slice.key
                        val pctText = PersianDateUtil.toPersianDigits("${slice.percentage.roundToInt()}٪")

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = if (isSelected) BorderStroke(1.dp, color.copy(alpha = 0.55f)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedSliceKey = slice.key }
                                .minimumInteractiveComponentSize()
                                .testTag("pie_slice_legend_${slice.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                    Text(
                                        text = slice.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = color.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = pctText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = color,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = formatCurrency(slice.amount),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IncomeExpenseMonthlyBarChartCard(
    payments: List<PaymentReceiptEntity>,
    expenses: List<ExpenseEntity>,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier
) {
    val monthlyItems = remember(payments, expenses) {
        FundAnalyticsAggregator.buildMonthlyIncomeVsExpense(payments, expenses)
    }

    var selectedMonthIndex by remember { mutableIntStateOf(5) }
    val selectedItem = monthlyItems.getOrNull(selectedMonthIndex) ?: monthlyItems.last()

    val maxBarValue = monthlyItems.maxOfOrNull { maxOf(it.incomeAmount, it.expenseAmount) } ?: 0L
    val chartCeiling = (maxBarValue * 115L / 100L).coerceAtLeast(100_000L)

    var animationTriggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animationTriggered = true }

    val totalSixMonthIncome = monthlyItems.sumOf { it.incomeAmount }
    val totalSixMonthExpense = monthlyItems.sumOf { it.expenseAmount }
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant
    val axisLineColor = MaterialTheme.colorScheme.outline

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("manager_fund_bar_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = "نمودار ستونی درآمد و هزینه",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "نمودار ستونی درآمد و هزینه ماهانه",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "مقایسه روند ۶ ماه اخیر صندوق ساختمان",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manager_bar_chart_tooltip")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedItem.yearMonthLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val netColor = if (selectedItem.netBalance >= 0L) StatusSuccess else StatusError
                        Text(
                            text = "تراز ماه: ${formatCurrency(selectedItem.netBalance)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = netColor
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "درآمد: ${formatCurrency(selectedItem.incomeAmount)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusSuccess,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "هزینه: ${formatCurrency(selectedItem.expenseAmount)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusError,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (selectedItem.pendingIncomeAmount > 0L) {
                        Text(
                            text = "فیش در انتظار تأیید این ماه: ${formatCurrency(selectedItem.pendingIncomeAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusWarning
                        )
                    }
                }
            }

            val chartHeight = 160.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight + 34.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .drawBehind {
                            val w = size.width
                            val h = size.height
                            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            drawLine(gridLineColor, Offset(0f, 0f), Offset(w, 0f), strokeWidth = 1f, pathEffect = dash)
                            drawLine(gridLineColor, Offset(0f, h * 0.33f), Offset(w, h * 0.33f), strokeWidth = 1f, pathEffect = dash)
                            drawLine(gridLineColor, Offset(0f, h * 0.66f), Offset(w, h * 0.66f), strokeWidth = 1f, pathEffect = dash)
                            drawLine(axisLineColor, Offset(0f, h), Offset(w, h), strokeWidth = 2f)
                        }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight + 34.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    monthlyItems.forEachIndexed { index, item ->
                        val isSelected = index == selectedMonthIndex
                        val incomeRatio = (item.incomeAmount.toFloat() / chartCeiling.toFloat()).coerceIn(0f, 1f)
                        val expenseRatio = (item.expenseAmount.toFloat() / chartCeiling.toFloat()).coerceIn(0f, 1f)

                        val animatedIncomeFraction by animateFloatAsState(
                            targetValue = if (animationTriggered) incomeRatio else 0f,
                            animationSpec = tween(durationMillis = 600 + index * 50, easing = FastOutSlowInEasing),
                            label = "income_bar_$index"
                        )
                        val animatedExpenseFraction by animateFloatAsState(
                            targetValue = if (animationTriggered) expenseRatio else 0f,
                            animationSpec = tween(durationMillis = 600 + index * 50, easing = FastOutSlowInEasing),
                            label = "expense_bar_$index"
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedMonthIndex = index }
                                .testTag("manager_bar_chart_month_$index")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(chartHeight)
                                    .then(
                                        if (isSelected) {
                                            Modifier.background(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                                                RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                                            )
                                        } else Modifier
                                    ),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .padding(horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    // Income bar
                                    Box(
                                        modifier = Modifier
                                            .width(if (isSelected) 13.dp else 11.dp)
                                            .fillMaxHeight(fraction = animatedIncomeFraction.coerceAtLeast(if (item.incomeAmount > 0L) 0.04f else 0.015f))
                                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                            .background(
                                                if (item.incomeAmount > 0L) {
                                                    Brush.verticalGradient(listOf(StatusSuccess, OnStatusSuccessContainer))
                                                } else {
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            MaterialTheme.colorScheme.outlineVariant,
                                                            MaterialTheme.colorScheme.outlineVariant
                                                        )
                                                    )
                                                }
                                            )
                                            .then(
                                                if (isSelected && item.incomeAmount > 0L) {
                                                    Modifier.border(
                                                        1.5.dp,
                                                        MaterialTheme.colorScheme.primary,
                                                        RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)
                                                    )
                                                } else Modifier
                                            )
                                    )
                                    // Expense bar
                                    Box(
                                        modifier = Modifier
                                            .width(if (isSelected) 13.dp else 11.dp)
                                            .fillMaxHeight(fraction = animatedExpenseFraction.coerceAtLeast(if (item.expenseAmount > 0L) 0.04f else 0.015f))
                                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                            .background(
                                                if (item.expenseAmount > 0L) {
                                                    Brush.verticalGradient(listOf(StatusError, OnStatusErrorContainer))
                                                } else {
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            MaterialTheme.colorScheme.outlineVariant,
                                                            MaterialTheme.colorScheme.outlineVariant
                                                        )
                                                    )
                                                }
                                            )
                                            .then(
                                                if (isSelected && item.expenseAmount > 0L) {
                                                    Modifier.border(
                                                        1.5.dp,
                                                        MaterialTheme.colorScheme.primary,
                                                        RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)
                                                    )
                                                } else Modifier
                                            )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = item.monthName,
                                fontSize = if (isSelected) 11.sp else 10.sp,
                                fontWeight = if (isSelected || item.isCurrentMonth) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    item.isCurrentMonth -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manager_bar_chart_legend"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(StatusSuccess))
                    Text("درآمد تأییدشده", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.width(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(StatusError))
                    Text("هزینه‌های ثبت‌شده", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("مجموع درآمد ۶ ماه:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatCurrency(totalSixMonthIncome), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = StatusSuccess)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("مجموع هزینه ۶ ماه:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatCurrency(totalSixMonthExpense), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = StatusError)
                    }
                }
            }
        }
    }
}

@Composable
private fun resolvePieSliceColor(token: FundPieColorToken): Color = when (token) {
    FundPieColorToken.INCOME -> StatusSuccess
    FundPieColorToken.EXPENSE -> StatusError
    FundPieColorToken.PENDING -> StatusWarning
    FundPieColorToken.CATEGORY_ELEVATOR -> MaterialTheme.colorScheme.primary
    FundPieColorToken.CATEGORY_CLEANING -> StatusSuccess
    FundPieColorToken.CATEGORY_UTILITIES -> StatusInfo
    FundPieColorToken.CATEGORY_FACILITIES -> StatusWarning
    FundPieColorToken.CATEGORY_SECURITY -> MaterialTheme.colorScheme.tertiary
    FundPieColorToken.CATEGORY_OTHER -> MaterialTheme.colorScheme.secondary
}
