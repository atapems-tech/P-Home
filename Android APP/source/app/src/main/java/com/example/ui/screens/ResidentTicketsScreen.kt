package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.UnitEntity
import com.example.data.repository.PartWarrantyRecord
import com.example.data.repository.TechnicianResumeProfile
import com.example.data.repository.TechnicianReview
import com.example.ui.components.LiquidGlassSearchField
import com.example.ui.components.LiquidGlassSegmentedBar
import com.example.ui.components.LiquidGlassTabItem
import com.example.ui.components.LocalFloatingChromeInsets
import com.example.ui.components.PendingResidentApprovalBanner
import com.example.ui.components.RepairOrdersBoard
import com.example.ui.components.glassInnerWell
import com.example.ui.components.liquidCardEntrance
import com.example.ui.components.liquidTabTransitionSpec
import com.example.ui.components.ScheduledServicesBoard
import com.example.ui.components.SlaEvaluationBadge
import com.example.ui.components.TechniciansDirectorySection
import com.example.ui.components.TicketAttachmentThumbnail
import com.example.ui.components.TicketEndorsementBadge
import com.example.ui.components.TicketStatusTimeline
import com.example.ui.components.WarrantyTrackerSection
import com.example.ui.components.isMembershipRestricted
import com.example.ui.components.matchesTechnicianOrder
import com.example.ui.components.ticketPriorityLabel
import com.example.ui.theme.LocalUiAppearance
import com.example.util.PersianDateUtil
import com.example.util.TicketingIntelligenceEngine

@Composable
fun ResidentTicketsScreen(
    tickets: List<MaintenanceTicketEntity>,
    sharedBuildingTickets: List<MaintenanceTicketEntity> = emptyList(),
    repairOrders: List<RepairOrderEntity> = emptyList(),
    scheduledServices: List<ScheduledServiceEntity> = emptyList(),
    warranties: List<PartWarrantyRecord> = emptyList(),
    formatCurrency: (Long) -> String = { "%,d تومان".format(it) },
    onNewTicketClick: () -> Unit,
    onNewRepairOrderClick: () -> Unit = {},
    onResidentRepairOrderClick: (RepairOrderEntity) -> Unit = {},
    onRateTechnicianForOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    onEndorseTicket: (String) -> Unit = {},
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
    initialSection: Int = 0,
    onConsumeInitialSection: () -> Unit = {},
    onOpenSuperappCatalog: (() -> Unit)? = null,
    onRepeatOrderClick: ((RepairOrderEntity) -> Unit)? = null,
    modifier: Modifier = Modifier,
    currentUnit: UnitEntity? = null
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val sectionTabs = remember {
        listOf(
            LiquidGlassTabItem("سفارش", "resident_segment_repair_orders"),
            LiquidGlassTabItem("گزارش", "resident_segment_tickets"),
            LiquidGlassTabItem("سرویس", "resident_segment_scheduled_services"),
            LiquidGlassTabItem("گارانتی", "resident_segment_warranties"),
            LiquidGlassTabItem("متخصص", "resident_segment_technicians")
        )
    }
    var selectedSection by remember { mutableIntStateOf(initialSection.coerceIn(0, 4)) } // 0 = سفارش‌ها، 1 = گزارش‌ها، 2 = سرویس‌ها، 3 = گارانتی، 4 = متخصصین
    LaunchedEffect(initialSection) {
        if (initialSection in 0..4 && initialSection != 0) {
            selectedSection = initialSection
            onConsumeInitialSection()
        }
    }
    var ticketSearch by remember { mutableStateOf("") }
    val isRestricted = currentUnit.isMembershipRestricted()
    val myUnitNumber = currentUnit?.unitNumber ?: -1

    val filteredMyTickets = remember(tickets, ticketSearch) {
        val q = ticketSearch.trim()
        if (q.isBlank()) tickets else tickets.filter {
            it.title.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            if (currentUnit != null && isRestricted) {
                Spacer(modifier = Modifier.height(8.dp))
                PendingResidentApprovalBanner(unit = currentUnit)
            }
            LiquidGlassSegmentedBar(
                items = sectionTabs,
                selectedIndex = selectedSection,
                onSelect = { selectedSection = it },
                labelFontSize = 10.sp,
                horizontalItemPadding = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp)
                    .liquidCardEntrance(index = 0)
            )

            AnimatedContent(
                targetState = selectedSection,
                transitionSpec = { liquidTabTransitionSpec(isRtl, animationsEnabled) },
                label = "resident_tickets_section_transition",
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { activeSection ->
            when (activeSection) {
                0 -> RepairOrdersBoard(
                    orders = repairOrders,
                    isManagerMode = false,
                    formatCurrency = formatCurrency,
                    onCreateOrderClick = onNewRepairOrderClick,
                    onOrderActionClick = onResidentRepairOrderClick,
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
                    isManagerMode = false,
                    formatCurrency = formatCurrency,
                    modifier = Modifier.fillMaxSize()
                )
                3 -> WarrantyTrackerSection(
                    warranties = warranties,
                    isManagerMode = false,
                    modifier = Modifier.fillMaxSize()
                )
                4 -> TechniciansDirectorySection(
                    technicians = directoryTechnicians ?: technicians,
                    resumes = technicianResumes,
                    reviews = technicianReviews,
                    repairOrders = repairOrders,
                    isManagerMode = false,
                    onOpenTechnicianProfile = { tech -> onOpenTechnicianProfile?.invoke(tech) },
                    onRateTechnicianClick = { tech -> onRateTechnicianClick?.invoke(tech) },
                    totalFilteredCountOverride = directoryFilteredCount,
                    totalTechniciansCountOverride = directoryTotalCount,
                    totalOnlineCountOverride = directoryOnlineCount,
                    allTechniciansForHistory = technicians,
                    onQueryParamsChanged = onDirectoryQueryChanged,
                    modifier = Modifier.fillMaxSize()
                )
                else -> Column(modifier = Modifier.fillMaxSize()) {
                    LiquidGlassSearchField(
                        query = ticketSearch,
                        onQueryChange = { ticketSearch = it },
                        placeholder = "جستجو در گزارش‌های خرابی...",
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(84.dp)),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                text = "گزارش‌های خرابی این واحد",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (filteredMyTickets.isEmpty()) {
                            item {
                                Text(
                                    text = "هیچ موردی ثبت نشده است. در صورت خرابی آسانسور، روشنایی یا تأسیسات دکمه زیر را لمس کنید.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                                )
                            }
                        } else {
                            items(filteredMyTickets, key = { it.id }) { ticket ->
                                ResidentTicketCard(ticket = ticket)
                            }
                        }

                        if (sharedBuildingTickets.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "گزارش‌های فعال مشاعات ساختمان (هم‌رأیی همسایگان)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(sharedBuildingTickets, key = { "shared_${it.id}" }) { shared ->
                                val alreadyEndorsed = myUnitNumber > 0 && shared.hasUnitEndorsed(myUnitNumber)
                                ResidentTicketCard(
                                    ticket = shared,
                                    canEndorse = !isRestricted && myUnitNumber > 0,
                                    alreadyEndorsed = alreadyEndorsed,
                                    onEndorseClick = { onEndorseTicket(shared.id) }
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        if (!isRestricted && selectedSection < 2) {
            FloatingActionButton(
                onClick = { if (selectedSection == 0) onNewRepairOrderClick() else onNewTicketClick() },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = (LocalFloatingChromeInsets.current.bottomPadding + 12.dp).coerceAtLeast(24.dp), end = 20.dp)
                    .testTag("resident_tickets_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = if (selectedSection == 0) "ثبت سفارش تعمیر" else "ثبت خرابی"
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ResidentTicketCard(
    ticket: MaintenanceTicketEntity,
    canEndorse: Boolean = false,
    alreadyEndorsed: Boolean = false,
    onEndorseClick: () -> Unit = {}
) {
    val sla = TicketingIntelligenceEngine.evaluateTicketSla(ticket)
    com.example.ui.components.LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        tier = com.example.ui.components.GlassTier.CARD,
        elevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .liquidCardEntrance(index = 0)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ticket.title,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                StatusBadge(ticket.status)
            }

            TicketStatusTimeline(status = ticket.status)

            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SlaEvaluationBadge(sla = sla)
                TicketEndorsementBadge(
                    supporterCount = ticket.supporterCount,
                    supporterUnitsCsv = ticket.supporterUnitsCsv
                )
            }

            Text(
                text = "ثبت‌شده توسط واحد ${PersianDateUtil.formatInt(ticket.unitNumber)} | تاریخ: ${PersianDateUtil.toPersianDigits(ticket.createdDate)} | ${ticketPriorityLabel(ticket.priority)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )

            Text(
                text = ticket.description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 4,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )

            if (ticket.attachmentImageUrl.isNotBlank()) {
                TicketAttachmentThumbnail(uriString = ticket.attachmentImageUrl)
            }

            if (ticket.managerResponse.isNotBlank()) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassInnerWell(
                            shape = RoundedCornerShape(12.dp),
                            accentTint = MaterialTheme.colorScheme.primary
                        )
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Default.ChatBubbleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "پاسخ مدیر: ${ticket.managerResponse}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (canEndorse) {
                OutlinedButton(
                    onClick = onEndorseClick,
                    enabled = !alreadyEndorsed,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("endorse_ticket_button_${ticket.id}")
                ) {
                    Icon(
                        imageVector = if (alreadyEndorsed) Icons.Default.Check else Icons.Default.ThumbUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (alreadyEndorsed) R.string.ticket_endorsed_label else R.string.ticket_endorse_action),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
