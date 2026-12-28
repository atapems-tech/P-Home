package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.RepairServiceCategory
import com.example.data.model.TechnicianEntity
import com.example.util.PersianDateUtil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianRegistrationDialog(
    editingTechnician: TechnicianEntity? = null,
    onDismiss: () -> Unit,
    onSubmit: (
        existingId: String?,
        fullName: String,
        phoneNumber: String,
        companyName: String,
        specialties: List<String>,
        isOnline: Boolean
    ) -> Unit
) {
    var fullName by remember(editingTechnician) {
        mutableStateOf(editingTechnician?.fullName ?: "")
    }
    var phoneNumber by remember(editingTechnician) {
        mutableStateOf(editingTechnician?.phoneNumber ?: "")
    }
    var companyName by remember(editingTechnician) {
        mutableStateOf(editingTechnician?.companyName ?: "")
    }
    var isOnline by remember(editingTechnician) {
        mutableStateOf(editingTechnician?.isOnline ?: true)
    }
    var specialtySearch by remember { mutableStateOf("") }
    val selectedSpecialties = remember(editingTechnician) {
        mutableStateListOf<String>().apply {
            val initial = editingTechnician?.specialtiesList().orEmpty()
                .ifEmpty { listOf(RepairServiceCategory.ELEVATOR) }
            addAll(initial)
        }
    }

    val isFormValid = fullName.trim().length >= 3 &&
        phoneNumber.trim().length >= 8 &&
        selectedSpecialties.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Engineering,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (editingTechnician == null) "ثبت‌نام تعمیرکار متخصص" else "ویرایش پروفایل و تخصص‌ها",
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
                    text = "با انتخاب حیطه کاری، سفارش‌های تعمیراتی مرتبط به‌صورت خودکار و فوری برای شما اعلان می‌شوند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("نام و نام خانوادگی *") },
                    placeholder = { Text("مثلاً مهندس رضا حیدری") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tech_reg_name_input")
                )

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = { Text("شماره همراه تماس *") },
                    placeholder = { Text("09xxxxxxxxx") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tech_reg_phone_input")
                )

                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("نام شرکت / تیم فنی (اختیاری)") },
                    placeholder = { Text("مثلاً سرویس تخصصی آسانسور فراز") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tech_reg_company_input")
                )

                Text(
                    text = "حیطه‌های کاری و تخصصی * (${PersianDateUtil.formatInt(selectedSpecialties.size)} مورد انتخاب‌شده):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = specialtySearch,
                    onValueChange = { specialtySearch = it },
                    placeholder = { Text("جستجو در ۱۴ دسته خدماتی...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (specialtySearch.isNotBlank()) {
                        {
                            IconButton(
                                onClick = { specialtySearch = "" },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "پاک کردن جستجو")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tech_specialty_search_input")
                )

                val normalizedSpecialtyQuery = specialtySearch.trim()
                val groupedOptions = remember(normalizedSpecialtyQuery) {
                    RepairServiceCategory.GROUPS.mapNotNull { (groupTitle, categoryKeys) ->
                        val matching = categoryKeys.mapNotNull { key ->
                            val label = RepairServiceCategory.OPTIONS.find { it.first == key }?.second ?: return@mapNotNull null
                            if (normalizedSpecialtyQuery.isBlank() ||
                                label.contains(normalizedSpecialtyQuery, ignoreCase = true) ||
                                groupTitle.contains(normalizedSpecialtyQuery, ignoreCase = true) ||
                                key.contains(normalizedSpecialtyQuery, ignoreCase = true)
                            ) {
                                key to label
                            } else null
                        }
                        if (matching.isNotEmpty()) groupTitle to matching else null
                    }
                }

                if (groupedOptions.isEmpty()) {
                    Text(
                        text = "دسته تخصصی با این عبارت پیدا نشد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    groupedOptions.forEach { (groupTitle, options) ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = groupTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                options.forEach { (key, label) ->
                                    val isSelected = key in selectedSpecialties
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            if (isSelected) {
                                                if (selectedSpecialties.size > 1) {
                                                    selectedSpecialties.remove(key)
                                                }
                                            } else {
                                                selectedSpecialties.add(key)
                                            }
                                        },
                                        label = { Text(label) },
                                        leadingIcon = {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = repairServiceCategoryIcon(key),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("tech_specialty_chip_$key")
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "آماده دریافت اعلان سفارش (شیفت آنلاین)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "اعلان‌های جدید فوراً نمایش داده شوند",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isOnline,
                            onCheckedChange = { isOnline = it },
                            modifier = Modifier.testTag("tech_reg_online_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        editingTechnician?.id,
                        fullName.trim(),
                        phoneNumber.trim(),
                        companyName.trim(),
                        selectedSpecialties.toList(),
                        isOnline
                    )
                },
                enabled = isFormValid,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("tech_reg_submit_button")
            ) {
                Text(if (editingTechnician == null) "ثبت‌نام و فعال‌سازی" else "ذخیره تغییرات")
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

@Composable
fun TechnicianLoginSelectorCard(
    technicians: List<TechnicianEntity>,
    selectedTechnicianId: String,
    onSelectTechnician: (String) -> Unit,
    onOpenRegisterDialog: () -> Unit
) {
    val activeTech = technicians.find { it.id == selectedTechnicianId }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_technician_selector_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (activeTech != null) {
                        "پروفایل فعال: ${activeTech.fullName}"
                    } else {
                        "ورود اختصاصی تعمیرکاران و سرویس‌کاران"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = activeTech?.let {
                        "تخصص: ${it.specialtiesPersianLabel()} • ${if (it.isOnline) "آنلاین" else "آفلاین"}"
                    } ?: "برای حفظ حریم خصوصی متخصصین، فهرست عمومی نام‌ها در صفحه ورود نمایش داده نمی‌شود. پس از ورود با Google مستقیماً به پروفایل شخصی خود متصل می‌شوید یا می‌توانید ثبت‌نام کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        androidx.compose.material3.OutlinedButton(
            onClick = onOpenRegisterDialog,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("login_register_technician_button")
        ) {
            Icon(Icons.Default.Engineering, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("ثبت‌نام تعمیرکار جدید / انتخاب تخصص")
        }
    }
}

