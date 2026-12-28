package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.TechnicianEntity
import com.example.data.repository.MaintenanceAutomationSettings
import com.example.data.repository.PartWarrantyRecord
import com.example.data.repository.TechnicianResumeProfile
import com.example.data.repository.TechnicianReview
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassFilterChip
import com.example.ui.components.LiquidGlassSearchField
import com.example.ui.components.LiquidGlassSegmentedBar
import com.example.ui.components.LiquidGlassTabItem
import com.example.ui.components.ManagerTicketDetailPane
import com.example.ui.components.ManagerTicketsListColumn
import com.example.ui.components.RepairOrdersBoard
import com.example.ui.components.ScheduledServicesBoard
import com.example.ui.components.TechniciansDirectorySection
import com.example.ui.components.WarrantyTrackerSection
import com.example.ui.components.liquidCardEntrance
import com.example.ui.components.liquidTabTransitionSpec
import com.example.ui.components.matchesTechnicianOrder
import com.example.ui.theme.LocalUiAppearance
import com.example.util.PersianDateUtil

@Composable
fun ManagerTicketsScreen(
    tickets: List<MaintenanceTicketEntity>,
    repairOrders: List<RepairOrderEntity> = emptyList(),
    scheduledServices: List<ScheduledServiceEntity> = emptyList(),
    warranties: List<PartWarrantyRecord> = emptyList(),
    warrantyAlertDaysBefore: Int = 30,
    postedExpenseOrderIds: Set<String> = emptySet(),
    autoPostRepairExpenseEnabled: Boolean = true,
    onToggleAutoPostRepairExpense: ((Boolean) -> Unit)? = null,
    techniciansCount: Int = 0,
    formatCurrency: (Long) -> String = { "%,d تومان".format(it) },
    onReviewTicket: (MaintenanceTicketEntity) -> Unit,
    onCreateRepairOrderClick: () -> Unit = {},
    onConvertTicketToOrder: (MaintenanceTicketEntity) -> Unit = {},
    onManageRepairOrderClick: (RepairOrderEntity) -> Unit = {},
    onOpenTechnicianRosterClick: (() -> Unit)? = null,
    onAddScheduledServiceClick: () -> Unit = {},
    onAddPresetServicesClick: () -> Unit = {},
    onEditScheduledServiceClick: (ScheduledServiceEntity) -> Unit = {},
    onDeleteScheduledServiceClick: (ScheduledServiceEntity) -> Unit = {},
    onTriggerScheduledOrderClick: (ScheduledServiceEntity) -> Unit = {},
    onTriggerAllOverdueClick: (() -> Unit)? = null,
    onAddWarrantyClick: () -> Unit = {},
    onAddWarrantyForOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    onEditWarrantyClick: (PartWarrantyRecord) -> Unit = {},
    onDeleteWarrantyClick: (PartWarrantyRecord) -> Unit = {},
    onConvertWarrantyToOrderClick: ((PartWarrantyRecord) -> Unit)? = null,
    onRateTechnicianForOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    initialSection: Int = 0,
    onConsumeInitialSection: () -> Unit = {},
    maintenanceSettings: MaintenanceAutomationSettings = MaintenanceAutomationSettings(),
    onOpenReminderSettings: (() -> Unit)? = null,
    onCheckAndSendServiceReminders: (() -> Unit)? = null,
    technicians: List<TechnicianEntity> = emptyList(),
    directoryTechnicians: List<TechnicianEntity>? = null,
    directoryTotalCount: Int? = null,
    directoryOnlineCount: Int? = null,
    directoryFilteredCount: Int? = null,
    onDirectoryQueryChanged: ((query: String, category: String, limit: Int) -> Unit)? = null,
    technicianResumes: Map<String, TechnicianResumeProfile> = emptyMap(),
    technicianReviews: List<TechnicianReview> = emptyList(),
    onOpenTechnicianProfile: ((TechnicianEntity) -> Unit)? = null,
    onRateTechnicianClick: ((TechnicianEntity) -> Unit)? = null,
    onAddTechnicianClick: (() -> Unit)? = null,
    onEditTechnicianClick: ((TechnicianEntity) -> Unit)? = null,
    onToggleVerifyTechnician: ((techId: String, verified: Boolean) -> Unit)? = null,
    onOpenSuperappCatalog: (() -> Unit)? = null,
    onRepeatOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val sectionTabs = remember {
        listOf(
            LiquidGlassTabItem("سفارش", "manager_segment_repair_orders"),
            LiquidGlassTabItem("گزارش", "manager_segment_tickets"),
            LiquidGlassTabItem("سرویس", "manager_segment_scheduled_services"),
            LiquidGlassTabItem("گارانتی", "manager_segment_warranties"),
            LiquidGlassTabItem("متخصص", "manager_segment_technicians")
        )
    }
    var selectedSection by remember { mutableIntStateOf(initialSection.coerceIn(0, 4)) } // 0 = سفارش‌ها، 1 = گزارش‌ها، 2 = سرویس‌های دوره‌ای، 3 = گارانتی، 4 = متخصصین
    LaunchedEffect(initialSection) {
        if (initialSection in 0..4 && initialSection != 0) {
            selectedSection = initialSection
            onConsumeInitialSection()
        }
    }
    var statusFilter by remember { mutableStateOf("ALL") }
    var priorityFilter by remember { mutableStateOf("ALL") }
    var ticketSearch by remember { mutableStateOf("") }

    val filteredTickets = remember(tickets, statusFilter, priorityFilter, ticketSearch) {
        val q = ticketSearch.trim()
        tickets.filter { t ->
            val matchesStatus = when (statusFilter) {
                "REGISTERED" -> t.status.uppercase().contains("SUBMIT") || t.status.uppercase() == "REGISTERED"
                "IN_PROGRESS" -> t.status.uppercase().contains("PROGRESS")
                "RESOLVED" -> t.status.uppercase().contains("RESOLV")
                else -> true
            }
            val matchesPriority = when (priorityFilter) {
                "URGENT" -> t.priority.uppercase() in listOf("HIGH", "URGENT", "CRITICAL")
                else -> true
            }
            val matchesSearch = q.isBlank() ||
                t.title.contains(q, ignoreCase = true) ||
                t.description.contains(q, ignoreCase = true) ||
                t.residentName.contains(q, ignoreCase = true) ||
                t.unitNumber.toString().contains(q)
            matchesStatus && matchesPriority && matchesSearch
        }
    }

    val displayedTickets = remember(filteredTickets, statusFilter, priorityFilter, ticketSearch) {
        filteredTickets
    }
    var ticketsVisibleCount by remember(statusFilter, priorityFilter, ticketSearch) { mutableIntStateOf(25) }
    val pagedTickets = remember(displayedTickets, ticketsVisibleCount) {
        displayedTickets.take(ticketsVisibleCount)
    }
    val remainingTicketsCount = (displayedTickets.size - pagedTickets.size).coerceAtLeast(0)

    var selectedTicketId by remember(filteredTickets) { mutableStateOf(filteredTickets.firstOrNull()?.id) }
    val selectedTicket = filteredTickets.find { it.id == selectedTicketId } ?: filteredTickets.firstOrNull()
    val ordersByTicketId = remember(repairOrders) {
        repairOrders.filter { !it.linkedTicketId.isNullOrBlank() }.associateBy { it.linkedTicketId!! }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        LiquidGlassSegmentedBar(
            items = sectionTabs,
            selectedIndex = selectedSection,
            onSelect = { selectedSection = it },
            labelFontSize = 10.sp,
            horizontalItemPadding = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 8.dp)
                .liquidCardEntrance(index = 0)
        )

        if (selectedSection == 0 && onToggleAutoPostRepairExpense != null) {
            LiquidGlassCard(
                shape = RoundedCornerShape(14.dp),
                tier = GlassTier.SUBTLE,
                accentTint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "ثبت خودکار هزینه سفارش‌های تکمیل‌شده در دفتر مالی",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = autoPostRepairExpenseEnabled,
                        onCheckedChange = onToggleAutoPostRepairExpense,
                        modifier = Modifier.testTag("auto_post_repair_expense_switch")
                    )
                }
            }
        }

        AnimatedContent(
            targetState = selectedSection,
            transitionSpec = { liquidTabTransitionSpec(isRtl, animationsEnabled) },
            label = "manager_tickets_section_transition",
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { activeSection ->
        when (activeSection) {
            0 -> RepairOrdersBoard(
                orders = repairOrders,
                isManagerMode = true,
                formatCurrency = formatCurrency,
                techniciansCount = techniciansCount,
                postedExpenseOrderIds = postedExpenseOrderIds,
                onOpenTechnicianRosterClick = onOpenTechnicianRosterClick,
                onCreateOrderClick = onCreateRepairOrderClick,
                onOrderActionClick = onManageRepairOrderClick,
                onAddWarrantyForOrderClick = onAddWarrantyForOrderClick,
                onRateTechnicianForOrderClick = onRateTechnicianForOrderClick,
                onOpenTechnicianByOrderClick = if (onOpenTechnicianProfile != null && technicians.isNotEmpty()) {
                    { order ->
                        technicians.firstOrNull { matchesTechnicianOrder(it, order) }?.let(onOpenTechnicianProfile)
                    }
                } else null,
                onOpenSuperappCatalog = onOpenSuperappCatalog,
                onRepeatOrderClick = onRepeatOrderClick,
                modifier = Modifier.fillMaxSize()
            )
            2 -> ScheduledServicesBoard(
                services = scheduledServices,
                isManagerMode = true,
                formatCurrency = formatCurrency,
                maintenanceSettings = maintenanceSettings,
                onOpenReminderSettings = onOpenReminderSettings,
                onCheckAndSendReminders = onCheckAndSendServiceReminders,
                onAddCustomServiceClick = onAddScheduledServiceClick,
                onAddPresetsClick = onAddPresetServicesClick,
                onEditServiceClick = onEditScheduledServiceClick,
                onDeleteServiceClick = onDeleteScheduledServiceClick,
                onTriggerOrderClick = onTriggerScheduledOrderClick,
                onTriggerAllOverdueClick = onTriggerAllOverdueClick,
                modifier = Modifier.fillMaxSize()
            )
            3 -> WarrantyTrackerSection(
                warranties = warranties,
                isManagerMode = true,
                alertDaysBefore = warrantyAlertDaysBefore,
                onAddWarrantyClick = onAddWarrantyClick,
                onEditWarrantyClick = onEditWarrantyClick,
                onDeleteWarrantyClick = onDeleteWarrantyClick,
                onConvertWarrantyToOrderClick = onConvertWarrantyToOrderClick,
                modifier = Modifier.fillMaxSize()
            )
            4 -> TechniciansDirectorySection(
                technicians = directoryTechnicians ?: technicians,
                resumes = technicianResumes,
                reviews = technicianReviews,
                repairOrders = repairOrders,
                isManagerMode = true,
                onOpenTechnicianProfile = { tech -> onOpenTechnicianProfile?.invoke(tech) },
                onRateTechnicianClick = { tech -> onRateTechnicianClick?.invoke(tech) },
                onAddTechnicianClick = onAddTechnicianClick,
                onEditTechnicianClick = onEditTechnicianClick,
                onToggleVerifyTechnician = onToggleVerifyTechnician,
                totalFilteredCountOverride = directoryFilteredCount,
                totalTechniciansCountOverride = directoryTotalCount,
                totalOnlineCountOverride = directoryOnlineCount,
                allTechniciansForHistory = technicians,
                onQueryParamsChanged = onDirectoryQueryChanged,
                modifier = Modifier.fillMaxSize()
            )
            else -> BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 720.dp

                Column(modifier = Modifier.fillMaxSize()) {
                    LiquidGlassSearchField(
                        query = ticketSearch,
                        onQueryChange = { ticketSearch = it },
                        placeholder = "جستجو در گزارش‌های خرابی، واحد یا نام ساکن...",
                        inputTestTag = "manager_tickets_search_input"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassFilterChip(selected = statusFilter == "ALL", onClick = { statusFilter = "ALL" }) {
                            Text("همه (${PersianDateUtil.formatInt(tickets.size)})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        LiquidGlassFilterChip(selected = statusFilter == "REGISTERED", onClick = { statusFilter = "REGISTERED" }) {
                            Text("جدید", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        LiquidGlassFilterChip(selected = statusFilter == "IN_PROGRESS", onClick = { statusFilter = "IN_PROGRESS" }) {
                            Text("در حال پیگیری", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        LiquidGlassFilterChip(selected = statusFilter == "RESOLVED", onClick = { statusFilter = "RESOLVED" }) {
                            Text("حل شده", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        LiquidGlassFilterChip(
                            selected = priorityFilter == "URGENT",
                            onClick = { priorityFilter = if (priorityFilter == "URGENT") "ALL" else "URGENT" }
                        ) {
                            Text("فقط فوری", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }

                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            ManagerTicketsListColumn(
                                tickets = pagedTickets,
                                ordersByTicketId = ordersByTicketId,
                                selectedTicketId = selectedTicket?.id,
                                onSelectTicket = { selectedTicketId = it.id },
                                onReviewTicket = onReviewTicket,
                                onConvertTicketToOrder = onConvertTicketToOrder,
                                onManageLinkedOrder = onManageRepairOrderClick,
                                remainingCount = remainingTicketsCount,
                                onLoadMore = { ticketsVisibleCount += 25 },
                                modifier = Modifier.weight(1.1f).fillMaxHeight()
                            )
                            ManagerTicketDetailPane(
                                ticket = selectedTicket,
                                linkedOrder = selectedTicket?.let { ordersByTicketId[it.id] },
                                onReviewTicket = onReviewTicket,
                                onConvertTicketToOrder = onConvertTicketToOrder,
                                onManageLinkedOrder = onManageRepairOrderClick,
                                modifier = Modifier.weight(1f).padding(top = 4.dp)
                            )
                        }
                    } else {
                        ManagerTicketsListColumn(
                            tickets = pagedTickets,
                            ordersByTicketId = ordersByTicketId,
                            selectedTicketId = null,
                            onSelectTicket = { onReviewTicket(it) },
                            onReviewTicket = onReviewTicket,
                            onConvertTicketToOrder = onConvertTicketToOrder,
                            onManageLinkedOrder = onManageRepairOrderClick,
                            remainingCount = remainingTicketsCount,
                            onLoadMore = { ticketsVisibleCount += 25 },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
        }
    }
}
