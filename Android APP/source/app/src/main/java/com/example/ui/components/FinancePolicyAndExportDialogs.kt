package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil

/**
 * دیالوگ تنظیم شماره کارت/شبا، نام بانک، مهلت پرداخت ماهانه و جریمه دیرکرد توسط مدیر ساختمان
 */
@Composable
fun BuildingFinancePolicyDialog(
    currentPolicy: BuildingFinancePolicy,
    onDismiss: () -> Unit,
    onSave: (BuildingFinancePolicy) -> Unit,
    onOpenDataGovernance: (() -> Unit)? = null
) {
    var bankName by remember(currentPolicy) { mutableStateOf(currentPolicy.bankName) }
    var accountHolder by remember(currentPolicy) { mutableStateOf(currentPolicy.accountHolderName) }
    var cardNumber by remember(currentPolicy) { mutableStateOf(currentPolicy.cardNumber) }
    var iban by remember(currentPolicy) { mutableStateOf(currentPolicy.iban) }
    var dueDayText by remember(currentPolicy) { mutableStateOf(currentPolicy.paymentDueDayOfMonth.toString()) }
    var lateFeeEnabled by remember(currentPolicy) { mutableStateOf(currentPolicy.lateFeeEnabled) }
    var lateFeePercentText by remember(currentPolicy) { mutableStateOf(currentPolicy.lateFeePercent.toString()) }
    var graceDaysText by remember(currentPolicy) { mutableStateOf(currentPolicy.lateFeeGraceDays.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "اطلاعات بانکی، مهلت و جریمه دیرکرد",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "اطلاعات بانکی ثبت‌شده برای کپی سریع ساکنان در بخش پرداخت شارژ نمایش داده می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it.take(60) },
                    label = { Text("نام بانک") },
                    placeholder = { Text("مثال: بانک ملت / ملی / سامان") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_policy_bank_name")
                )

                OutlinedTextField(
                    value = accountHolder,
                    onValueChange = { accountHolder = it.take(80) },
                    label = { Text("نام صاحب حساب / صندوق") },
                    placeholder = { Text("مثال: صندوق مجتمع P-Home") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_policy_holder_name")
                )

                OutlinedTextField(
                    value = cardNumber,
                    onValueChange = { cardNumber = it.filter { ch -> ch.isDigit() }.take(16) },
                    label = { Text("شماره کارت ۱۶ رقمی") },
                    placeholder = { Text("6104337700001234") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_policy_card_number")
                )

                OutlinedTextField(
                    value = iban,
                    onValueChange = { iban = it.uppercase().replace(" ", "").take(26) },
                    label = { Text("شماره شبا (IBAN)") },
                    placeholder = { Text("IR000000000000000000000000") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("finance_policy_iban")
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "مهلت پرداخت و جریمه دیرکرد ماهانه",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Switch(
                                checked = lateFeeEnabled,
                                onCheckedChange = { lateFeeEnabled = it },
                                modifier = Modifier.testTag("finance_policy_late_fee_switch")
                            )
                        }

                        OutlinedTextField(
                            value = dueDayText,
                            onValueChange = { dueDayText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("روز سررسید پرداخت در هر ماه (۱ تا ۲۹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("finance_policy_due_day")
                        )

                        if (lateFeeEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = lateFeePercentText,
                                    onValueChange = { input ->
                                        lateFeePercentText = input.filter { it.isDigit() || it == '.' }.take(5)
                                    },
                                    label = { Text("درصد جریمه") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("finance_policy_late_fee_percent")
                                )
                                OutlinedTextField(
                                    value = graceDaysText,
                                    onValueChange = { graceDaysText = it.filter { ch -> ch.isDigit() }.take(2) },
                                    label = { Text("مهلت ارفاق (روز)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("finance_policy_grace_days")
                                )
                            }
                            Text(
                                text = "در صورت بدهکاری پس از روز ${((dueDayText.toIntOrNull() ?: 10).coerceIn(1, 29) + (graceDaysText.toIntOrNull() ?: 3).coerceIn(0, 15)).coerceAtMost(30)} هر ماه، جریمه به‌صورت خودکار محاسبه می‌شود.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (onOpenDataGovernance != null) {
                    OutlinedButton(
                        onClick = onOpenDataGovernance,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_open_data_governance_policy")
                    ) {
                        Text(
                            text = "تنظیم سیاست‌های دسترسی و حریم خصوصی (قفل تماس و تخفیف)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val policy = BuildingFinancePolicy(
                        bankName = bankName.trim(),
                        accountHolderName = accountHolder.trim(),
                        cardNumber = cardNumber.filter { it.isDigit() }.take(16),
                        iban = iban.trim().uppercase(),
                        paymentDueDayOfMonth = (dueDayText.toIntOrNull() ?: 10).coerceIn(1, 29),
                        lateFeeEnabled = lateFeeEnabled,
                        lateFeePercent = (lateFeePercentText.toDoubleOrNull() ?: 2.0).coerceIn(0.0, 25.0),
                        lateFeeGraceDays = (graceDaysText.toIntOrNull() ?: 3).coerceIn(0, 15)
                    )
                    onSave(policy)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_finance_policy")
            ) {
                Text("ذخیره تنظیمات", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("انصراف")
            }
        }
    )
}

/**
 * کارت نمایش شماره کارت و شبای مدیر برای کپی سریع توسط ساکنان به همراه نمایش سررسید پرداخت و جریمه دیرکرد
 */
@Composable
fun ResidentManagerBankInfoCard(
    policy: BuildingFinancePolicy,
    onCopiedFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val todayDay = remember { PersianDateUtil.currentJalaliDate().day }
    val isPastDue = policy.isPastDue(todayDay)
    val lateFeeActive = policy.isLateFeeTriggered(todayDay)
    val daysRemaining = policy.daysUntilDue(todayDay)

    val cardAccent = when {
        lateFeeActive -> StatusError
        isPastDue -> StatusWarning
        else -> MaterialTheme.colorScheme.primary
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        accentTint = cardAccent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("resident_manager_bank_info_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            cardAccent.copy(alpha = 0.09f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.03f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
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
                        modifier = Modifier
                            .size(34.dp)
                            .glassInnerWell(RoundedCornerShape(10.dp), accentTint = cardAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreditCard,
                            contentDescription = null,
                            tint = cardAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = buildString {
                            append("اطلاعات واریز شارژ")
                            if (policy.bankName.isNotBlank()) append(" • ${policy.bankName}")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        lateFeeActive -> StatusErrorContainer
                        isPastDue -> StatusWarningContainer
                        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    }
                ) {
                    val badgeText = when {
                        lateFeeActive -> "شامل جریمه ${policy.lateFeePercent}%"
                        isPastDue -> "گذشته از سررسید"
                        daysRemaining == 0 -> "سررسید امروز"
                        else -> "سررسید ${policy.paymentDueDayOfMonth}م ماه"
                    }
                    val badgeColor = when {
                        lateFeeActive -> OnStatusErrorContainer
                        isPastDue -> OnStatusWarningContainer
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (policy.accountHolderName.isNotBlank()) {
                Text(
                    text = "به نام: ${policy.accountHolderName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (policy.normalizedCardDigits().isNotBlank()) {
                BankCopyValueRow(
                    label = "شماره کارت",
                    value = policy.formattedCardNumber(),
                    copyButtonTag = "btn_copy_manager_card",
                    onCopy = {
                        clipboard.setText(AnnotatedString(policy.normalizedCardDigits()))
                        onCopiedFeedback("شماره کارت کپی شد.")
                    }
                )
            }

            if (policy.normalizedIban().isNotBlank()) {
                BankCopyValueRow(
                    label = "شماره شبا",
                    value = policy.formattedIban(),
                    copyButtonTag = "btn_copy_manager_iban",
                    onCopy = {
                        clipboard.setText(AnnotatedString(policy.normalizedIban()))
                        onCopiedFeedback("شماره شبا کپی شد.")
                    }
                )
            }

            if (policy.lateFeeEnabled) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(RoundedCornerShape(10.dp), accentTint = if (lateFeeActive) StatusError else StatusWarning)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = if (lateFeeActive) StatusError else StatusWarning,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "مهلت پرداخت تا روز ${policy.paymentDueDayOfMonth}م هر ماه (مهلت ارفاق ${policy.lateFeeGraceDays} روز) • جریمه دیرکرد: ${policy.lateFeePercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BankCopyValueRow(
    label: String,
    value: String,
    copyButtonTag: String,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onCopy,
                modifier = Modifier.testTag(copyButtonTag)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "کپی $label",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * نوار خلاصه و دکمه ویرایش سیاست مالی مدیر (شبا/کارت/مهلت/جریمه دیرکرد)
 */
@Composable
fun ManagerFinancePolicySummaryChipRow(
    policy: BuildingFinancePolicy,
    onEditPolicyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("manager_finance_policy_summary_row")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = buildString {
                            append("سررسید: ${policy.paymentDueDayOfMonth}م ماه")
                            if (policy.lateFeeEnabled) {
                                append(" • جریمه ${policy.lateFeePercent}%")
                            } else {
                                append(" • بدون جریمه")
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = if (policy.hasBankInfo()) {
                        buildString {
                            if (policy.bankName.isNotBlank()) append("${policy.bankName} • ")
                            if (policy.normalizedCardDigits().isNotBlank()) {
                                append("کارت ثبت‌شده")
                            }
                            if (policy.normalizedIban().isNotBlank()) {
                                if (policy.normalizedCardDigits().isNotBlank()) append(" و ")
                                append("شبا ثبت‌شده")
                            }
                        }
                    } else {
                        "شماره کارت و شبا هنوز ثبت نشده است"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (policy.hasBankInfo()) StatusSuccess else StatusWarning
                )
            }

            OutlinedButton(
                onClick = onEditPolicyClick,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_edit_finance_policy")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("تنظیم بانکی", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * دیالوگ انتخاب فرمت خروجی و اشتراک‌گذاری بیلان مالی (PDF، CSV/اکسل یا متن خلاصه)
 */
@Composable
fun ShareFinanceReportDialog(
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onShareText: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "صدور و اشتراک‌گذاری گزارش مالی",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExportFormatOptionCard(
                    icon = Icons.Default.PictureAsPdf,
                    title = "خروجی فایل PDF رسمی",
                    subtitle = "بیلان مالی، لیست هزینه‌ها و رسیدهای تأییدشده آماده چاپ و ارسال",
                    testTag = "btn_export_finance_pdf",
                    onClick = onExportPdf
                )
                ExportFormatOptionCard(
                    icon = Icons.Default.TableChart,
                    title = "خروجی فایل CSV (اکسل فارسی)",
                    subtitle = "جدول کامل بدهی واحدها، فیش‌ها و هزینه‌ها سازگار با Excel",
                    testTag = "btn_export_finance_csv",
                    onClick = onExportCsv
                )
                ExportFormatOptionCard(
                    icon = Icons.Default.Description,
                    title = "اشتراک‌گذاری خلاصه متنی",
                    subtitle = "ارسال سریع خلاصه وضعیت صندوق در پیام‌رسان‌ها و پیامک",
                    testTag = "btn_export_finance_text",
                    onClick = onShareText
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("بستن")
            }
        }
    )
}

@Composable
private fun ExportFormatOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
