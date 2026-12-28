package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.OverdueReminderRule
import com.example.data.security.BuildingFinancePolicy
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
import com.example.util.OverdueExpenseHighlight
import com.example.util.OverdueReminderCandidate
import com.example.util.PersianDateUtil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverdueReminderAutomationCard(
    rule: OverdueReminderRule,
    candidates: List<OverdueReminderCandidate>,
    recentLogsCount: Int,
    formatCurrency: (Long) -> String,
    onOpenSettings: () -> Unit,
    onOpenDispatch: () -> Unit,
    onOpenHistory: () -> Unit,
    onQuickBulkSms: () -> Unit,
    modifier: Modifier = Modifier
) {
    val autoEligibleCount = candidates.count { it.isEligibleForAuto }
    val totalOverdueAmount = candidates.sumOf { it.totalPayable }
    val cooldownCount = candidates.count { it.inCooldown }
    val smsReadyCount = candidates.count { it.hasValidSmsPhone }

    val reminderAccent = if (rule.enabled && autoEligibleCount > 0) StatusWarning else MaterialTheme.colorScheme.primary
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        accentTint = reminderAccent,
        elevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("overdue_reminder_automation_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(
                            reminderAccent.copy(alpha = 0.11f),
                            androidx.compose.ui.graphics.Color.Transparent
                        )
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .glassInnerWell(
                                shape = RoundedCornerShape(12.dp),
                                accentTint = if (rule.enabled) reminderAccent else null
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "سیستم یادآور خودکار",
                            tint = if (rule.enabled) reminderAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "یادآور خودکار معوقی شارژ",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "هر ${PersianDateUtil.formatInt(rule.repeatIntervalDays)} روز • حداقل: ${formatCurrency(rule.minDebtThreshold)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (rule.enabled) StatusSuccessContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = if (rule.enabled) "فعال" else "غیرفعال",
                        color = if (rule.enabled) OnStatusSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Summary metrics row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReminderStatPill(
                    label = "مشمول یادآور",
                    value = "${PersianDateUtil.formatInt(candidates.size)} واحد",
                    isAlert = candidates.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                )
                ReminderStatPill(
                    label = "جمع معوقی",
                    value = formatCurrency(totalOverdueAmount),
                    isAlert = totalOverdueAmount > 0L,
                    modifier = Modifier.weight(1.3f)
                )
                ReminderStatPill(
                    label = "آماده پیامک",
                    value = "${PersianDateUtil.formatInt(smsReadyCount)} شماره",
                    isAlert = false,
                    modifier = Modifier.weight(1f)
                )
            }

            // Active channels chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (rule.sendInAppMessage) ChannelTag("پیام درون‌برنامه‌ای")
                if (rule.sendLocalNotification) ChannelTag("اعلان گوشی")
                if (rule.enableSmsQueue) ChannelTag("صف پیامک (smsto)")
                if (rule.includeRecentBuildingExpenses) ChannelTag("شامل هزینه‌های ساختمان")
                if (cooldownCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = StatusWarningContainer
                    ) {
                        Text(
                            text = "${PersianDateUtil.formatInt(cooldownCount)} واحد در دوره انتظار",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnStatusWarningContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (autoEligibleCount > 0 && rule.enabled) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusWarningContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${PersianDateUtil.formatInt(autoEligibleCount)} واحد هم‌اکنون واجد شرایط ارسال یادآور هستند.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = OnStatusWarningContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Primary actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenDispatch,
                    enabled = candidates.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_dispatch_overdue_reminders")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ارسال و مدیریت صف", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onQuickBulkSms,
                    enabled = candidates.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_overdue_sms_queue")
                ) {
                    Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("پیامک گروهی", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_overdue_reminder_settings")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تنظیمات قوانین", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenHistory,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_overdue_reminder_history")
                ) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (recentLogsCount > 0) "تاریخچه (${PersianDateUtil.formatInt(recentLogsCount)})" else "تاریخچه ارسال",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            if (rule.lastAutoRunTimestamp > 0L) {
                Text(
                    text = "آخرین اجرای خودکار: ${PersianDateUtil.formatJalaliDateTime(rule.lastAutoRunTimestamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReminderStatPill(
    label: String,
    value: String,
    isAlert: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isAlert) StatusErrorContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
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
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isAlert) OnStatusErrorContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChannelTag(label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = StatusInfo.copy(alpha = 0.12f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ResidentOverdueReminderBanner(
    unitNumber: Int,
    baseDebt: Long,
    lateFee: Long,
    daysOverdue: Int,
    expenseHighlights: List<OverdueExpenseHighlight>,
    policy: BuildingFinancePolicy?,
    formatCurrency: (Long) -> String,
    onPayNowClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    canPay: Boolean = true
) {
    if (baseDebt <= 0L) return
    val totalPayable = baseDebt + lateFee.coerceAtLeast(0L)
    val isUrgent = daysOverdue > 0
    val containerColor = if (isUrgent) StatusErrorContainer.copy(alpha = 0.72f) else StatusWarningContainer.copy(alpha = 0.72f)
    val borderColor = if (isUrgent) StatusError.copy(alpha = 0.45f) else StatusWarning.copy(alpha = 0.45f)
    val contentInk = if (isUrgent) OnStatusErrorContainer else OnStatusWarningContainer

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("resident_overdue_reminder_banner")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "یادآوری بدهی معوقه",
                        tint = if (isUrgent) StatusError else StatusWarning,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = if (isUrgent) {
                                "یادآوری معوقی شارژ واحد ${PersianDateUtil.formatInt(unitNumber)} (${PersianDateUtil.formatInt(daysOverdue)} روز تأخیر)"
                            } else {
                                "یادآوری پرداخت شارژ واحد ${PersianDateUtil.formatInt(unitNumber)}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = contentInk
                        )
                        Text(
                            text = "جمع قابل پرداخت: ${formatCurrency(totalPayable)}" +
                                if (lateFee > 0L) " (شامل ${formatCurrency(lateFee)} جریمه دیرکرد)" else "",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = contentInk
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("btn_dismiss_resident_overdue_banner")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "بستن یادآور",
                        tint = contentInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (expenseHighlights.isNotEmpty()) {
                val summaryLine = expenseHighlights.joinToString(" • ") {
                    "${it.title} (${formatCurrency(it.amount)})"
                }
                Text(
                    text = "هزینه‌های شاخص اخیر ساختمان: $summaryLine",
                    style = MaterialTheme.typography.labelSmall,
                    color = contentInk.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (policy != null && policy.hasBankInfo()) {
                val bankHint = buildString {
                    if (policy.bankName.isNotBlank()) append("${policy.bankName}: ")
                    if (policy.cardNumber.isNotBlank()) append(policy.formattedCardNumber())
                    else append(policy.formattedIban())
                }
                Text(
                    text = "واریز به حساب مدیریت — $bankHint",
                    style = MaterialTheme.typography.labelSmall,
                    color = contentInk.copy(alpha = 0.88f)
                )
            }

            if (canPay) {
                Button(
                    onClick = onPayNowClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isUrgent) StatusError else StatusWarning,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_pay_from_overdue_banner")
                ) {
                    Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ثبت فیش پرداخت شارژ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
