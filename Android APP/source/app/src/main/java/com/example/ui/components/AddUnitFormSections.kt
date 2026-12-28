package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.repository.UnitDebtSplit
import com.example.util.PersianDateUtil

enum class UnitOccupancyType(val code: String, val label: String, val testTag: String) {
    OWNER_RESIDENT(UnitDebtSplit.OCCUPANCY_OWNER_RESIDENT, "مالک ساکن", "occupancy_owner_resident"),
    TENANT(UnitDebtSplit.OCCUPANCY_TENANT, "اجاره‌ای (مستاجر)", "occupancy_tenant"),
    VACANT(UnitDebtSplit.OCCUPANCY_VACANT, "تخلیه / خالی", "occupancy_vacant")
}

data class AddUnitFormData(
    val unitNumber: Int,
    val floorNumber: Int,
    val areaSqm: Double,
    val personCount: Int,
    val parkingCount: Int,
    val storageUnitNumber: String,
    val occupancyType: UnitOccupancyType,
    val ownerName: String,
    val ownerPhone: String,
    val ownerNationalId: String,
    val ownershipSharePercent: Double,
    val tenantName: String,
    val tenantPhone: String,
    val notes: String,
    val primaryResidentName: String,
    val primaryResidentPhone: String,
    val initialDebt: Long,
    val useSplitDebt: Boolean,
    val ownerInitialDebt: Long,
    val tenantInitialDebt: Long,
    val saveAndAddAnother: Boolean
) {
    fun toUnitDebtSplit(unitId: String): UnitDebtSplit = UnitDebtSplit(
        unitId = unitId,
        ownerDebt = if (useSplitDebt) ownerInitialDebt.coerceAtLeast(0L) else 0L,
        tenantDebt = if (useSplitDebt) tenantInitialDebt.coerceAtLeast(0L) else 0L,
        ownerName = ownerName.trim(),
        tenantName = if (occupancyType == UnitOccupancyType.TENANT) tenantName.trim() else "",
        ownerPhone = ownerPhone.trim(),
        ownerNationalId = ownerNationalId.trim(),
        ownershipSharePercent = ownershipSharePercent.coerceIn(0.0, 100.0),
        tenantPhone = if (occupancyType == UnitOccupancyType.TENANT) tenantPhone.trim() else "",
        occupancyType = occupancyType.code,
        parkingCount = parkingCount.coerceIn(0, 20),
        storageUnitNumber = storageUnitNumber.trim(),
        notes = notes.trim(),
        updatedAt = System.currentTimeMillis()
    )

    fun hasExtraProfileData(): Boolean =
        useSplitDebt ||
            ownerName.isNotBlank() ||
            ownerPhone.isNotBlank() ||
            ownerNationalId.isNotBlank() ||
            tenantName.isNotBlank() ||
            tenantPhone.isNotBlank() ||
            parkingCount > 0 ||
            storageUnitNumber.isNotBlank() ||
            notes.isNotBlank() ||
            occupancyType != UnitOccupancyType.OWNER_RESIDENT ||
            ownershipSharePercent != 100.0
}

private val AreaPresets = listOf(65, 85, 110, 140, 180)

internal fun normalizeFormDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
        when (ch) {
            in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
            in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
            '٫' -> sb.append('.')
            ',' , '،' , ' ' -> Unit
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

internal fun parseFormInt(input: String): Int? = normalizeFormDigits(input).trim().toIntOrNull()
internal fun parseFormDouble(input: String): Double? = normalizeFormDigits(input).trim().toDoubleOrNull()
internal fun parseFormLong(input: String): Long? = normalizeFormDigits(input).trim().toLongOrNull()

internal fun isValidIranMobile(raw: String): Boolean {
    val clean = normalizeFormDigits(raw).trim()
    if (clean.isEmpty()) return true
    return clean.length == 11 && clean.startsWith("09") && clean.all { it.isDigit() }
}

internal fun isValidNationalId(raw: String): Boolean {
    val clean = normalizeFormDigits(raw).trim()
    if (clean.isEmpty()) return true
    return clean.length == 10 && clean.all { it.isDigit() }
}

internal fun formatAreaDisplay(area: Double): String {
    val text = if (area % 1.0 == 0.0) area.toLong().toString() else "%.1f".format(java.util.Locale.US, area)
    return PersianDateUtil.toPersianDigits(text)
}

@Composable
internal fun AddUnitSpecsSection(
    unitNumberText: String,
    onUnitNumberChange: (String) -> Unit,
    isDuplicateUnitNumber: Boolean,
    floorNumberText: String,
    onFloorNumberChange: (String) -> Unit,
    areaSqmText: String,
    onAreaSqmChange: (String) -> Unit,
    personCount: Int,
    onPersonCountChange: (Int) -> Unit,
    parkingCount: Int,
    onParkingCountChange: (Int) -> Unit,
    storageUnitNumber: String,
    onStorageUnitNumberChange: (String) -> Unit,
    occupancyType: UnitOccupancyType,
    onOccupancyTypeChange: (UnitOccupancyType) -> Unit,
    previewMonthlyCharge: Long?,
    formatCurrency: (Long) -> String
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = unitNumberText,
                onValueChange = onUnitNumberChange,
                label = { Text("شماره واحد *") },
                leadingIcon = { Icon(Icons.Default.Numbers, contentDescription = null) },
                isError = isDuplicateUnitNumber,
                supportingText = if (isDuplicateUnitNumber) {
                    { Text("این شماره واحد قبلاً ثبت شده است") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("input_unit_number")
            )

            OutlinedTextField(
                value = floorNumberText,
                onValueChange = onFloorNumberChange,
                label = { Text("طبقه") },
                leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null) },
                supportingText = { Text("همکف = ۰") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("input_floor_number")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = areaSqmText,
                onValueChange = onAreaSqmChange,
                label = { Text("متراژ مفید (متر مربع) *") },
                leadingIcon = { Icon(Icons.Default.SquareFoot, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_unit_area")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val parsedArea = parseFormDouble(areaSqmText)
                AreaPresets.forEach { preset ->
                    val selected = parsedArea != null && parsedArea == preset.toDouble()
                    FilterChip(
                        selected = selected,
                        onClick = { onAreaSqmChange(preset.toString()) },
                        label = { Text("${PersianDateUtil.formatInt(preset)} متر") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("area_preset_$preset")
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactCounterCard(
                label = "تعداد نفرات",
                value = personCount,
                icon = Icons.Default.Groups,
                inputTestTag = "input_person_count",
                decTestTag = "btn_dec_persons",
                incTestTag = "btn_inc_persons",
                onDecrement = { if (personCount > 0) onPersonCountChange(personCount - 1) },
                onIncrement = { if (personCount < 25) onPersonCountChange(personCount + 1) },
                modifier = Modifier.weight(1f)
            )
            CompactCounterCard(
                label = "تعداد پارکینگ",
                value = parkingCount,
                icon = Icons.Default.DirectionsCar,
                inputTestTag = "input_parking_count",
                decTestTag = "btn_dec_parking",
                incTestTag = "btn_inc_parking",
                onDecrement = { if (parkingCount > 0) onParkingCountChange(parkingCount - 1) },
                onIncrement = { if (parkingCount < 10) onParkingCountChange(parkingCount + 1) },
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = storageUnitNumber,
            onValueChange = onStorageUnitNumberChange,
            label = { Text("شماره یا کد انباری (اختیاری)") },
            placeholder = { Text("مثلاً: انباری ۳ یا B-2") },
            leadingIcon = { Icon(Icons.Default.Inventory2, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_storage_number")
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "وضعیت سکونت واحد",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UnitOccupancyType.entries.forEach { option ->
                    FilterChip(
                        selected = occupancyType == option,
                        onClick = { onOccupancyTypeChange(option) },
                        label = { Text(option.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(option.testTag)
                    )
                }
            }
        }

        if (previewMonthlyCharge != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preview_monthly_charge_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "برآورد شارژ ماهانه",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "محاسبه زنده بر اساس متراژ و نفرات",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                            )
                        }
                    }
                    Text(
                        text = formatCurrency(previewMonthlyCharge),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("preview_monthly_charge")
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactCounterCard(
    label: String,
    value: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    inputTestTag: String,
    decTestTag: String,
    incTestTag: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier.testTag(decTestTag)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "کاهش $label")
                }
                Text(
                    text = PersianDateUtil.formatInt(value),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag(inputTestTag)
                )
                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier.testTag(incTestTag)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "افزایش $label")
                }
            }
        }
    }
}

@Composable
internal fun AddUnitOwnerSection(
    occupancyType: UnitOccupancyType,
    ownerName: String,
    onOwnerNameChange: (String) -> Unit,
    ownerPhone: String,
    onOwnerPhoneChange: (String) -> Unit,
    ownerNationalId: String,
    onOwnerNationalIdChange: (String) -> Unit,
    ownershipShareText: String,
    onOwnershipShareChange: (String) -> Unit,
    tenantName: String,
    onTenantNameChange: (String) -> Unit,
    tenantPhone: String,
    onTenantPhoneChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit
) {
    val ownerPhoneValid = isValidIranMobile(ownerPhone)
    val tenantPhoneValid = isValidIranMobile(tenantPhone)
    val nationalIdValid = isValidNationalId(ownerNationalId)
    val isTenantMode = occupancyType == UnitOccupancyType.TENANT

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "مشخصات مالک واحد",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = ownerName,
                    onValueChange = onOwnerNameChange,
                    label = { Text("نام و نام خانوادگی مالک") },
                    placeholder = { Text("مثلاً: علیرضا حسینی") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (isTenantMode) "input_owner_name" else "input_resident_name")
                )

                OutlinedTextField(
                    value = ownerPhone,
                    onValueChange = onOwnerPhoneChange,
                    label = { Text("شماره موبایل مالک") },
                    placeholder = { Text("۰۹۱۲۳۴۵۶۷۸۹") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    isError = !ownerPhoneValid,
                    supportingText = if (!ownerPhoneValid) {
                        { Text("شماره موبایل باید ۱۱ رقم و با ۰۹ شروع شود") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (isTenantMode) "input_owner_phone" else "input_resident_phone")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = ownerNationalId,
                        onValueChange = onOwnerNationalIdChange,
                        label = { Text("کد ملی مالک") },
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                        isError = !nationalIdValid,
                        supportingText = if (!nationalIdValid) {
                            { Text("۱۰ رقم") }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("input_owner_national_id")
                    )

                    OutlinedTextField(
                        value = ownershipShareText,
                        onValueChange = onOwnershipShareChange,
                        label = { Text("سهم مالکیت") },
                        leadingIcon = { Icon(Icons.Default.Percent, contentDescription = null) },
                        supportingText = { Text("درصد") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_ownership_share")
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isTenantMode,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tenant_details_section")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "مشخصات مستاجر (ساکن فعلی)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    OutlinedTextField(
                        value = tenantName,
                        onValueChange = onTenantNameChange,
                        label = { Text("نام و نام خانوادگی مستاجر") },
                        placeholder = { Text("مثلاً: سارا کریمی") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_resident_name")
                    )
                    OutlinedTextField(
                        value = tenantPhone,
                        onValueChange = onTenantPhoneChange,
                        label = { Text("شماره موبایل مستاجر") },
                        placeholder = { Text("۰۹۳۵...") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        isError = !tenantPhoneValid,
                        supportingText = if (!tenantPhoneValid) {
                            { Text("شماره موبایل باید ۱۱ رقم و با ۰۹ شروع شود") }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_resident_phone")
                    )
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            label = { Text("توضیحات تکمیلی واحد (اختیاری)") },
            placeholder = { Text("شماره پارکینگ، وضعیت سند، تاریخ پایان اجاره...") },
            leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null) },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_unit_notes")
        )
    }
}

@Composable
internal fun AddUnitFinanceSection(
    unitNumberText: String,
    floorNumberText: String,
    areaSqmText: String,
    personCount: Int,
    parkingCount: Int,
    storageUnitNumber: String,
    occupancyType: UnitOccupancyType,
    ownerName: String,
    ownerPhone: String,
    ownerNationalId: String,
    ownershipShareText: String,
    tenantName: String,
    useSplitDebt: Boolean,
    onUseSplitDebtChange: (Boolean) -> Unit,
    initialDebtText: String,
    onInitialDebtChange: (String) -> Unit,
    ownerDebtText: String,
    onOwnerDebtChange: (String) -> Unit,
    tenantDebtText: String,
    onTenantDebtChange: (String) -> Unit,
    previewMonthlyCharge: Long?,
    formatCurrency: (Long) -> String
) {
    val totalDebt = if (useSplitDebt) {
        (parseFormLong(ownerDebtText)?.coerceAtLeast(0L) ?: 0L) +
            (parseFormLong(tenantDebtText)?.coerceAtLeast(0L) ?: 0L)
    } else {
        parseFormLong(initialDebtText) ?: 0L
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "نحوه ثبت مانده حساب اولیه",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !useSplitDebt,
                    onClick = { onUseSplitDebtChange(false) },
                    label = { Text("ثبت یکجا") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("debt_mode_single")
                )
                FilterChip(
                    selected = useSplitDebt,
                    onClick = { onUseSplitDebtChange(true) },
                    label = { Text("تفکیک مالک و مستاجر") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("debt_mode_split")
                )
            }
        }

        if (!useSplitDebt) {
            MoneyAmountTextField(
                value = initialDebtText,
                onValueChange = onInitialDebtChange,
                label = { Text("مانده حساب اولیه (تومان)") },
                placeholder = { Text("مثبت = بدهکار، منفی = بستانکار") },
                leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                allowNegative = true,
                modifier = Modifier.testTag("input_initial_debt")
            )
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MoneyAmountTextField(
                        value = ownerDebtText,
                        onValueChange = onOwnerDebtChange,
                        label = { Text("سهم بدهی اولیه مالک (تومان)") },
                        modifier = Modifier.testTag("input_owner_initial_debt")
                    )
                    MoneyAmountTextField(
                        value = tenantDebtText,
                        onValueChange = onTenantDebtChange,
                        label = { Text("سهم بدهی اولیه مستاجر (تومان)") },
                        modifier = Modifier.testTag("input_tenant_initial_debt")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "جمع کل بدهی اولیه:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(totalDebt),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("computed_total_debt")
                        )
                    }
                }
            }
        }

        // Summary Review Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("unit_review_summary_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "خلاصه اطلاعات قبل از ثبت",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                val uNum = parseFormInt(unitNumberText)
                val fNum = parseFormInt(floorNumberText) ?: 1
                val areaVal = parseFormDouble(areaSqmText) ?: 0.0
                SummaryRow(
                    label = "واحد / طبقه",
                    value = if (uNum != null) "واحد ${PersianDateUtil.formatInt(uNum)} — طبقه ${PersianDateUtil.formatInt(fNum)}" else "نامشخص"
                )
                SummaryRow(
                    label = "متراژ و نفرات",
                    value = "${formatAreaDisplay(areaVal)} متر — ${PersianDateUtil.formatInt(personCount)} نفر"
                )
                SummaryRow(
                    label = "پارکینگ / انباری",
                    value = "${PersianDateUtil.formatInt(parkingCount)} پارکینگ${if (storageUnitNumber.isNotBlank()) " — $storageUnitNumber" else ""}"
                )
                SummaryRow(label = "وضعیت سکونت", value = occupancyType.label)
                SummaryRow(
                    label = "مالک",
                    value = buildString {
                        append(ownerName.trim().ifBlank { "ثبت‌نشده" })
                        val share = parseFormDouble(ownershipShareText) ?: 100.0
                        if (share != 100.0) append(" (${formatAreaDisplay(share)}٪)")
                    }
                )
                if (ownerPhone.isNotBlank()) {
                    SummaryRow(label = "موبایل مالک", value = PersianDateUtil.toPersianDigits(ownerPhone.trim()))
                }
                if (ownerNationalId.isNotBlank()) {
                    SummaryRow(label = "کد ملی مالک", value = PersianDateUtil.toPersianDigits(ownerNationalId.trim()))
                }
                if (occupancyType == UnitOccupancyType.TENANT && tenantName.isNotBlank()) {
                    SummaryRow(label = "مستاجر", value = tenantName.trim())
                }
                if (previewMonthlyCharge != null) {
                    SummaryRow(label = "برآورد شارژ ماهانه", value = formatCurrency(previewMonthlyCharge))
                }
                SummaryRow(label = "مانده اولیه", value = formatCurrency(totalDebt))
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "مشخصات واحد در فضای ابری ذخیره شده و پرونده مالک و متراژ به صورت خودکار همگام‌سازی می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun FormStatusBanner(
    message: String,
    isError: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Default.Warning else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}
