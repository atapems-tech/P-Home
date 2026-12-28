package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.UnitEntity
import com.example.util.PersianDateUtil

/**
 * فرم درخواست تغییر مشخصات یا ارسال اطلاعات مدارک مالکیت توسط ساکن برای بررسی مدیر ساختمان.
 */
@Composable
fun ResidentProfileUpdateRequestDialog(
    unit: UnitEntity,
    onDismiss: () -> Unit,
    onSubmitRequest: (formattedMessageBody: String) -> Unit
) {
    val requestTypes = listOf(
        "OWNER_DOCS" to "مدارک مالکیت / سند",
        "RESIDENT_CHANGE" to "تغییر ساکن یا مستاجر",
        "UNIT_SPECS" to "اصلاح متراژ / پارکینگ / انباری"
    )
    var selectedType by remember { mutableStateOf(requestTypes.first().first) }
    var fullName by remember(unit.id) { mutableStateOf(unit.residentName) }
    var phone by remember(unit.id) { mutableStateOf(if (unit.residentPhone == "-") "" else unit.residentPhone) }
    var nationalIdOrDocRef by remember { mutableStateOf("") }
    var detailsNote by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp)
                .testTag("resident_profile_request_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "درخواست به‌روزرسانی واحد ${PersianDateUtil.formatInt(unit.unitNumber)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "درخواست شما مستقیماً در صندوق پیام‌های مدیر ساختمان ثبت و پیگیری می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        requestTypes.forEach { (key, label) ->
                            FilterChip(
                                selected = selectedType == key,
                                onClick = { selectedType = key },
                                label = { Text(label) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_req_type_$key")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it; errorMessage = null },
                        label = { Text("نام و نام خانوادگی") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_req_name")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it; errorMessage = null },
                        label = { Text("شماره تماس معتبر") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_req_phone")
                    )
                    OutlinedTextField(
                        value = nationalIdOrDocRef,
                        onValueChange = { nationalIdOrDocRef = it },
                        label = { Text("کد ملی / شماره سند یا قرارداد (اختیاری)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_req_doc_ref")
                    )
                    OutlinedTextField(
                        value = detailsNote,
                        onValueChange = { detailsNote = it; errorMessage = null },
                        label = { Text("توضیحات درخواست *") },
                        placeholder = { Text("جزئیات تغییرات، تعداد پارکینگ، انباری یا اطلاعات مالکیت...") },
                        minLines = 3,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("profile_req_notes")
                    )
                    if (errorMessage != null) {
                        FormStatusBanner(message = errorMessage.orEmpty(), isError = true)
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = {
                            val cleanNote = detailsNote.trim()
                            if (cleanNote.isEmpty()) {
                                errorMessage = "لطفاً توضیحات درخواست خود را وارد کنید."
                                return@Button
                            }
                            if (!isValidIranMobile(phone)) {
                                errorMessage = "شماره موبایل واردشده معتبر نیست."
                                return@Button
                            }
                            val typeLabel = requestTypes.firstOrNull { it.first == selectedType }?.second ?: "به‌روزرسانی مشخصات"
                            val formatted = buildString {
                                appendLine("📋 درخواست $typeLabel — واحد ${PersianDateUtil.formatInt(unit.unitNumber)}")
                                if (fullName.isNotBlank()) appendLine("نام: ${fullName.trim()}")
                                if (phone.isNotBlank()) appendLine("موبایل: ${PersianDateUtil.toPersianDigits(phone.trim())}")
                                if (nationalIdOrDocRef.isNotBlank()) appendLine("کد ملی / شماره مدرک: ${PersianDateUtil.toPersianDigits(nationalIdOrDocRef.trim())}")
                                append("شرح: $cleanNote")
                            }
                            onSubmitRequest(formatted)
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_submit_profile_request")
                    ) {
                        Text("ارسال برای مدیر")
                    }
                }
            }
        }
    }
}
