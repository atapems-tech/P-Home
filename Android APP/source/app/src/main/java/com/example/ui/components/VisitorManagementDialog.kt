package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarningContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VisitorManagementDialog(
    visitorLogs: List<VisitorLogEntity>,
    cachedResidents: List<ResidentInfoEntity>,
    units: List<UnitEntity>,
    onDismiss: () -> Unit,
    onLogVisitorEntry: (unitNumber: Int, visitorName: String, phone: String, plate: String, purpose: String, hostName: String, notes: String) -> Unit,
    onRecordVisitorExit: (logId: String) -> Unit,
    onSaveResidentInfo: (unitNumber: Int, fullName: String, phone: String, nationalId: String, emergencyContact: String, plate: String, residencyType: String, occupants: Int) -> Unit,
    onGenerateVisitorQrClick: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showNewVisitorDialog by remember { mutableStateOf(false) }
    var showEditResidentDialog by remember { mutableStateOf<ResidentInfoEntity?>(null) }
    var residentSearchQuery by remember { mutableStateOf("") }
    var visitorFilterOnlyInside by remember { mutableStateOf(false) }

    val insideVisitorsCount = remember(visitorLogs) {
        visitorLogs.count { it.status.equals("INSIDE", ignoreCase = true) }
    }
    val filteredVisitorLogs = remember(visitorLogs, visitorFilterOnlyInside) {
        if (visitorFilterOnlyInside) visitorLogs.filter { it.status.equals("INSIDE", ignoreCase = true) } else visitorLogs
    }
    val filteredResidents = remember(cachedResidents, residentSearchQuery) {
        if (residentSearchQuery.isBlank()) cachedResidents else {
            val q = residentSearchQuery.trim().lowercase()
            cachedResidents.filter {
                it.fullName.lowercase().contains(q) ||
                    it.unitNumber.toString().contains(q) ||
                    it.phoneNumber.contains(q) ||
                    it.vehiclePlate.contains(q)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth(0.96f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(26.dp))
                    Column {
                        Text(text = "تردد مراجعین و کش محلی ساکنان", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(text = "پایگاه داده پایدار Room (عملکرد کامل در قطعی شبکه)", style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "بستن")
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().height(520.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, BrandPrimary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "داده‌ها در حافظه دستگاه ذخیره می‌شوند و حتی در صورت قطعی اینترنت کاملاً در دسترس هستند.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                TabRow(selectedTabIndex = selectedTab, modifier = Modifier.clip(RoundedCornerShape(12.dp))) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("ثبت تردد مراجعین")
                                if (insideVisitorsCount > 0) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Surface(shape = CircleShape, color = StatusSuccessContainer, modifier = Modifier.size(18.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "$insideVisitorsCount",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnStatusSuccessContainer,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.testTag("tab_visitor_logs")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("دفترچه آفلاین ساکنان") },
                        modifier = Modifier.testTag("tab_cached_residents")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (selectedTab == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showNewVisitorDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("btn_add_new_visitor")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("ثبت ورود")
                            }
                            OutlinedButton(
                                onClick = onGenerateVisitorQrClick,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("btn_generate_visitor_qr_from_mgmt")
                            ) {
                                Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("صدور QR")
                            }
                        }

                        FilterChip(
                            selected = visitorFilterOnlyInside,
                            onClick = { visitorFilterOnlyInside = !visitorFilterOnlyInside },
                            label = { Text("فقط حاضرین ($insideVisitorsCount)", fontSize = 11.sp) },
                            leadingIcon = {
                                if (visitorFilterOnlyInside) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (filteredVisitorLogs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text(text = "هیچ تردد ثبت‌شده‌ای یافت نشد.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filteredVisitorLogs, key = { it.id }) { log ->
                                VisitorLogItemCard(log = log, onRecordExit = { onRecordVisitorExit(log.id) })
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = residentSearchQuery,
                        onValueChange = { residentSearchQuery = it },
                        placeholder = { Text("جستجو: نام، واحد، تلفن، پلاک خودرو...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (residentSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { residentSearchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "پاک کردن")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("search_cached_residents_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "نمایش ${filteredResidents.size} ساکن ثبت‌شده در کش محلی دیتابیس",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredResidents, key = { it.id }) { resident ->
                            CachedResidentItemCard(resident = resident, onEdit = { showEditResidentDialog = resident })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("بستن") }
        }
    )

    if (showNewVisitorDialog) {
        AddNewVisitorDialog(
            units = units,
            onDismiss = { showNewVisitorDialog = false },
            onConfirm = { unitNum, name, phone, plate, purpose, host, notes ->
                onLogVisitorEntry(unitNum, name, phone, plate, purpose, host, notes)
                showNewVisitorDialog = false
            }
        )
    }

    showEditResidentDialog?.let { resident ->
        EditCachedResidentDialog(
            resident = resident,
            onDismiss = { showEditResidentDialog = null },
            onConfirm = { unitNum, fullName, phone, nationalId, emergency, plate, residencyType, occupants ->
                onSaveResidentInfo(unitNum, fullName, phone, nationalId, emergency, plate, residencyType, occupants)
                showEditResidentDialog = null
            }
        )
    }
}

@Composable
private fun VisitorLogItemCard(
    log: VisitorLogEntity,
    onRecordExit: () -> Unit
) {
    val isInside = log.status.equals("INSIDE", ignoreCase = true)
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val entryTimeFormatted = remember(log.entryTimestamp) { timeFormatter.format(Date(log.entryTimestamp)) }
    val exitTimeFormatted = remember(log.exitTimestamp) { log.exitTimestamp?.let { timeFormatter.format(Date(it)) } ?: "حاضر در ساختمان" }

    ElevatedCard(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isInside) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth().testTag("visitor_log_item_${log.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = if (isInside) StatusSuccessContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (log.visitPurpose.uppercase()) {
                                    "DELIVERY" -> Icons.Default.LocalShipping
                                    "SERVICE" -> Icons.Default.Apartment
                                    else -> Icons.Default.Person
                                },
                                contentDescription = null,
                                tint = if (isInside) OnStatusSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(text = log.visitorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "مقصد: واحد ${log.unitNumber} (${log.hostResidentName})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val statusBg = when (log.status.uppercase()) {
                    "INSIDE" -> StatusSuccessContainer
                    "EXPECTED" -> StatusWarningContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val statusFg = when (log.status.uppercase()) {
                    "INSIDE" -> OnStatusSuccessContainer
                    "EXPECTED" -> OnStatusWarningContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                    Text(
                        text = log.getStatusPersian(),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "هدف: ${log.getPurposePersian()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(text = "ورود: $entryTimeFormatted", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (log.exitTimestamp != null) {
                        Text(text = "خروج: $exitTimeFormatted", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (log.visitorPassCode.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                text = "کد: ${log.visitorPassCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (log.vehiclePlate.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(
                                text = log.vehiclePlate,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            if (isInside) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(
                        onClick = onRecordExit,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_record_exit_${log.id}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ثبت خروج مراجع")
                    }
                }
            }
        }
    }
}
