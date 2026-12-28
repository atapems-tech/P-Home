package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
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
import com.example.util.PersianDateUtil

/**
 * فرم پیشرفته افزودن واحد مسکونی جدید شامل:
 * ۱. مشخصات واحد، طبقه، متراژ (با مقادیر پیش‌فرض سریع)، نفرات، پارکینگ، انباری و برآورد زنده شارژ
 * ۲. مشخصات کامل مالک (نام، موبایل، کد ملی، سهم مالکیت) و مستاجر (در صورت اجاره‌ای بودن)
 * ۳. ثبت مانده حساب یکجا یا تفکیک بدهی مالک و مستاجر، مرور نهایی و امکان «ثبت و افزودن بعدی»
 */
@Composable
fun AddUnitDialog(
    suggestedUnitNumber: Int = 1,
    existingUnitNumbers: Set<Int> = emptySet(),
    calculatePreviewCharge: ((areaSqm: Double, personCount: Int) -> Long)? = null,
    formatCurrency: (Long) -> String = { PersianDateUtil.formatCurrencyToman(it) },
    onDismiss: () -> Unit,
    onConfirmAdvanced: ((AddUnitFormData) -> Unit)? = null,
    onConfirm: (
        unitNumber: Int,
        floorNumber: Int,
        residentName: String,
        residentPhone: String,
        areaSqm: Double,
        personCount: Int,
        initialDebt: Long
    ) -> Unit = { _, _, _, _, _, _, _ -> }
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var unitNumberText by remember { mutableStateOf(suggestedUnitNumber.toString()) }
    var floorNumberText by remember { mutableStateOf(((suggestedUnitNumber + 1) / 2).toString()) }
    var areaSqmText by remember { mutableStateOf("85") }
    var personCount by remember { mutableIntStateOf(3) }
    var parkingCount by remember { mutableIntStateOf(1) }
    var storageUnitNumber by remember { mutableStateOf("") }
    var occupancyType by remember { mutableStateOf(UnitOccupancyType.OWNER_RESIDENT) }

    var ownerName by remember { mutableStateOf("") }
    var ownerPhone by remember { mutableStateOf("") }
    var ownerNationalId by remember { mutableStateOf("") }
    var ownershipShareText by remember { mutableStateOf("100") }
    var tenantName by remember { mutableStateOf("") }
    var tenantPhone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    var useSplitDebt by remember { mutableStateOf(false) }
    var initialDebtText by remember { mutableStateOf("0") }
    var ownerDebtText by remember { mutableStateOf("0") }
    var tenantDebtText by remember { mutableStateOf("0") }

    var locallyAddedNumbers by remember { mutableStateOf(emptySet<Int>()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val allTakenNumbers = remember(existingUnitNumbers, locallyAddedNumbers) {
        existingUnitNumbers + locallyAddedNumbers
    }
    val parsedUnitNumber = parseFormInt(unitNumberText)
    val isDuplicateUnitNumber = parsedUnitNumber != null && parsedUnitNumber in allTakenNumbers
    val parsedArea = parseFormDouble(areaSqmText) ?: 0.0
    val previewCharge = remember(parsedArea, personCount, calculatePreviewCharge) {
        if (calculatePreviewCharge != null && parsedArea > 0.0) {
            calculatePreviewCharge(parsedArea, personCount)
        } else null
    }

    val scrollState = rememberScrollState()

    fun resetForNextUnit(justAddedNumber: Int) {
        locallyAddedNumbers = locallyAddedNumbers + justAddedNumber
        var nextCandidate = maxOf(justAddedNumber + 1, suggestedUnitNumber + 1)
        val taken = allTakenNumbers + justAddedNumber
        while (nextCandidate in taken) {
            nextCandidate++
        }
        unitNumberText = nextCandidate.toString()
        floorNumberText = ((nextCandidate + 1) / 2).toString()
        ownerName = ""
        ownerPhone = ""
        ownerNationalId = ""
        ownershipShareText = "100"
        tenantName = ""
        tenantPhone = ""
        storageUnitNumber = ""
        notes = ""
        initialDebtText = "0"
        ownerDebtText = "0"
        tenantDebtText = "0"
        errorMessage = null
        statusMessage = "واحد شماره ${PersianDateUtil.formatInt(justAddedNumber)} ثبت شد — آماده ثبت واحد بعدی."
        activeTab = 0
    }

    fun submit(saveAndAddAnother: Boolean) {
        val unitNum = parseFormInt(unitNumberText)
        val floorNum = parseFormInt(floorNumberText) ?: 1
        val area = parseFormDouble(areaSqmText)
        val share = parseFormDouble(ownershipShareText) ?: 100.0

        if (unitNum == null || unitNum <= 0) {
            errorMessage = "لطفاً شماره واحد معتبر وارد کنید."
            activeTab = 0
            return
        }
        if (unitNum in allTakenNumbers) {
            errorMessage = "واحد شماره ${PersianDateUtil.formatInt(unitNum)} قبلاً ثبت شده است."
            activeTab = 0
            return
        }
        if (area == null || area <= 0.0) {
            errorMessage = "لطفاً متراژ معتبر (بزرگ‌تر از صفر) وارد کنید."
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
        val totalDebt = if (useSplitDebt) ownerDebt + tenantDebt else (parseFormLong(initialDebtText) ?: 0L)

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

        val payload = AddUnitFormData(
            unitNumber = unitNum,
            floorNumber = floorNum,
            areaSqm = area,
            personCount = personCount.coerceAtLeast(0),
            parkingCount = parkingCount.coerceIn(0, 20),
            storageUnitNumber = storageUnitNumber.trim(),
            occupancyType = occupancyType,
            ownerName = cleanOwnerName,
            ownerPhone = cleanOwnerPhone,
            ownerNationalId = normalizeFormDigits(ownerNationalId).trim(),
            ownershipSharePercent = share,
            tenantName = cleanTenantName,
            tenantPhone = cleanTenantPhone,
            notes = notes.trim(),
            primaryResidentName = primaryName,
            primaryResidentPhone = primaryPhone,
            initialDebt = totalDebt,
            useSplitDebt = useSplitDebt,
            ownerInitialDebt = ownerDebt,
            tenantInitialDebt = tenantDebt,
            saveAndAddAnother = saveAndAddAnother
        )

        errorMessage = null
        if (onConfirmAdvanced != null) {
            onConfirmAdvanced(payload)
        } else {
            onConfirm(
                payload.unitNumber,
                payload.floorNumber,
                payload.primaryResidentName,
                payload.primaryResidentPhone,
                payload.areaSqm,
                payload.personCount,
                payload.initialDebt
            )
        }

        if (saveAndAddAnother) {
            resetForNextUnit(unitNum)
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
                .heightIn(max = 760.dp)
                .testTag("add_unit_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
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
                            imageVector = Icons.Default.AddHome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "افزودن پیشرفته واحد مسکونی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ثبت مشخصات واحد، متراژ، مالک و مانده حساب",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_cancel_add_unit")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "انصراف و بستن فرم"
                        )
                    }
                }

                // 3-Step Tabs
                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("واحد و متراژ", maxLines = 1) },
                        icon = { Icon(Icons.Default.Apartment, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("tab_unit_specs")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("مالک و ساکن", maxLines = 1) },
                        icon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("tab_owner_info")
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        text = { Text("مالی و ثبت", maxLines = 1) },
                        icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("tab_unit_finance")
                    )
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (statusMessage != null && errorMessage == null) {
                        FormStatusBanner(
                            message = statusMessage.orEmpty(),
                            isError = false,
                            modifier = Modifier.testTag("add_unit_success_banner")
                        )
                    }

                    when (activeTab) {
                        0 -> AddUnitSpecsSection(
                            unitNumberText = unitNumberText,
                            onUnitNumberChange = {
                                unitNumberText = it
                                errorMessage = null
                                statusMessage = null
                            },
                            isDuplicateUnitNumber = isDuplicateUnitNumber,
                            floorNumberText = floorNumberText,
                            onFloorNumberChange = { floorNumberText = it },
                            areaSqmText = areaSqmText,
                            onAreaSqmChange = {
                                areaSqmText = it
                                errorMessage = null
                            },
                            personCount = personCount,
                            onPersonCountChange = { personCount = it },
                            parkingCount = parkingCount,
                            onParkingCountChange = { parkingCount = it },
                            storageUnitNumber = storageUnitNumber,
                            onStorageUnitNumberChange = { storageUnitNumber = it },
                            occupancyType = occupancyType,
                            onOccupancyTypeChange = {
                                occupancyType = it
                                errorMessage = null
                            },
                            previewMonthlyCharge = previewCharge,
                            formatCurrency = formatCurrency
                        )

                        1 -> AddUnitOwnerSection(
                            occupancyType = occupancyType,
                            ownerName = ownerName,
                            onOwnerNameChange = { ownerName = it },
                            ownerPhone = ownerPhone,
                            onOwnerPhoneChange = {
                                ownerPhone = it
                                errorMessage = null
                            },
                            ownerNationalId = ownerNationalId,
                            onOwnerNationalIdChange = {
                                ownerNationalId = it
                                errorMessage = null
                            },
                            ownershipShareText = ownershipShareText,
                            onOwnershipShareChange = {
                                ownershipShareText = it
                                errorMessage = null
                            },
                            tenantName = tenantName,
                            onTenantNameChange = { tenantName = it },
                            tenantPhone = tenantPhone,
                            onTenantPhoneChange = {
                                tenantPhone = it
                                errorMessage = null
                            },
                            notes = notes,
                            onNotesChange = { notes = it }
                        )

                        else -> AddUnitFinanceSection(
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
                    }
                }

                HorizontalDivider()

                // Sticky Footer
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
                            modifier = Modifier.testTag("add_unit_error_banner")
                        )
                    }

                    if (activeTab == 2) {
                        OutlinedButton(
                            onClick = { submit(saveAndAddAnother = true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_submit_and_add_another")
                        ) {
                            Text("ثبت و افزودن واحد بعدی")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeTab > 0) {
                            OutlinedButton(
                                onClick = { activeTab -= 1 },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_prev_step")
                            ) {
                                Text("مرحله قبل", maxLines = 1)
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { activeTab = 1 },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_next_step")
                            ) {
                                Text("مرحله بعد", maxLines = 1)
                            }
                        }

                        if (activeTab == 1) {
                            FilledTonalButton(
                                onClick = { activeTab = 2 },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_next_step")
                            ) {
                                Text("مرحله بعد", maxLines = 1)
                            }
                        }

                        Button(
                            onClick = { submit(saveAndAddAnother = false) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(if (activeTab == 1) 1f else 1.25f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_submit_add_unit")
                        ) {
                            Text("ثبت واحد", maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(0.dp))
                }
            }
        }
    }
}
