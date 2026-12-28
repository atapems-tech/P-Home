package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun PaymentHistoryBarChart(
    payments: List<PaymentReceiptEntity>,
    currentUnit: UnitEntity?,
    monthlyTargetDue: Long,
    formatCurrency: (Long) -> String,
    modifier: Modifier = Modifier
) {
    val targetDue = monthlyTargetDue.coerceAtLeast(0L)
    val monthlyData = remember(payments, currentUnit, targetDue) {
        buildSixMonthPaymentHistory(payments, currentUnit, targetDue)
    }

    var selectedMonthIndex by remember { mutableIntStateOf(5) }
    val selectedItem = monthlyData.getOrNull(selectedMonthIndex) ?: monthlyData.last()

    val maxRecorded = monthlyData.maxOfOrNull { it.totalRecorded } ?: targetDue
    val chartCeiling = kotlin.math.max(targetDue * 12 / 10, maxRecorded * 11 / 10).coerceAtLeast(100000L)

    var animationTriggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animationTriggered = true }

    val totalSixMonthPaid = monthlyData.sumOf { it.paidAmount }
    val fullyPaidMonthsCount = monthlyData.count { it.isFullyPaid }
    val complianceRate = if (targetDue > 0L) (fullyPaidMonthsCount * 100) / 6 else 0

    val gridLineColor = MaterialTheme.colorScheme.outlineVariant
    val axisLineColor = MaterialTheme.colorScheme.outline

    val chartAccent = if (complianceRate >= 80) StatusSuccess else MaterialTheme.colorScheme.primary

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        accentTint = chartAccent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("resident_payment_bar_chart")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            chartAccent.copy(alpha = 0.08f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.03f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                            .size(36.dp)
                            .glassInnerWell(RoundedCornerShape(11.dp), accentTint = MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "نمودار پرداخت ۶ ماه گذشته",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "روند واریزی نسبت به شارژ مصوب ماهانه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (complianceRate >= 80) StatusSuccess.copy(alpha = 0.15f) else StatusWarning.copy(alpha = 0.15f),
                    modifier = Modifier.testTag("chart_compliance_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = null,
                            tint = if (complianceRate >= 80) OnStatusSuccessContainer else OnStatusWarningContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$complianceRate٪ انضباط مالی",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (complianceRate >= 80) OnStatusSuccessContainer else OnStatusWarningContainer
                        )
                    }
                }
            }

            AnimatedVisibility(visible = true, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(RoundedCornerShape(14.dp))
                        .padding(12.dp)
                        .testTag("chart_tooltip_info"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = selectedItem.yearMonthLabel,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (selectedItem.isCurrentMonth) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 2.dp)
                                    ) {
                                        Text(
                                            text = "دوره جاری",
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (selectedItem.targetDue > 0L) {
                                    "شارژ مصوب: ${formatCurrency(selectedItem.targetDue)}"
                                } else {
                                    "تعرفه شارژ ثبت‌نشده"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val statusAccent = when {
                                selectedItem.isFullyPaid -> StatusSuccess
                                selectedItem.isPendingOnly || selectedItem.isPartiallyPaid -> StatusWarning
                                else -> StatusError
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = when {
                                        selectedItem.paidAmount > 0 -> formatCurrency(selectedItem.paidAmount)
                                        selectedItem.pendingAmount > 0 -> formatCurrency(selectedItem.pendingAmount)
                                        else -> "۰ تومان"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    color = statusAccent,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Icon(
                                    imageVector = when {
                                        selectedItem.isFullyPaid -> Icons.Default.CheckCircle
                                        selectedItem.isPendingOnly -> Icons.Default.HourglassTop
                                        selectedItem.isPartiallyPaid -> Icons.Default.Info
                                        else -> Icons.Default.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = statusAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = when {
                                    selectedItem.isFullyPaid -> "تسویه کامل (${selectedItem.paymentCount} فیش)"
                                    selectedItem.isPendingOnly -> "در انتظار تأیید مدیریت"
                                    selectedItem.isPartiallyPaid -> "پرداخت ناقص (${formatCurrency(selectedItem.targetDue - selectedItem.paidAmount)} مانده)"
                                    else -> "پرداخت نشده (معوق)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

            val chartHeight = 160.dp
            val targetRatio = if (targetDue > 0L) (targetDue.toFloat() / chartCeiling.toFloat()).coerceIn(0.1f, 0.95f) else 0f

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight + 36.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .drawBehind {
                            val w = size.width
                            val h = size.height
                            drawLine(gridLineColor, Offset(0f, 0f), Offset(w, 0f), strokeWidth = 1f)
                            drawLine(gridLineColor, Offset(0f, h * 0.33f), Offset(w, h * 0.33f), strokeWidth = 1f)
                            drawLine(gridLineColor, Offset(0f, h * 0.66f), Offset(w, h * 0.66f), strokeWidth = 1f)
                            drawLine(axisLineColor, Offset(0f, h), Offset(w, h), strokeWidth = 2f)

                            if (targetRatio > 0f) {
                                val targetY = h * (1f - targetRatio)
                                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                drawLine(
                                    color = StatusInfo.copy(alpha = 0.85f),
                                    start = Offset(0f, targetY),
                                    end = Offset(w, targetY),
                                    strokeWidth = 2.5f,
                                    pathEffect = dashEffect
                                )
                            }
                        }
                        .testTag("chart_reference_line")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight + 36.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    monthlyData.forEachIndexed { index, item ->
                        val isSelected = index == selectedMonthIndex
                        val fillRatio = (item.totalRecorded.toFloat() / chartCeiling.toFloat()).coerceIn(0f, 1f)
                        val animatedHeightFraction by animateFloatAsState(
                            targetValue = if (animationTriggered) fillRatio else 0f,
                            animationSpec = tween(durationMillis = 650 + (index * 60), easing = FastOutSlowInEasing),
                            label = "bar_anim_$index"
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedMonthIndex = index }
                                .testTag("bar_chart_month_$index")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(chartHeight),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(if (isSelected) 28.dp else 22.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        )
                                )

                                if (animatedHeightFraction > 0.01f) {
                                    val barBrush = when {
                                        item.isFullyPaid -> Brush.verticalGradient(listOf(StatusSuccess, OnStatusSuccessContainer))
                                        item.isPendingOnly -> Brush.verticalGradient(listOf(StatusWarning, OnStatusWarningContainer))
                                        item.isPartiallyPaid -> Brush.verticalGradient(listOf(StatusWarning, StatusSuccess))
                                        else -> Brush.verticalGradient(listOf(StatusError.copy(alpha = 0.7f), StatusError))
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(if (isSelected) 28.dp else 22.dp)
                                            .fillMaxHeight(fraction = animatedHeightFraction)
                                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                            .background(barBrush)
                                            .then(
                                                if (isSelected) {
                                                    Modifier.border(
                                                        width = 2.dp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                                                    )
                                                } else Modifier
                                            )
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .width(if (isSelected) 28.dp else 22.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(StatusError.copy(alpha = 0.6f))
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
                                textAlign = TextAlign.Center
                            )

                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            item.isFullyPaid -> StatusSuccess
                                            item.isPendingOnly || item.isPartiallyPaid -> StatusWarning
                                            else -> StatusError
                                        }
                                    )
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .testTag("chart_legend"),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(StatusSuccess))
                    Text("واریز تأیید شده", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(StatusWarning))
                    Text("در انتظار بررسی", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.width(16.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(StatusInfo))
                    Text(
                        text = if (targetDue > 0L) "شارژ مصوب (${formatCurrency(targetDue)})" else "شارژ مصوب: نامشخص",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassInnerWell(RoundedCornerShape(14.dp), accentTint = MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مجموع واریزی ۶ ماه:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatCurrency(totalSixMonthPaid),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = "میانگین واریزی ماهانه:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatCurrency(totalSixMonthPaid / 6),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
