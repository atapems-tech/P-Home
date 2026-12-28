package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.RecurringExpenseTemplate
import com.example.data.repository.UnitDebtSplit
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.util.PersianDateUtil
import com.example.util.StatementPeriodFilter
import com.example.util.UnitStatementExporter

@Composable
fun UnitStatementDialog(
    unit: UnitEntity,
    monthlyChargeAmount: Long,
    debtSplit: UnitDebtSplit?,
    payments: List<PaymentReceiptEntity>,
    policy: BuildingFinancePolicy?,
    formatCurrency: (Long) -> String,
    isManagerMode: Boolean = false,
    onEditDebtSplit: (() -> Unit)? = null,
    onExportPdf: () -> Unit,
    onShareText: () -> Unit,
    onExportPdfForPeriod: ((StatementPeriodFilter) -> Unit)? = null,
    onShareTextForPeriod: ((StatementPeriodFilter) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val lateFee = if (unit.currentDebt > 0L) policy?.calculateLateFee(unit.currentDebt) ?: 0L else 0L
    var selectedPeriod by remember(unit.id) { mutableStateOf(StatementPeriodFilter.ALL) }
    val filteredPayments = remember(payments, selectedPeriod) {
        UnitStatementExporter.filterPayments(payments, selectedPeriod)
    }
    val sortedPayments = remember(filteredPayments) { filteredPayments.sortedByDescending { it.createdTimestamp } }
    val approvedPeriodTotal = remember(sortedPayments) {
        sortedPayments.filter { it.status.contains("APPROV", true) }.sumOf { it.amount }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PHomeBrandIcon(size = 28.dp)
                Column {
                    Text(
                        text = "صورت‌حساب واحد ${PersianDateUtil.formatInt(unit.unitNumber)}",
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "P-Home • ${PersianDateUtil.todayJalali()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = unit.residentName.ifBlank { "ساکن ثبت نشده" },
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                        StatementRow("شارژ ماهانه مصوب", formatCurrency(monthlyChargeAmount))
                        StatementRow(
                            label = if (unit.currentDebt > 0L) "مانده بدهی" else if (unit.currentDebt < 0L) "بستانکاری" else "وضعیت حساب",
                            value = when {
                                unit.currentDebt > 0L -> formatCurrency(unit.currentDebt)
                                unit.currentDebt < 0L -> formatCurrency(-unit.currentDebt)
                                else -> "تسویه کامل"
                            },
                            valueColor = if (unit.currentDebt > 0L) StatusError else StatusSuccess
                        )
                        if (lateFee > 0L) {
                            StatementRow("جریمه دیرکرد", formatCurrency(lateFee), StatusError)
                            StatementRow("مبلغ نهایی با جریمه", formatCurrency(unit.currentDebt + lateFee), StatusError)
                        }
                    }
                }

                if (debtSplit != null && debtSplit.hasSplit()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth().testTag("unit_statement_debt_split_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("تفکیک بدهی مالک و مستاجر", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                            StatementRow(
                                label = "سهم ${debtSplit.ownerName.ifBlank { "مالک" }}",
                                value = formatCurrency(debtSplit.ownerDebt)
                            )
                            StatementRow(
                                label = "سهم ${debtSplit.tenantName.ifBlank { "مستاجر" }}",
                                value = formatCurrency(debtSplit.tenantDebt)
                            )
                        }
                    }
                }

                if (isManagerMode && onEditDebtSplit != null) {
                    OutlinedButton(
                        onClick = onEditDebtSplit,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_open_debt_split_from_statement")
                    ) {
                        Text("ویرایش تفکیک بدهی مالک و مستاجر", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider()
                Text(
                    text = "بازه زمانی صورت‌حساب",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatementPeriodFilter.entries.forEach { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { selectedPeriod = period },
                            label = {
                                Text(
                                    text = period.labelFa,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("statement_period_${period.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = "کاردکس رسیدهای بانکی (${selectedPeriod.labelFa} • ${PersianDateUtil.formatInt(sortedPayments.size)})",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                if (approvedPeriodTotal > 0L) {
                    StatementRow(
                        label = "جمع پرداختی‌های تأییدشده دوره",
                        value = formatCurrency(approvedPeriodTotal),
                        valueColor = StatusSuccess
                    )
                }

                if (sortedPayments.isEmpty()) {
                    Text(
                        text = if (selectedPeriod == StatementPeriodFilter.ALL) {
                            "تاکنون رسیدی برای این واحد ثبت نشده است."
                        } else {
                            "رسیدی در بازه «${selectedPeriod.labelFa}» برای این واحد ثبت نشده است."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    sortedPayments.take(12).forEach { p ->
                        val (badgeText, badgeBg, badgeFg) = when {
                            p.status.contains("APPROV", true) -> Triple("تأیید", StatusSuccessContainer, OnStatusSuccessContainer)
                            p.status.contains("REJECT", true) -> Triple("رد", StatusErrorContainer, OnStatusErrorContainer)
                            else -> Triple("بررسی", MaterialTheme.colorScheme.surfaceVariant, StatusWarning)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(formatCurrency(p.amount), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "${p.paymentDate} • پیگیری: ${p.trackingNumber.ifBlank { "-" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                                    Text(
                                        text = badgeText,
                                        color = badgeFg,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (onExportPdfForPeriod != null) onExportPdfForPeriod(selectedPeriod)
                            else onExportPdf()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_unit_statement_pdf")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("خروجی PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            if (onShareTextForPeriod != null) onShareTextForPeriod(selectedPeriod)
                            else onShareText()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_share_unit_statement_text")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("اشتراک متنی", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("بستن")
            }
        }
    )
}

@Composable
private fun StatementRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
fun UnitDebtSplitDialog(
    unit: UnitEntity,
    existingSplit: UnitDebtSplit?,
    formatCurrency: (Long) -> String,
    onSave: (UnitDebtSplit) -> Unit,
    onDismiss: () -> Unit
) {
    var ownerName by remember(existingSplit, unit.id) { mutableStateOf(existingSplit?.ownerName.orEmpty()) }
    var tenantName by remember(existingSplit, unit.id) { mutableStateOf(existingSplit?.tenantName.orEmpty()) }
    var ownerDebtInput by remember(existingSplit, unit.id) {
        mutableStateOf((existingSplit?.ownerDebt ?: 0L).takeIf { it > 0L }?.toString().orEmpty())
    }
    var tenantDebtInput by remember(existingSplit, unit.id) {
        mutableStateOf((existingSplit?.tenantDebt ?: unit.currentDebt.coerceAtLeast(0L)).takeIf { it > 0L }?.toString().orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "تفکیک بدهی مالک و مستاجر (واحد ${PersianDateUtil.formatInt(unit.unitNumber)})",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "بدهی کل واحد: ${formatCurrency(unit.currentDebt.coerceAtLeast(0L))}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("نام مالک (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_split_owner_name")
                )
                MoneyAmountTextField(
                    value = ownerDebtInput,
                    onValueChange = { ownerDebtInput = it },
                    label = { Text("سهم بدهی مالک (تومان)") },
                    modifier = Modifier.testTag("input_split_owner_debt")
                )
                OutlinedTextField(
                    value = tenantName,
                    onValueChange = { tenantName = it },
                    label = { Text("نام مستاجر (اختیاری)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_split_tenant_name")
                )
                MoneyAmountTextField(
                    value = tenantDebtInput,
                    onValueChange = { tenantDebtInput = it },
                    label = { Text("سهم بدهی مستاجر (تومان)") },
                    modifier = Modifier.testTag("input_split_tenant_debt")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        UnitDebtSplit(
                            unitId = unit.id,
                            ownerDebt = ownerDebtInput.toLongOrNull() ?: 0L,
                            tenantDebt = tenantDebtInput.toLongOrNull() ?: 0L,
                            ownerName = ownerName,
                            tenantName = tenantName
                        )
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_save_debt_split")
            ) {
                Text("ذخیره تفکیک")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("انصراف")
            }
        }
    )
}

@Composable
fun RecurringExpensesDialog(
    templates: List<RecurringExpenseTemplate>,
    formatCurrency: (Long) -> String,
    onAddTemplate: (title: String, category: String, amount: Long, vendor: String, note: String) -> Unit,
    onIssueTemplate: (RecurringExpenseTemplate) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val currentMonthKey = remember { PersianDateUtil.currentJalaliMonthKey() }
    var showAddForm by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var vendor by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("FACILITIES") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("هزینه‌های ثابت ماهانه", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showAddForm = !showAddForm },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_toggle_add_recurring_template")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (showAddForm) "بستن فرم الگو" else "افزودن الگوی هزینه ثابت", fontWeight = FontWeight.Bold)
                }

                if (showAddForm) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("عنوان (مثلاً حقوق نگهبان / سرویس آسانسور)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("input_recurring_title")
                            )
                            MoneyAmountTextField(
                                value = amountInput,
                                onValueChange = { amountInput = it },
                                label = { Text("مبلغ پیش‌فرض (تومان)") },
                                modifier = Modifier.testTag("input_recurring_amount")
                            )
                            OutlinedTextField(
                                value = vendor,
                                onValueChange = { vendor = it },
                                label = { Text("طرف حساب / پیمانکار (اختیاری)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("FACILITIES" to "تأسیسات", "CLEANING" to "نظافت", "ELEVATOR" to "آسانسور").forEach { (code, label) ->
                                    OutlinedButton(
                                        onClick = { category = code },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = if (category == code) "✓ $label" else label,
                                            fontSize = 10.sp,
                                            fontWeight = if (category == code) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    val amt = amountInput.toLongOrNull() ?: 0L
                                    if (title.isNotBlank() && amt > 0L) {
                                        onAddTemplate(title, category, amt, vendor, "")
                                        title = ""
                                        amountInput = ""
                                        vendor = ""
                                        showAddForm = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_recurring_template")
                            ) {
                                Text("ثبت الگو")
                            }
                        }
                    }
                }

                if (templates.isEmpty()) {
                    Text(
                        text = "هنوز الگوی هزینه ثابت ثبت نشده است. با ثبت الگوهایی مانند سرویس آسانسور یا نظافت ماهانه، هر ماه با یک لمس هزینه را صادر کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    templates.forEach { tpl ->
                        val issuedThisMonth = tpl.isIssuedForMonth(currentMonthKey)
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth().testTag("recurring_template_card_${tpl.id}")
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
                                        Text(tpl.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = buildString {
                                                append(formatCurrency(tpl.defaultAmount))
                                                if (tpl.vendorName.isNotBlank()) append(" • ${tpl.vendorName}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteTemplate(tpl.id) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف الگو", tint = StatusError, modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (issuedThisMonth) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = StatusSuccessContainer) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OnStatusSuccessContainer, modifier = Modifier.size(14.dp))
                                            Text("هزینه این ماه صادر شده است", color = OnStatusSuccessContainer, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { onIssueTemplate(tpl) },
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_issue_recurring_${tpl.id}")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("صدور هزینه این ماه", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("بستن")
            }
        }
    )
}
