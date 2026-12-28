package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.CategoryComparisonItem
import com.example.util.ComparativePeriodBucket
import com.example.util.FinancialRangeAnalytics
import com.example.util.PersianDateUtil
import com.example.util.RangeFinancialMetrics
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * شبکه شاخص‌های کلیدی بازه زمانی شمسی با نمایش درصد تغییر نسبت به دوره معادل قبلی.
 */
@Composable
fun RangeKpiComparisonGrid(
    metrics: RangeFinancialMetrics,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("range_kpi_comparison_grid"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RangeKpiTile(
                title = "شارژ وصول‌شده",
                value = formatCurrency(metrics.approvedIncome),
                subtitle = "${PersianDateUtil.formatInt(metrics.approvedCount)} فیش تأییدشده",
                accent = StatusSuccess,
                deltaPercent = metrics.incomeDeltaPercent,
                higherIsBetter = true,
                modifier = Modifier.weight(1f)
            )
            RangeKpiTile(
                title = "کل هزینه‌های بازه",
                value = formatCurrency(metrics.totalExpenses),
                subtitle = "${PersianDateUtil.formatInt(metrics.expenseCount)} سند هزینه",
                accent = StatusError,
                deltaPercent = metrics.expenseDeltaPercent,
                higherIsBetter = false,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val netAccent = if (metrics.netBalance >= 0L) StatusSuccess else StatusError
            RangeKpiTile(
                title = "تراز خالص بازه",
                value = formatCurrency(metrics.netBalance),
                subtitle = if (metrics.netBalance >= 0L) "مازاد درآمد بر هزینه" else "کسری بودجه بازه",
                accent = netAccent,
                deltaPercent = null,
                higherIsBetter = true,
                modifier = Modifier.weight(1f)
            )
            RangeKpiTile(
                title = "نرخ وصول شارژ",
                value = FinancialRangeAnalytics.formatPercentPersian(metrics.collectionRatePercent),
                subtitle = if (metrics.expectedChargeTotal > 0L) {
                    "از ${formatCurrency(metrics.expectedChargeTotal)}"
                } else {
                    "بر اساس شارژ ثبت‌شده"
                },
                accent = MaterialTheme.colorScheme.primary,
                deltaPercent = null,
                higherIsBetter = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RangeKpiTile(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    deltaPercent: Float?,
    higherIsBetter: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.08f), Color.Transparent)))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (deltaPercent != null) {
                    val isPositiveDelta = deltaPercent >= 0f
                    val isGood = if (higherIsBetter) isPositiveDelta else !isPositiveDelta
                    val badgeBg = if (isGood) StatusSuccessContainer else StatusErrorContainer
                    val badgeFg = if (isGood) OnStatusSuccessContainer else OnStatusErrorContainer
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = if (isPositiveDelta) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = FinancialRangeAnalytics.formatSignedDeltaPercent(deltaPercent),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeFg
                            )
                        }
                    }
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * نمودار مقایسه‌ای پیشرفته هزینه‌ها، شارژ مورد انتظار و شارژ وصول‌شده
 * با دو حالت نمایش: «ستونی مقایسه‌ای» و «روند خطی».
 */
@Composable
fun ComparativeChargeExpenseChartCard(
    buckets: List<ComparativePeriodBucket>,
    rangeLabel: String,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier
) {
    var displayMode by remember { mutableIntStateOf(0) } // 0 = grouped bar, 1 = trend line
    var selectedIdx by remember(buckets) { mutableIntStateOf((buckets.size - 1).coerceAtLeast(0)) }
    val selected = buckets.getOrNull(selectedIdx) ?: buckets.lastOrNull()

    var animated by remember(buckets, displayMode) { mutableStateOf(false) }
    LaunchedEffect(buckets, displayMode) { animated = true }
    val progress by animateFloatAsState(
        targetValue = if (animated) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "comparative_chart_progress"
    )

    val expectedColor = StatusInfo
    val collectedColor = StatusSuccess
    val expenseColor = StatusError
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val axisColor = MaterialTheme.colorScheme.outline

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("comparative_charge_expense_chart_card")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (displayMode == 0) Icons.Default.BarChart else Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = "نمودار مقایسه‌ای هزینه‌ها و شارژها",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "مقایسه هزینه‌ها و شارژها",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = rangeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = displayMode == 0,
                    onClick = { displayMode = 0 },
                    label = { Text("ستونی مقایسه‌ای", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("chart_mode_grouped_bars")
                )
                FilterChip(
                    selected = displayMode == 1,
                    onClick = { displayMode = 1 },
                    label = { Text("روند خطی", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("chart_mode_trend_line")
                )
            }

            if (buckets.isEmpty() || selected == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "در بازه زمانی انتخاب‌شده داده‌ای برای مقایسه وجود ندارد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                // Interactive Tooltip Card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("comparative_chart_tooltip")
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
                                text = selected.fullLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected.netBalance >= 0L) StatusSuccessContainer else StatusErrorContainer
                            ) {
                                Text(
                                    text = "تراز: ${formatCurrency(selected.netBalance)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected.netBalance >= 0L) OnStatusSuccessContainer else OnStatusErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "مورد انتظار: ${formatCurrency(selected.expectedCharge)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = expectedColor,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "وصول: ${FinancialRangeAnalytics.formatPercentPersian(selected.collectionRatePercent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "شارژ وصول‌شده: ${formatCurrency(selected.collectedCharge)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = collectedColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "هزینه: ${formatCurrency(selected.expenseAmount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = expenseColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                val maxVal = max(
                    100_000L,
                    buckets.maxOf { max(it.expectedCharge, max(it.collectedCharge, it.expenseAmount)) } * 115L / 100L
                )

                if (displayMode == 0) {
                    val useScroll = buckets.size > 6
                    val chartHeight = 165.dp
                    val rowMod = if (useScroll) {
                        Modifier.horizontalScroll(rememberScrollState()).width((buckets.size * 68).dp)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = rowMod
                                .height(chartHeight + 36.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(chartHeight)
                                    .drawBehind {
                                        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                        drawLine(gridColor, Offset(0f, 0f), Offset(size.width, 0f), 1f, pathEffect = dash)
                                        drawLine(gridColor, Offset(0f, size.height * 0.33f), Offset(size.width, size.height * 0.33f), 1f, pathEffect = dash)
                                        drawLine(gridColor, Offset(0f, size.height * 0.66f), Offset(size.width, size.height * 0.66f), 1f, pathEffect = dash)
                                        drawLine(axisColor, Offset(0f, size.height), Offset(size.width, size.height), 2f)
                                    }
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(chartHeight + 36.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                buckets.forEachIndexed { idx, bucket ->
                                    val isSelected = idx == selectedIdx
                                    val expFrac = (bucket.expectedCharge.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                                    val colFrac = (bucket.collectedCharge.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                                    val costFrac = (bucket.expenseAmount.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedIdx = idx }
                                            .testTag("comparative_bucket_$idx")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(chartHeight)
                                                .then(
                                                    if (isSelected) Modifier.background(
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                                        RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                                                    ) else Modifier
                                                ),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxHeight(),
                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                verticalAlignment = Alignment.Bottom
                                            ) {
                                                MiniBar(expFrac, bucket.expectedCharge > 0L, expectedColor, isSelected)
                                                MiniBar(colFrac, bucket.collectedCharge > 0L, collectedColor, isSelected)
                                                MiniBar(costFrac, bucket.expenseAmount > 0L, expenseColor, isSelected)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = bucket.shortLabel,
                                            fontSize = if (isSelected) 10.5.sp else 9.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Trend Line Chart on Canvas
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(175.dp)
                                .semantics { contentDescription = "نمودار خطی روند شارژ وصول‌شده و هزینه‌ها" }
                                .testTag("comparative_trend_line_canvas")
                        ) {
                            val w = size.width
                            val h = size.height
                            val padTop = 14.dp.toPx()
                            val padBottom = 10.dp.toPx()
                            val usableH = (h - padTop - padBottom).coerceAtLeast(10f)
                            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                            for (i in 0..3) {
                                val y = padTop + usableH * (i / 3f)
                                drawLine(gridColor, Offset(0f, y), Offset(w, y), 1f, pathEffect = dash)
                            }
                            drawLine(axisColor, Offset(0f, h - padBottom), Offset(w, h - padBottom), 2f)

                            val count = buckets.size
                            fun xFor(i: Int): Float = if (count <= 1) w / 2f else (w * 0.06f) + (w * 0.88f) * (i.toFloat() / (count - 1))
                            fun yFor(amount: Long): Float {
                                val ratio = (amount.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                                return (h - padBottom) - ratio * usableH
                            }

                            fun drawSeries(color: Color, selector: (ComparativePeriodBucket) -> Long, fillArea: Boolean) {
                                val linePath = Path()
                                val areaPath = Path()
                                buckets.forEachIndexed { idx, b ->
                                    val pt = Offset(xFor(idx), yFor(selector(b)))
                                    if (idx == 0) {
                                        linePath.moveTo(pt.x, pt.y)
                                        areaPath.moveTo(pt.x, h - padBottom)
                                        areaPath.lineTo(pt.x, pt.y)
                                    } else {
                                        linePath.lineTo(pt.x, pt.y)
                                        areaPath.lineTo(pt.x, pt.y)
                                    }
                                }
                                if (fillArea && count > 1) {
                                    areaPath.lineTo(xFor(count - 1), h - padBottom)
                                    areaPath.close()
                                    drawPath(
                                        path = areaPath,
                                        brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.18f), Color.Transparent))
                                    )
                                }
                                drawPath(
                                    path = linePath,
                                    color = color,
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                buckets.forEachIndexed { idx, b ->
                                    val pt = Offset(xFor(idx), yFor(selector(b)))
                                    val isSel = idx == selectedIdx
                                    drawCircle(color = color, radius = if (isSel) 5.5.dp.toPx() else 3.5.dp.toPx(), center = pt)
                                    if (isSel) {
                                        drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = pt)
                                    }
                                }
                            }

                            drawSeries(expectedColor, { it.expectedCharge }, fillArea = false)
                            drawSeries(collectedColor, { it.collectedCharge }, fillArea = true)
                            drawSeries(expenseColor, { it.expenseAmount }, fillArea = true)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            buckets.forEachIndexed { idx, b ->
                                val isSel = idx == selectedIdx
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedIdx = idx }
                                        .testTag("trend_select_bucket_$idx")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = b.shortLabel,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot("مورد انتظار", expectedColor)
                    Spacer(modifier = Modifier.width(12.dp))
                    LegendDot("وصول‌شده", collectedColor)
                    Spacer(modifier = Modifier.width(12.dp))
                    LegendDot("هزینه‌ها", expenseColor)
                }
            }
        }
    }
}

@Composable
private fun MiniBar(
    fraction: Float,
    hasValue: Boolean,
    color: Color,
    highlighted: Boolean
) {
    val barColor = if (hasValue) color else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = Modifier
            .width(if (highlighted) 10.dp else 8.dp)
            .fillMaxHeight(fraction.coerceAtLeast(if (hasValue) 0.04f else 0.015f))
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
            .background(barColor)
            .then(
                if (highlighted && hasValue) {
                    Modifier.border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                } else Modifier
            )
    )
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * کارت مقایسه سرفصل‌های هزینه بازه انتخاب‌شده نسبت به دوره معادل قبل.
 */
@Composable
fun CategoryExpenseComparisonCard(
    comparisons: List<CategoryComparisonItem>,
    hasPreviousComparison: Boolean,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier
) {
    val active = remember(comparisons) { comparisons.filter { it.currentAmount > 0L || it.previousAmount > 0L } }
    val maxAmount = remember(active) { active.maxOfOrNull { max(it.currentAmount, it.previousAmount) } ?: 1L }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("category_expense_comparison_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusWarningContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = "مقایسه دسته‌بندی هزینه‌ها",
                            tint = OnStatusWarningContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "مقایسه سرفصل‌های هزینه",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasPreviousComparison) {
                            "بازه فعلی در برابر بازه معادل قبلی"
                        } else {
                            "سهم هر سرفصل از کل هزینه‌های ثبت‌شده"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (active.isEmpty()) {
                Text(
                    text = "هزینه‌ای در این بازه زمانی ثبت نشده است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                active.forEach { item ->
                    val currentRatio = (item.currentAmount.toFloat() / maxAmount.toFloat()).coerceIn(0f, 1f)
                    val prevRatio = (item.previousAmount.toFloat() / maxAmount.toFloat()).coerceIn(0f, 1f)
                    val barColor = categoryAccentColor(item.categoryCode)

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(barColor))
                                Text(
                                    text = item.categoryLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "(${FinancialRangeAnalytics.formatPercentPersian(item.sharePercent)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (hasPreviousComparison && item.deltaPercent != null) {
                                    val isUp = item.deltaAmount > 0L
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isUp) StatusErrorContainer else StatusSuccessContainer
                                    ) {
                                        Text(
                                            text = FinancialRangeAnalytics.formatSignedDeltaPercent(item.deltaPercent!!),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isUp) OnStatusErrorContainer else OnStatusSuccessContainer,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = formatCurrency(item.currentAmount),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Current bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(currentRatio.coerceAtLeast(if (item.currentAmount > 0L) 0.03f else 0f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(barColor)
                            )
                        }

                        if (hasPreviousComparison && item.previousAmount > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(prevRatio.coerceAtLeast(0.03f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(MaterialTheme.colorScheme.outline)
                                    )
                                }
                                Text(
                                    text = "قبل: ${formatCurrency(item.previousAmount)}",
                                    fontSize = 9.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * کارت وضعیت وصول شارژ در بازه زمانی شمسی (وصول‌شده، در انتظار تأیید، باقی‌مانده).
 */
@Composable
fun ChargeCollectionProgressCard(
    metrics: RangeFinancialMetrics,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier
) {
    val denominator = max(
        metrics.expectedChargeTotal,
        metrics.approvedIncome + metrics.pendingIncome
    ).coerceAtLeast(1L)
    val approvedWeight = (metrics.approvedIncome.toFloat() / denominator.toFloat()).coerceIn(0f, 1f)
    val pendingWeight = (metrics.pendingIncome.toFloat() / denominator.toFloat()).coerceIn(0f, 1f - approvedWeight)
    val remainingWeight = (1f - approvedWeight - pendingWeight).coerceAtLeast(0f)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("charge_collection_progress_card")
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
                        color = StatusSuccessContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "وضعیت وصول شارژ",
                                tint = OnStatusSuccessContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "نرخ وصول شارژ واحدها",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${PersianDateUtil.formatInt(metrics.settledUnitsCount)} واحد تسویه • ${PersianDateUtil.formatInt(metrics.debtorUnitsCount)} واحد بدهکار",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = FinancialRangeAnalytics.formatPercentPersian(metrics.collectionRatePercent),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Stacked horizontal bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (approvedWeight > 0.005f) {
                    Box(modifier = Modifier.weight(approvedWeight).fillMaxHeight().background(StatusSuccess))
                }
                if (pendingWeight > 0.005f) {
                    Box(modifier = Modifier.weight(pendingWeight).fillMaxHeight().background(StatusWarning))
                }
                if (remainingWeight > 0.005f) {
                    Box(modifier = Modifier.weight(remainingWeight).fillMaxHeight().background(StatusError.copy(alpha = 0.25f)))
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isCompact = maxWidth < 330.dp
                if (isCompact) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CollectionStatRow("وصول‌شده (تأییدشده)", formatCurrency(metrics.approvedIncome), StatusSuccess)
                        CollectionStatRow("در انتظار تأیید", formatCurrency(metrics.pendingIncome), StatusWarning)
                        CollectionStatRow("باقی‌مانده بازه", formatCurrency(metrics.unpaidChargeGap), StatusError)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CollectionMiniCard("وصول‌شده", formatCurrency(metrics.approvedIncome), StatusSuccess, Modifier.weight(1f))
                        CollectionMiniCard("در انتظار", formatCurrency(metrics.pendingIncome), StatusWarning, Modifier.weight(1f))
                        CollectionMiniCard("باقی‌مانده", formatCurrency(metrics.unpaidChargeGap), StatusError, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CollectionStatRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(accent))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(text = value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent)
    }
}

@Composable
private fun categoryAccentColor(code: String): Color = when (code) {
    "ELEVATOR" -> MaterialTheme.colorScheme.primary
    "CLEANING" -> StatusSuccess
    "UTILITIES" -> StatusInfo
    "FACILITIES" -> StatusWarning
    "SECURITY" -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.secondary
}
