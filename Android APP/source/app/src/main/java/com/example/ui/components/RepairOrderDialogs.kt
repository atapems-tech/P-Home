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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.NotificationsActive
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.TechnicianEntity
import com.example.ui.theme.OnStatusSuccessContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.util.PersianDateUtil

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ManagerRepairOrderDialog(
    order: RepairOrderEntity,
    availableTechnicians: List<TechnicianEntity> = emptyList(),
    formatCurrency: (Long) -> String,
    onDismiss: () -> Unit,
    onSubmitQuote: (estimatedCost: Long, vendorCompany: String, managerNote: String) -> Unit,
    onApproveDirect: () -> Unit,
    onBroadcastToSpecialists: () -> Unit = {},
    onDispatchTechnician: (technicianName: String, technicianPhone: String, vendorCompany: String, scheduledDate: String, managerNote: String, technicianId: String) -> Unit,
    onUpdateProgress: (status: String, finalCost: Long, partsSummary: String, managerNote: String) -> Unit,
    onSettleExpense: () -> Unit
) {
    val defaultTab = when (order.status.uppercase()) {
        RepairOrderStatus.REQUESTED, RepairOrderStatus.QUOTED -> 0
        RepairOrderStatus.APPROVED -> 1
        else -> 2
    }
    var activeTab by remember(order.id) { mutableIntStateOf(defaultTab) }
    var vendorCompany by remember(order.id) { mutableStateOf(order.vendorCompany) }
    var estimatedCostText by remember(order.id) { mutableStateOf(if (order.estimatedCost > 0) order.estimatedCost.toString() else "") }
    var technicianId by remember(order.id) { mutableStateOf(order.technicianId) }
    var technicianName by remember(order.id) { mutableStateOf(order.technicianName) }
    var technicianPhone by remember(order.id) { mutableStateOf(order.technicianPhone) }
    var scheduledDate by remember(order.id) { mutableStateOf(order.scheduledDate.ifBlank { "فردا ${order.preferredTimeSlot}" }) }
    var selectedStatus by remember(order.id) {
        mutableStateOf(
            if (order.status in listOf(RepairOrderStatus.IN_PROGRESS, RepairOrderStatus.COMPLETED, RepairOrderStatus.CANCELLED)) {
                order.status
            } else {
                RepairOrderStatus.COMPLETED
            }
        )
    }
    var finalCostText by remember(order.id) {
        val initial = if (order.finalCost > 0) order.finalCost else order.estimatedCost
        mutableStateOf(if (initial > 0) initial.toString() else "")
    }
    var partsSummary by remember(order.id) { mutableStateOf(order.partsSummary) }
    var managerNote by remember(order.id) { mutableStateOf(order.managerNote) }

    val estimatedVal = estimatedCostText.toLongOrNull() ?: 0L
    val finalVal = finalCostText.toLongOrNull() ?: 0L
    val isSettled = order.isPaidFromFund || order.status == RepairOrderStatus.PAID

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${order.orderCode} • ${order.title}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "واحد ${order.unitNumber} (${order.requestedByName}) • ${RepairOrderScope.persianLabel(order.scope)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                RepairOrderStatusBadge(order.status)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RepairOrderStepper(order.status)

                if (order.description.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = order.description,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                run {
                    val governance = LocalDataGovernanceContext.current
                    val msgCount = governance.orderMessageCounts[order.id] ?: 0
                    val unreadCount = governance.unreadCountForOrder(order.id)
                    OutlinedButton(
                        onClick = { governance.onOpenOrderChat(order) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("manager_open_order_chat_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (msgCount > 0) {
                                    "گفتگوی داخل سفارش (${PersianDateUtil.formatInt(msgCount)} پیام)"
                                } else {
                                    "گفتگوی داخل سفارش (نظارت مدیر)"
                                },
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            UnreadChatBadge(
                                count = unreadCount,
                                modifier = Modifier.testTag("manager_order_unread_badge")
                            )
                        }
                    }
                }

                PrimaryTabRow(selectedTabIndex = activeTab) {
                    Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("برآورد و تأیید") })
                    Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("اعزام تکنسین") })
                    Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("اجرا و تسویه") })
                }

                when (activeTab) {
                    0 -> {
                        OutlinedTextField(
                            value = vendorCompany,
                            onValueChange = { vendorCompany = it },
                            label = { Text("شرکت یا پیمانکار مجری") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        MoneyAmountTextField(
                            value = estimatedCostText,
                            onValueChange = { estimatedCostText = it },
                            label = { Text("مبلغ برآوردی (تومان)") },
                            modifier = Modifier.testTag("repair_estimated_cost_input")
                        )
                        OutlinedTextField(
                            value = managerNote,
                            onValueChange = { managerNote = it },
                            label = { Text("یادداشت فنی و توضیحات پیش‌فاکتور") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onSubmitQuote(estimatedVal, vendorCompany, managerNote) },
                                enabled = estimatedVal > 0L && !isSettled,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("submit_repair_quote_button")
                            ) {
                                Text("ارسال پیش‌فاکتور")
                            }
                            OutlinedButton(
                                onClick = onApproveDirect,
                                enabled = !isSettled && order.status in listOf(RepairOrderStatus.REQUESTED, RepairOrderStatus.QUOTED),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("تأیید مستقیم")
                            }
                        }
                    }

                    1 -> {
                        var techSearchQuery by remember(order.id) { mutableStateOf("") }
                        val matchingTechs = remember(availableTechnicians, order.serviceCategory) {
                            availableTechnicians
                                .filter { it.matchesCategory(order.serviceCategory) }
                                .sortedWith(
                                    compareByDescending<TechnicianEntity> { it.isOnline }
                                        .thenByDescending { it.isVerified }
                                        .thenByDescending { it.ratingAverage }
                                        .thenByDescending { it.completedJobsCount }
                                )
                        }
                        val suggestedTechs = remember(matchingTechs, techSearchQuery) {
                            val q = techSearchQuery.trim()
                            if (q.isBlank()) {
                                matchingTechs.take(6)
                            } else {
                                val digits = PersianDateUtil.toLatinDigits(q).filter { it.isDigit() }
                                matchingTechs.filter { tech ->
                                    val phone = PersianDateUtil.toLatinDigits(tech.phoneNumber).filter { it.isDigit() }
                                    tech.fullName.contains(q, ignoreCase = true) ||
                                        tech.companyName.contains(q, ignoreCase = true) ||
                                        (digits.isNotEmpty() && phone.contains(digits))
                                }.take(10)
                            }
                        }
                        if (matchingTechs.isNotEmpty()) {
                            Text(
                                text = if (techSearchQuery.isBlank() && matchingTechs.size > 6) {
                                    "۶ پیشنهاد برتر حیطه ${RepairServiceCategory.persianLabel(order.serviceCategory)} (از ${PersianDateUtil.formatInt(matchingTechs.size)} نفر):"
                                } else {
                                    "متخصصین ثبت‌شده حیطه ${RepairServiceCategory.persianLabel(order.serviceCategory)} (${PersianDateUtil.formatInt(matchingTechs.size)} نفر):"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (matchingTechs.size > 6) {
                                OutlinedTextField(
                                    value = techSearchQuery,
                                    onValueChange = { techSearchQuery = it },
                                    placeholder = { Text("جستجوی سریع نام، شرکت یا تلفن متخصص...") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("repair_tech_search_input")
                                )
                            }
                            if (suggestedTechs.isEmpty()) {
                                Text(
                                    text = "متخصصی با این عبارت پیدا نشد.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    suggestedTechs.forEach { tech ->
                                        FilterChip(
                                            selected = (technicianId.isNotBlank() && technicianId == tech.id) || technicianName == tech.fullName,
                                            onClick = {
                                                technicianId = tech.id
                                                technicianName = tech.fullName
                                                technicianPhone = tech.phoneNumber
                                                if (tech.companyName.isNotBlank()) vendorCompany = tech.companyName
                                            },
                                            label = {
                                                Text("${tech.fullName} (${if (tech.isOnline) "آنلاین" else "آفلاین"})")
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = onBroadcastToSpecialists,
                            enabled = !isSettled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("broadcast_specialists_button")
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ارسال اعلان فوری (اسنپ‌مانند) به متخصصین حیطه")
                        }
                        OutlinedTextField(
                            value = technicianName,
                            onValueChange = {
                                technicianName = it
                                technicianId = ""
                            },
                            label = { Text("نام تکنسین / استادکار *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("repair_tech_name_input")
                        )
                        OutlinedTextField(
                            value = technicianPhone,
                            onValueChange = {
                                technicianPhone = it
                                technicianId = ""
                            },
                            label = { Text("شماره تماس تکنسین") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = vendorCompany,
                            onValueChange = { vendorCompany = it },
                            label = { Text("نام شرکت خدماتی") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val dispatchDatePart = remember(scheduledDate) {
                            PersianDateUtil.parseJalaliDate(scheduledDate)?.let {
                                PersianDateUtil.formatJalaliDate(it)
                            } ?: PersianDateUtil.formatJalaliDate(
                                PersianDateUtil.addDaysToJalali(PersianDateUtil.currentJalaliDate(), 1)
                            )
                        }
                        val slotOptions = remember { listOf("صبح (۸ تا ۱۲)", "ظهر (۱۲ تا ۱۶)", "عصر (۱۶ تا ۲۰)", "شب (۲۰ تا ۲۲)") }
                        val activeSlotPart = remember(scheduledDate, order.preferredTimeSlot) {
                            slotOptions.firstOrNull { scheduledDate.contains(it.substringBefore(" ")) }
                                ?: order.preferredTimeSlot.ifBlank { slotOptions.first() }
                        }
                        PersianDatePickerField(
                            label = "تاریخ حضور و اعزام",
                            value = dispatchDatePart,
                            onDateSelected = { picked -> scheduledDate = "$picked $activeSlotPart" },
                            presets = ShamsiDatePresets.future,
                            modifier = Modifier.testTag("repair_scheduled_date_input")
                        )
                        androidx.compose.foundation.lazy.LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(slotOptions.size) { idx ->
                                val slot = slotOptions[idx]
                                FilterChip(
                                    selected = activeSlotPart == slot,
                                    onClick = { scheduledDate = "$dispatchDatePart $slot" },
                                    label = { Text(slot, fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = managerNote,
                            onValueChange = { managerNote = it },
                            label = { Text("دستورالعمل هماهنگی") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onDispatchTechnician(technicianName, technicianPhone, vendorCompany, scheduledDate, managerNote, technicianId)
                            },
                            enabled = technicianName.isNotBlank() && !isSettled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("dispatch_technician_button")
                        ) {
                            Icon(Icons.Default.Engineering, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ثبت و اعزام تکنسین")
                        }
                    }

                    else -> {
                        Text("تغییر وضعیت عملیات:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                RepairOrderStatus.IN_PROGRESS to "در حال تعمیر",
                                RepairOrderStatus.COMPLETED to "تکمیل شده",
                                RepairOrderStatus.CANCELLED to "لغو سفارش"
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = selectedStatus == key,
                                    onClick = { selectedStatus = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = partsSummary,
                            onValueChange = { partsSummary = it },
                            label = { Text("گزارش قطعات تعویضی و کار انجام‌شده") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        MoneyAmountTextField(
                            value = finalCostText,
                            onValueChange = { finalCostText = it },
                            label = { Text("هزینه نهایی فاکتور (تومان)") },
                            modifier = Modifier.testTag("repair_final_cost_input")
                        )
                        OutlinedTextField(
                            value = managerNote,
                            onValueChange = { managerNote = it },
                            label = { Text("یادداشت نهایی مدیر") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onUpdateProgress(selectedStatus, finalVal, partsSummary, managerNote) },
                            enabled = !isSettled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("update_repair_progress_button")
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ثبت گزارش پیشرفت و وضعیت")
                        }
                        HorizontalDivider()
                        if (isSettled) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusSuccessContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess)
                                    Text(
                                        text = "این سفارش با مبلغ ${formatCurrency(if (order.finalCost > 0) order.finalCost else order.estimatedCost)} در هزینه‌های صندوق ساختمان تسویه شده است.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnStatusSuccessContainer
                                    )
                                }
                            }
                        } else {
                            val settleAmount = if (order.finalCost > 0) order.finalCost else order.estimatedCost
                            Button(
                                onClick = onSettleExpense,
                                enabled = settleAmount > 0L && order.status != RepairOrderStatus.CANCELLED,
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settle_repair_expense_button")
                            ) {
                                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (settleAmount > 0L) "تسویه و ثبت هزینه (${formatCurrency(settleAmount)}) در صندوق"
                                    else "ابتدا مبلغ هزینه را ثبت کنید"
                                )
                            }
                        }
                    }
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
fun RepairModalDialogsHost(
    state: AppModalDialogsState,
    onStateChange: (AppModalDialogsState) -> Unit,
    viewModel: com.example.ui.viewmodel.BuildingViewModel,
    currentRole: com.example.ui.viewmodel.UserRole,
    units: List<com.example.data.model.UnitEntity>,
    currentResidentUnit: com.example.data.model.UnitEntity?,
    technicians: List<com.example.data.model.TechnicianEntity>,
    liveRepairOrders: List<RepairOrderEntity>
) {
    if (state.showSuperappCatalogDialog) {
        SuperappServiceCatalogDialog(
            formatCurrency = { viewModel.formatCurrency(it) },
            onDismiss = { onStateChange(state.copy(showSuperappCatalogDialog = false)) },
            onSelectCategoryForWizard = { categoryKey, subIds, handymanMode ->
                onStateChange(
                    state.copy(
                        showSuperappCatalogDialog = false,
                        showCreateRepairOrderDialog = true,
                        prefillCatalogCategory = categoryKey,
                        prefillCatalogSubIds = subIds,
                        prefillHandymanMode = handymanMode,
                        repeatingRepairOrder = null
                    )
                )
            }
        )
    }

    if (state.showCreateRepairOrderDialog || state.convertingTicketToOrder != null || state.repeatingRepairOrder != null) {
        CreateRepairOrderDialog(
            units = units,
            currentRole = currentRole,
            currentResidentUnit = currentResidentUnit,
            sourceTicket = state.convertingTicketToOrder,
            availableTechnicians = technicians,
            initialCategory = state.prefillCatalogCategory,
            initialSubServiceIds = state.prefillCatalogSubIds,
            initialHandymanMode = state.prefillHandymanMode,
            initialOrderToRepeat = state.repeatingRepairOrder,
            formatCurrency = { viewModel.formatCurrency(it) },
            onCreateRecurringSchedule = if (currentRole == com.example.ui.viewmodel.UserRole.MANAGER) {
                { recTitle, recCat, intervalDays, budget, notes ->
                    viewModel.saveScheduledService(
                        existing = null,
                        title = recTitle,
                        category = recCat,
                        intervalDays = intervalDays,
                        vendorName = "",
                        vendorPhone = "",
                        estimatedBudget = budget,
                        notes = notes,
                        dueImmediately = false
                    )
                }
            } else null,
            onDismiss = {
                onStateChange(
                    state.copy(
                        showCreateRepairOrderDialog = false,
                        convertingTicketToOrder = null,
                        repeatingRepairOrder = null,
                        prefillCatalogCategory = null,
                        prefillCatalogSubIds = emptyList(),
                        prefillHandymanMode = false
                    )
                )
            },
            onSubmitWithEstimate = { targetUnitId, scope, category, title, desc, timeSlot, urgency, estimatedCost ->
                val srcTicket = state.convertingTicketToOrder
                if (srcTicket != null) {
                    viewModel.convertTicketToRepairOrder(srcTicket, scope, timeSlot)
                } else {
                    viewModel.createRepairOrder(targetUnitId, scope, category, title, desc, timeSlot, urgency, estimatedCost)
                }
                onStateChange(
                    state.copy(
                        showCreateRepairOrderDialog = false,
                        convertingTicketToOrder = null,
                        repeatingRepairOrder = null,
                        prefillCatalogCategory = null,
                        prefillCatalogSubIds = emptyList(),
                        prefillHandymanMode = false
                    )
                )
            },
            onSubmit = { targetUnitId, scope, category, title, desc, timeSlot, urgency ->
                val srcTicket = state.convertingTicketToOrder
                if (srcTicket != null) {
                    viewModel.convertTicketToRepairOrder(srcTicket, scope, timeSlot)
                } else {
                    viewModel.createRepairOrder(targetUnitId, scope, category, title, desc, timeSlot, urgency)
                }
                onStateChange(
                    state.copy(
                        showCreateRepairOrderDialog = false,
                        convertingTicketToOrder = null,
                        repeatingRepairOrder = null,
                        prefillCatalogCategory = null,
                        prefillCatalogSubIds = emptyList(),
                        prefillHandymanMode = false
                    )
                )
            }
        )
    }

    state.activeManagerRepairOrder?.let { selectedOrder ->
        val liveOrder = liveRepairOrders.find { it.id == selectedOrder.id } ?: selectedOrder
        ManagerRepairOrderDialog(
            order = liveOrder,
            availableTechnicians = technicians,
            formatCurrency = { viewModel.formatCurrency(it) },
            onDismiss = { onStateChange(state.copy(activeManagerRepairOrder = null)) },
            onSubmitQuote = { estCost, vendor, note -> viewModel.submitRepairOrderQuote(liveOrder.id, estCost, vendor, note) },
            onApproveDirect = { viewModel.approveRepairOrderQuote(liveOrder.id) },
            onBroadcastToSpecialists = { viewModel.reBroadcastRepairOrder(liveOrder) },
            onDispatchTechnician = { techName, techPhone, vendor, schedDate, note, techId ->
                viewModel.dispatchRepairTechnician(liveOrder.id, techName, techPhone, vendor, schedDate, note, techId)
            },
            onUpdateProgress = { status, finalCost, parts, note ->
                viewModel.updateRepairOrderProgress(liveOrder.id, status, finalCost, parts, note)
            },
            onSettleExpense = { viewModel.settleRepairOrderAsExpense(liveOrder.id) }
        )
    }

    state.activeResidentRepairOrder?.let { selectedOrder ->
        val liveOrder = liveRepairOrders.find { it.id == selectedOrder.id } ?: selectedOrder
        ResidentRepairOrderDialog(
            order = liveOrder,
            formatCurrency = { viewModel.formatCurrency(it) },
            onDismiss = { onStateChange(state.copy(activeResidentRepairOrder = null)) },
            onApproveQuote = { viewModel.approveRepairOrderQuote(liveOrder.id) },
            onCancelOrder = { reason ->
                viewModel.cancelRepairOrder(liveOrder.id, reason)
                onStateChange(state.copy(activeResidentRepairOrder = null))
            },
            onSubmitFeedback = { rating, feedback ->
                viewModel.submitRepairOrderFeedback(liveOrder.id, rating, feedback)
                onStateChange(state.copy(activeResidentRepairOrder = null))
            }
        )
    }
}
