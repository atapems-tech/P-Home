package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.OverdueReminderRule
import com.example.data.repository.ReserveFundSettings
import com.example.ui.components.MonthlyAutomationReminderCard
import com.example.ui.components.OverdueReminderAutomationCard
import com.example.ui.components.ReserveFundBreakdownCard
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.util.OverdueReminderCandidate

/**
 * تب «اتوماسیون و یادآوری‌ها» در کنار تب‌های هزینه‌ها، فیش‌ها، شارژ و نمودارها.
 */
@Composable
internal fun ManagerFinanceAutomationTabPane(
    totalBalance: Long,
    needsMonthlyCharge: Boolean,
    eligibleLateFeeCount: Int,
    estimatedLateFeeTotal: Long,
    debtorUnitsCount: Int,
    formatCurrency: (Long) -> String,
    onIssueMonthlyCharge: () -> Unit,
    onApplyLateFees: () -> Unit,
    onSendBulkSms: () -> Unit,
    reserveFund: ReserveFundSettings?,
    onEditReserveFund: (() -> Unit)?,
    onOpenRecurringExpenses: (() -> Unit)?,
    onOpenPeriodSettings: () -> Unit,
    onEditFinancePolicy: () -> Unit,
    onExportUnitsCsv: (() -> Unit)? = null,
    onExportExpensesCsv: (() -> Unit)? = null,
    onExportPaymentsCsv: (() -> Unit)? = null,
    onOpenAdvancedReport: (() -> Unit)? = null,
    overdueReminderRule: OverdueReminderRule? = null,
    overdueReminderCandidates: List<OverdueReminderCandidate> = emptyList(),
    overdueReminderLogsCount: Int = 0,
    onOpenReminderSettings: (() -> Unit)? = null,
    onOpenReminderDispatch: (() -> Unit)? = null,
    onOpenReminderHistory: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val hasPendingAutomation = needsMonthlyCharge ||
        (eligibleLateFeeCount > 0 && estimatedLateFeeTotal > 0L) ||
        debtorUnitsCount > 0

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("manager_automation_tab_list"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            if (hasPendingAutomation) {
                MonthlyAutomationReminderCard(
                    needsMonthlyCharge = needsMonthlyCharge,
                    eligibleLateFeeCount = eligibleLateFeeCount,
                    estimatedLateFeeTotal = estimatedLateFeeTotal,
                    debtorUnitsCount = debtorUnitsCount,
                    formatCurrency = formatCurrency,
                    onIssueMonthlyCharge = onIssueMonthlyCharge,
                    onApplyLateFees = onApplyLateFees,
                    onSendBulkSms = onSendBulkSms
                )
            } else {
                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    tier = GlassTier.DENSE,
                    accentTint = StatusSuccess,
                    elevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("automation_all_clear_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(StatusSuccess.copy(alpha = 0.12f), Color.Transparent)
                                )
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = StatusSuccess
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "همه یادآوری‌های این ماه انجام شده است",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "شارژ ماه جاری صادر شده و اقدام معوقه‌ای ثبت نشده است.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (overdueReminderRule != null && onOpenReminderSettings != null && onOpenReminderDispatch != null && onOpenReminderHistory != null) {
            item {
                OverdueReminderAutomationCard(
                    rule = overdueReminderRule,
                    candidates = overdueReminderCandidates,
                    recentLogsCount = overdueReminderLogsCount,
                    formatCurrency = formatCurrency,
                    onOpenSettings = onOpenReminderSettings,
                    onOpenDispatch = onOpenReminderDispatch,
                    onOpenHistory = onOpenReminderHistory,
                    onQuickBulkSms = onSendBulkSms
                )
            }
        }

        if (reserveFund != null) {
            item {
                ReserveFundBreakdownCard(
                    totalBalance = totalBalance,
                    settings = reserveFund,
                    formatCurrency = formatCurrency,
                    isManager = true,
                    onEditSettings = onEditReserveFund
                )
            }
        }

        if (onOpenRecurringExpenses != null) {
            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    tier = GlassTier.DENSE,
                    accentTint = MaterialTheme.colorScheme.primary,
                    elevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), Color.Transparent)
                                )
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "هزینه‌های ثابت و تکرارشونده ماهانه",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = "ثبت الگوهایی مثل نظافت، سرویس آسانسور و نگهبانی برای درج سریع هر ماه.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        OutlinedButton(
                            onClick = onOpenRecurringExpenses,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_recurring_expenses")
                        ) {
                            Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مدیریت الگوهای هزینه ثابت", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                tier = GlassTier.DENSE,
                accentTint = MaterialTheme.colorScheme.secondary,
                elevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("finance_settings_redirect_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f), Color.Transparent)
                            )
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "تنظیمات دوره مالی و حساب بانکی",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "ویرایش دوره مالی جاری، شماره کارت و شبا، روز سررسید و جریمه دیرکرد در بخش تنظیمات ساختمان قرار دارد.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenPeriodSettings,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_period_settings")
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("دوره مالی", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onEditFinancePolicy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_bank_settings_from_finance")
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("بانک و جریمه", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        if (onOpenAdvancedReport != null || onExportUnitsCsv != null || onExportExpensesCsv != null || onExportPaymentsCsv != null) {
            item {
                LiquidGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    tier = GlassTier.DENSE,
                    accentTint = MaterialTheme.colorScheme.primary,
                    elevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_csv_export_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), Color.Transparent)
                                )
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "گزارش‌های تحلیلی و خروجی اکسل (CSV)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = "گزارش جامع PDF با نمودار مقایسه‌ای، یا فایل‌های اکسل/CSV فارسی بر اساس بازه زمانی شمسی.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (onOpenAdvancedReport != null) {
                            Button(
                                onClick = onOpenAdvancedReport,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_open_advanced_report_automation")
                            ) {
                                Icon(Icons.Default.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("گزارش جامع بازه شمسی (PDF / Excel)", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onExportUnitsCsv != null) {
                                OutlinedButton(
                                    onClick = onExportUnitsCsv,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_export_units_csv_finance")
                                ) {
                                    Text("واحدها", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (onExportExpensesCsv != null) {
                                OutlinedButton(
                                    onClick = onExportExpensesCsv,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_export_expenses_csv")
                                ) {
                                    Text("هزینه‌ها", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (onExportPaymentsCsv != null) {
                                OutlinedButton(
                                    onClick = onExportPaymentsCsv,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_export_payments_csv")
                                ) {
                                    Text("فیش‌ها", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
