package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalPhone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.UnitEntity
import com.example.data.repository.EmergencyContactItem
import com.example.data.repository.UnitHandoverRecord
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.util.PersianDateUtil

/**
 * شماره‌گیر بدون نیاز به مجوز CALL_PHONE (مطابق با سیاست‌های Google Play)
 */
fun openPhoneDialer(context: Context, phoneNumber: String): Boolean {
    val clean = phoneNumber.filter { it.isDigit() || it == '+' }
    if (clean.isBlank()) return false
    return runCatching {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

@Composable
fun EmergencyContactsDialog(
    contacts: List<EmergencyContactItem>,
    isManager: Boolean,
    onAddContact: (title: String, category: String, phone: String, note: String) -> Unit,
    onDeleteContact: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showAddForm by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("TECHNICIAN") }

    val builtIn = remember(contacts) { contacts.filter { it.isBuiltIn } }
    val custom = remember(contacts) { contacts.filterNot { it.isBuiltIn } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.LocalPhone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("دفترچه اضطراری و تعمیرکاران", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isManager) {
                    OutlinedButton(
                        onClick = { showAddForm = !showAddForm },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_toggle_add_emergency_contact")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showAddForm) "بستن فرم افزودن" else "افزودن شماره سرویس‌کار / نگهبانی", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                if (showAddForm && isManager) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("نام یا سمت (مثلاً سرویس آسانسور)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("input_emergency_title")
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == '-' } },
                                label = { Text("شماره تماس") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.fillMaxWidth().testTag("input_emergency_phone")
                            )
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it },
                                label = { Text("توضیحات (مثلاً ۲۴ ساعته / شیفت شب)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("TECHNICIAN" to "تعمیرکار", "BUILDING" to "مدیریت/نگهبان").forEach { (code, label) ->
                                    OutlinedButton(
                                        onClick = { category = code },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text(if (category == code) "✓ $label" else label, fontSize = 11.sp)
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    if (title.isNotBlank() && phone.isNotBlank()) {
                                        onAddContact(title, category, phone, note)
                                        title = ""
                                        phone = ""
                                        note = ""
                                        showAddForm = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_emergency_contact")
                            ) {
                                Text("ثبت شماره")
                            }
                        }
                    }
                }

                if (custom.isNotEmpty()) {
                    val governance = LocalDataGovernanceContext.current
                    Text("تعمیرکاران و شماره‌های اختصاصی ساختمان", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    custom.forEach { contact ->
                        val isTechContact = contact.category.equals("TECHNICIAN", ignoreCase = true) &&
                            !com.example.data.security.DataAccessPolicyEngine.isPublicEmergencyNumber(contact.phoneNumber)
                        val eval = if (!isManager && isTechContact) {
                            governance.evaluateTechPhoneByKey(
                                technicianId = "",
                                technicianName = contact.title,
                                technicianPhone = contact.phoneNumber
                            )
                        } else {
                            com.example.data.security.AccessEvaluation.ALLOWED
                        }
                        if (eval.isAllowed) {
                            EmergencyContactRow(
                                contact = contact,
                                canDelete = isManager,
                                onCall = {
                                    if (isManager && isTechContact) {
                                        governance.onAuditManagerPhoneAccess("تماس با ${contact.title} از دفترچه اضطراری")
                                    }
                                    openPhoneDialer(context, contact.phoneNumber)
                                },
                                onDelete = { onDeleteContact(contact.id) }
                            )
                        } else {
                            MaskedContactBadge(
                                rawPhone = contact.phoneNumber,
                                evaluation = eval,
                                onUnlockClick = {
                                    governance.onRequestUnlock(eval, contact.title)
                                },
                                testTag = "emergency_masked_${contact.id}"
                            )
                        }
                    }
                    HorizontalDivider()
                }

                Text("شماره‌های اضطراری و امدادی کشور", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, color = StatusError)
                builtIn.forEach { contact ->
                    EmergencyContactRow(
                        contact = contact,
                        canDelete = false,
                        onCall = { openPhoneDialer(context, contact.phoneNumber) },
                        onDelete = {}
                    )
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
private fun EmergencyContactRow(
    contact: EmergencyContactItem,
    canDelete: Boolean,
    onCall: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (contact.category == "EMERGENCY") StatusErrorContainer.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().testTag("emergency_contact_${contact.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.title,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (contact.category == "EMERGENCY") OnStatusErrorContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = buildString {
                        append(contact.phoneNumber)
                        if (contact.note.isNotBlank()) append(" • ${contact.note}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف شماره", tint = StatusError, modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(
                    onClick = onCall,
                    modifier = Modifier.size(48.dp).testTag("btn_dial_${contact.phoneNumber}")
                ) {
                    Icon(Icons.Default.Call, contentDescription = "تماس با ${contact.title}", tint = StatusSuccess, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
fun UnitHandoverChecklistDialog(
    unit: UnitEntity,
    initialRecord: UnitHandoverRecord,
    onSave: (UnitHandoverRecord) -> Unit,
    onShareText: (UnitHandoverRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var handoverType by remember(unit.id, initialRecord) { mutableStateOf(initialRecord.handoverType) }
    var waterMeter by remember(unit.id, initialRecord) { mutableStateOf(initialRecord.waterMeter) }
    var elecMeter by remember(unit.id, initialRecord) { mutableStateOf(initialRecord.electricityMeter) }
    var gasMeter by remember(unit.id, initialRecord) { mutableStateOf(initialRecord.gasMeter) }
    var keysInput by remember(unit.id, initialRecord) { mutableStateOf(initialRecord.keysCount.toString()) }
    var remotesInput by remember(unit.id, initialRecord) { mutableStateOf(initialRecord.remotesCount.toString()) }
    var debtCleared by remember(unit.id, initialRecord) { mutableStateOf(initialRecord.debtCleared || unit.currentDebt <= 0L) }
    var notes by remember(unit.id, initialRecord) { mutableStateOf(initialRecord.notes) }
    var items by remember(unit.id, initialRecord) { mutableStateOf(initialRecord.items) }

    fun buildCurrentRecord() = UnitHandoverRecord(
        unitId = unit.id,
        handoverType = handoverType,
        dateJalali = PersianDateUtil.todayJalali(),
        waterMeter = waterMeter,
        electricityMeter = elecMeter,
        gasMeter = gasMeter,
        keysCount = keysInput.toIntOrNull() ?: 0,
        remotesCount = remotesInput.toIntOrNull() ?: 0,
        debtCleared = debtCleared,
        notes = notes,
        items = items
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Checklist, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("چک‌لیست تحویل واحد ${PersianDateUtil.formatInt(unit.unitNumber)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { handoverType = UnitHandoverRecord.TYPE_MOVE_IN },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_handover_move_in")
                    ) {
                        Text(
                            text = if (handoverType == UnitHandoverRecord.TYPE_MOVE_IN) "✓ تحویل / ورود" else "تحویل / ورود",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { handoverType = UnitHandoverRecord.TYPE_MOVE_OUT },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_handover_move_out")
                    ) {
                        Text(
                            text = if (handoverType == UnitHandoverRecord.TYPE_MOVE_OUT) "✓ تخلیه / خروج" else "تخلیه / خروج",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text("ثبت شماره کنتورها", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = waterMeter,
                        onValueChange = { waterMeter = it },
                        label = { Text("آب", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_meter_water")
                    )
                    OutlinedTextField(
                        value = elecMeter,
                        onValueChange = { elecMeter = it },
                        label = { Text("برق", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_meter_elec")
                    )
                    OutlinedTextField(
                        value = gasMeter,
                        onValueChange = { gasMeter = it },
                        label = { Text("گاز", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_meter_gas")
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = keysInput,
                        onValueChange = { keysInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("تعداد کلید") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = remotesInput,
                        onValueChange = { remotesInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("تعداد ریموت") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("تأیید تسویه شارژ معوقه", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Switch(checked = debtCleared, onCheckedChange = { debtCleared = it })
                }

                HorizontalDivider()
                Text("بندهای بررسی تحویل", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                items.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                items = items.toMutableList().apply {
                                    this[idx] = item.copy(isChecked = !item.isChecked)
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.isChecked,
                            onCheckedChange = { checked ->
                                items = items.toMutableList().apply {
                                    this[idx] = item.copy(isChecked = checked)
                                }
                            }
                        )
                        Text(item.label, style = MaterialTheme.typography.bodySmall)
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("توضیحات یا خسارات احتمالی") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { onShareText(buildCurrentRecord()) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_share_handover_summary")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اشتراک صورت‌جلسه تحویل", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(buildCurrentRecord()) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_save_handover_checklist")
            ) {
                Text("ذخیره چک‌لیست")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("انصراف")
            }
        }
    )
}
