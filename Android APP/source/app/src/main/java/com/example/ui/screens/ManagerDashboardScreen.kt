package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.LocalPhone
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import com.example.data.security.BuildingFinancePolicy
import com.example.ui.components.LocalFloatingChromeInsets
import com.example.ui.components.ManagerFinancePolicySummaryChipRow
import com.example.ui.components.liquidCardEntrance
import com.example.data.model.AnnouncementEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.MaintenanceAutomationSettings
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.SyncState
import com.example.ui.components.LiquidGlassSegmentedBar
import com.example.ui.components.LiquidGlassTabItem
import com.example.ui.components.ManagerFundAnalyticsSection
import com.example.ui.components.ManagerImportantNewsQuickCard
import com.example.ui.components.ManagerMaintenanceCalendarQuickCard
import com.example.ui.components.ManagerNotificationPermissionBanner
import com.example.ui.components.ManagerPendingJoinRequestsCartableCard
import com.example.ui.components.ManagerSmartStatusCard
import com.example.ui.components.PresenceMapBannerCard
import com.example.ui.components.RepairOrdersDashboardBanner
import com.example.ui.components.SyncStatusDashboardCard
import com.example.ui.theme.LocalUiAppearance
import com.example.ui.theme.OnStatusWarningContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import com.example.ui.viewmodel.FinancialSummary
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.util.ManagerNotificationHelper
import com.example.util.PersianDateUtil

@Composable
fun ManagerDashboardScreen(
    building: BuildingEntity?,
    summary: FinancialSummary,
    pendingPayments: List<PaymentReceiptEntity>,
    recentTickets: List<MaintenanceTicketEntity>,
    auditLogs: List<AuditLogEntity>,
    isOnline: Boolean = true,
    syncState: SyncState = SyncState.Idle,
    unsyncedRecordsCount: Int = 0,
    lastSyncTimestamp: Long = 0L,
    isBiometricLockEnabled: Boolean = false,
    onTriggerFirestoreSync: () -> Unit = {},
    isFirestoreSyncing: Boolean = false,
    firestoreSummary: FirestoreSyncSummary? = null,
    onAddExpenseClick: () -> Unit,
    onQrInviteClick: () -> Unit,
    onNewAnnouncementClick: () -> Unit,
    onBuildingSettingsClick: () -> Unit,
    onVisitorLogsClick: () -> Unit = {},
    onGenerateVisitorPassClick: () -> Unit = {},
    onTriggerSync: () -> Unit = {},
    onOpenSyncDashboard: () -> Unit = {},
    onOpenNetworkDiagnostics: (() -> Unit)? = null,
    offlineQueueCount: Int = 0,
    activeSyncError: String? = null,
    isRetryingQueue: Boolean = false,
    onRetryOfflineQueue: (() -> Unit)? = null,
    onApprovePayment: (String) -> Unit,
    onReviewPayment: (PaymentReceiptEntity) -> Unit,
    onReviewTicket: (MaintenanceTicketEntity) -> Unit,
    onViewAllPayments: () -> Unit,
    onViewAllTickets: () -> Unit,
    formatCurrency: (Long) -> String,
    units: List<UnitEntity> = emptyList(),
    pendingUnits: List<UnitEntity> = emptyList(),
    onApproveMembership: (unitId: String, unitNumber: Int, residentName: String) -> Unit = { _, _, _ -> },
    onRejectMembership: (unitId: String, unitNumber: Int, residentName: String) -> Unit = { _, _, _ -> },
    onAddUnitClick: () -> Unit = {},
    onViewAllUnits: () -> Unit = {},
    onOpenScannerClick: () -> Unit = {},
    repairOrders: List<RepairOrderEntity> = emptyList(),
    onCreateRepairOrderClick: () -> Unit = {},
    presenceMapSnapshot: PresenceMapSnapshot? = null,
    onOpenPresenceMap: () -> Unit = {},
    onOpenFullAuditLogs: () -> Unit = {},
    expenses: List<ExpenseEntity> = emptyList(),
    payments: List<PaymentReceiptEntity> = emptyList(),
    announcements: List<AnnouncementEntity> = emptyList(),
    onOpenAnnouncements: () -> Unit = {},
    financePolicy: BuildingFinancePolicy? = null,
    onEditFinancePolicy: () -> Unit = {},
    activePollsCount: Int = 0,
    unreadMessagesCount: Int = 0,
    onOpenPolls: () -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onOpenEmergencyContacts: (() -> Unit)? = null,
    onOpenDocumentsArchive: (() -> Unit)? = null,
    dueServicesCount: Int = 0,
    expiringWarrantiesCount: Int = 0,
    scheduledServices: List<ScheduledServiceEntity> = emptyList(),
    maintenanceSettings: MaintenanceAutomationSettings = MaintenanceAutomationSettings(),
    onOpenMaintenanceCalendar: (() -> Unit)? = null,
    onOpenMaintenanceReminderSettings: (() -> Unit)? = null,
    onOpenSuperappCatalog: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val managerTabs = remember {
        listOf(
            LiquidGlassTabItem(label = "خلاصه", testTag = "manager_dashboard_tab_overview"),
            LiquidGlassTabItem(label = "مالی و نمودار", testTag = "manager_dashboard_tab_finance"),
            LiquidGlassTabItem(label = "عملیات", testTag = "manager_dashboard_tab_operations")
        )
    }
    var dashboardTab by remember { mutableIntStateOf(0) }
    var hasNotificationPermission by remember {
        mutableStateOf(ManagerNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || ManagerNotificationHelper.hasNotificationPermission(context)
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = androidx.compose.ui.Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1120.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = (28.dp + LocalFloatingChromeInsets.current.bottomPadding).coerceAtLeast(80.dp)
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    ManagerNotificationPermissionBanner(
                        onEnableNotificationsClick = {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    )
                }
            }

            if (pendingUnits.isNotEmpty()) {
                item {
                    ManagerPendingJoinRequestsCartableCard(
                        pendingUnits = pendingUnits,
                        onApproveUnit = { unit ->
                            onApproveMembership(unit.id, unit.unitNumber, unit.residentName)
                        },
                        onRejectUnit = { unit ->
                            onRejectMembership(unit.id, unit.unitNumber, unit.residentName)
                        },
                        onOpenUnitsCartable = onViewAllUnits
                    )
                }
            }

            if (units.isEmpty()) {
                item {
                    com.example.ui.components.LiquidGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        tier = com.example.ui.components.GlassTier.CARD,
                        accentTint = MaterialTheme.colorScheme.primary,
                        elevation = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidCardEntrance(index = 0)
                            .testTag("empty_building_quickstart_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "راهنمای شروع سریع راه‌اندازی ساختمان",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Text(
                                text = "برای تکمیل راه‌اندازی «${building?.name?.ifBlank { "مجتمع شما" } ?: "مجتمع شما"}»، این گام‌ها را انجام دهید:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                androidx.compose.material3.Button(
                                    onClick = onAddUnitClick,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_quickstart_add_unit")
                                ) {
                                    Text("۱. افزودن واحد", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = onEditFinancePolicy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_quickstart_bank_policy")
                                ) {
                                    Text("۲. ثبت شبا و کارت", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onQrInviteClick,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_quickstart_qr_invite")
                                ) {
                                    Text("۳. دعوت با QR", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = onNewAnnouncementClick,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("۴. اولین اطلاعیه", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            item {
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidCardEntrance(index = 0),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1.3f)) {
                            ManagerHeroCard(building, summary, formatCurrency)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatCard(
                                title = "کل درآمد تأییدشده",
                                value = formatCurrency(summary.totalApprovedIncome),
                                icon = Icons.Default.Payments,
                                color = StatusSuccess,
                                modifier = Modifier.fillMaxWidth()
                            )
                            StatCard(
                                title = "مجموع هزینه‌های جاری",
                                value = formatCurrency(summary.totalExpenses),
                                icon = Icons.Default.MoneyOff,
                                color = StatusWarning,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.liquidCardEntrance(index = 0),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ManagerHeroCard(building, summary, formatCurrency)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidCardEntrance(index = 1),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatCard(
                                title = "کل درآمد تأییدشده",
                                value = formatCurrency(summary.totalApprovedIncome),
                                icon = Icons.Default.Payments,
                                color = StatusSuccess,
                                modifier = Modifier.weight(1f)
                            )
                            StatCard(
                                title = "مجموع هزینه‌های جاری",
                                value = formatCurrency(summary.totalExpenses),
                                icon = Icons.Default.MoneyOff,
                                color = StatusWarning,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.liquidCardEntrance(index = 2)) {
                    Text(
                        text = "دسترسی سریع مدیر",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    QuickActionButton(
                        icon = Icons.Default.Add,
                        label = "ثبت هزینه",
                        onClick = onAddExpenseClick,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionButton(
                        icon = Icons.Default.QrCode,
                        label = "کد دعوت QR",
                        onClick = onQrInviteClick,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionButton(
                        icon = Icons.Default.Campaign,
                        label = "اطلاعیه",
                        onClick = onNewAnnouncementClick,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionButton(
                        icon = Icons.Default.Settings,
                        label = "تنظیمات",
                        onClick = onBuildingSettingsClick,
                        modifier = Modifier.weight(1f)
                    )
                }
                }
            }

            item {
                LiquidGlassSegmentedBar(
                    items = managerTabs,
                    selectedIndex = dashboardTab,
                    onSelect = { dashboardTab = it },
                    modifier = Modifier.liquidCardEntrance(index = 3)
                )
            }

            item(key = "manager_dashboard_tab_content") {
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
                    label = "manager_dashboard_tab_transition"
                ) { activeTab ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (activeTab) {
                            0 -> {
                                val debtorUnits = remember(units) { units.filter { it.currentDebt > 0L } }
                                val openTickets = remember(recentTickets) {
                                    recentTickets.filter {
                                        val st = it.status.uppercase()
                                        !st.contains("RESOLV") && !st.contains("CLOSED")
                                    }
                                }
                                val urgentTickets = remember(openTickets) {
                                    openTickets.count { it.priority.uppercase() in listOf("HIGH", "URGENT", "CRITICAL") }
                                }
                                ManagerSmartStatusCard(
                                    debtorUnitsCount = debtorUnits.size,
                                    totalOverdueDebt = debtorUnits.sumOf { it.currentDebt },
                                    openTicketsCount = openTickets.size,
                                    urgentTicketsCount = urgentTickets,
                                    dueServicesCount = dueServicesCount,
                                    expiringWarrantiesCount = expiringWarrantiesCount,
                                    pendingPaymentsCount = pendingPayments.size,
                                    formatCurrency = formatCurrency,
                                    onOpenFinance = onViewAllPayments,
                                    onOpenTickets = onViewAllTickets,
                                    modifier = Modifier.liquidCardEntrance(index = 0)
                                )

                                if (onOpenMaintenanceCalendar != null && onOpenMaintenanceReminderSettings != null &&
                                    maintenanceSettings.enableInAppMaintenanceBanner
                                ) {
                                    ManagerMaintenanceCalendarQuickCard(
                                        services = scheduledServices,
                                        settings = maintenanceSettings,
                                        onOpenCalendar = onOpenMaintenanceCalendar,
                                        onOpenReminderSettings = onOpenMaintenanceReminderSettings,
                                        modifier = Modifier.liquidCardEntrance(index = 1)
                                    )
                                }

                                ManagerImportantNewsQuickCard(
                                    announcements = announcements,
                                    onPublishAnnouncementClick = onNewAnnouncementClick,
                                    onOpenAnnouncementsBoard = onOpenAnnouncements,
                                    modifier = Modifier.liquidCardEntrance(index = 2)
                                )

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
                                            .testTag("btn_manager_open_polls")
                                    ) {
                                        Icon(Icons.Default.HowToVote, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (activePollsCount > 0) "نظرسنجی (${PersianDateUtil.formatInt(activePollsCount)})" else "نظرسنجی مصوبات",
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
                                            .testTag("btn_manager_open_messages")
                                    ) {
                                        Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (unreadMessagesCount > 0) "گفتگو (${PersianDateUtil.formatInt(unreadMessagesCount)} جدید)" else "گفتگوی مستقیم",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (isWide) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidCardEntrance(index = 4),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            PendingPaymentsPreviewSection(
                                                pendingPayments = pendingPayments,
                                                formatCurrency = formatCurrency,
                                                onApprovePayment = onApprovePayment,
                                                onReviewPayment = onReviewPayment,
                                                onViewAllPayments = onViewAllPayments
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            RecentTicketsPreviewSection(
                                                recentTickets = recentTickets,
                                                onReviewTicket = onReviewTicket,
                                                onViewAllTickets = onViewAllTickets
                                            )
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.liquidCardEntrance(index = 4),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        PendingPaymentsPreviewSection(
                                            pendingPayments = pendingPayments,
                                            formatCurrency = formatCurrency,
                                            onApprovePayment = onApprovePayment,
                                            onReviewPayment = onReviewPayment,
                                            onViewAllPayments = onViewAllPayments
                                        )
                                        RecentTicketsPreviewSection(
                                            recentTickets = recentTickets,
                                            onReviewTicket = onReviewTicket,
                                            onViewAllTickets = onViewAllTickets
                                        )
                                    }
                                }
                            }

                            1 -> {
                                Column(modifier = Modifier.liquidCardEntrance(index = 0)) {
                                    ManagerFundAnalyticsSection(
                                        summary = summary,
                                        payments = payments,
                                        expenses = expenses,
                                        formatCurrency = formatCurrency
                                    )
                                }

                                if (financePolicy != null) {
                                    Column(modifier = Modifier.liquidCardEntrance(index = 1)) {
                                        ManagerFinancePolicySummaryChipRow(
                                            policy = financePolicy,
                                            onEditPolicyClick = onEditFinancePolicy
                                        )
                                    }
                                }

                                Column(modifier = Modifier.liquidCardEntrance(index = 2)) {
                                    ManagerUnitsOverviewCard(
                                        units = units,
                                        formatCurrency = formatCurrency,
                                        onAddUnitClick = onAddUnitClick,
                                        onViewAllUnits = onViewAllUnits,
                                        pendingUnitsCount = units.count { it.membershipStatus.equals("Pending", ignoreCase = true) }
                                    )
                                }
                            }

                            else -> {
                                Column(modifier = Modifier.liquidCardEntrance(index = 0)) {
                                    SyncStatusDashboardCard(
                                        isOnline = isOnline,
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

                                if (isWide) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidCardEntrance(index = 1),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            ManagerScannerQuickCard(onOpenScannerClick)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            ManagerVisitorQuickCard(onVisitorLogsClick, onGenerateVisitorPassClick)
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.liquidCardEntrance(index = 1),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        ManagerScannerQuickCard(onOpenScannerClick)
                                        ManagerVisitorQuickCard(onVisitorLogsClick, onGenerateVisitorPassClick)
                                    }
                                }

                                if (presenceMapSnapshot != null) {
                                    PresenceMapBannerCard(
                                        snapshot = presenceMapSnapshot,
                                        onOpenPresenceMap = onOpenPresenceMap,
                                        modifier = Modifier.liquidCardEntrance(index = 2)
                                    )
                                }

                                Column(modifier = Modifier.liquidCardEntrance(index = 3)) {
                                    RepairOrdersDashboardBanner(
                                        openOrdersCount = repairOrders.count {
                                            it.status !in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID, RepairOrderStatus.CANCELLED)
                                        },
                                        quotedOrdersCount = repairOrders.count { it.status == RepairOrderStatus.QUOTED },
                                        isManagerMode = true,
                                        onOpenRepairOrders = onViewAllTickets,
                                        onCreateRepairOrder = onCreateRepairOrderClick,
                                        onOpenSuperappCatalog = onOpenSuperappCatalog
                                    )
                                }

                                if (onOpenMaintenanceCalendar != null && onOpenMaintenanceReminderSettings != null) {
                                    ManagerMaintenanceCalendarQuickCard(
                                        services = scheduledServices,
                                        settings = maintenanceSettings,
                                        onOpenCalendar = onOpenMaintenanceCalendar,
                                        onOpenReminderSettings = onOpenMaintenanceReminderSettings,
                                        modifier = Modifier.liquidCardEntrance(index = 4)
                                    )
                                }

                                if (onOpenEmergencyContacts != null) {
                                    OutlinedButton(
                                        onClick = onOpenEmergencyContacts,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_open_emergency_contacts")
                                    ) {
                                        Icon(Icons.Default.LocalPhone, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "دفترچه تلفن اضطراری و شماره تعمیرکاران ساختمان",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
                                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "آرشیو اساسنامه و صورت‌جلسات هیئت‌مدیره",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                BuildingSpecsOverviewCard(
                                    building = building,
                                    onBuildingSettingsClick = onBuildingSettingsClick
                                )

                                RecentAuditLogsSection(auditLogs = auditLogs, onOpenFullAuditLogs = onOpenFullAuditLogs)
                            }
                        }
                    }
                }
            }
        }
    }
}
