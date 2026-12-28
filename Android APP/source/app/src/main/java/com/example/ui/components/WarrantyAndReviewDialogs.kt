package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.UnitEntity
import com.example.data.repository.PartWarrantyRecord
import com.example.data.repository.TechnicianReview
import com.example.data.repository.WarrantyStatus
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.util.PersianDateUtil

data class WarrantyRepairOrderDraft(
    val targetUnitId: String?,
    val scope: String,
    val serviceCategory: String,
    val title: String,
    val description: String,
    val preferredTimeSlot: String,
    val urgency: String
)

fun inferCategoryForWarrantyPart(partName: String): String {
    val n = partName.lowercase()
    return when {
        n.contains("آسانسور") || n.contains("کابین") || n.contains("موتور گیربکس") || n.contains("elevator") -> RepairServiceCategory.ELEVATOR
        n.contains("موتورخانه") || n.contains("چیلر") || n.contains("پکیج") || n.contains("کولر") || n.contains("بویلر") || n.contains("hvac") -> RepairServiceCategory.HVAC
        n.contains("پمپ") || n.contains("لوله") || n.contains("شیر") || n.contains("مخزن") || n.contains("آب") -> RepairServiceCategory.PLUMBING
        n.contains("برق") || n.contains("تابلو") || n.contains("باتری") || n.contains("آیفون") || n.contains("دوربین") -> RepairServiceCategory.ELECTRICAL
        n.contains("جک") || n.contains("پارکینگ") || n.contains("درب") || n.contains("ریموت") -> RepairServiceCategory.PARKING_GATE
        else -> RepairServiceCategory.GENERAL
    }
}

fun buildRepairOrderDraftFromWarranty(
    record: PartWarrantyRecord,
    units: List<UnitEntity>,
    status: WarrantyStatus
): WarrantyRepairOrderDraft {
    val isPrivate = record.unitNumber > 0
    val targetUnitId = if (isPrivate) units.firstOrNull { it.unitNumber == record.unitNumber }?.id else null
    val scope = if (isPrivate) RepairOrderScope.PRIVATE_UNIT else RepairOrderScope.COMMON_AREA
    val category = inferCategoryForWarrantyPart(record.partName)
    val isExpired = status == WarrantyStatus.EXPIRED
    val prefix = if (isExpired) "بررسی و تعویض پس از پایان گارانتی" else "بررسی پیش از پایان گارانتی"
    val description = buildString {
        append("$prefix قطعه «${record.partName}».")
        append("\nتاریخ پایان ضمانت: ${PersianDateUtil.toPersianDigits(record.expiryDateJalali)}")
        if (record.vendorOrTechName.isNotBlank()) append("\nتأمین‌کننده/تکنسین قبلی: ${record.vendorOrTechName}")
        if (record.invoiceRef.isNotBlank()) append("\nشماره فاکتور: ${PersianDateUtil.toPersianDigits(record.invoiceRef)}")
        if (record.repairOrderCode.isNotBlank()) append("\nسفارش مرجع: ${record.repairOrderCode}")
        if (record.notes.isNotBlank()) append("\nتوضیحات: ${record.notes}")
    }
    return WarrantyRepairOrderDraft(
        targetUnitId = targetUnitId,
        scope = scope,
        serviceCategory = category,
        title = if (isExpired) "بررسی/تعویض ${record.partName}" else "بازدید گارانتی ${record.partName}",
        description = description,
        preferredTimeSlot = "صبح (۹ تا ۱۳)",
        urgency = if (isExpired) RepairUrgency.HIGH else RepairUrgency.NORMAL
    )
}

@Composable
fun WarrantyTrackerSection(
    warranties: List<PartWarrantyRecord>,
    isManagerMode: Boolean,
    alertDaysBefore: Int = 30,
    onAddWarrantyClick: () -> Unit = {},
    onEditWarrantyClick: (PartWarrantyRecord) -> Unit = {},
    onDeleteWarrantyClick: (PartWarrantyRecord) -> Unit = {},
    onConvertWarrantyToOrderClick: ((PartWarrantyRecord) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var statusFilter by remember { mutableStateOf("ALL") }
    val today = remember { PersianDateUtil.currentJalaliDate() }

    val enriched = remember(warranties, alertDaysBefore, today) {
        warranties.map { it to it.evaluateStatus(today, alertDaysBefore) }
    }
    val activeCount = enriched.count { it.second == WarrantyStatus.ACTIVE }
    val expiringCount = enriched.count { it.second == WarrantyStatus.EXPIRING_SOON }
    val expiredCount = enriched.count { it.second == WarrantyStatus.EXPIRED }

    val filtered = remember(enriched, statusFilter) {
        when (statusFilter) {
            "ACTIVE" -> enriched.filter { it.second == WarrantyStatus.ACTIVE }
            "EXPIRING" -> enriched.filter { it.second == WarrantyStatus.EXPIRING_SOON }
            "EXPIRED" -> enriched.filter { it.second == WarrantyStatus.EXPIRED }
            else -> enriched
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RepairKpiCard("فعال", "${PersianDateUtil.formatInt(activeCount)} مورد", StatusSuccess, Modifier.weight(1f))
            RepairKpiCard("نزدیک پایان", "${PersianDateUtil.formatInt(expiringCount)} مورد", StatusWarning, Modifier.weight(1f))
            RepairKpiCard("منقضی", "${PersianDateUtil.formatInt(expiredCount)} مورد", StatusError, Modifier.weight(1f))
        }

        if (isManagerMode) {
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onAddWarrantyClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("add_warranty_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("ثبت گارانتی قطعه تعویض‌شده", fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "ALL" to "همه (${PersianDateUtil.formatInt(warranties.size)})",
                "ACTIVE" to "فعال",
                "EXPIRING" to "نزدیک پایان",
                "EXPIRED" to "منقضی‌شده"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = statusFilter == key,
                    onClick = { statusFilter = key },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = "گارانتی قطعات", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                            Text(
                                text = "هنوز گارانتی قطعه‌ای ثبت نشده است.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "با ثبت قطعات تعویضی (مانند پمپ، برد آسانسور یا باتری)، هشدار پیش از پایان ضمانت فعال می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.first.id }) { (record, status) ->
                    val (bg, fg) = when (status) {
                        WarrantyStatus.ACTIVE -> StatusSuccessContainer to OnStatusSuccessContainer
                        WarrantyStatus.EXPIRING_SOON -> StatusWarningContainer to OnStatusWarningContainer
                        WarrantyStatus.EXPIRED -> StatusErrorContainer to OnStatusErrorContainer
                    }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("warranty_card_${record.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (status == WarrantyStatus.ACTIVE) Icons.Default.Shield else Icons.Default.WarningAmber,
                                        contentDescription = status.persianLabel,
                                        tint = fg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = record.partName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                                    Text(
                                        text = status.persianLabel,
                                        color = fg,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            val unitLabel = if (record.unitNumber > 0) "واحد ${PersianDateUtil.formatInt(record.unitNumber)}" else "مشاعات ساختمان"
                            Text(
                                text = "$unitLabel • ${record.remainingLabel(today)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (status == WarrantyStatus.EXPIRED) StatusError else MaterialTheme.colorScheme.primary
                            )

                            Text(
                                text = "شروع: ${PersianDateUtil.toPersianDigits(record.startDateJalali)} | پایان: ${PersianDateUtil.toPersianDigits(record.expiryDateJalali)} (${PersianDateUtil.formatInt(record.durationMonths)} ماهه)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (record.vendorOrTechName.isNotBlank() || record.repairOrderCode.isNotBlank()) {
                                val parts = buildList {
                                    if (record.vendorOrTechName.isNotBlank()) add("تأمین‌کننده/تکنسین: ${record.vendorOrTechName}")
                                    if (record.repairOrderCode.isNotBlank()) add("سفارش: ${record.repairOrderCode}")
                                }
                                Text(
                                    text = parts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (record.invoiceRef.isNotBlank() || record.notes.isNotBlank()) {
                                val extra = buildList {
                                    if (record.invoiceRef.isNotBlank()) add("شماره فاکتور: ${PersianDateUtil.toPersianDigits(record.invoiceRef)}")
                                    if (record.notes.isNotBlank()) add(record.notes)
                                }
                                Text(
                                    text = extra.joinToString(" | "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (isManagerMode) {
                                if (status != WarrantyStatus.ACTIVE && onConvertWarrantyToOrderClick != null) {
                                    Button(
                                        onClick = { onConvertWarrantyToOrderClick(record) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("warranty_convert_to_order_${record.id}")
                                    ) {
                                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (status == WarrantyStatus.EXPIRED) "ثبت سفارش تعمیر / تعویض" else "ثبت سفارش بررسی گارانتی",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(
                                        onClick = { onEditWarrantyClick(record) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "ویرایش گارانتی")
                                    }
                                    IconButton(
                                        onClick = { onDeleteWarrantyClick(record) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف گارانتی", tint = StatusError)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddEditWarrantyDialog(
    initialRecord: PartWarrantyRecord? = null,
    prefillOrderId: String = "",
    prefillOrderCode: String = "",
    prefillVendor: String = "",
    prefillUnitNumber: Int = 0,
    onSave: (PartWarrantyRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember { PersianDateUtil.currentJalaliDate() }
    val defaultStart = remember(initialRecord) {
        initialRecord?.startDateJalali?.takeIf { it.isNotBlank() } ?: PersianDateUtil.formatJalaliDate(today)
    }
    var partName by remember(initialRecord) { mutableStateOf(initialRecord?.partName.orEmpty()) }
    var vendorName by remember(initialRecord) { mutableStateOf(initialRecord?.vendorOrTechName?.ifBlank { prefillVendor } ?: prefillVendor) }
    var startDate by remember(initialRecord) { mutableStateOf(defaultStart) }
    var durationMonths by remember(initialRecord) { mutableIntStateOf(initialRecord?.durationMonths ?: 12) }
    var expiryDate by remember(initialRecord) {
        mutableStateOf(
            initialRecord?.expiryDateJalali?.takeIf { it.isNotBlank() }
                ?: PersianDateUtil.formatJalaliDate(
                    PartWarrantyRecord.addMonthsToJalali(PersianDateUtil.parseJalaliDate(defaultStart) ?: today, 12)
                )
        )
    }
    var invoiceRef by remember(initialRecord) { mutableStateOf(initialRecord?.invoiceRef.orEmpty()) }
    var notes by remember(initialRecord) { mutableStateOf(initialRecord?.notes.orEmpty()) }
    var unitText by remember(initialRecord) {
        val u = initialRecord?.unitNumber ?: prefillUnitNumber
        mutableStateOf(if (u > 0) u.toString() else "")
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
                .testTag("add_edit_warranty_dialog")
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (initialRecord == null) "ثبت گارانتی قطعه جدید" else "ویرایش گارانتی قطعه",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = partName,
                        onValueChange = { partName = it },
                        label = { Text("نام قطعه تعویض‌شده *") },
                        placeholder = { Text("مثلاً برد آسانسور، پمپ آب، باتری UPS") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("warranty_part_name_input")
                    )
                    OutlinedTextField(
                        value = vendorName,
                        onValueChange = { vendorName = it },
                        label = { Text("فروشگاه / شرکت / تعمیرکار") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PersianDatePickerField(
                        label = "تاریخ شروع گارانتی",
                        value = startDate,
                        onDateSelected = { picked ->
                            startDate = picked
                            PersianDateUtil.parseJalaliDate(picked)?.let { d ->
                                expiryDate = PersianDateUtil.formatJalaliDate(
                                    PartWarrantyRecord.addMonthsToJalali(d, durationMonths)
                                )
                            }
                        },
                        presets = ShamsiDatePresets.standard,
                        modifier = Modifier.testTag("warranty_start_date_picker")
                    )
                    Text("مدت گارانتی (محاسبه خودکار پایان):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(3, 6, 12, 18, 24).forEach { m ->
                            FilterChip(
                                selected = durationMonths == m,
                                onClick = {
                                    durationMonths = m
                                    val base = PersianDateUtil.parseJalaliDate(startDate) ?: today
                                    expiryDate = PersianDateUtil.formatJalaliDate(
                                        PartWarrantyRecord.addMonthsToJalali(base, m)
                                    )
                                },
                                label = { Text("${PersianDateUtil.formatInt(m)} ماه") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    PersianDatePickerField(
                        label = "تاریخ پایان گارانتی",
                        value = expiryDate,
                        onDateSelected = { expiryDate = it },
                        presets = ShamsiDatePresets.future,
                        modifier = Modifier.testTag("warranty_expiry_date_picker")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = unitText,
                            onValueChange = { unitText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("شماره واحد (خالی=مشاعات)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = invoiceRef,
                            onValueChange = { invoiceRef = it },
                            label = { Text("شماره فاکتور/سریال") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("شرایط و توضیحات ضمانت") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = {
                            onSave(
                                PartWarrantyRecord(
                                    id = initialRecord?.id.orEmpty(),
                                    repairOrderId = initialRecord?.repairOrderId?.ifBlank { prefillOrderId } ?: prefillOrderId,
                                    repairOrderCode = initialRecord?.repairOrderCode?.ifBlank { prefillOrderCode } ?: prefillOrderCode,
                                    partName = partName.trim(),
                                    vendorOrTechName = vendorName.trim(),
                                    unitNumber = unitText.toIntOrNull() ?: 0,
                                    startDateJalali = startDate,
                                    expiryDateJalali = expiryDate,
                                    durationMonths = durationMonths,
                                    invoiceRef = invoiceRef.trim(),
                                    notes = notes.trim()
                                )
                            )
                        },
                        enabled = partName.isNotBlank(),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("save_warranty_button")
                    ) {
                        Text("ذخیره گارانتی", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun TechnicianReviewDialog(
    technicianName: String,
    orderCode: String = "",
    onSubmit: (rating: Int, comment: String, tags: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var selectedTags by remember { mutableStateOf(setOf<String>()) }
    val quickTags = remember {
        listOf("خوش‌قول", "کار تمیز", "قیمت منصفانه", "پاسخگویی عالی", "تأخیر در حضور", "نیاز به پیگیری مجدد")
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
                .widthIn(max = 500.dp)
                .heightIn(max = 720.dp)
                .testTag("technician_review_dialog")
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.RateReview, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("امتیازدهی و ثبت نظر تعمیرکار", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = buildString {
                                append(technicianName.ifBlank { "تعمیرکار" })
                                if (orderCode.isNotBlank()) append(" • سفارش $orderCode")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "امتیاز شما: ${PersianDateUtil.formatInt(rating)} از ۵ ستاره",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (star in 1..5) {
                            IconButton(
                                onClick = { rating = star },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("review_star_$star")
                            ) {
                                Icon(
                                    imageVector = if (star <= rating) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = "امتیاز ${PersianDateUtil.formatInt(star)} ستاره",
                                    tint = if (star <= rating) StatusWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                    Text("نکات کلیدی تجربه شما:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickTags.forEach { tag ->
                            val selected = tag in selectedTags
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedTags = if (selected) selectedTags - tag else selectedTags + tag
                                },
                                label = { Text(tag, fontSize = 11.sp) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text("نظر و تجربه شما درباره کیفیت کار") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("review_comment_input")
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = { onSubmit(rating, comment.trim(), selectedTags.toList()) },
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("submit_review_button")
                    ) {
                        Text("ثبت امتیاز و نظر", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun TechnicianReviewsSummaryCard(
    reviews: List<TechnicianReview>,
    fallbackAverage: Double = 0.0,
    completedJobsCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val average = if (reviews.isEmpty()) fallbackAverage else reviews.map { it.rating }.average()
    val avgFormatted = PersianDateUtil.toPersianDigits(String.format(java.util.Locale.US, "%.1f", average))

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("technician_reviews_summary_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                    Text(
                        text = "امتیاز: $avgFormatted از ۵",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${PersianDateUtil.formatInt(reviews.size)} نظر • ${PersianDateUtil.formatInt(completedJobsCount)} کار",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (reviews.isEmpty()) {
                Text(
                    text = "هنوز نظری از سوی ساکنان یا مدیر ثبت نشده است.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                reviews.take(3).forEach { r ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append(r.reviewerName.ifBlank { if (r.reviewerRole == "MANAGER") "مدیر ساختمان" else "ساکن" })
                                    if (r.unitNumber > 0) append(" (واحد ${PersianDateUtil.formatInt(r.unitNumber)})")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "★ ${PersianDateUtil.formatInt(r.rating)}/۵",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusWarning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (r.tags.isNotEmpty()) {
                            Text(
                                text = r.tags.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (r.comment.isNotBlank()) {
                            Text(
                                text = r.comment,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
