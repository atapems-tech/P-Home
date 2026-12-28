package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.LocalPhone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.model.AnnouncementEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.UnitEntity
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.components.GlassTier
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassSegmentedBar
import com.example.ui.components.LiquidGlassTabItem
import com.example.ui.components.LocalFloatingChromeInsets
import com.example.ui.components.liquidCardEntrance
import com.example.ui.theme.LocalUiAppearance
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.SyncState
import com.example.ui.components.PaymentHistoryBarChart
import com.example.ui.components.PendingResidentApprovalBanner
import com.example.ui.components.PresenceMapBannerCard
import com.example.ui.components.RepairOrdersDashboardBanner
import com.example.ui.components.ResidentImportantNewsBanner
import com.example.ui.components.ResidentManagerBankInfoCard
import com.example.ui.components.ResidentMetricsSummaryRow
import com.example.ui.components.ResidentOverdueReminderBanner
import com.example.ui.components.ResidentQuickAccessGridCard
import com.example.ui.components.ResidentRegistrationStatusCard
import com.example.ui.components.SyncStatusDashboardCard
import com.example.ui.components.isMembershipRestricted
import com.example.data.repository.ReserveFundSettings
import com.example.ui.components.ReserveFundBreakdownCard
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.util.OverdueExpenseHighlight
import com.example.util.PersianDateUtil

@Composable
fun ResidentDashboardScreen(
    building: BuildingEntity?,
    currentUnit: UnitEntity?,
    allUnits: List<UnitEntity>,
    payments: List<PaymentReceiptEntity>,
    tickets: List<MaintenanceTicketEntity>,
    announcements: List<AnnouncementEntity>,
    isManagerOnline: Boolean,
    lastSyncTimestamp: Long,
    syncState: SyncState = SyncState.Idle,
    unsyncedRecordsCount: Int = 0,
    onSelectUnit: (String) -> Unit,
    onNewPaymentClick: () -> Unit,
    onNewTicketClick: () -> Unit,
    onViewAllPayments: () -> Unit,
    onViewAllTickets: () -> Unit,
    onVisitorManagementClick: () -> Unit = {},
    onGenerateVisitorPassClick: () -> Unit = {},
    onTriggerSync: () -> Unit = {},
    onOpenSyncDashboard: () -> Unit = {},
    firestoreSummary: FirestoreSyncSummary? = null,
    isFirestoreSyncing: Boolean = false,
    onTriggerFirestoreSync: (() -> Unit)? = null,
    onOpenNetworkDiagnostics: (() -> Unit)? = null,
    offlineQueueCount: Int = 0,
    activeSyncError: String? = null,
    isRetryingQueue: Boolean = false,
    onRetryOfflineQueue: (() -> Unit)? = null,
    formatCurrency: (Long) -> String,
    formatMonthlyCharge: (UnitEntity) -> String,
    onShowResidentQrClick: () -> Unit = {},
    repairOrders: List<RepairOrderEntity> = emptyList(),
    onNewRepairOrderClick: () -> Unit = {},
    presenceMapSnapshot: PresenceMapSnapshot? = null,
    onOpenPresenceMap: () -> Unit = {},
    onOpenDiscountBulletin: () -> Unit = {},
    onViewAllAnnouncements: () -> Unit = {},
    allowUnitSwitching: Boolean = BuildConfig.DEBUG,
    financePolicy: BuildingFinancePolicy? = null,
    onCopiedFeedback: (String) -> Unit = {},
    activePollsCount: Int = 0,
    unreadMessagesCount: Int = 0,
    onOpenPolls: () -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onOpenEmergencyContacts: (() -> Unit)? = null,
    onOpenHandoverChecklist: (() -> Unit)? = null,
    onOpenDocumentsArchive: (() -> Unit)? = null,
    onOpenUnitStatement: (() -> Unit)? = null,
    reserveFund: ReserveFundSettings? = null,
    totalBuildingBalance: Long = 0L,
    onOpenProfileUpdateRequest: (() -> Unit)? = null,
    overdueExpenseHighlights: List<OverdueExpenseHighlight> = emptyList(),
    showOverdueReminderBanner: Boolean = false,
    overdueReminderLateFee: Long = 0L,
    overdueReminderDays: Int = 0,
    onOpenSuperappCatalog: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val residentTabs = remember {
        listOf(
            LiquidGlassTabItem(label = "خانه", testTag = "resident_dashboard_tab_home"),
            LiquidGlassTabItem(label = "پرداخت‌ها", testTag = "resident_dashboard_tab_payments"),
            LiquidGlassTabItem(label = "خدمات و تعامل", testTag = "resident_dashboard_tab_services")
        )
    }
    var paymentFilter by remember { mutableStateOf("ALL") }
    var dashboardTab by remember { mutableIntStateOf(0) }
    var overdueBannerDismissed by remember(currentUnit?.id) { mutableStateOf(false) }

    val approvedPayments = remember(payments) { payments.filter { it.status.equals("APPROVED", true) } }
    val pendingPayments = remember(payments) { payments.filter { it.status.contains("PENDING", true) } }
    val totalApprovedPaid = remember(approvedPayments) { approvedPayments.sumOf { it.amount } }

    val isUnitRestricted = currentUnit.isMembershipRestricted()

    val filteredPayments = remember(paymentFilter, payments, approvedPayments, pendingPayments) {
        when (paymentFilter) {
            "APPROVED" -> approvedPayments
            "PENDING" -> pendingPayments
            else -> payments
        }
    }

    val monthlyTargetDue = remember(currentUnit, building) {
        if (currentUnit != null && building != null) {
            when (building.chargeCalculationType) {
                "FIXED" -> building.baseCharge
                "BY_AREA" -> (currentUnit.areaSqm * building.ratePerSqm).toLong().coerceAtLeast(building.baseCharge)
                "BY_PERSON_COUNT" -> (currentUnit.personCount * building.ratePerPerson).coerceAtLeast(building.baseCharge)
                else -> building.baseCharge
            }
        } else {
            building?.baseCharge ?: 0L
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 920.dp)
                .padding(horizontal = 16.dp)
                .testTag("resident_home_container"),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(80.dp)
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!isManagerOnline) {
                item { ResidentOfflineWarningBanner() }
            }

            if (currentUnit != null && isUnitRestricted) {
                item { PendingResidentApprovalBanner(unit = currentUnit) }
            }

            if (currentUnit != null && showOverdueReminderBanner && !overdueBannerDismissed && currentUnit.currentDebt > 0L) {
                item {
                    ResidentOverdueReminderBanner(
                        unitNumber = currentUnit.unitNumber,
                        baseDebt = currentUnit.currentDebt,
                        lateFee = overdueReminderLateFee,
                        daysOverdue = overdueReminderDays,
                        expenseHighlights = overdueExpenseHighlights,
                        policy = financePolicy,
                        formatCurrency = formatCurrency,
                        onPayNowClick = onNewPaymentClick,
                        onDismiss = { overdueBannerDismissed = true },
                        canPay = !isUnitRestricted
                    )
                }
            }

            item {
                SyncStatusDashboardCard(
                    isOnline = isManagerOnline,
                    syncState = syncState,
                    unsyncedCount = unsyncedRecordsCount,
                    lastSyncTimestamp = lastSyncTimestamp,
                    onTriggerSync = onTriggerSync,
                    onOpenFullDashboard = onOpenSyncDashboard,
                    onTriggerFirestoreSync = onTriggerFirestoreSync,
                    isFirestoreSyncing = isFirestoreSyncing,
                    firestoreSummary = firestoreSummary,
                    onOpenNetworkDiagnostics = onOpenNetworkDiagnostics,
                    offlineQueueCount = offlineQueueCount,
                    activeSyncError = activeSyncError,
                    isRetryingQueue = isRetryingQueue,
                    onRetryOfflineQueue = onRetryOfflineQueue
                )
            }

            item {
                ResidentImportantNewsBanner(
                    announcements = announcements,
                    onViewAllAnnouncements = onViewAllAnnouncements
                )
            }

            if (allowUnitSwitching) {
                item {
                    if (allUnits.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("resident_empty_units_card")
                        ) {
                            Text(
                                text = "هنوز هیچ واحدی برای این ساختمان ثبت نشده است. با اسکن کد QR یا ورود لینک دعوت مدیر، واحد خود را فعال کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "انتخاب واحد جهت مشاهده پنل ساکن:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(allUnits, key = { it.id }) { unit ->
                                FilterChip(
                                    selected = currentUnit?.id == unit.id,
                                    onClick = { onSelectUnit(unit.id) },
                                    label = {
                                        Text(
                                            text = "واحد ${PersianDateUtil.formatInt(unit.unitNumber)} (${unit.residentName})",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("unit_chip_${unit.unitNumber}")
                                )
                            }
                        }
                    }
                }
            } else if (currentUnit == null) {
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        tier = GlassTier.SUBTLE,
                        elevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidCardEntrance(index = 0)
                            .testTag("resident_empty_units_card")
                    ) {
                        Text(
                            text = if (allUnits.isEmpty()) {
                                "هنوز هیچ واحدی برای این ساختمان ثبت نشده است. با اسکن کد QR یا ورود لینک دعوت مدیر، واحد خود را فعال کنید."
                            } else {
                                "واحد کاربری شما متصل نشده است. از دکمه کد دعوت QR جهت اتصال به واحد خود استفاده کنید."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            if (currentUnit != null) {
                item {
                    Column(modifier = Modifier.liquidCardEntrance(index = 0)) {
                        ResidentDuesHeroCard(
                            building = building,
                            currentUnit = currentUnit,
                            formatCurrency = formatCurrency,
                            formatMonthlyCharge = formatMonthlyCharge,
                            onNewPaymentClick = onNewPaymentClick,
                            canPay = !isUnitRestricted
                        )
                    }
                }
            }

            item {
                LiquidGlassSegmentedBar(
                    items = residentTabs,
                    selectedIndex = dashboardTab,
                    onSelect = { dashboardTab = it },
                    modifier = Modifier.liquidCardEntrance(index = 1)
                )
            }

            item(key = "resident_dashboard_tab_content") {
                AnimatedContent(
                    targetState = dashboardTab,
                    transitionSpec = {
                        if (!animationsEnabled) {
                            EnterTransition.None.togetherWith(ExitTransition.None)
                        } else {
                            val dir = if (targetState > initialState) {
                                if (isRtl) -1 else 1
                            } else {
                                if (isRtl) 1 else -1
                            }
                            (fadeIn(tween(220)) +
                                scaleIn(initialScale = 0.985f, animationSpec = tween(220)) +
                                slideInHorizontally(tween(260)) { full -> dir * (full / 10) })
                                .togetherWith(
                                    fadeOut(tween(140)) +
                                        slideOutHorizontally(tween(180)) { full -> -dir * (full / 12) }
                                )
                        }
                    },
                    label = "resident_dashboard_tab_transition"
                ) { activeTab ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (activeTab) {
                            0 -> {
                                ResidentRegistrationStatusCard(
                                    modifier = Modifier.liquidCardEntrance(index = 0)
                                )

                                ResidentMetricsSummaryRow(
                                    totalApprovedPaid = totalApprovedPaid,
                                    pendingCount = pendingPayments.size,
                                    totalCount = payments.size,
                                    formatCurrency = formatCurrency,
                                    modifier = Modifier.liquidCardEntrance(index = 1)
                                )

                                val openTicketsCount = remember(tickets) {
                                    tickets.count {
                                        val st = it.status.uppercase()
                                        !st.contains("RESOLV") && !st.contains("CLOSED")
                                    }
                                }
                                Column(modifier = Modifier.liquidCardEntrance(index = 1)) {
                                    ResidentQuickAccessGridCard(
                                        canPerformUnitActions = !isUnitRestricted,
                                        openTicketsCount = openTicketsCount,
                                        onNewPaymentClick = onNewPaymentClick,
                                        onNewTicketClick = onNewTicketClick,
                                        onOpenMaintenanceClick = onViewAllTickets,
                                        onOpenStatementClick = onOpenUnitStatement,
                                        onOpenEmergencyContactsClick = onOpenEmergencyContacts,
                                        onOpenMessagesClick = onOpenMessages
                                    )
                                }

                                if (financePolicy != null && financePolicy.hasBankInfo()) {
                                    Column(modifier = Modifier.liquidCardEntrance(index = 2)) {
                                        ResidentManagerBankInfoCard(
                                            policy = financePolicy,
                                            onCopiedFeedback = onCopiedFeedback
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidCardEntrance(index = 3),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onOpenPolls,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_resident_open_polls")
                                    ) {
                                        Icon(Icons.Default.HowToVote, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (activePollsCount > 0) "نظرسنجی (${PersianDateUtil.formatInt(activePollsCount)})" else "نظرسنجی‌ها",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onOpenMessages,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_resident_open_messages")
                                    ) {
                                        Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (unreadMessagesCount > 0) "پیام مدیر (${PersianDateUtil.formatInt(unreadMessagesCount)})" else "گفتگو با مدیر",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (presenceMapSnapshot != null && presenceMapSnapshot.activeOffersCount > 0) {
                                    LiquidGlassCard(
                                        shape = RoundedCornerShape(18.dp),
                                        tier = GlassTier.DENSE,
                                        accentTint = MaterialTheme.colorScheme.secondary,
                                        elevation = 4.dp,
                                        pressScale = 0.968f,
                                        onClick = onOpenDiscountBulletin,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidCardEntrance(index = 4)
                                            .testTag("resident_discount_bulletin_banner")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "تابلو تخفیف سرویس‌کاران (${PersianDateUtil.formatInt(presenceMapSnapshot.activeOffersCount)} پیشنهاد فعال)",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "مشاهده و رزرو",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            1 -> {
                                if (onOpenUnitStatement != null && currentUnit != null) {
                                    OutlinedButton(
                                        onClick = onOpenUnitStatement,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .liquidCardEntrance(index = 0)
                                            .testTag("btn_resident_open_statement_pdf")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "صورت‌حساب و کاردکس اختصاصی واحد (PDF)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (reserveFund != null) {
                                    Column(modifier = Modifier.liquidCardEntrance(index = 1)) {
                                        ReserveFundBreakdownCard(
                                            totalBalance = totalBuildingBalance,
                                            settings = reserveFund,
                                            formatCurrency = formatCurrency,
                                            isManager = false,
                                            onEditSettings = null
                                        )
                                    }
                                }

                                PaymentHistoryBarChart(
                                    payments = payments,
                                    currentUnit = currentUnit,
                                    monthlyTargetDue = monthlyTargetDue,
                                    formatCurrency = formatCurrency,
                                    modifier = Modifier
                                        .padding(vertical = 4.dp)
                                        .liquidCardEntrance(index = 2)
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidCardEntrance(index = 3)
                                        .testTag("recent_payments_summary_section"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "خلاصه پرداخت‌های اخیر این واحد",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        TextButton(
                                            onClick = onViewAllPayments,
                                            modifier = Modifier.testTag("btn_view_all_payments")
                                        ) {
                                            Text("مشاهده همه (${PersianDateUtil.formatInt(payments.size)})", maxLines = 1)
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = paymentFilter == "ALL",
                                            onClick = { paymentFilter = "ALL" },
                                            label = { Text("همه (${PersianDateUtil.formatInt(payments.size)})", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            modifier = Modifier.testTag("filter_chip_all")
                                        )
                                        FilterChip(
                                            selected = paymentFilter == "APPROVED",
                                            onClick = { paymentFilter = "APPROVED" },
                                            label = { Text("تأیید شده (${PersianDateUtil.formatInt(approvedPayments.size)})", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            modifier = Modifier.testTag("filter_chip_approved")
                                        )
                                        FilterChip(
                                            selected = paymentFilter == "PENDING",
                                            onClick = { paymentFilter = "PENDING" },
                                            label = { Text("در انتظار (${PersianDateUtil.formatInt(pendingPayments.size)})", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            modifier = Modifier.testTag("filter_chip_pending")
                                        )
                                    }

                                    if (filteredPayments.isEmpty()) {
                                        LiquidGlassCard(
                                            shape = RoundedCornerShape(18.dp),
                                            tier = GlassTier.SUBTLE,
                                            elevation = 2.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(18.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                                Text(
                                                    text = if (payments.isEmpty()) {
                                                        "هنوز هیچ فیش واریزی برای این واحد ثبت نشده است."
                                                    } else {
                                                        "هیچ پرداختی در این دسته‌بندی یافت نشد."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                OutlinedButton(
                                                    onClick = onNewPaymentClick,
                                                    enabled = !isUnitRestricted,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Text(
                                                        text = if (isUnitRestricted) "در انتظار تأیید مدیر" else "ثبت فیش واریز جدید",
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            filteredPayments.take(3).forEach { payment ->
                                                ResidentRecentPaymentItemCard(payment = payment, formatCurrency = formatCurrency)
                                            }
                                        }
                                    }
                                }
                            }

                            else -> {
                                if (currentUnit != null) {
                                    Box(modifier = Modifier.liquidCardEntrance(index = 0)) {
                                        ResidentPersonalQrPassCard(onShowResidentQrClick)
                                    }
                                }

                                if (presenceMapSnapshot != null) {
                                    PresenceMapBannerCard(
                                        snapshot = presenceMapSnapshot,
                                        onOpenPresenceMap = onOpenPresenceMap,
                                        modifier = Modifier.liquidCardEntrance(index = 1)
                                    )
                                }

                                Column(modifier = Modifier.liquidCardEntrance(index = 2)) {
                                    RepairOrdersDashboardBanner(
                                        openOrdersCount = repairOrders.count {
                                            it.status !in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID, RepairOrderStatus.CANCELLED)
                                        },
                                        quotedOrdersCount = repairOrders.count { it.status == RepairOrderStatus.QUOTED },
                                        isManagerMode = false,
                                        onOpenRepairOrders = onViewAllTickets,
                                        onCreateRepairOrder = onNewRepairOrderClick,
                                        createOrderEnabled = !isUnitRestricted,
                                        onOpenSuperappCatalog = onOpenSuperappCatalog
                                    )
                                }

                                if (onOpenEmergencyContacts != null || onOpenHandoverChecklist != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidCardEntrance(index = 3),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (onOpenEmergencyContacts != null) {
                                            OutlinedButton(
                                                onClick = onOpenEmergencyContacts,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("btn_open_emergency_contacts")
                                            ) {
                                                Icon(Icons.Default.LocalPhone, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("دفترچه اضطراری", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        if (onOpenHandoverChecklist != null && currentUnit != null) {
                                            OutlinedButton(
                                                onClick = onOpenHandoverChecklist,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("btn_resident_open_handover")
                                            ) {
                                                Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("چک‌لیست تحویل", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }

                                if (onOpenDocumentsArchive != null) {
                                    OutlinedButton(
                                        onClick = onOpenDocumentsArchive,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_open_documents_archive")
                                    ) {
                                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("اساسنامه و صورت‌جلسات ساختمان", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                if (onOpenProfileUpdateRequest != null && currentUnit != null) {
                                    OutlinedButton(
                                        onClick = onOpenProfileUpdateRequest,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_resident_profile_update_request")
                                    ) {
                                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("درخواست تغییر مشخصات / ارسال مدارک مالکیت", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                Column(modifier = Modifier.liquidCardEntrance(index = 4)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "تابلو اعلانات ساختمان",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (announcements.isNotEmpty()) {
                                            TextButton(
                                                onClick = onViewAllAnnouncements,
                                                modifier = Modifier.testTag("btn_resident_bottom_view_all_announcements")
                                            ) {
                                                Text("مشاهده همه (${PersianDateUtil.formatInt(announcements.size)})", maxLines = 1)
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    if (announcements.isEmpty()) {
                                        LiquidGlassCard(
                                            shape = RoundedCornerShape(16.dp),
                                            tier = GlassTier.SUBTLE,
                                            elevation = 2.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "اطلاعیه‌ای وجود ندارد.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            announcements.take(2).forEach { anc ->
                                                LiquidGlassCard(
                                                    shape = RoundedCornerShape(18.dp),
                                                    tier = GlassTier.CARD,
                                                    elevation = 4.dp,
                                                    pressScale = 0.972f,
                                                    onClick = onViewAllAnnouncements,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(14.dp)) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = anc.title,
                                                                fontWeight = FontWeight.Bold,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            PriorityBadge(anc.priority)
                                                        }
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text(
                                                            text = anc.content,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
