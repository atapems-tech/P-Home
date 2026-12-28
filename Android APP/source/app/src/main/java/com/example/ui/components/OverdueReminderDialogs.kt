package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Sms
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExpenseEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.OverdueReminderRule
import com.example.data.repository.ReminderChannel
import com.example.data.repository.ReminderDispatchStatus
import com.example.data.repository.ReminderLogEntry
import com.example.data.repository.ReminderTriggerType
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarningContainer
import com.example.util.OverdueReminderCandidate
import com.example.util.OverdueReminderEngine
import com.example.util.PersianDateUtil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverdueReminderSettingsDialog(
    initialRule: OverdueReminderRule,
    buildingName: String,
    policy: BuildingFinancePolicy?,
    sampleUnit: UnitEntity?,
    recentExpenses: List<ExpenseEntity>,
    totalUnitsCount: Int,
    formatCurrency: (Long) -> String,
    onSave: (OverdueReminderRule) -> Unit,
    onDismiss: () -> Unit
) {
    var enabled by remember(initialRule) { mutableStateOf(initialRule.enabled) }
    var sendInApp by remember(initialRule) { mutableStateOf(initialRule.sendInAppMessage) }
    var sendNotif by remember(initialRule) { mutableStateOf(initialRule.sendLocalNotification) }
    var enableSms by remember(initialRule) { mutableStateOf(initialRule.enableSmsQueue) }
    var minDebtInput by remember(initialRule) {
        mutableStateOf(if (initialRule.minDebtThreshold > 0L) initialRule.minDebtThreshold.toString() else "0")
    }
    var repeatDays by remember(initialRule) { mutableStateOf(initialRule.repeatIntervalDays) }
    var startDelayDays by remember(initialRule) { mutableStateOf(initialRule.startDaysAfterDue) }
    var includeLateFee by remember(initialRule) { mutableStateOf(initialRule.includeLateFeeEstimate) }
    var includeExpenses by remember(initialRule) { mutableStateOf(initialRule.includeRecentBuildingExpenses) }
    var includeBankInfo by remember(initialRule) { mutableStateOf(initialRule.includeBankInfo) }
    var targetSplit by remember(initialRule) { mutableStateOf(initialRule.targetSplitOwnerAndTenant) }
    var customNote by remember(initialRule) { mutableStateOf(initialRule.customNote) }

    val draftRule = remember(
        enabled, sendInApp, sendNotif, enableSms, minDebtInput,
        repeatDays, startDelayDays, includeLateFee, includeExpenses,
        includeBankInfo, targetSplit, customNote
    ) {
        OverdueReminderRule(
            enabled = enabled,
            sendInAppMessage = sendInApp,
            sendLocalNotification = sendNotif,
            enableSmsQueue = enableSms,
            minDebtThreshold = minDebtInput.filter { it.isDigit() }.toLongOrNull() ?: 0L,
            repeatIntervalDays = repeatDays,
            startDaysAfterDue = startDelayDays,
            includeLateFeeEstimate = includeLateFee,
            includeRecentBuildingExpenses = includeExpenses,
            includeBankInfo = includeBankInfo,
            targetSplitOwnerAndTenant = targetSplit,
            customNote = customNote,
            lastAutoRunTimestamp = initialRule.lastAutoRunTimestamp,
            updatedAt = initialRule.updatedAt
        ).normalized()
    }

    val previewText = remember(draftRule, buildingName, policy, sampleUnit, recentExpenses, totalUnitsCount) {
        val unit = sampleUnit ?: UnitEntity(
            id = "sample",
            buildingId = "sample",
            unitNumber = 4,
            residentName = "خانواده رضایی",
            residentPhone = "09120000000",
            areaSqm = 95.0,
            currentDebt = 1_500_000L
        )
        val previewDebt = unit.currentDebt.coerceAtLeast(1_500_000L)
        val previewLateFee = if (draftRule.includeLateFeeEstimate && policy != null) {
            policy.calculateLateFee(previewDebt)
        } else 0L
        val highlights = if (draftRule.includeRecentBuildingExpenses) {
            OverdueReminderEngine.computeExpenseHighlights(recentExpenses, totalUnitsCount.coerceAtLeast(1), 2)
        } else emptyList()

        OverdueReminderEngine.buildUnitReminderMessage(
            buildingName = buildingName,
            unit = unit,
            baseDebt = previewDebt,
            lateFee = previewLateFee,
            policy = policy,
            rule = draftRule,
            expenseHighlights = highlights,
            daysOverdue = draftRule.startDaysAfterDue.coerceAtLeast(3),
            formatCurrency = formatCurrency
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 760.dp)
                .testTag("dialog_overdue_reminder_settings")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "تنظیمات یادآور خودکار معوقی‌ها",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                ReminderSwitchRow(
                    title = "فعال‌سازی یادآور خودکار",
                    subtitle = "ارسال خودکار پیام درون‌برنامه‌ای و اعلان پس از سررسید",
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    testTag = "switch_overdue_reminder_enabled"
                )

                HorizontalDivider()
                Text("کانال‌های یادآوری", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                ReminderSwitchRow(
                    title = "پیام درون‌برنامه‌ای به واحد",
                    subtitle = "ثبت خودکار در گفتگوی مستقیم مدیر و ساکن",
                    checked = sendInApp,
                    onCheckedChange = { sendInApp = it },
                    testTag = "switch_channel_in_app"
                )
                ReminderSwitchRow(
                    title = "اعلان سیستمی گوشی",
                    subtitle = "نمایش نوتیفیکیشن خلاصه و یادآوری سررسید",
                    checked = sendNotif,
                    onCheckedChange = { sendNotif = it },
                    testTag = "switch_channel_notification"
                )
                ReminderSwitchRow(
                    title = "آماده‌سازی صف پیامک (smsto)",
                    subtitle = "باز کردن اپلیکیشن پیامک با متن و شماره‌ها بدون نیاز به مجوز حساس",
                    checked = enableSms,
                    onCheckedChange = { enableSms = it },
                    testTag = "switch_channel_sms_queue"
                )

                HorizontalDivider()
                Text("بازه تکرار یادآور", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OverdueReminderRule.INTERVAL_OPTIONS_DAYS.forEach { days ->
                        FilterChip(
                            selected = repeatDays == days,
                            onClick = { repeatDays = days },
                            label = { Text("هر ${PersianDateUtil.formatInt(days)} روز", fontSize = 11.sp, maxLines = 1) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("chip_repeat_days_$days")
                        )
                    }
                }

                Text("شروع پس از روز سررسید", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OverdueReminderRule.START_DELAY_OPTIONS_DAYS.forEach { delay ->
                        FilterChip(
                            selected = startDelayDays == delay,
                            onClick = { startDelayDays = delay },
                            label = {
                                Text(
                                    text = if (delay == 0) "روز سررسید" else "+${PersianDateUtil.formatInt(delay)} روز",
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("chip_start_delay_$delay")
                        )
                    }
                }

                MoneyAmountTextField(
                    value = minDebtInput,
                    onValueChange = { minDebtInput = it },
                    label = { Text("حداقل مبلغ بدهی برای ارسال یادآور (تومان)") },
                    modifier = Modifier.testTag("input_min_debt_threshold")
                )

                HorizontalDivider()
                Text("محتوای پیام یادآور", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                ReminderSwitchRow(
                    title = "درج خلاصه هزینه‌های اخیر ساختمان",
                    subtitle = "نمایش اقلام هزینه شاخص و سهم تقریبی واحد برای شفافیت",
                    checked = includeExpenses,
                    onCheckedChange = { includeExpenses = it },
                    testTag = "switch_include_expenses"
                )
                ReminderSwitchRow(
                    title = "درج برآورد جریمه دیرکرد",
                    subtitle = "محاسبه بر اساس سیاست مالی ساختمان",
                    checked = includeLateFee,
                    onCheckedChange = { includeLateFee = it },
                    testTag = "switch_include_late_fee"
                )
                ReminderSwitchRow(
                    title = "درج شماره کارت و شبا",
                    subtitle = "نمایش اطلاعات بانکی مدیریت در متن پیام",
                    checked = includeBankInfo,
                    onCheckedChange = { includeBankInfo = it },
                    testTag = "switch_include_bank_info"
                )
                ReminderSwitchRow(
                    title = "تفکیک مخاطب مالک و مستاجر",
                    subtitle = "در صورت ثبت تفکیک بدهی، شماره مالک و مستاجر جداگانه درج می‌شود",
                    checked = targetSplit,
                    onCheckedChange = { targetSplit = it },
                    testTag = "switch_target_split"
                )

                OutlinedTextField(
                    value = customNote,
                    onValueChange = { customNote = it.take(280) },
                    label = { Text("یادداشت اختیاری مدیر (مثلاً زمان جلسه)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_reminder_custom_note")
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "پیش‌نمایش متن یادآور:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = { onSave(draftRule.copy(updatedAt = System.currentTimeMillis())) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_save_overdue_reminder_settings")
                    ) {
                        Text("ذخیره تنظیمات", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun OverdueReminderDispatchDialog(
    candidates: List<OverdueReminderCandidate>,
    formatCurrency: (Long) -> String,
    onDispatchInApp: (List<OverdueReminderCandidate>) -> Unit,
    onSendSingleSms: (OverdueReminderCandidate) -> Unit,
    onSendBulkSms: (List<OverdueReminderCandidate>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedUnitIds by remember(candidates) {
        mutableStateOf(
            candidates.filter { !it.inCooldown }.map { it.unit.id }.ifEmpty { candidates.map { it.unit.id } }.toSet()
        )
    }
    val selectedCandidates = remember(candidates, selectedUnitIds) {
        candidates.filter { it.unit.id in selectedUnitIds }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "صف ارسال یادآور معوقی‌ها (${PersianDateUtil.formatInt(candidates.size)} واحد)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusInfo.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "پیام درون‌برنامه‌ای بلافاصله ارسال می‌شود. برای پیامک، اپلیکیشن پیامک گوشی با متن و شماره‌ها باز می‌شود.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (candidates.isEmpty()) {
                    Text(
                        text = "هیچ واحد بدهکاری در آستانه تعریف‌شده برای ارسال یادآور وجود ندارد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${PersianDateUtil.formatInt(selectedCandidates.size)} واحد انتخاب شده",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = {
                                selectedUnitIds = if (selectedUnitIds.size == candidates.size) {
                                    emptySet()
                                } else {
                                    candidates.map { it.unit.id }.toSet()
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_toggle_select_all_reminders")
                        ) {
                            Text(if (selectedUnitIds.size == candidates.size) "لغو همه" else "انتخاب همه", fontSize = 11.sp)
                        }
                    }

                    candidates.forEach { cand ->
                        val isChecked = cand.unit.id in selectedUnitIds
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, if (isChecked) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reminder_candidate_card_${cand.unit.unitNumber}")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selectedUnitIds = if (checked) selectedUnitIds + cand.unit.id else selectedUnitIds - cand.unit.id
                                        },
                                        modifier = Modifier.testTag("checkbox_reminder_unit_${cand.unit.unitNumber}")
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "واحد ${PersianDateUtil.formatInt(cand.unit.unitNumber)} • ${cand.unit.residentName.ifBlank { "ساکن" }}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "بدهی: ${formatCurrency(cand.totalPayable)}" +
                                                if (cand.lateFee > 0L) " (دیرکرد: ${formatCurrency(cand.lateFee)})" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusError
                                        )
                                        val phonesLabel = cand.recipients.joinToString(" / ") {
                                            "${it.roleLabel}: ${it.phone.ifBlank { "بدون شماره" }}"
                                        }
                                        Text(
                                            text = phonesLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (cand.inCooldown) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = StatusWarningContainer) {
                                            Text(
                                                text = "در دوره انتظار",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnStatusWarningContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else {
                                        Surface(shape = RoundedCornerShape(6.dp), color = StatusSuccessContainer) {
                                            Text(
                                                text = "آماده ارسال",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnStatusSuccessContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { onSendSingleSms(cand) },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_single_sms_unit_${cand.unit.unitNumber}")
                                    ) {
                                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("پیامک تکی", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { onDispatchInApp(selectedCandidates) },
                    enabled = selectedCandidates.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_confirm_send_in_app_reminders")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ارسال درون‌برنامه‌ای + اعلان (${PersianDateUtil.formatInt(selectedCandidates.size)})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSendBulkSms(selectedCandidates) },
                        enabled = selectedCandidates.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_confirm_send_bulk_sms_reminders")
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("پیامک گروهی", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("بستن")
                    }
                }
            }
        },
        modifier = Modifier.testTag("dialog_overdue_reminder_dispatch")
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverdueReminderHistoryDialog(
    logs: List<ReminderLogEntry>,
    formatCurrency: (Long) -> String,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit
) {
    var channelFilter by remember { mutableStateOf("ALL") }
    var confirmClear by remember { mutableStateOf(false) }

    val filtered = remember(logs, channelFilter) {
        when (channelFilter) {
            "IN_APP" -> logs.filter { it.channel == ReminderChannel.IN_APP_MESSAGE }
            "SMS" -> logs.filter { it.channel == ReminderChannel.SMS_INTENT || it.channel == ReminderChannel.BULK_SMS }
            "NOTIF" -> logs.filter { it.channel == ReminderChannel.LOCAL_NOTIFICATION }
            else -> logs
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("تاریخچه ارسال یادآورها", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = channelFilter == "ALL",
                        onClick = { channelFilter = "ALL" },
                        label = { Text("همه (${PersianDateUtil.formatInt(logs.size)})", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("filter_log_all")
                    )
                    FilterChip(
                        selected = channelFilter == "IN_APP",
                        onClick = { channelFilter = "IN_APP" },
                        label = { Text("درون‌برنامه‌ای", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("filter_log_in_app")
                    )
                    FilterChip(
                        selected = channelFilter == "SMS",
                        onClick = { channelFilter = "SMS" },
                        label = { Text("پیامک", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("filter_log_sms")
                    )
                    FilterChip(
                        selected = channelFilter == "NOTIF",
                        onClick = { channelFilter = "NOTIF" },
                        label = { Text("اعلان", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("filter_log_notif")
                    )
                }

                if (filtered.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "هنوز هیچ یادآوری در این دسته ثبت نشده است.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    filtered.take(40).forEach { log ->
                        val (bg, fg) = when (log.status) {
                            ReminderDispatchStatus.SENT -> StatusSuccessContainer to OnStatusSuccessContainer
                            ReminderDispatchStatus.QUEUED_SMS -> StatusWarningContainer to OnStatusWarningContainer
                            ReminderDispatchStatus.SKIPPED -> StatusErrorContainer to OnStatusErrorContainer
                        }
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reminder_log_item_${log.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "واحد ${PersianDateUtil.formatInt(log.unitNumber)} • ${log.recipientName.ifBlank { "ساکن" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
                                        Text(
                                            text = log.status.persianLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${log.channel.persianLabel} • ${log.triggerType.persianLabel} • ${formatCurrency(log.amountDue + log.lateFeeAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = log.jalaliDateTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (log.messagePreview.isNotBlank()) {
                                    Text(
                                        text = log.messagePreview,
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

                if (confirmClear) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StatusErrorContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تاریخچه پاک شود؟",
                                style = MaterialTheme.typography.labelMedium,
                                color = OnStatusErrorContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = { confirmClear = false },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("خیر") }
                                TextButton(
                                    onClick = {
                                        onClearLogs()
                                        confirmClear = false
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_confirm_clear_reminder_logs")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusError)
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text("بله، پاک کن", color = StatusError, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("بستن")
            }
        },
        dismissButton = {
            if (logs.isNotEmpty() && !confirmClear) {
                TextButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_clear_reminder_logs")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusError)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("پاک کردن تاریخچه", color = StatusError)
                }
            }
        },
        modifier = Modifier.testTag("dialog_overdue_reminder_history")
    )
}
