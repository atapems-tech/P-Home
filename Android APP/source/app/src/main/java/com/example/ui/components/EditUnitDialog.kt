package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.UnitEntity
import com.example.data.repository.UnitDebtSplit
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.util.PersianDateUtil

/**
 * فرم پیشرفته و یکپارچه ویرایش واحد مسکونی، مشخصات مالک، پارکینگ/انباری و وضعیت مالی.
 * هم‌راستا با فرم افزودن واحد جدید (AddUnitDialog) با ۳ تب و سازگار با فراخوانی‌های قبلی.
 */
@Composable
fun EditUnitDialog(
    unit: UnitEntity,
    existingSplit: UnitDebtSplit? = null,
    existingUnitNumbers: Set<Int> = emptySet(),
    calculatePreviewCharge: ((areaSqm: Double, personCount: Int) -> Long)? = null,
    formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
    onDismiss: () -> Unit,
    onSave: (UnitEntity) -> Unit,
    onSaveAdvanced: ((UnitEntity, UnitDebtSplit) -> Unit)? = null,
    onDelete: (UnitEntity) -> Unit,
    onResetLocalPassword: ((UnitEntity) -> Unit)? = null
) {
    val initialOccupancy = remember(existingSplit?.occupancyType, unit.id) {
        when (existingSplit?.occupancyType) {
            UnitDebtSplit.OCCUPANCY_TENANT -> UnitOccupancyType.TENANT
            UnitDebtSplit.OCCUPANCY_VACANT -> UnitOccupancyType.VACANT
            else -> UnitOccupancyType.OWNER_RESIDENT
        }
    }
    val initialHasSplit = remember(existingSplit?.unitId) {
        existingSplit != null && (existingSplit.ownerDebt > 0L || existingSplit.tenantDebt > 0L)
    }

    var activeTab by remember { mutableIntStateOf(0) }
    var unitNumberText by remember(unit.id) { mutableStateOf(unit.unitNumber.toString()) }
    var floorNumberText by remember(unit.id) { mutableStateOf(unit.floorNumber.toString()) }
    var areaSqmText by remember(unit.id) {
        mutableStateOf(
            if (unit.areaSqm % 1.0 == 0.0) unit.areaSqm.toLong().toString()
            else unit.areaSqm.toString()
        )
    }
    var personCount by remember(unit.id) { mutableIntStateOf(unit.personCount.coerceAtLeast(0)) }
    var parkingCount by remember(unit.id, existingSplit?.parkingCount) {
        mutableIntStateOf((existingSplit?.parkingCount ?: 0).coerceIn(0, 20))
    }
    var storageUnitNumber by remember(unit.id, existingSplit?.storageUnitNumber) {
        mutableStateOf(existingSplit?.storageUnitNumber.orEmpty())
    }
    var occupancyType by remember(unit.id, initialOccupancy) { mutableStateOf(initialOccupancy) }

    var ownerName by remember(unit.id, existingSplit?.ownerName) {
        mutableStateOf(
            existingSplit?.ownerName?.takeIf { it.isNotBlank() }
                ?: if (initialOccupancy != UnitOccupancyType.TENANT) unit.residentName else ""
        )
    }
    var ownerPhone by remember(unit.id, existingSplit?.ownerPhone) {
        mutableStateOf(
            existingSplit?.ownerPhone?.takeIf { it.isNotBlank() }
                ?: if (initialOccupancy != UnitOccupancyType.TENANT && unit.residentPhone != "-") unit.residentPhone else ""
        )
    }
    var ownerNationalId by remember(unit.id, existingSplit?.ownerNationalId) {
        mutableStateOf(existingSplit?.ownerNationalId.orEmpty())
    }
    var ownershipShareText by remember(unit.id, existingSplit?.ownershipSharePercent) {
        val share = existingSplit?.ownershipSharePercent ?: 100.0
        mutableStateOf(if (share % 1.0 == 0.0) share.toLong().toString() else share.toString())
    }
    var tenantName by remember(unit.id, existingSplit?.tenantName) {
        mutableStateOf(
            existingSplit?.tenantName?.takeIf { it.isNotBlank() }
                ?: if (initialOccupancy == UnitOccupancyType.TENANT) unit.residentName else ""
        )
    }
    var tenantPhone by remember(unit.id, existingSplit?.tenantPhone) {
        mutableStateOf(
            existingSplit?.tenantPhone?.takeIf { it.isNotBlank() }
                ?: if (initialOccupancy == UnitOccupancyType.TENANT && unit.residentPhone != "-") unit.residentPhone else ""
        )
    }
    var notes by remember(unit.id, existingSplit?.notes) {
        mutableStateOf(existingSplit?.notes.orEmpty())
    }

    var useSplitDebt by remember(unit.id, initialHasSplit) { mutableStateOf(initialHasSplit) }
    var initialDebtText by remember(unit.id) { mutableStateOf(unit.currentDebt.toString()) }
    var ownerDebtText by remember(unit.id, existingSplit?.ownerDebt) {
        mutableStateOf((existingSplit?.ownerDebt ?: 0L).toString())
    }
    var tenantDebtText by remember(unit.id, existingSplit?.tenantDebt) {
        mutableStateOf((existingSplit?.tenantDebt ?: 0L).toString())
    }
    var membershipStatus by remember(unit.id) { mutableStateOf(unit.membershipStatus) }
    var confirmResetPassword by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val otherTakenNumbers = remember(existingUnitNumbers, unit.unitNumber) {
        existingUnitNumbers - unit.unitNumber
    }
    val parsedUnitNum = parseFormInt(unitNumberText)
    val isDuplicateUnitNumber = parsedUnitNum != null && parsedUnitNum in otherTakenNumbers
    val parsedArea = parseFormDouble(areaSqmText) ?: 0.0
    val previewCharge = remember(parsedArea, personCount, calculatePreviewCharge) {
        if (calculatePreviewCharge != null && parsedArea > 0.0) {
            calculatePreviewCharge(parsedArea, personCount)
        } else null
    }

    fun submit() {
        val unitNum = parseFormInt(unitNumberText)
        val floorNum = parseFormInt(floorNumberText) ?: unit.floorNumber
        val area = parseFormDouble(areaSqmText)
        val share = parseFormDouble(ownershipShareText) ?: 100.0

        if (unitNum == null || unitNum <= 0) {
            errorMessage = "شماره واحد معتبر وارد کنید."
            activeTab = 0
            return
        }
        if (unitNum in otherTakenNumbers) {
            errorMessage = "واحد شماره ${PersianDateUtil.formatInt(unitNum)} قبلاً ثبت شده است."
            activeTab = 0
            return
        }
        if (area == null || area <= 0.0) {
            errorMessage = "متراژ معتبر وارد کنید."
            activeTab = 0
            return
        }
        if (!isValidIranMobile(ownerPhone)) {
            errorMessage = "شماره موبایل مالک باید ۱۱ رقم و با ۰۹ شروع شود."
            activeTab = 1
            return
        }
        if (occupancyType == UnitOccupancyType.TENANT && !isValidIranMobile(tenantPhone)) {
            errorMessage = "شماره موبایل مستاجر باید ۱۱ رقم و با ۰۹ شروع شود."
            activeTab = 1
            return
        }
        if (!isValidNationalId(ownerNationalId)) {
            errorMessage = "کد ملی مالک باید ۱۰ رقم عددی باشد."
            activeTab = 1
            return
        }
        if (share < 0.0 || share > 100.0) {
            errorMessage = "درصد سهم مالکیت باید بین ۰ تا ۱۰۰ باشد."
            activeTab = 1
            return
        }

        val ownerDebt = (parseFormLong(ownerDebtText) ?: 0L).coerceAtLeast(0L)
        val tenantDebt = (parseFormLong(tenantDebtText) ?: 0L).coerceAtLeast(0L)
        val totalDebt = if (useSplitDebt) ownerDebt + tenantDebt else (parseFormLong(initialDebtText) ?: unit.currentDebt)

        val cleanOwnerName = ownerName.trim()
        val cleanOwnerPhone = normalizeFormDigits(ownerPhone).trim()
        val cleanTenantName = tenantName.trim()
        val cleanTenantPhone = normalizeFormDigits(tenantPhone).trim()

        val primaryName = when (occupancyType) {
            UnitOccupancyType.TENANT -> cleanTenantName.ifEmpty { cleanOwnerName.ifEmpty { "واحد $unitNum (مستاجر)" } }
            UnitOccupancyType.VACANT -> cleanOwnerName.ifEmpty { "واحد $unitNum (تخلیه)" }
            UnitOccupancyType.OWNER_RESIDENT -> cleanOwnerName.ifEmpty { "واحد $unitNum (مالک)" }
        }
        val primaryPhone = when (occupancyType) {
            UnitOccupancyType.TENANT -> cleanTenantPhone.ifEmpty { cleanOwnerPhone.ifEmpty { "-" } }
            else -> cleanOwnerPhone.ifEmpty { "-" }
        }

        val updatedUnit = unit.copy(
            unitNumber = unitNum,
            floorNumber = floorNum,
            residentName = primaryName,
            residentPhone = primaryPhone,
            areaSqm = area,
            personCount = personCount.coerceAtLeast(0),
            currentDebt = totalDebt,
            membershipStatus = membershipStatus
        )
        val updatedSplit = UnitDebtSplit(
            unitId = unit.id,
            ownerDebt = if (useSplitDebt) ownerDebt else (existingSplit?.ownerDebt ?: 0L),
            tenantDebt = if (useSplitDebt) tenantDebt else (existingSplit?.tenantDebt ?: 0L),
            ownerName = cleanOwnerName,
            tenantName = if (occupancyType == UnitOccupancyType.TENANT) cleanTenantName else "",
            ownerPhone = cleanOwnerPhone,
            ownerNationalId = normalizeFormDigits(ownerNationalId).trim(),
            ownershipSharePercent = share,
            tenantPhone = if (occupancyType == UnitOccupancyType.TENANT) cleanTenantPhone else "",
            occupancyType = occupancyType.code,
            parkingCount = parkingCount.coerceIn(0, 20),
            storageUnitNumber = storageUnitNumber.trim(),
            notes = notes.trim(),
            updatedAt = System.currentTimeMillis()
        )

        errorMessage = null
        if (onSaveAdvanced != null) {
            onSaveAdvanced(updatedUnit, updatedSplit)
        } else {
            onSave(updatedUnit)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .heightIn(max = 780.dp)
                .testTag("edit_unit_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ویرایش پرونده واحد ${PersianDateUtil.formatInt(unit.unitNumber)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "به‌روزرسانی مشخصات واحد، مالک، پارکینگ و مالی",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "بستن")
                    }
                }

                TabRow(selectedTabIndex = activeTab, containerColor = MaterialTheme.colorScheme.surface) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("واحد و متراژ", maxLines = 1) },
                        icon = { Icon(Icons.Default.Apartment, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("edit_tab_unit_specs")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("مالک و ساکن", maxLines = 1) },
                        icon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("edit_tab_owner_info")
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        text = { Text("مالی و مدیریت", maxLines = 1) },
                        icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("edit_tab_unit_finance")
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (activeTab) {
                        0 -> AddUnitSpecsSection(
                            unitNumberText = unitNumberText,
                            onUnitNumberChange = { unitNumberText = it; errorMessage = null },
                            isDuplicateUnitNumber = isDuplicateUnitNumber,
                            floorNumberText = floorNumberText,
                            onFloorNumberChange = { floorNumberText = it },
                            areaSqmText = areaSqmText,
                            onAreaSqmChange = { areaSqmText = it; errorMessage = null },
                            personCount = personCount,
                            onPersonCountChange = { personCount = it },
                            parkingCount = parkingCount,
                            onParkingCountChange = { parkingCount = it },
                            storageUnitNumber = storageUnitNumber,
                            onStorageUnitNumberChange = { storageUnitNumber = it },
                            occupancyType = occupancyType,
                            onOccupancyTypeChange = { occupancyType = it; errorMessage = null },
                            previewMonthlyCharge = previewCharge,
                            formatCurrency = formatCurrency
                        )

                        1 -> AddUnitOwnerSection(
                            occupancyType = occupancyType,
                            ownerName = ownerName,
                            onOwnerNameChange = { ownerName = it },
                            ownerPhone = ownerPhone,
                            onOwnerPhoneChange = { ownerPhone = it; errorMessage = null },
                            ownerNationalId = ownerNationalId,
                            onOwnerNationalIdChange = { ownerNationalId = it; errorMessage = null },
                            ownershipShareText = ownershipShareText,
                            onOwnershipShareChange = { ownershipShareText = it; errorMessage = null },
                            tenantName = tenantName,
                            onTenantNameChange = { tenantName = it },
                            tenantPhone = tenantPhone,
                            onTenantPhoneChange = { tenantPhone = it; errorMessage = null },
                            notes = notes,
                            onNotesChange = { notes = it }
                        )

                        else -> {
                            AddUnitFinanceSection(
                                unitNumberText = unitNumberText,
                                floorNumberText = floorNumberText,
                                areaSqmText = areaSqmText,
                                personCount = personCount,
                                parkingCount = parkingCount,
                                storageUnitNumber = storageUnitNumber,
                                occupancyType = occupancyType,
                                ownerName = ownerName,
                                ownerPhone = ownerPhone,
                                ownerNationalId = ownerNationalId,
                                ownershipShareText = ownershipShareText,
                                tenantName = tenantName,
                                useSplitDebt = useSplitDebt,
                                onUseSplitDebtChange = { useSplitDebt = it },
                                initialDebtText = initialDebtText,
                                onInitialDebtChange = { initialDebtText = it },
                                ownerDebtText = ownerDebtText,
                                onOwnerDebtChange = { ownerDebtText = it },
                                tenantDebtText = tenantDebtText,
                                onTenantDebtChange = { tenantDebtText = it },
                                previewMonthlyCharge = previewCharge,
                                formatCurrency = formatCurrency
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("وضعیت عضویت واحد:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                TextButton(
                                    onClick = {
                                        initialDebtText = "0"
                                        ownerDebtText = "0"
                                        tenantDebtText = "0"
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_zero_unit_debt")
                                ) {
                                    Text("تسویه حساب (۰)")
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Active" to "فعال", "Pending" to "در انتظار", "Suspended" to "معلق").forEach { (key, label) ->
                                    FilterChip(
                                        selected = membershipStatus.equals(key, ignoreCase = true),
                                        onClick = { membershipStatus = key },
                                        label = { Text(label) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_unit_status_$key")
                                    )
                                }
                            }

                            HorizontalDivider()

                            if (onResetLocalPassword != null) {
                                if (!confirmResetPassword) {
                                    OutlinedButton(
                                        onClick = { confirmResetPassword = true },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_reset_unit_local_password")
                                    ) {
                                        Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("بازنشانی رمز عبور محلی واحد به ۱۲۳۴")
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = "آیا رمز عبور محلی واحد ${PersianDateUtil.formatInt(unit.unitNumber)} به «۱۲۳۴» بازنشانی شود؟",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = { confirmResetPassword = false },
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) { Text("انصراف") }
                                                Button(
                                                    onClick = {
                                                        confirmResetPassword = false
                                                        onResetLocalPassword(unit)
                                                    },
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_confirm_reset_unit_local_password")
                                                ) { Text("تأیید بازنشانی") }
                                            }
                                        }
                                    }
                                }
                            }

                            if (!confirmDelete) {
                                OutlinedButton(
                                    onClick = { confirmDelete = true },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("edit_unit_delete_button")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("حذف این واحد از ساختمان")
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StatusErrorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = OnStatusErrorContainer, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = "آیا از حذف واحد ${PersianDateUtil.formatInt(unit.unitNumber)} مطمئن هستید؟",
                                                color = OnStatusErrorContainer,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { confirmDelete = false },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) { Text("انصراف") }
                                            Button(
                                                onClick = { onDelete(unit) },
                                                colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("edit_unit_confirm_delete_button")
                                            ) { Text("تأیید حذف") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (errorMessage != null) {
                        FormStatusBanner(
                            message = errorMessage.orEmpty(),
                            isError = true,
                            modifier = Modifier.testTag("edit_unit_error_banner")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("بستن") }
                        Spacer(modifier = Modifier.weight(1f))
                        Button(
                            onClick = { submit() },
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("edit_unit_save_button")
                        ) {
                            Text("ذخیره تغییرات")
                        }
                    }
                }
            }
        }
    }
}
