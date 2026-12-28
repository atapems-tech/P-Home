package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.UnitEntity
import com.example.data.security.BuildingFinancePolicy
import com.example.util.PaymentMethodOption
import com.example.util.PersianDateUtil

@Composable
fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, category: String, amount: Long, date: String, desc: String, vendor: String, receipt: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("FACILITIES") }
    var amountText by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(PersianDateUtil.todayJalali()) }
    var description by remember { mutableStateOf("") }
    var vendor by remember { mutableStateOf("") }
    var receiptNumber by remember { mutableStateOf("") }

    val categories = listOf(
        "FACILITIES" to "تعمیرات و تأسیسات",
        "CLEANING" to "نظافت و بهداشت",
        "UTILITIES" to "قبوض آب، برق، گاز",
        "ELEVATOR" to "سرویس و نگهداری آسانسور",
        "SECURITY" to "حفاظت و دوربین",
        "OTHER" to "سایر هزینه‌های متفرقه"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "ثبت سند هزینه جدید", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان هزینه *") },
                    placeholder = { Text("مثال: تعمیر مشعل موتورخانه") },
                    modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                )

                Text(text = "دسته‌بندی هزینه:", style = MaterialTheme.typography.labelMedium)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    categories.forEach { (catKey, catLabel) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { category = catKey }
                                .padding(vertical = 2.dp)
                        ) {
                            RadioButton(
                                selected = (category == catKey),
                                onClick = { category = catKey }
                            )
                            Text(text = catLabel, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                MoneyAmountTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("مبلغ به تومان *") },
                    modifier = Modifier.testTag("expense_amount_input")
                )

                PersianDatePickerField(
                    label = "تاریخ سند *",
                    value = date,
                    onDateSelected = { date = it },
                    modifier = Modifier.testTag("expense_date_input")
                )

                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text("تأمین‌کننده / دریافت‌کننده وجه") },
                    placeholder = { Text("مثال: تکنسین تأسیسات") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = receiptNumber,
                    onValueChange = { receiptNumber = it },
                    label = { Text("شماره فاکتور / رسید") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات تکمیلی") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    if (title.isNotBlank() && amount > 0) {
                        onConfirm(title, category, amount, date, description, vendor, receiptNumber)
                    }
                },
                enabled = title.isNotBlank() && amountText.toLongOrNull() != null,
                modifier = Modifier.testTag("confirm_add_expense_button")
            ) {
                Text("ثبت هزینه")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewPaymentDialog(
    currentDebt: Long,
    managerName: String = "",
    managerPhone: String = "",
    isManagerMode: Boolean = false,
    units: List<UnitEntity> = emptyList(),
    preselectedUnitId: String? = null,
    suggestedChargeByUnit: (UnitEntity) -> Long = { it.currentDebt },
    financePolicy: BuildingFinancePolicy? = null,
    registrationFeeAmount: Long = 0L,
    initialPurposeRegistrationFee: Boolean = false,
    onCopiedFeedback: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: (
        amount: Long,
        trackingNo: String,
        date: String,
        note: String,
        receiptImageUrl: String,
        paymentMethod: String,
        targetUnitId: String?,
        autoApprove: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val initialSelectedUnit = remember(units, preselectedUnitId) {
        if (!isManagerMode) null
        else units.firstOrNull { it.id == preselectedUnitId } ?: units.firstOrNull()
    }
    var selectedUnitId by remember(preselectedUnitId, units) {
        mutableStateOf(initialSelectedUnit?.id)
    }
    val activeUnit = units.firstOrNull { it.id == selectedUnitId }
    val initialSuggestedAmount = remember(isManagerMode, initialSelectedUnit, currentDebt) {
        val raw = if (isManagerMode && initialSelectedUnit != null) {
            if (initialSelectedUnit.currentDebt > 0L) initialSelectedUnit.currentDebt
            else suggestedChargeByUnit(initialSelectedUnit)
        } else {
            currentDebt
        }
        if (raw > 0L) raw.toString() else ""
    }

    var amountText by remember(selectedUnitId) {
        val unitAmount = if (isManagerMode && activeUnit != null) {
            if (activeUnit.currentDebt > 0L) activeUnit.currentDebt else suggestedChargeByUnit(activeUnit)
        } else {
            currentDebt
        }
        mutableStateOf(
            if (unitAmount > 0L) unitAmount.toString() else initialSuggestedAmount
        )
    }
    var isRegistrationFeePurpose by remember(initialPurposeRegistrationFee) {
        mutableStateOf(initialPurposeRegistrationFee)
    }
    var trackingNumber by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(PersianDateUtil.todayJalali()) }
    var note by remember { mutableStateOf("") }
    var selectedMethod by remember(initialPurposeRegistrationFee) {
        mutableStateOf(
            if (initialPurposeRegistrationFee) com.example.data.security.DataAccessPolicyEngine.PAYMENT_METHOD_REGISTRATION_FEE
            else PaymentMethodOption.CARD_TO_CARD.code
        )
    }
    var receiptImageUri by remember { mutableStateOf("") }
    var autoApproveByManager by remember { mutableStateOf(isManagerMode) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {
            }
            receiptImageUri = uri.toString().take(480)
        }
    }

    val amountValid = (amountText.toLongOrNull() ?: 0L) > 0L
    val unitValid = !isManagerMode || !selectedUnitId.isNullOrBlank()
    val canSubmit = amountValid && trackingNumber.isNotBlank() && unitValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isManagerMode) "ثبت رسید بانکی واحد توسط مدیر" else "ثبت رسید بانکی پرداخت شارژ",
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
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val managerDisplay = managerName.ifBlank { "مدیر ساختمان" }
                    val phoneHint = if (managerPhone.isNotBlank()) "\nشماره تماس مدیر: $managerPhone" else ""
                    Text(
                        text = if (isManagerMode) {
                            "رسید بانکی دریافت‌شده از ساکن (کارت‌به‌کارت، پایا/شبا یا کارتخوان) را برای واحد انتخاب‌شده ثبت نمایید."
                        } else {
                            "پس از واریز مبلغ شارژ به حساب $managerDisplay، شماره پیگیری و تصویر رسید بانکی را ثبت نمایید.$phoneHint"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                if (!isManagerMode && financePolicy != null && financePolicy.hasBankInfo()) {
                    ResidentManagerBankInfoCard(
                        policy = financePolicy,
                        onCopiedFeedback = onCopiedFeedback
                    )
                }

                if (isManagerMode && units.isNotEmpty()) {
                    Text(
                        text = "انتخاب واحد جهت ثبت رسید:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(units.sortedBy { it.unitNumber }, key = { it.id }) { unit ->
                            FilterChip(
                                selected = selectedUnitId == unit.id,
                                onClick = { selectedUnitId = unit.id },
                                label = {
                                    Text(
                                        text = "واحد ${unit.unitNumber} (${unit.residentName.ifBlank { "ساکن" }})",
                                        fontSize = 11.sp
                                    )
                                },
                                modifier = Modifier.testTag("manager_receipt_unit_chip_${unit.unitNumber}")
                            )
                        }
                    }
                }

                if (registrationFeeAmount > 0L) {
                    Text(
                        text = "نوع پرداخت:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = !isRegistrationFeePurpose,
                            onClick = {
                                isRegistrationFeePurpose = false
                                if (selectedMethod == com.example.data.security.DataAccessPolicyEngine.PAYMENT_METHOD_REGISTRATION_FEE) {
                                    selectedMethod = PaymentMethodOption.CARD_TO_CARD.code
                                }
                            },
                            label = { Text("شارژ ماهانه", fontSize = 11.sp) },
                            modifier = Modifier.testTag("payment_purpose_monthly_charge")
                        )
                        FilterChip(
                            selected = isRegistrationFeePurpose,
                            onClick = {
                                isRegistrationFeePurpose = true
                                selectedMethod = com.example.data.security.DataAccessPolicyEngine.PAYMENT_METHOD_REGISTRATION_FEE
                                amountText = registrationFeeAmount.toString()
                            },
                            label = {
                                Text(
                                    "هزینه ثبت‌نام اولیه (${PersianDateUtil.formatCurrencyToman(registrationFeeAmount)})",
                                    fontSize = 11.sp
                                )
                            },
                            modifier = Modifier.testTag("payment_purpose_registration_fee")
                        )
                    }
                }

                Text(
                    text = "روش پرداخت بانکی:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentMethodOption.entries.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method.code,
                            onClick = {
                                selectedMethod = method.code
                            },
                            label = { Text(method.persianLabel, fontSize = 11.sp) },
                            modifier = Modifier.testTag("payment_method_chip_${method.code}")
                        )
                    }
                }

                MoneyAmountTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("مبلغ واریزی (تومان) *") },
                    modifier = Modifier.testTag("payment_amount_input")
                )

                OutlinedTextField(
                    value = trackingNumber,
                    onValueChange = { trackingNumber = it },
                    label = { Text("کد پیگیری / شماره ارجاع بانکی *") },
                    placeholder = { Text("مثال: 94827163") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("payment_tracking_input")
                )

                PersianDatePickerField(
                    label = "تاریخ واریز *",
                    value = date,
                    onDateSelected = { date = it },
                    modifier = Modifier.testTag("payment_date_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("توضیحات / شماره کارت مبدا (اختیاری)") },
                    placeholder = { Text("مثال: پرداخت شارژ ماه جاری از کارت ۶۰۳۷...") },
                    modifier = Modifier.fillMaxWidth().testTag("payment_note_input")
                )

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("pick_receipt_photo_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.add_receipt_photo_action), fontSize = 12.sp)
                }

                if (receiptImageUri.isNotBlank()) {
                    TicketAttachmentThumbnail(
                        uriString = receiptImageUri,
                        onRemove = { receiptImageUri = "" }
                    )
                }

                if (isManagerMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { autoApproveByManager = !autoApproveByManager }
                            .padding(vertical = 4.dp)
                            .testTag("manager_auto_approve_row")
                    ) {
                        Checkbox(
                            checked = autoApproveByManager,
                            onCheckedChange = { autoApproveByManager = it },
                            modifier = Modifier.testTag("manager_auto_approve_checkbox")
                        )
                        Text(
                            text = "تأیید قطعی و کسر فوری از بدهی واحد",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    if (amount > 0 && trackingNumber.isNotBlank()) {
                        val finalNote = if (isRegistrationFeePurpose &&
                            !note.contains(com.example.data.security.DataAccessPolicyEngine.REGISTRATION_FEE_NOTE_TAG)
                        ) {
                            "${com.example.data.security.DataAccessPolicyEngine.REGISTRATION_FEE_NOTE_TAG} ${note.trim()}".trim()
                        } else {
                            note.trim()
                        }
                        val finalMethod = if (isRegistrationFeePurpose) {
                            com.example.data.security.DataAccessPolicyEngine.PAYMENT_METHOD_REGISTRATION_FEE
                        } else {
                            selectedMethod
                        }
                        onSubmit(
                            amount,
                            trackingNumber.trim(),
                            date.trim(),
                            finalNote,
                            receiptImageUri,
                            finalMethod,
                            selectedUnitId,
                            autoApproveByManager
                        )
                    }
                },
                enabled = canSubmit,
                modifier = Modifier.heightIn(min = 48.dp).testTag("submit_payment_button")
            ) {
                Text(
                    if (isManagerMode) {
                        if (autoApproveByManager) "ثبت و تأیید رسید" else "ثبت رسید در انتظار"
                    } else {
                        "ارسال رسید برای مدیر"
                    }
                )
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
