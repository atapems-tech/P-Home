package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.UnitEntity
import com.example.data.repository.UnitDebtSplit
import com.example.ui.components.LocalFloatingChromeInsets
import com.example.ui.components.normalizeFormDigits
import com.example.ui.theme.OnStatusErrorContainer
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.util.PersianDateUtil

@Composable
fun ManagerUnitsScreen(
    units: List<UnitEntity>,
    pendingUnits: List<UnitEntity>,
    onApproveMembership: (unitId: String, unitNumber: Int, residentName: String) -> Unit,
    onRejectMembership: (unitId: String, unitNumber: Int, residentName: String) -> Unit,
    onSelectUnitAsResident: (unitId: String) -> Unit,
    formatCurrency: (Long) -> String,
    formatMonthlyCharge: (UnitEntity) -> String,
    onAddUnitClick: () -> Unit = {},
    onEditUnit: (UnitEntity) -> Unit = {},
    onIssueCycleCharges: () -> Unit = {},
    allowUserSwitching: Boolean = BuildConfig.DEBUG,
    onOpenUnitStatement: ((UnitEntity) -> Unit)? = null,
    onOpenHandoverChecklist: ((UnitEntity) -> Unit)? = null,
    debtSplits: Map<String, UnitDebtSplit> = emptyMap(),
    onBulkAddUnitsClick: (() -> Unit)? = null,
    onExportUnitsCsv: (() -> Unit)? = null,
    onShareDebtorsSummary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var selectedFloor by remember { mutableStateOf<Int?>(null) }
    val totalDebtorsCount = remember(units) { units.count { it.currentDebt > 0L } }

    val availableFloors = remember(units) {
        units.map { it.floorNumber }.distinct().sorted()
    }

    val filteredUnits = remember(units, debtSplits, searchQuery, selectedFilter, selectedFloor) {
        units.filter { unit ->
            val split = debtSplits[unit.id]
            val q = searchQuery.trim()
            val qAscii = normalizeFormDigits(q)
            val matchesQuery = q.isEmpty() ||
                unit.unitNumber.toString().contains(qAscii) ||
                unit.residentName.contains(q, ignoreCase = true) ||
                normalizeFormDigits(unit.residentPhone).contains(qAscii, ignoreCase = true) ||
                (split?.ownerName?.contains(q, ignoreCase = true) == true) ||
                (split?.ownerPhone?.let { normalizeFormDigits(it).contains(qAscii) } == true) ||
                (split?.tenantName?.contains(q, ignoreCase = true) == true) ||
                (split?.storageUnitNumber?.contains(q, ignoreCase = true) == true)
            val statusUpper = unit.membershipStatus.uppercase()
            val occ = split?.occupancyType ?: UnitDebtSplit.OCCUPANCY_OWNER_RESIDENT
            val matchesFilter = when (selectedFilter) {
                "ACTIVE" -> statusUpper == "ACTIVE" || statusUpper == "APPROVED"
                "DEBT" -> unit.currentDebt > 0L
                "SETTLED" -> unit.currentDebt <= 0L
                "OWNER_RESIDENT" -> occ == UnitDebtSplit.OCCUPANCY_OWNER_RESIDENT
                "TENANT" -> occ == UnitDebtSplit.OCCUPANCY_TENANT
                "VACANT" -> occ == UnitDebtSplit.OCCUPANCY_VACANT
                "PENDING" -> statusUpper == "PENDING"
                "SUSPENDED" -> statusUpper == "SUSPENDED" || statusUpper == "REJECTED"
                else -> true
            }
            val matchesFloor = selectedFloor == null || unit.floorNumber == selectedFloor
            matchesQuery && matchesFilter && matchesFloor
        }
    }

    var selectedUnitId by remember(filteredUnits) { mutableStateOf(filteredUnits.firstOrNull()?.id) }
    val selectedUnit = filteredUnits.find { it.id == selectedUnitId } ?: filteredUnits.firstOrNull()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                UnitsListPane(
                    units = filteredUnits,
                    totalUnitsCount = units.size,
                    debtSplits = debtSplits,
                    pendingUnits = pendingUnits,
                    availableFloors = availableFloors,
                    selectedFloor = selectedFloor,
                    onFloorChange = { selectedFloor = it },
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    selectedFilter = selectedFilter,
                    onFilterChange = { selectedFilter = it },
                    selectedUnitId = selectedUnit?.id,
                    onSelectUnit = { selectedUnitId = it.id },
                    onApproveMembership = onApproveMembership,
                    onRejectMembership = onRejectMembership,
                    onSelectUnitAsResident = onSelectUnitAsResident,
                    onEditUnit = onEditUnit,
                    onIssueCycleCharges = onIssueCycleCharges,
                    formatCurrency = formatCurrency,
                    formatMonthlyCharge = formatMonthlyCharge,
                    onAddUnitClick = onAddUnitClick,
                    onBulkAddUnitsClick = onBulkAddUnitsClick,
                    onExportUnitsCsv = onExportUnitsCsv,
                    totalDebtorsCount = totalDebtorsCount,
                    onShareDebtorsSummary = onShareDebtorsSummary,
                    allowUserSwitching = allowUserSwitching,
                    onOpenUnitStatement = onOpenUnitStatement,
                    onOpenHandoverChecklist = onOpenHandoverChecklist,
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                )
                UnitDetailPane(
                    unit = selectedUnit,
                    debtSplit = selectedUnit?.let { debtSplits[it.id] },
                    formatCurrency = formatCurrency,
                    formatMonthlyCharge = formatMonthlyCharge,
                    onEditUnit = { selectedUnit?.let(onEditUnit) },
                    onViewAsResident = { selectedUnit?.let { onSelectUnitAsResident(it.id) } },
                    onOpenStatement = if (selectedUnit != null && onOpenUnitStatement != null) { { onOpenUnitStatement(selectedUnit) } } else null,
                    onOpenHandover = if (selectedUnit != null && onOpenHandoverChecklist != null) { { onOpenHandoverChecklist(selectedUnit) } } else null,
                    allowUserSwitching = allowUserSwitching,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 12.dp)
                )
            }
        } else {
            UnitsListPane(
                units = filteredUnits,
                totalUnitsCount = units.size,
                debtSplits = debtSplits,
                pendingUnits = pendingUnits,
                availableFloors = availableFloors,
                selectedFloor = selectedFloor,
                onFloorChange = { selectedFloor = it },
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                selectedFilter = selectedFilter,
                onFilterChange = { selectedFilter = it },
                selectedUnitId = null,
                onSelectUnit = onEditUnit,
                onApproveMembership = onApproveMembership,
                onRejectMembership = onRejectMembership,
                onSelectUnitAsResident = onSelectUnitAsResident,
                onEditUnit = onEditUnit,
                onIssueCycleCharges = onIssueCycleCharges,
                formatCurrency = formatCurrency,
                formatMonthlyCharge = formatMonthlyCharge,
                onAddUnitClick = onAddUnitClick,
                onBulkAddUnitsClick = onBulkAddUnitsClick,
                onExportUnitsCsv = onExportUnitsCsv,
                totalDebtorsCount = totalDebtorsCount,
                onShareDebtorsSummary = onShareDebtorsSummary,
                allowUserSwitching = allowUserSwitching,
                onOpenUnitStatement = onOpenUnitStatement,
                onOpenHandoverChecklist = onOpenHandoverChecklist,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun UnitsListPane(
    units: List<UnitEntity>,
    totalUnitsCount: Int,
    debtSplits: Map<String, UnitDebtSplit>,
    pendingUnits: List<UnitEntity>,
    availableFloors: List<Int>,
    selectedFloor: Int?,
    onFloorChange: (Int?) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedFilter: String,
    onFilterChange: (String) -> Unit,
    selectedUnitId: String?,
    onSelectUnit: (UnitEntity) -> Unit,
    onApproveMembership: (unitId: String, unitNumber: Int, residentName: String) -> Unit,
    onRejectMembership: (unitId: String, unitNumber: Int, residentName: String) -> Unit,
    onSelectUnitAsResident: (unitId: String) -> Unit,
    onEditUnit: (UnitEntity) -> Unit,
    onIssueCycleCharges: () -> Unit,
    formatCurrency: (Long) -> String,
    formatMonthlyCharge: (UnitEntity) -> String,
    onAddUnitClick: () -> Unit,
    onBulkAddUnitsClick: (() -> Unit)?,
    onExportUnitsCsv: (() -> Unit)?,
    totalDebtorsCount: Int = 0,
    onShareDebtorsSummary: (() -> Unit)? = null,
    allowUserSwitching: Boolean = BuildConfig.DEBUG,
    onOpenUnitStatement: ((UnitEntity) -> Unit)? = null,
    onOpenHandoverChecklist: ((UnitEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(80.dp)
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (pendingUnits.isNotEmpty()) {
            item {
                Text(
                    text = "درخواست‌های عضویت با کد QR (در انتظار تأیید مدیر)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = StatusWarning
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pendingUnits.forEach { unit ->
                        com.example.ui.components.LiquidGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            tier = com.example.ui.components.GlassTier.CARD,
                            accentTint = StatusWarning,
                            elevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "واحد ${PersianDateUtil.formatInt(unit.unitNumber)}: ${unit.residentName}",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "تلفن: ${PersianDateUtil.toPersianDigits(unit.residentPhone)} • طبقه ${PersianDateUtil.formatInt(unit.floorNumber)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(onClick = { onApproveMembership(unit.id, unit.unitNumber, unit.residentName) }, modifier = Modifier.size(48.dp)) {
                                        Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(StatusSuccessContainer), contentAlignment = Alignment.Center) {
                                            Icon(imageVector = Icons.Default.Check, contentDescription = "تأیید", tint = OnStatusSuccessContainer, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = { onRejectMembership(unit.id, unit.unitNumber, unit.residentName) }, modifier = Modifier.size(48.dp)) {
                                        Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(StatusErrorContainer), contentAlignment = Alignment.Center) {
                                            Icon(imageVector = Icons.Default.Close, contentDescription = "رد", tint = OnStatusErrorContainer, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "واحدهای ساختمان (${PersianDateUtil.formatInt(totalUnitsCount)} واحد)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "نمایش ${PersianDateUtil.formatInt(units.size)} واحد • همگام با فضای ابری",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = onAddUnitClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_add_unit_dialog")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("افزودن واحد", fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onIssueCycleCharges,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_units_issue_cycle_charges")
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("صدور شارژ ماهانه", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (onBulkAddUnitsClick != null) {
                        OutlinedButton(
                            onClick = onBulkAddUnitsClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_bulk_add_units")
                        ) {
                            Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ساخت گروهی برج", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (onShareDebtorsSummary != null && totalDebtorsCount > 0) {
                        OutlinedButton(
                            onClick = onShareDebtorsSummary,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_share_debtors_summary")
                        ) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "یادآور بدهکاران (${PersianDateUtil.formatInt(totalDebtorsCount)})",
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onExportUnitsCsv != null) {
                        OutlinedButton(
                            onClick = onExportUnitsCsv,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_export_units_csv")
                        ) {
                            Icon(imageVector = Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("خروجی اکسل", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("جستجو با شماره واحد، نام ساکن، مالک، تلفن یا انباری") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchQueryChange("") }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Clear, contentDescription = "پاک کردن جستجو")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("units_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "ALL" to "همه",
                        "DEBT" to "بدهکار",
                        "SETTLED" to "تسویه",
                        "OWNER_RESIDENT" to "مالک ساکن",
                        "TENANT" to "مستاجر",
                        "VACANT" to "تخلیه",
                        "ACTIVE" to "فعال",
                        "PENDING" to "در انتظار",
                        "SUSPENDED" to "معلق"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { onFilterChange(key) },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("filter_units_$key")
                        )
                    }
                }

                if (availableFloors.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "طبقه:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilterChip(
                            selected = selectedFloor == null,
                            onClick = { onFloorChange(null) },
                            label = { Text("همه طبقات") },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("filter_floor_all")
                        )
                        availableFloors.forEach { floor ->
                            FilterChip(
                                selected = selectedFloor == floor,
                                onClick = { onFloorChange(if (selectedFloor == floor) null else floor) },
                                label = { Text("طبقه ${PersianDateUtil.formatInt(floor)}") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("filter_floor_$floor")
                            )
                        }
                    }
                }
            }
        }

        if (units.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (totalUnitsCount > 0) "واحدی با این فیلتر یافت نشد." else stringResource(R.string.empty_units_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(units, key = { it.id }) { unit ->
                UnitItemCard(
                    unit = unit,
                    debtSplit = debtSplits[unit.id],
                    isSelected = unit.id == selectedUnitId,
                    formatCurrency = formatCurrency,
                    formatMonthlyCharge = formatMonthlyCharge,
                    onClick = { onSelectUnit(unit) },
                    onEditUnit = { onEditUnit(unit) },
                    onViewAsResident = { onSelectUnitAsResident(unit.id) },
                    onOpenStatement = onOpenUnitStatement?.let { cb -> { cb(unit) } },
                    onOpenHandover = onOpenHandoverChecklist?.let { cb -> { cb(unit) } },
                    allowUserSwitching = allowUserSwitching
                )
            }
        }
    }
}
