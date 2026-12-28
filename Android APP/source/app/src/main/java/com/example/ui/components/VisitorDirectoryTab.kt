package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.UnitEntity
import com.example.ui.theme.BrandPrimary

@Composable
internal fun CachedResidentItemCard(
    resident: ResidentInfoEntity,
    onEdit: () -> Unit
) {
    val governance = LocalDataGovernanceContext.current
    val safeResident = com.example.data.security.DataAccessPolicyEngine.sanitizeResidentForRole(
        resident = resident,
        role = governance.role,
        currentUnitNumber = governance.currentUnitNumber,
        policy = governance.policy
    )
    val isRestrictedOther = safeResident.phoneNumber.isBlank() && resident.phoneNumber.isNotBlank()
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cached_resident_card_${resident.unitNumber}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = com.example.util.PersianDateUtil.formatInt(safeResident.unitNumber),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = safeResident.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = safeResident.getResidencyTypePersian(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isRestrictedOther) {
                            "اطلاعات تماس و پلاک محرمانه است"
                        } else {
                            "همراه: ${com.example.util.PersianDateUtil.toPersianDigits(safeResident.phoneNumber)} | خودرو: ${safeResident.getFormattedPlate()}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isRestrictedOther) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.PersonSearch,
                        contentDescription = "مشاهده و ویرایش",
                        tint = BrandPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddNewVisitorDialog(
    units: List<UnitEntity>,
    onDismiss: () -> Unit,
    onConfirm: (unitNum: Int, name: String, phone: String, plate: String, purpose: String, host: String, notes: String) -> Unit
) {
    var visitorName by remember { mutableStateOf("") }
    var visitorPhone by remember { mutableStateOf("") }
    var vehiclePlate by remember { mutableStateOf("") }
    var selectedUnitNumber by remember { mutableIntStateOf(units.firstOrNull()?.unitNumber ?: 1) }
    var visitPurpose by remember { mutableStateOf("GUEST") }
    var notes by remember { mutableStateOf("") }
    var unitDropdownExpanded by remember { mutableStateOf(false) }

    val purposes = listOf(
        "GUEST" to "مهمان",
        "DELIVERY" to "پیک و مرسوله",
        "SERVICE" to "تعمیرات و خدمات فنی",
        "INSPECTION" to "بازرسی / مأمور",
        "OTHER" to "سایر مراجعات"
    )
    val currentUnit = units.find { it.unitNumber == selectedUnitNumber }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت ورود مراجع جدید به ساختمان", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = visitorName,
                    onValueChange = { visitorName = it },
                    label = { Text("نام و نام خانوادگی مراجع *") },
                    placeholder = { Text("مثال: مهدی رضایی") },
                    modifier = Modifier.fillMaxWidth().testTag("new_visitor_name_input")
                )

                ExposedDropdownMenuBox(
                    expanded = unitDropdownExpanded,
                    onExpandedChange = { unitDropdownExpanded = !unitDropdownExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = "واحد $selectedUnitNumber (${currentUnit?.residentName ?: "ساکن"})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("واحد مقصد *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitDropdownExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = unitDropdownExpanded,
                        onDismissRequest = { unitDropdownExpanded = false }
                    ) {
                        units.forEach { unit ->
                            DropdownMenuItem(
                                text = { Text("واحد ${unit.unitNumber} - ${unit.residentName}") },
                                onClick = {
                                    selectedUnitNumber = unit.unitNumber
                                    unitDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Text(text = "علت مراجعه:", style = MaterialTheme.typography.labelMedium)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    purposes.forEach { (key, label) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { visitPurpose = key }
                                .padding(vertical = 2.dp)
                        ) {
                            RadioButton(selected = visitPurpose == key, onClick = { visitPurpose = key })
                            Text(text = label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                OutlinedTextField(
                    value = visitorPhone,
                    onValueChange = { visitorPhone = it },
                    label = { Text("شماره تماس مراجع") },
                    placeholder = { Text("09xxxxxxxxx") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = vehiclePlate,
                    onValueChange = { vehiclePlate = it },
                    label = { Text("پلاک خودرو یا موتور (اختیاری)") },
                    placeholder = { Text("مثال: 22ب345-ایران11") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("توضیحات و یادداشت نگهبانی") },
                    placeholder = { Text("مثال: کارت شناسایی در لابی امانت است") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val isReady = visitorName.trim().isNotBlank()
            Button(
                onClick = {
                    if (isReady) {
                        onConfirm(
                            selectedUnitNumber,
                            visitorName.trim(),
                            visitorPhone.trim(),
                            vehiclePlate.trim(),
                            visitPurpose,
                            currentUnit?.residentName ?: "واحد $selectedUnitNumber",
                            notes.trim()
                        )
                    }
                },
                enabled = isReady,
                modifier = Modifier.testTag("btn_confirm_add_visitor")
            ) {
                Text("ثبت ورود")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
internal fun EditCachedResidentDialog(
    resident: ResidentInfoEntity,
    onDismiss: () -> Unit,
    onConfirm: (unitNum: Int, fullName: String, phone: String, nationalId: String, emergency: String, plate: String, residencyType: String, occupants: Int) -> Unit
) {
    var fullName by remember { mutableStateOf(resident.fullName) }
    var phone by remember { mutableStateOf(resident.phoneNumber) }
    var nationalId by remember { mutableStateOf(resident.nationalId) }
    var emergencyContact by remember { mutableStateOf(resident.emergencyContact) }
    var vehiclePlate by remember { mutableStateOf(resident.vehiclePlate) }
    var residencyType by remember { mutableStateOf(resident.residencyType) }
    var occupantCountText by remember { mutableStateOf(resident.occupantCount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("پروفایل کش‌شده ساکن واحد ${resident.unitNumber}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("نام و نام خانوادگی *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("شماره همراه *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = residencyType == "OWNER", onClick = { residencyType = "OWNER" }, label = { Text("مالک") })
                    FilterChip(selected = residencyType == "TENANT", onClick = { residencyType = "TENANT" }, label = { Text("مستأجر") })
                }

                OutlinedTextField(
                    value = vehiclePlate,
                    onValueChange = { vehiclePlate = it },
                    label = { Text("پلاک خودرو اختصاصی") },
                    placeholder = { Text("مثال: ۴۴ب۷۸۹-ایران۲۲") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nationalId,
                    onValueChange = { nationalId = it },
                    label = { Text("کد ملی") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emergencyContact,
                    onValueChange = { emergencyContact = it },
                    label = { Text("شماره تماس اضطراری") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = occupantCountText,
                    onValueChange = { occupantCountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("تعداد ساکنان") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val isReady = fullName.trim().isNotBlank() && phone.trim().isNotBlank()
            Button(
                onClick = {
                    if (isReady) {
                        onConfirm(
                            resident.unitNumber,
                            fullName.trim(),
                            phone.trim(),
                            nationalId.trim(),
                            emergencyContact.trim(),
                            vehiclePlate.trim(),
                            residencyType,
                            occupantCountText.toIntOrNull() ?: resident.occupantCount
                        )
                    }
                },
                enabled = isReady
            ) {
                Text("ذخیره در کش محلی")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
