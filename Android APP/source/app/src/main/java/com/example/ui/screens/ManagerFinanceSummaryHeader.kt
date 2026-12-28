package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FinancialPeriodEntity
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassAnimatedText
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassStatusPulseDot
import com.example.ui.components.glassInnerWell
import com.example.ui.components.liquidGlassShimmer
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.ui.viewmodel.FinancialSummary
import com.example.util.PersianDateUtil

/**
 * سربرگ بازطراحی‌شده و فشرده امور مالی:
 * فقط موجودی صندوق، آمار کلیدی، نشانگر دوره فعال و ۲ اقدام اصلی (صدور شارژ و گزارش مالی).
 * تنظیمات دوره مالی و حساب بانکی به بخش تنظیمات منتقل شده است.
 */
@Composable
internal fun ManagerFinanceSummaryHeader(
    summary: FinancialSummary,
    currentPeriod: FinancialPeriodEntity?,
    activeUnitsCount: Int,
    estimatedCycleChargeTotal: Long,
    formatCurrency: (Long) -> String,
    onIssueCycleCharges: (String) -> Unit,
    onShareReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showIssueConfirmDialog by remember { mutableStateOf(false) }
    val balanceAccent by animateColorAsState(
        targetValue = if (summary.totalBalance >= 0L) StatusSuccess else StatusError,
        animationSpec = tween(durationMillis = 280),
        label = "finance_header_balance_accent"
    )
    val gradientStart = balanceAccent.copy(alpha = 0.14f)
    val gradientMid = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)

    LiquidGlassCard(
        shape = RoundedCornerShape(24.dp),
        tier = GlassTier.DENSE,
        accentTint = balanceAccent,
        elevation = 6.dp,
        borderWidth = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("manager_finance_summary_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassShimmer(shape = RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(gradientStart, gradientMid, Color.Transparent)
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .glassInnerWell(
                                    shape = RoundedCornerShape(12.dp),
                                    accentTint = balanceAccent
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = balanceAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مانده صندوق ساختمان",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            LiquidGlassAnimatedText(
                                text = formatCurrency(summary.totalBalance),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = balanceAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (currentPeriod != null) {
                        val isOpen = currentPeriod.status.equals("Open", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOpen) StatusSuccessContainer.copy(alpha = 0.85f) else StatusWarningContainer.copy(alpha = 0.85f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LiquidGlassStatusPulseDot(
                                    color = if (isOpen) StatusSuccess else StatusWarning,
                                    isLive = isOpen,
                                    size = 5.dp
                                )
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = if (isOpen) OnStatusSuccessContainer else OnStatusWarningContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = currentPeriod.periodName,
                                    color = if (isOpen) OnStatusSuccessContainer else OnStatusWarningContainer,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FinanceKpiChip(
                        label = "درآمد تأییدشده",
                        value = formatCurrency(summary.totalApprovedIncome),
                        accent = StatusSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    FinanceKpiChip(
                        label = "هزینه‌ها",
                        value = formatCurrency(summary.totalExpenses),
                        accent = StatusWarning,
                        modifier = Modifier.weight(1f)
                    )
                    FinanceKpiChip(
                        label = "بدهی واحدها",
                        value = formatCurrency(summary.totalOutstandingDebt),
                        accent = StatusError,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showIssueConfirmDialog = true },
                        enabled = activeUnitsCount > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_issue_cycle_charges")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("صدور شارژ دوره", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onShareReport,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_share_finance_report")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("گزارش مالی", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    if (showIssueConfirmDialog) {
        val label = currentPeriod?.periodName ?: "دوره جاری"
        AlertDialog(
            onDismissRequest = { showIssueConfirmDialog = false },
            title = { Text("تأیید صدور شارژ دوره", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "شارژ محاسبه‌شده مطابق فرمول ساختمان برای ${PersianDateUtil.formatInt(activeUnitsCount)} واحد فعال به مجموع تقریبی ${formatCurrency(estimatedCycleChargeTotal)} به مانده بدهی واحدها در «$label» اضافه شود؟",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showIssueConfirmDialog = false
                        onIssueCycleCharges(label)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_confirm_issue_cycle_charges")
                ) {
                    Text("صدور قطعی شارژ")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showIssueConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun FinanceKpiChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.glassInnerWell(
            shape = RoundedCornerShape(14.dp),
            accentTint = accent
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LiquidGlassAnimatedText(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

internal fun financeExpenseCategoryLabel(category: String): String = when (category.uppercase()) {
    "ELEVATOR" -> "آسانسور"
    "CLEANING" -> "نظافت"
    "UTILITIES" -> "قبوض"
    "FACILITIES" -> "تأسیسات"
    "SECURITY" -> "حفاظت"
    else -> "سایر"
}
