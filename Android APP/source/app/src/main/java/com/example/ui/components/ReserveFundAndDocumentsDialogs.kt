package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.BuildingDocumentItem
import com.example.data.repository.ReserveFundSettings
import com.example.ui.theme.OnStatusInfoContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil

@Composable
fun ReserveFundBreakdownCard(
    totalBalance: Long,
    settings: ReserveFundSettings,
    formatCurrency: (Long) -> String,
    isManager: Boolean,
    onEditSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val reserveBalance = settings.computeReserveBalance(totalBalance)
    val operatingBalance = settings.computeOperatingBalance(totalBalance)
    val progress = settings.reserveProgress(totalBalance)

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        accentTint = StatusSuccess,
        elevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("reserve_fund_breakdown_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(
                            StatusInfo.copy(alpha = 0.08f),
                            StatusSuccess.copy(alpha = 0.06f),
                            androidx.compose.ui.graphics.Color.Transparent
                        )
                    )
                )
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "تفکیک صندوق جاری و عمرانی",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                if (isManager && onEditSettings != null) {
                    TextButton(
                        onClick = onEditSettings,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_edit_reserve_fund")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تنظیم درصد", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .glassInnerWell(shape = RoundedCornerShape(14.dp), accentTint = OnStatusInfoContainer)
                ) {
                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "صندوق جاری",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnStatusInfoContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatCurrency(operatingBalance),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = OnStatusInfoContainer,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .glassInnerWell(shape = RoundedCornerShape(14.dp), accentTint = OnStatusSuccessContainer)
                ) {
                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "عمرانی (${PersianDateUtil.toPersianDigits(settings.allocationPercent.toInt().toString())}٪)",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnStatusSuccessContainer.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatCurrency(reserveBalance),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = OnStatusSuccessContainer,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (settings.targetAmount > 0L) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "پیشرفت هدف عمرانی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${PersianDateUtil.formatInt((progress * 100).toInt())}٪ از ${formatCurrency(settings.targetAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusSuccess,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }
    }
}

@Composable
fun MonthlyAutomationReminderCard(
    needsMonthlyCharge: Boolean,
    eligibleLateFeeCount: Int,
    estimatedLateFeeTotal: Long,
    debtorUnitsCount: Int,
    formatCurrency: (Long) -> String,
    onIssueMonthlyCharge: () -> Unit,
    onApplyLateFees: () -> Unit,
    onSendBulkSms: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!needsMonthlyCharge && eligibleLateFeeCount == 0 && debtorUnitsCount == 0) return

    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp),
        tier = GlassTier.DENSE,
        accentTint = StatusWarning,
        elevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_automation_reminder_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(
                            StatusWarning.copy(alpha = 0.12f),
                            androidx.compose.ui.graphics.Color.Transparent
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                Text(
                    text = "اتوماسیون مالی و یادآورهای این ماه",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            if (needsMonthlyCharge) {
                Button(
                    onClick = onIssueMonthlyCharge,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_reminder_issue_monthly_charge")
                ) {
                    Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "صدور شارژ ماه (${PersianDateUtil.currentJalaliMonthKey().let { PersianDateUtil.toPersianDigits(it) }})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            if (eligibleLateFeeCount > 0 && estimatedLateFeeTotal > 0L) {
                OutlinedButton(
                    onClick = onApplyLateFees,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_apply_monthly_late_fees")
                ) {
                    Text(
                        text = "جریمه دیرکرد (${PersianDateUtil.formatInt(eligibleLateFeeCount)} واحد • ${formatCurrency(estimatedLateFeeTotal)})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            if (debtorUnitsCount > 0) {
                OutlinedButton(
                    onClick = onSendBulkSms,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_bulk_sms_debtors")
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "پیامک یادآوری گروهی (${PersianDateUtil.formatInt(debtorUnitsCount)} واحد بدهکار)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun ReserveFundSettingsDialog(
    initial: ReserveFundSettings,
    onSave: (ReserveFundSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var percentInput by remember(initial) { mutableStateOf(initial.allocationPercent.toInt().toString()) }
    var targetInput by remember(initial) { mutableStateOf(initial.targetAmount.takeIf { it > 0L }?.toString().orEmpty()) }
    var openingInput by remember(initial) { mutableStateOf(initial.openingReserveBalance.takeIf { it > 0L }?.toString().orEmpty()) }
    var adjustInput by remember(initial) { mutableStateOf(initial.manualAdjustment.takeIf { it != 0L }?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("تنظیمات صندوق عمرانی", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = percentInput,
                    onValueChange = { percentInput = it.filter(Char::isDigit).take(2) },
                    label = { Text("درصد سهم عمرانی از موجودی صندوق (۰ تا ۸۰)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("input_reserve_percent")
                )
                MoneyAmountTextField(
                    value = targetInput,
                    onValueChange = { targetInput = it },
                    label = { Text("هدف مالی ذخیره عمرانی (تومان)") },
                    modifier = Modifier.testTag("input_reserve_target")
                )
                MoneyAmountTextField(
                    value = openingInput,
                    onValueChange = { openingInput = it },
                    label = { Text("موجودی اولیه صندوق عمرانی (تومان)") }
                )
                MoneyAmountTextField(
                    value = adjustInput,
                    onValueChange = { adjustInput = it },
                    label = { Text("تعدیل دستی (+/- تومان)") },
                    allowNegative = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            allocationPercent = (percentInput.toDoubleOrNull() ?: initial.allocationPercent).coerceIn(0.0, 80.0),
                            targetAmount = targetInput.toLongOrNull() ?: 0L,
                            openingReserveBalance = openingInput.toLongOrNull() ?: 0L,
                            manualAdjustment = adjustInput.toLongOrNull() ?: 0L,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_save_reserve_fund")
            ) {
                Text("ذخیره تنظیمات")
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
fun BuildingDocumentsArchiveDialog(
    documents: List<BuildingDocumentItem>,
    isManager: Boolean,
    onSaveDocument: (title: String, category: String, dateJalali: String, summary: String, content: String, isPinned: Boolean, existingId: String?) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onShareDocument: (BuildingDocumentItem) -> Unit,
    onDismiss: () -> Unit
) {
    var categoryFilter by remember { mutableStateOf("ALL") }
    var showEditor by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(BuildingDocumentItem.CAT_MINUTES) }
    var dateJalali by remember { mutableStateOf(PersianDateUtil.todayJalali()) }
    var summary by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var isPinned by remember { mutableStateOf(false) }

    val filtered = remember(documents, categoryFilter) {
        if (categoryFilter == "ALL") documents
        else documents.filter { it.category.equals(categoryFilter, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("اساسنامه و صورت‌جلسات", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "ALL" to "همه",
                        BuildingDocumentItem.CAT_BYLAWS to "اساسنامه",
                        BuildingDocumentItem.CAT_MINUTES to "صورت‌جلسه"
                    ).forEach { (code, label) ->
                        OutlinedButton(
                            onClick = { categoryFilter = code },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (categoryFilter == code) "✓ $label" else label,
                                fontSize = 10.sp,
                                fontWeight = if (categoryFilter == code) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (isManager) {
                    OutlinedButton(
                        onClick = {
                            if (showEditor) {
                                showEditor = false
                                editingId = null
                            } else {
                                title = ""
                                summary = ""
                                content = ""
                                dateJalali = PersianDateUtil.todayJalali()
                                category = BuildingDocumentItem.CAT_MINUTES
                                isPinned = false
                                editingId = null
                                showEditor = true
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_toggle_add_document")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showEditor) "بستن فرم ثبت سند" else "ثبت صورت‌جلسه یا اساسنامه جدید", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }

                if (showEditor && isManager) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("عنوان سند / جلسه") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("input_document_title")
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(
                                    BuildingDocumentItem.CAT_BYLAWS to "اساسنامه",
                                    BuildingDocumentItem.CAT_MINUTES to "صورت‌جلسه",
                                    BuildingDocumentItem.CAT_RULE to "مصوبه"
                                ).forEach { (code, label) ->
                                    OutlinedButton(
                                        onClick = { category = code },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text(if (category == code) "✓ $label" else label, fontSize = 10.sp)
                                    }
                                }
                            }
                            PersianDatePickerField(
                                label = "تاریخ (شمسی)",
                                value = dateJalali,
                                onDateSelected = { dateJalali = it },
                                modifier = Modifier.testTag("document_date_input")
                            )
                            OutlinedTextField(
                                value = summary,
                                onValueChange = { summary = it },
                                label = { Text("خلاصه کوتاه (اختیاری)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = content,
                                onValueChange = { content = it },
                                label = { Text("متن کامل اساسنامه یا مصوبات جلسه") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("input_document_content")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("سنجاق کردن به بالای لیست", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                            }
                            Button(
                                onClick = {
                                    if (title.isNotBlank() && content.isNotBlank()) {
                                        onSaveDocument(title, category, dateJalali, summary, content, isPinned, editingId)
                                        showEditor = false
                                        editingId = null
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_document")
                            ) {
                                Text("ذخیره در آرشیو ساختمان")
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    Text(
                        text = "هنوز سندی در این دسته ثبت نشده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filtered.forEach { doc ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth().testTag("building_doc_card_${doc.id}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (doc.isPinned) {
                                            Icon(Icons.Default.PushPin, contentDescription = "سنجاق‌شده", tint = StatusInfo, modifier = Modifier.size(14.dp))
                                        }
                                        Text(doc.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Surface(shape = RoundedCornerShape(6.dp), color = StatusInfoContainer) {
                                        Text(
                                            text = BuildingDocumentItem.categoryLabel(doc.category),
                                            color = OnStatusInfoContainer,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(doc.dateJalali, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (doc.summary.isNotBlank()) {
                                    Text(doc.summary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                                Text(doc.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { onShareDocument(doc) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Default.Share, contentDescription = "اشتراک سند", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                    if (isManager) {
                                        IconButton(
                                            onClick = {
                                                editingId = doc.id
                                                title = doc.title
                                                category = doc.category
                                                dateJalali = doc.dateJalali
                                                summary = doc.summary
                                                content = doc.content
                                                isPinned = doc.isPinned
                                                showEditor = true
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "ویرایش سند", tint = StatusInfo, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteDocument(doc.id) }, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "حذف سند", tint = StatusError, modifier = Modifier.size(18.dp))
                                        }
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
