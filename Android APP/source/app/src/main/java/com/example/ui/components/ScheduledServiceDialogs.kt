package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ScheduledServiceEntity
import com.example.ui.viewmodel.BuildingViewModel
import com.example.util.TicketingIntelligenceEngine

@Composable
fun ScheduledServiceModalDialogsHost(
    state: AppModalDialogsState,
    onStateChange: (AppModalDialogsState) -> Unit,
    viewModel: BuildingViewModel,
    existingServices: List<ScheduledServiceEntity>
) {
    if (state.showScheduledServiceDialog || state.editingScheduledService != null) {
        ScheduledServiceEditorDialog(
            existing = state.editingScheduledService,
            onDismiss = {
                onStateChange(
                    state.copy(
                        showScheduledServiceDialog = false,
                        editingScheduledService = null
                    )
                )
            },
            onSave = { title, category, intervalDays, vendorName, vendorPhone, estimatedBudget, notes, dueImmediately ->
                viewModel.saveScheduledService(
                    existing = state.editingScheduledService,
                    title = title,
                    category = category,
                    intervalDays = intervalDays,
                    vendorName = vendorName,
                    vendorPhone = vendorPhone,
                    estimatedBudget = estimatedBudget,
                    notes = notes,
                    dueImmediately = dueImmediately
                )
                onStateChange(
                    state.copy(
                        showScheduledServiceDialog = false,
                        editingScheduledService = null
                    )
                )
            }
        )
    }

    if (state.showPresetServicesDialog) {
        PresetScheduledServicesDialog(
            existingTitles = existingServices.map { it.title }.toSet(),
            onDismiss = { onStateChange(state.copy(showPresetServicesDialog = false)) },
            onConfirm = { selectedKeys, dueImmediately ->
                viewModel.addPresetScheduledServices(selectedKeys, dueImmediately)
                onStateChange(state.copy(showPresetServicesDialog = false))
            }
        )
    }
}

@Composable
fun ScheduledServiceEditorDialog(
    existing: ScheduledServiceEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: String,
        intervalDays: Int,
        vendorName: String,
        vendorPhone: String,
        estimatedBudget: Long,
        notes: String,
        dueImmediately: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember { mutableStateOf(existing?.serviceCategory ?: RepairServiceCategory.ELEVATOR) }
    var intervalDaysText by remember { mutableStateOf((existing?.intervalDays ?: 30).toString()) }
    var vendorName by remember { mutableStateOf(existing?.vendorName.orEmpty()) }
    var vendorPhone by remember { mutableStateOf(existing?.vendorPhone.orEmpty()) }
    var estimatedBudgetText by remember {
        mutableStateOf(if ((existing?.estimatedBudget ?: 0L) > 0L) existing!!.estimatedBudget.toString() else "")
    }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var dueImmediately by remember { mutableStateOf(existing == null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "افزودن سرویس دوره‌ای ساختمان" else "ویرایش سرویس دوره‌ای",
                fontWeight = FontWeight.Bold
            )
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
                    label = { Text("عنوان سرویس *") },
                    placeholder = { Text("مثال: سرویس ماهانه آسانسور") },
                    modifier = Modifier.fillMaxWidth().testTag("scheduled_service_title_input")
                )

                Text(text = "تخصص و دسته سرویس:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RepairServiceCategory.OPTIONS.forEach { (key, label) ->
                        FilterChip(
                            selected = category == key,
                            onClick = { category = key },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }

                Text(text = "دوره تکرار (روز):", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(30 to "ماهانه", 90 to "فصلی", 180 to "شش‌ماهه", 365 to "سالانه").forEach { (days, label) ->
                        FilterChip(
                            selected = intervalDaysText == days.toString(),
                            onClick = { intervalDaysText = days.toString() },
                            label = { Text("$label ($days روز)", fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = intervalDaysText,
                    onValueChange = { intervalDaysText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("فاصله دوره‌ای بر حسب روز *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = vendorName,
                    onValueChange = { vendorName = it },
                    label = { Text("نام پیمانکار / شرکت طرف قرارداد") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = vendorPhone,
                    onValueChange = { vendorPhone = it },
                    label = { Text("شماره تماس پیمانکار") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )

                MoneyAmountTextField(
                    value = estimatedBudgetText,
                    onValueChange = { estimatedBudgetText = it },
                    label = { Text("بودجه برآوردی هر نوبت (تومان)") },
                    modifier = Modifier.testTag("scheduled_service_budget_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("چک‌لیست فنی / توضیحات") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (existing == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "نیازمند سرویس فوری در همین هفته",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = dueImmediately, onCheckedChange = { dueImmediately = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = (intervalDaysText.toIntOrNull() ?: 30).coerceIn(1, 730)
                    val budget = estimatedBudgetText.toLongOrNull() ?: 0L
                    onSave(title, category, days, vendorName, vendorPhone, budget, notes, dueImmediately)
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp).testTag("save_scheduled_service_button")
            ) {
                Text("ذخیره برنامه")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun PresetScheduledServicesDialog(
    existingTitles: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (selectedKeys: Set<String>, dueImmediately: Boolean) -> Unit
) {
    val availableTemplates = TicketingIntelligenceEngine.PRESET_TEMPLATES
    var selectedKeys by remember {
        mutableStateOf(
            availableTemplates.filter { it.title !in existingTitles }.take(3).map { it.key }.toSet()
        )
    }
    var dueImmediately by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("بسته سرویس‌های استاندارد آپارتمان", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "موارد مورد نیاز ساختمان خود را انتخاب کنید تا به تقویم نگهداری اضافه شوند:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                availableTemplates.forEach { preset ->
                    val alreadyAdded = preset.title in existingTitles
                    val isChecked = preset.key in selectedKeys
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !alreadyAdded) {
                                selectedKeys = if (isChecked) selectedKeys - preset.key else selectedKeys + preset.key
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = alreadyAdded || isChecked,
                                enabled = !alreadyAdded,
                                onCheckedChange = { checked ->
                                    selectedKeys = if (checked) selectedKeys + preset.key else selectedKeys - preset.key
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (alreadyAdded) "قبلاً اضافه شده است"
                                    else "هر ${preset.intervalDays} روز • ${preset.notes}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "علامت‌گذاری به عنوان سررسید فوری",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = dueImmediately, onCheckedChange = { dueImmediately = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedKeys, dueImmediately) },
                enabled = selectedKeys.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_add_presets_button")
            ) {
                Text("افزودن (${selectedKeys.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
