package com.example.ui.navigation

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AnnouncementEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.AccountingEnhancementsStore
import com.example.data.repository.AnnouncementExtrasStore
import com.example.data.sync.AnnouncementExtrasCloudSync
import com.example.data.repository.BuildingOperationsStore
import com.example.data.repository.CommunityHubStore
import com.example.data.repository.MaintenanceAutomationSettings
import com.example.data.repository.MaintenanceEnhancementsStore
import com.example.data.repository.MaintenanceNotificationHelper
import com.example.data.repository.OverdueReminderRule
import com.example.data.repository.OverdueReminderStore
import com.example.data.repository.WarrantyStatus
import com.example.data.security.BuildingFinancePolicy
import com.example.data.security.BuildingFinancePolicyStore
import com.example.data.sync.CommunityAndFinanceCloudSync
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.OperationsAndAccountingCloudSync
import com.example.data.sync.SyncState
import com.example.ui.components.AppModalDialogsState
import com.example.ui.screens.BuildingManagementScreen
import com.example.ui.screens.ManagerAnnouncementsScreen
import com.example.ui.screens.ManagerDashboardScreen
import com.example.ui.screens.ManagerFinanceScreen
import com.example.ui.screens.ManagerTicketsScreen
import com.example.ui.screens.ManagerUnitsScreen
import com.example.ui.screens.ResidentDashboardScreen
import com.example.ui.screens.ResidentPaymentsScreen
import com.example.ui.screens.ResidentTicketsScreen
import com.example.ui.screens.TechnicianDashboardScreen
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.FinancialSummary
import com.example.ui.viewmodel.ManagerQrState
import com.example.ui.viewmodel.ManagerTab
import com.example.ui.viewmodel.PresenceMapSnapshot
import com.example.ui.viewmodel.ResidentTab
import com.example.ui.viewmodel.TechnicianTab
import com.example.ui.viewmodel.UserRole
import com.example.util.AnnouncementNotificationHelper
import com.example.util.CsvExcelExporter
import com.example.util.DebtReminderHelper
import com.example.util.OverdueReminderEngine
import com.example.util.PersianDateUtil
import com.example.util.ScheduledServiceStatus
import com.example.util.TicketingIntelligenceEngine

private data class RoleNavigationDestination(
    val role: UserRole,
    val managerTab: ManagerTab,
    val residentTab: ResidentTab,
    val technicianTab: TechnicianTab
)

@Composable
fun AppRoleDashboardContent(
    viewModel: BuildingViewModel,
    currentRole: UserRole,
    managerTab: ManagerTab,
    residentTab: ResidentTab,
    technicianTab: TechnicianTab,
    building: BuildingEntity?,
    chargeRule: ChargeRuleEntity?,
    units: List<UnitEntity>,
    pendingUnits: List<UnitEntity>,
    expenses: List<ExpenseEntity>,
    payments: List<PaymentReceiptEntity>,
    pendingPayments: List<PaymentReceiptEntity>,
    tickets: List<MaintenanceTicketEntity>,
    repairOrders: List<RepairOrderEntity>,
    announcements: List<AnnouncementEntity>,
    auditLogs: List<AuditLogEntity>,
    financialSummary: FinancialSummary,
    currentResidentUnit: UnitEntity?,
    currentResidentPayments: List<PaymentReceiptEntity>,
    currentResidentTickets: List<MaintenanceTicketEntity>,
    currentResidentRepairOrders: List<RepairOrderEntity>,
    technicians: List<TechnicianEntity>,
    currentTechnician: TechnicianEntity?,
    currentTechnicianNotifications: List<TechnicianNotificationEntity>,
    pendingTechnicianOffers: List<TechnicianNotificationEntity>,
    activeTechnicianOrders: List<RepairOrderEntity>,
    isManagerOnline: Boolean,
    syncState: SyncState,
    unsyncedRecordsCount: Int,
    lastSyncTimestamp: Long,
    isBiometricDashboardLockEnabled: Boolean,
    isFirestoreSyncing: Boolean,
    firestoreSyncSummary: FirestoreSyncSummary?,
    managerQrState: ManagerQrState?,
    presenceMapSnapshot: PresenceMapSnapshot,
    onOpenPresenceMap: () -> Unit,
    dialogState: AppModalDialogsState,
    onDialogStateChange: (AppModalDialogsState) -> Unit,
    currentFinancialPeriod: FinancialPeriodEntity? = null,
    financePolicyStore: BuildingFinancePolicyStore? = null,
    communityHubStore: CommunityHubStore? = null,
    accountingStore: AccountingEnhancementsStore? = null,
    operationsStore: BuildingOperationsStore? = null,
    announcementExtrasStore: AnnouncementExtrasStore? = null,
    overdueReminderStore: OverdueReminderStore? = null,
    maintenanceEnhancementsStore: MaintenanceEnhancementsStore? = null,
    initialCommunityBoardMode: Int = 0,
    onConsumeCommunityBoardMode: () -> Unit = {},
    initialTicketsSection: Int = 0,
    onConsumeTicketsSection: () -> Unit = {}
) {
    val context = LocalContext.current
    val scheduledServices by viewModel.scheduledServices.collectAsStateWithLifecycle()
    val sharedBuildingTickets by viewModel.sharedBuildingTickets.collectAsStateWithLifecycle()
    val serviceOffers by viewModel.serviceOffers.collectAsStateWithLifecycle()
    val isCloudConnected by viewModel.isCloudConnected.collectAsStateWithLifecycle()
    val pendingOfflineQueueCount by viewModel.pendingOfflineSyncCount.collectAsStateWithLifecycle()
    val activeSyncError by viewModel.activeSyncError.collectAsStateWithLifecycle()
    val isOfflineQueueFlushing by viewModel.isOfflineQueueFlushing.collectAsStateWithLifecycle()
    val deviceLocation by viewModel.deviceLocation.collectAsStateWithLifecycle()
    val isLiveGpsSharingEnabled by viewModel.isLiveGpsSharingEnabled.collectAsStateWithLifecycle()
    val financePolicy = if (financePolicyStore != null) {
        financePolicyStore.policyFlow.collectAsStateWithLifecycle().value
    } else {
        BuildingFinancePolicy()
    }
    val polls = if (communityHubStore != null) {
        communityHubStore.polls.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }
    val directMessages = if (communityHubStore != null) {
        communityHubStore.messages.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }
    val threadSummaries = remember(directMessages, communityHubStore) {
        communityHubStore?.buildThreadSummaries(directMessages).orEmpty()
    }
    val activePollsCount = remember(polls) { polls.count { !it.isClosed } }
    val unreadManagerMessages = remember(threadSummaries) { threadSummaries.sumOf { it.unreadForManager } }
    val unreadResidentMessages = remember(directMessages, currentResidentUnit?.id) {
        directMessages.count { !it.isReadByResident && (currentResidentUnit == null || it.unitId == currentResidentUnit.id) }
    }
    val debtSplits = if (accountingStore != null) {
        accountingStore.debtSplits.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }
    val reserveFund = if (accountingStore != null) {
        accountingStore.reserveFund.collectAsStateWithLifecycle().value
    } else {
        null
    }
    val announcementExtras = if (announcementExtrasStore != null) {
        announcementExtrasStore.extrasMap.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }
    val overdueReminderRule = if (overdueReminderStore != null) {
        overdueReminderStore.rule.collectAsStateWithLifecycle().value
    } else {
        OverdueReminderRule()
    }
    val overdueReminderLogs = if (overdueReminderStore != null) {
        overdueReminderStore.logs.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }
    val warranties = if (maintenanceEnhancementsStore != null) {
        maintenanceEnhancementsStore.warranties.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }
    val technicianReviews = if (maintenanceEnhancementsStore != null) {
        maintenanceEnhancementsStore.reviews.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }
    val technicianResumes = if (maintenanceEnhancementsStore != null) {
        maintenanceEnhancementsStore.resumes.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }
    val jobPhotos = if (maintenanceEnhancementsStore != null) {
        maintenanceEnhancementsStore.jobPhotos.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }
    val maintenanceSettings = if (maintenanceEnhancementsStore != null) {
        maintenanceEnhancementsStore.settings.collectAsStateWithLifecycle().value
    } else {
        MaintenanceAutomationSettings()
    }
    val dueScheduledServicesCount = remember(scheduledServices, maintenanceSettings.serviceReminderDaysBefore) {
        val leadDays = maintenanceSettings.serviceReminderDaysBefore
        scheduledServices.count {
            val st = TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = leadDays)
            st == ScheduledServiceStatus.OVERDUE || st == ScheduledServiceStatus.DUE_SOON
        }
    }
    val overdueScheduledServicesCount = remember(scheduledServices, maintenanceSettings.serviceReminderDaysBefore) {
        val leadDays = maintenanceSettings.serviceReminderDaysBefore
        scheduledServices.count {
            TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = leadDays) == ScheduledServiceStatus.OVERDUE
        }
    }
    var overdueAlertShownForBuilding by remember(building?.id) { mutableStateOf(false) }
    LaunchedEffect(currentRole, building?.id, overdueScheduledServicesCount) {
        if (currentRole == UserRole.MANAGER && building?.id != null && !overdueAlertShownForBuilding && overdueScheduledServicesCount > 0) {
            overdueAlertShownForBuilding = true
            viewModel.showMessage("${PersianDateUtil.formatInt(overdueScheduledServicesCount)} سرویس دوره‌ای موعدگذشته نیاز به صدور سفارش تعمیر دارد.")
        }
    }
    var dirQuery by remember { mutableStateOf("") }
    var dirCategory by remember { mutableStateOf("ALL") }
    var dirLimit by remember { mutableIntStateOf(25) }
    val directoryTechniciansFlow = remember(viewModel, dirQuery, dirCategory, dirLimit) {
        viewModel.searchTechniciansPagedFlow(
            query = dirQuery,
            statusFilter = "ALL",
            category = dirCategory,
            limit = dirLimit,
            offset = 0
        )
    }
    val directoryFilteredCountFlow = remember(viewModel, dirQuery, dirCategory) {
        viewModel.countTechniciansFilteredFlow(
            query = dirQuery,
            statusFilter = "ALL",
            category = dirCategory
        )
    }
    val directoryTechnicians by directoryTechniciansFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val directoryFilteredCount by directoryFilteredCountFlow.collectAsStateWithLifecycle(initialValue = technicians.size)
    val directoryOnlineCount = remember(technicians) { technicians.count { it.isOnline } }
    val expiringWarrantiesCount = remember(warranties, maintenanceSettings.warrantyAlertDaysBefore) {
        val today = PersianDateUtil.currentJalaliDate()
        warranties.count { it.evaluateStatus(today, maintenanceSettings.warrantyAlertDaysBefore) != WarrantyStatus.ACTIVE }
    }
    val overdueReminderCandidates = remember(
        building?.id, building?.name, units, expenses, financePolicy,
        overdueReminderRule, debtSplits, overdueReminderLogs, overdueReminderStore
    ) {
        OverdueReminderEngine.evaluateCandidates(
            buildingId = building?.id.orEmpty(),
            buildingName = building?.name.orEmpty(),
            units = units,
            expenses = expenses,
            policy = financePolicy,
            rule = overdueReminderRule,
            debtSplits = debtSplits,
            store = overdueReminderStore,
            formatCurrency = { viewModel.formatCurrency(it) }
        )
    }
    val residentExpenseHighlights = remember(expenses, units.size, overdueReminderRule.includeRecentBuildingExpenses) {
        if (overdueReminderRule.includeRecentBuildingExpenses) {
            OverdueReminderEngine.computeExpenseHighlights(expenses, units.size.coerceAtLeast(1), 2)
        } else {
            emptyList()
        }
    }
    val residentOverdueDays = remember(financePolicy) {
        (PersianDateUtil.currentJalaliDate().day - financePolicy.paymentDueDayOfMonth.coerceIn(1, 29)).coerceAtLeast(0)
    }
    val residentOverdueLateFee = remember(currentResidentUnit?.currentDebt, financePolicy, overdueReminderRule.includeLateFeeEstimate) {
        val debt = currentResidentUnit?.currentDebt ?: 0L
        if (debt > 0L && overdueReminderRule.includeLateFeeEstimate) financePolicy.calculateLateFee(debt) else 0L
    }
    val showResidentOverdueBanner = remember(currentResidentUnit?.currentDebt, overdueReminderRule, financePolicy) {
        val debt = currentResidentUnit?.currentDebt ?: 0L
        overdueReminderRule.enabled && debt > 0L && debt >= overdueReminderRule.minDebtThreshold
    }
    val residentVisibleActiveAnnouncements = remember(announcements, announcementExtras, currentResidentUnit, debtSplits) {
        val today = com.example.util.PersianDateUtil.currentJalaliDate()
        announcements.filter { ann ->
            val ext = announcementExtras[ann.id]
            (ext == null || (ext.matchesUnit(currentResidentUnit, debtSplits) && !ext.isExpired(today)))
        }.sortedWith(
            compareByDescending<AnnouncementEntity> { announcementExtras[it.id]?.isPinned == true }
                .thenByDescending { it.createdTimestamp }
        )
    }
    var communityBoardMode by remember { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(initialCommunityBoardMode) {
        if (initialCommunityBoardMode > 0) {
            communityBoardMode = initialCommunityBoardMode
            onConsumeCommunityBoardMode()
        }
    }
    var localTicketsSection by remember { mutableStateOf(0) }
    val effectiveTicketsSection = if (localTicketsSection > 0) localTicketsSection else initialTicketsSection

    val destination = RoleNavigationDestination(
        role = currentRole,
        managerTab = managerTab,
        residentTab = residentTab,
        technicianTab = technicianTab
    )

    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            (fadeIn(animationSpec = tween(210)) +
                slideInHorizontally(animationSpec = tween(220)) { width -> width / 18 })
                .togetherWith(fadeOut(animationSpec = tween(140)))
        },
        label = "RoleDashboardNavigationTransition"
    ) { target ->
        when (target.role) {
            UserRole.MANAGER -> when (target.managerTab) {
                ManagerTab.DASHBOARD -> ManagerDashboardScreen(
                building = building,
                summary = financialSummary,
                pendingPayments = pendingPayments,
                recentTickets = tickets,
                auditLogs = auditLogs,
                isOnline = isManagerOnline,
                syncState = syncState,
                unsyncedRecordsCount = unsyncedRecordsCount,
                lastSyncTimestamp = lastSyncTimestamp,
                isBiometricLockEnabled = isBiometricDashboardLockEnabled,
                onTriggerFirestoreSync = { viewModel.triggerFirestoreSync() },
                isFirestoreSyncing = isFirestoreSyncing,
                firestoreSummary = firestoreSyncSummary,
                onAddExpenseClick = { onDialogStateChange(dialogState.copy(showAddExpenseDialog = true)) },
                onQrInviteClick = { viewModel.selectManagerTab(ManagerTab.BUILDING_MGMT) },
                onNewAnnouncementClick = { onDialogStateChange(dialogState.copy(showNewAnnouncementDialog = true)) },
                onBuildingSettingsClick = { viewModel.selectManagerTab(ManagerTab.BUILDING_MGMT) },
                onVisitorLogsClick = { onDialogStateChange(dialogState.copy(showVisitorManagementDialog = true)) },
                onGenerateVisitorPassClick = { onDialogStateChange(dialogState.copy(showVisitorPassQrDialog = true)) },
                onTriggerSync = { viewModel.triggerBidirectionalSync() },
                onOpenSyncDashboard = { onDialogStateChange(dialogState.copy(showServerStatusDialog = true)) },
                onOpenNetworkDiagnostics = { onDialogStateChange(dialogState.copy(showNetworkDiagnosticsDialog = true)) },
                offlineQueueCount = pendingOfflineQueueCount,
                activeSyncError = activeSyncError,
                isRetryingQueue = isOfflineQueueFlushing,
                onRetryOfflineQueue = { viewModel.retryOfflineSyncQueue(context) },
                onApprovePayment = { viewModel.approvePayment(it) },
                onReviewPayment = { onDialogStateChange(dialogState.copy(reviewingPayment = it)) },
                onReviewTicket = { onDialogStateChange(dialogState.copy(reviewingTicket = it)) },
                onViewAllPayments = { viewModel.selectManagerTab(ManagerTab.FINANCE) },
                onViewAllTickets = { viewModel.selectManagerTab(ManagerTab.TICKETS) },
                formatCurrency = { viewModel.formatCurrency(it) },
                units = units,
                pendingUnits = pendingUnits,
                onApproveMembership = { id, num, name -> viewModel.approveMembership(id, num, name) },
                onRejectMembership = { id, num, name -> viewModel.rejectMembership(id, num, name) },
                onAddUnitClick = { onDialogStateChange(dialogState.copy(showAddUnitDialog = true)) },
                onViewAllUnits = { viewModel.selectManagerTab(ManagerTab.UNITS) },
                onOpenScannerClick = { onDialogStateChange(dialogState.copy(showManagerAccessScanner = true)) },
                repairOrders = repairOrders,
                onCreateRepairOrderClick = { onDialogStateChange(dialogState.copy(showCreateRepairOrderDialog = true)) },
                presenceMapSnapshot = presenceMapSnapshot,
                onOpenPresenceMap = onOpenPresenceMap,
                onOpenFullAuditLogs = { viewModel.selectManagerTab(ManagerTab.BUILDING_MGMT) },
                expenses = expenses,
                payments = payments,
                announcements = announcements,
                onOpenAnnouncements = {
                    communityBoardMode = 0
                    viewModel.selectManagerTab(ManagerTab.ANNOUNCEMENTS)
                },
                financePolicy = financePolicy,
                onEditFinancePolicy = { onDialogStateChange(dialogState.copy(showFinancePolicyDialog = true)) },
                activePollsCount = activePollsCount,
                unreadMessagesCount = unreadManagerMessages,
                onOpenPolls = {
                    communityBoardMode = 2
                    viewModel.selectManagerTab(ManagerTab.ANNOUNCEMENTS)
                },
                onOpenMessages = {
                    communityBoardMode = 3
                    viewModel.selectManagerTab(ManagerTab.ANNOUNCEMENTS)
                },
                onOpenEmergencyContacts = if (operationsStore != null) {
                    { onDialogStateChange(dialogState.copy(showEmergencyContactsDialog = true)) }
                } else null,
                onOpenDocumentsArchive = if (operationsStore != null) {
                    { onDialogStateChange(dialogState.copy(showDocumentsArchiveDialog = true)) }
                } else null,
                dueServicesCount = dueScheduledServicesCount,
                expiringWarrantiesCount = expiringWarrantiesCount,
                scheduledServices = scheduledServices,
                maintenanceSettings = maintenanceSettings,
                onOpenMaintenanceCalendar = {
                    localTicketsSection = 2
                    viewModel.selectManagerTab(ManagerTab.TICKETS)
                },
                onOpenMaintenanceReminderSettings = if (maintenanceEnhancementsStore != null) {
                    { onDialogStateChange(dialogState.copy(showMaintenanceReminderSettingsDialog = true)) }
                } else null,
                onOpenSuperappCatalog = { onDialogStateChange(dialogState.copy(showSuperappCatalogDialog = true)) }
            )
            ManagerTab.FINANCE -> {
                val activeUnits = remember(units) {
                    units.filter {
                        val s = it.membershipStatus.uppercase()
                        s == "ACTIVE" || s == "APPROVED"
                    }
                }
                val estimatedCycleTotal = remember(activeUnits, building, chargeRule) {
                    activeUnits.sumOf { viewModel.calculateMonthlyChargeAmount(it) }
                }
                ManagerFinanceScreen(
                    expenses = expenses,
                    payments = payments,
                    onAddExpenseClick = { onDialogStateChange(dialogState.copy(showAddExpenseDialog = true)) },
                    onDeleteExpense = { viewModel.deleteExpense(it) },
                    onApprovePayment = { viewModel.approvePayment(it) },
                    onReviewPayment = { onDialogStateChange(dialogState.copy(reviewingPayment = it)) },
                    formatCurrency = { viewModel.formatCurrency(it) },
                    summary = financialSummary,
                    currentPeriod = currentFinancialPeriod,
                    activeUnitsCount = activeUnits.size,
                    estimatedCycleChargeTotal = estimatedCycleTotal,
                    onIssueCycleCharges = { periodLabel ->
                        viewModel.issueCycleCharges(periodLabel)
                        val bldId = building?.id.orEmpty()
                        accountingStore?.markMonthlyChargeIssued(bldId)?.let { updated ->
                            OperationsAndAccountingCloudSync.pushReserveFund(context, bldId, updated)
                        }
                    },
                    onOpenPeriodSettings = {
                        onDialogStateChange(dialogState.copy(showBuildingSettingsDialog = true, buildingSettingsInitialTab = 2))
                    },
                    onShareReport = {
                        onDialogStateChange(dialogState.copy(showShareFinanceReportDialog = true))
                    },
                    units = units,
                    calculateMonthlyCharge = { viewModel.calculateMonthlyChargeAmount(it) },
                    onSubmitBankReceiptForUnit = { unitId ->
                        onDialogStateChange(
                            dialogState.copy(
                                showNewPaymentDialog = true,
                                preselectedPaymentUnitId = unitId
                            )
                        )
                    },
                    financePolicy = financePolicy,
                    onEditFinancePolicy = {
                        onDialogStateChange(dialogState.copy(showBuildingSettingsDialog = true, buildingSettingsInitialTab = 3))
                    },
                    onSendSmsReminder = { unit, _ ->
                        val msg = DebtReminderHelper.buildReminderMessage(
                            buildingName = building?.name.orEmpty(),
                            unit = unit,
                            policy = financePolicy,
                            formatCurrency = { viewModel.formatCurrency(it) }
                        )
                        DebtReminderHelper.openSmsReminder(context, unit.residentPhone, msg)
                    },
                    onShareReminder = { unit, _ ->
                        val msg = DebtReminderHelper.buildReminderMessage(
                            buildingName = building?.name.orEmpty(),
                            unit = unit,
                            policy = financePolicy,
                            formatCurrency = { viewModel.formatCurrency(it) }
                        )
                        DebtReminderHelper.shareReminderText(context, msg)
                    },
                    onOpenRecurringExpenses = if (accountingStore != null) {
                        { onDialogStateChange(dialogState.copy(showRecurringExpensesDialog = true)) }
                    } else null,
                    debtSplits = debtSplits,
                    onOpenUnitStatement = { unit ->
                        onDialogStateChange(dialogState.copy(statementUnit = unit))
                    },
                    onEditDebtSplit = if (accountingStore != null) {
                        { unit -> onDialogStateChange(dialogState.copy(debtSplitUnit = unit)) }
                    } else null,
                    reserveFund = reserveFund,
                    onEditReserveFund = if (accountingStore != null) {
                        { onDialogStateChange(dialogState.copy(showReserveFundDialog = true)) }
                    } else null,
                    onApplyLateFees = if (accountingStore != null) {
                        {
                            val bldId = building?.id.orEmpty()
                            val eligible = units.filter { financePolicy.calculateLateFee(it.currentDebt) > 0L }
                            if (eligible.isNotEmpty()) {
                                var totalAdded = 0L
                                eligible.forEach { u ->
                                    val fee = financePolicy.calculateLateFee(u.currentDebt)
                                    totalAdded += fee
                                    viewModel.updateUnitDetails(u.copy(currentDebt = u.currentDebt + fee))
                                }
                                val updated = accountingStore.markLateFeesApplied(bldId)
                                OperationsAndAccountingCloudSync.pushReserveFund(context, bldId, updated)
                                viewModel.showMessage("جریمه دیرکرد برای ${eligible.size} واحد به مبلغ کل ${viewModel.formatCurrency(totalAdded)} اعمال شد.")
                            }
                        }
                    } else null,
                    onSendBulkSms = {
                        if (overdueReminderStore != null && overdueReminderCandidates.isNotEmpty()) {
                            val opened = OverdueReminderEngine.openBulkSmsForCandidates(
                                context = context,
                                buildingId = building?.id.orEmpty(),
                                buildingName = building?.name.orEmpty(),
                                candidates = overdueReminderCandidates,
                                policy = financePolicy,
                                rule = overdueReminderRule,
                                expenses = expenses,
                                store = overdueReminderStore,
                                formatCurrency = { viewModel.formatCurrency(it) }
                            )
                            if (opened) {
                                viewModel.showMessage("اپلیکیشن پیامک گروهی برای ${PersianDateUtil.formatInt(overdueReminderCandidates.size)} واحد باز شد.")
                            }
                        } else {
                            val debtors = units.filter { it.currentDebt > 0L }
                            if (debtors.isNotEmpty()) {
                                val msg = DebtReminderHelper.buildBulkOverdueMessage(
                                    buildingName = building?.name.orEmpty(),
                                    debtorUnits = debtors,
                                    policy = financePolicy,
                                    formatCurrency = { viewModel.formatCurrency(it) }
                                )
                                DebtReminderHelper.openBulkSmsReminder(context, debtors, msg)
                            }
                        }
                    },
                    onExportUnitsCsv = {
                        val csv = CsvExcelExporter.buildUnitsCsv(units, debtSplits)
                        CsvExcelExporter.exportAndShareCsv(context, "units_${building?.id.orEmpty()}", "خروجی اکسل واحدهای ساختمان", csv)
                            .onSuccess { viewModel.showMessage("فایل اکسل/CSV واحدها آماده اشتراک‌گذاری است.") }
                            .onFailure { viewModel.showMessage("خطا در تولید فایل CSV واحدها.") }
                    },
                    onExportExpensesCsv = {
                        val csv = CsvExcelExporter.buildExpensesCsv(expenses)
                        CsvExcelExporter.exportAndShareCsv(context, "expenses_${building?.id.orEmpty()}", "خروجی اکسل هزینه‌های ساختمان", csv)
                            .onSuccess { viewModel.showMessage("فایل اکسل/CSV هزینه‌ها آماده اشتراک‌گذاری است.") }
                            .onFailure { viewModel.showMessage("خطا در تولید فایل CSV هزینه‌ها.") }
                    },
                    onExportPaymentsCsv = {
                        val csv = CsvExcelExporter.buildPaymentsCsv(payments, units)
                        CsvExcelExporter.exportAndShareCsv(context, "payments_${building?.id.orEmpty()}", "خروجی اکسل فیش‌های پرداختی", csv)
                            .onSuccess { viewModel.showMessage("فایل اکسل/CSV فیش‌های پرداختی آماده اشتراک‌گذاری است.") }
                            .onFailure { viewModel.showMessage("خطا در تولید فایل CSV فیش‌ها.") }
                    },
                    onShareReportWithRange = { range ->
                        onDialogStateChange(
                            dialogState.copy(
                                showShareFinanceReportDialog = true,
                                reportInitialRange = range
                            )
                        )
                    },
                    overdueReminderRule = if (overdueReminderStore != null) overdueReminderRule else null,
                    overdueReminderCandidates = overdueReminderCandidates,
                    overdueReminderLogsCount = overdueReminderLogs.size,
                    onOpenReminderSettings = if (overdueReminderStore != null) {
                        { onDialogStateChange(dialogState.copy(showOverdueReminderSettingsDialog = true)) }
                    } else null,
                    onOpenReminderDispatch = if (overdueReminderStore != null) {
                        { onDialogStateChange(dialogState.copy(showOverdueReminderDispatchDialog = true)) }
                    } else null,
                    onOpenReminderHistory = if (overdueReminderStore != null) {
                        { onDialogStateChange(dialogState.copy(showOverdueReminderHistoryDialog = true)) }
                    } else null,
                    repairOrders = repairOrders,
                    technicians = technicians,
                    buildingName = building?.name.orEmpty(),
                    onSettleRepairOrder = { orderId, persianDate ->
                        viewModel.settleRepairOrderAsExpense(orderId, persianDate)
                    },
                    onSettleTechnicianOrders = { orderIds, techName, persianDate ->
                        viewModel.settleTechnicianPendingOrders(orderIds, techName, persianDate)
                    },
                    onFeedbackMessage = { msg -> viewModel.showMessage(msg) }
                )
            }
            ManagerTab.UNITS -> ManagerUnitsScreen(
                units = units,
                pendingUnits = pendingUnits,
                onApproveMembership = { id, num, name -> viewModel.approveMembership(id, num, name) },
                onRejectMembership = { id, num, name -> viewModel.rejectMembership(id, num, name) },
                onSelectUnitAsResident = { unitId ->
                    viewModel.selectResidentUnit(unitId)
                    viewModel.switchRole(UserRole.RESIDENT)
                },
                formatCurrency = { viewModel.formatCurrency(it) },
                formatMonthlyCharge = { viewModel.formatMonthlyChargeForUnit(it) },
                onAddUnitClick = { onDialogStateChange(dialogState.copy(showAddUnitDialog = true)) },
                onEditUnit = { onDialogStateChange(dialogState.copy(editingUnit = it)) },
                onIssueCycleCharges = { viewModel.issueCycleCharges() },
                allowUserSwitching = viewModel.isUserSwitchingAllowed,
                onOpenUnitStatement = { unit ->
                    onDialogStateChange(dialogState.copy(statementUnit = unit))
                },
                onOpenHandoverChecklist = if (operationsStore != null) {
                    { unit -> onDialogStateChange(dialogState.copy(handoverUnit = unit)) }
                } else null,
                debtSplits = debtSplits,
                onBulkAddUnitsClick = { onDialogStateChange(dialogState.copy(showBulkAddUnitsDialog = true)) },
                onExportUnitsCsv = {
                    val csv = CsvExcelExporter.buildUnitsCsv(units, debtSplits)
                    CsvExcelExporter.exportAndShareCsv(context, "units_${building?.id.orEmpty()}", "خروجی اکسل واحدهای ساختمان", csv)
                        .onSuccess { viewModel.showMessage("فایل اکسل/CSV واحدها آماده اشتراک‌گذاری است.") }
                        .onFailure { viewModel.showMessage("خطا در تولید فایل CSV واحدها.") }
                },
                onShareDebtorsSummary = {
                    val summary = com.example.util.UnitStatementExporter.buildDebtorsSummaryText(
                        buildingName = building?.name.orEmpty(),
                        units = units,
                        debtSplits = debtSplits,
                        formatCurrency = { viewModel.formatCurrency(it) }
                    )
                    com.example.util.FinancialReportExporter.sharePlainText(
                        context = context,
                        text = summary,
                        chooserTitle = "اشتراک‌گذاری خلاصه بدهکاران ساختمان"
                    )
                }
            )
            ManagerTab.TICKETS -> ManagerTicketsScreen(
                tickets = tickets,
                repairOrders = repairOrders,
                scheduledServices = scheduledServices,
                warranties = warranties,
                warrantyAlertDaysBefore = maintenanceSettings.warrantyAlertDaysBefore,
                postedExpenseOrderIds = maintenanceSettings.linkedExpenseOrderIds,
                autoPostRepairExpenseEnabled = maintenanceSettings.autoPostRepairExpense,
                onToggleAutoPostRepairExpense = if (maintenanceEnhancementsStore != null) {
                    { enabled ->
                        val bldId = building?.id.orEmpty()
                        maintenanceEnhancementsStore.saveSettings(
                            bldId,
                            maintenanceSettings.copy(autoPostRepairExpense = enabled)
                        )
                        viewModel.showMessage(
                            if (enabled) "ثبت خودکار هزینه تعمیرات تکمیل‌شده در دفتر مالی فعال شد."
                            else "ثبت خودکار هزینه تعمیرات غیرفعال شد."
                        )
                    }
                } else null,
                techniciansCount = technicians.size,
                formatCurrency = { viewModel.formatCurrency(it) },
                onReviewTicket = { onDialogStateChange(dialogState.copy(reviewingTicket = it)) },
                onCreateRepairOrderClick = { onDialogStateChange(dialogState.copy(showCreateRepairOrderDialog = true)) },
                onConvertTicketToOrder = { onDialogStateChange(dialogState.copy(convertingTicketToOrder = it)) },
                onManageRepairOrderClick = { onDialogStateChange(dialogState.copy(activeManagerRepairOrder = it)) },
                onOpenTechnicianRosterClick = { onDialogStateChange(dialogState.copy(showTechnicianRosterDialog = true)) },
                onAddScheduledServiceClick = { onDialogStateChange(dialogState.copy(showScheduledServiceDialog = true, editingScheduledService = null)) },
                onAddPresetServicesClick = { onDialogStateChange(dialogState.copy(showPresetServicesDialog = true)) },
                onEditScheduledServiceClick = { onDialogStateChange(dialogState.copy(showScheduledServiceDialog = true, editingScheduledService = it)) },
                onDeleteScheduledServiceClick = { viewModel.deleteScheduledService(it) },
                onTriggerScheduledOrderClick = { viewModel.triggerScheduledServiceOrder(it) },
                onTriggerAllOverdueClick = { viewModel.triggerAllOverdueScheduledServices() },
                onAddWarrantyClick = {
                    onDialogStateChange(
                        dialogState.copy(
                            showAddEditWarrantyDialog = true,
                            editingWarranty = null,
                            warrantyPrefillOrder = null
                        )
                    )
                },
                onAddWarrantyForOrderClick = if (maintenanceEnhancementsStore != null) {
                    { order ->
                        onDialogStateChange(
                            dialogState.copy(
                                showAddEditWarrantyDialog = true,
                                editingWarranty = null,
                                warrantyPrefillOrder = order
                            )
                        )
                    }
                } else null,
                onEditWarrantyClick = { record ->
                    onDialogStateChange(
                        dialogState.copy(
                            showAddEditWarrantyDialog = true,
                            editingWarranty = record,
                            warrantyPrefillOrder = null
                        )
                    )
                },
                onDeleteWarrantyClick = { record ->
                    maintenanceEnhancementsStore?.deleteWarranty(building?.id.orEmpty(), record.id)
                    viewModel.showMessage("رکورد گارانتی «${record.partName}» حذف شد.")
                },
                onConvertWarrantyToOrderClick = { record ->
                    val today = PersianDateUtil.currentJalaliDate()
                    val status = record.evaluateStatus(today, maintenanceSettings.warrantyAlertDaysBefore)
                    val draft = com.example.ui.components.buildRepairOrderDraftFromWarranty(record, units, status)
                    viewModel.createRepairOrder(
                        targetUnitId = draft.targetUnitId,
                        scope = draft.scope,
                        serviceCategory = draft.serviceCategory,
                        title = draft.title,
                        description = draft.description,
                        preferredTimeSlot = draft.preferredTimeSlot,
                        urgency = draft.urgency
                    )
                    viewModel.showMessage("سفارش تعمیر برای قطعه «${record.partName}» ثبت و ارسال شد.")
                },
                onRateTechnicianForOrderClick = if (maintenanceEnhancementsStore != null) {
                    { order -> onDialogStateChange(dialogState.copy(ratingRepairOrder = order)) }
                } else null,
                technicians = technicians,
                directoryTechnicians = directoryTechnicians,
                directoryTotalCount = technicians.size,
                directoryOnlineCount = directoryOnlineCount,
                directoryFilteredCount = directoryFilteredCount,
                onDirectoryQueryChanged = { query, category, limit ->
                    dirQuery = query
                    dirCategory = category
                    dirLimit = limit
                },
                technicianResumes = technicianResumes,
                technicianReviews = technicianReviews,
                onOpenTechnicianProfile = { tech ->
                    onDialogStateChange(dialogState.copy(viewingTechnicianProfile = tech))
                },
                onRateTechnicianClick = if (maintenanceEnhancementsStore != null) {
                    { tech -> onDialogStateChange(dialogState.copy(ratingTechnician = tech)) }
                } else null,
                onAddTechnicianClick = {
                    onDialogStateChange(dialogState.copy(showTechnicianRegistrationDialog = true, editingTechnician = null))
                },
                onEditTechnicianClick = { tech ->
                    onDialogStateChange(dialogState.copy(editingTechnician = tech))
                },
                onToggleVerifyTechnician = { techId, verified ->
                    viewModel.verifyTechnician(techId, verified)
                },
                initialSection = effectiveTicketsSection,
                onConsumeInitialSection = {
                    localTicketsSection = 0
                    onConsumeTicketsSection()
                },
                maintenanceSettings = maintenanceSettings,
                onOpenReminderSettings = if (maintenanceEnhancementsStore != null) {
                    { onDialogStateChange(dialogState.copy(showMaintenanceReminderSettingsDialog = true)) }
                } else null,
                onCheckAndSendServiceReminders = if (maintenanceEnhancementsStore != null) {
                    {
                        val bldId = building?.id.orEmpty()
                        val bldName = building?.name.orEmpty()
                        val sent = MaintenanceNotificationHelper.checkAndNotifyDueAlerts(
                            context = context,
                            buildingId = bldId,
                            buildingName = bldName,
                            services = scheduledServices,
                            store = maintenanceEnhancementsStore,
                            forceResend = true
                        )
                        val leadDays = maintenanceSettings.serviceReminderDaysBefore
                        val dueCount = scheduledServices.count {
                            val st = TicketingIntelligenceEngine.evaluateScheduledServiceStatus(it, dueSoonDays = leadDays)
                            st == ScheduledServiceStatus.OVERDUE || st == ScheduledServiceStatus.DUE_SOON
                        }
                        val msg = when {
                            sent > 0 -> "تعداد ${PersianDateUtil.formatInt(sent)} یادآور سرویس و گارانتی ارسال شد."
                            dueCount == 0 -> "در حال حاضر همه سرویس‌ها در بازه ${PersianDateUtil.formatInt(leadDays)} روزه به‌روز هستند."
                            else -> "تعداد ${PersianDateUtil.formatInt(dueCount)} سرویس در نوبت شناسایی شد (برای نمایش اعلان گوشی، مجوز نوتیفیکیشن را فعال کنید)."
                        }
                        viewModel.showMessage(msg)
                    }
                } else null,
                onOpenSuperappCatalog = { onDialogStateChange(dialogState.copy(showSuperappCatalogDialog = true)) },
                onRepeatOrderClick = { order -> onDialogStateChange(dialogState.copy(repeatingRepairOrder = order)) }
            )
            ManagerTab.ANNOUNCEMENTS -> ManagerAnnouncementsScreen(
                announcements = announcements,
                onNewAnnouncementClick = { onDialogStateChange(dialogState.copy(showNewAnnouncementDialog = true, editingAnnouncement = null)) },
                onDeleteAnnouncement = { annId ->
                    val bldId = building?.id.orEmpty()
                    viewModel.deleteAnnouncement(annId)
                    announcementExtrasStore?.removeExtras(bldId, annId)
                    AnnouncementExtrasCloudSync.deleteExtras(context, bldId, annId)
                },
                buildingName = building?.name.orEmpty(),
                announcementExtras = announcementExtras,
                debtSplits = debtSplits,
                onEditAnnouncement = { item ->
                    onDialogStateChange(dialogState.copy(editingAnnouncement = item, showNewAnnouncementDialog = false))
                },
                onTogglePinAnnouncement = { item ->
                    val bldId = building?.id.orEmpty()
                    announcementExtrasStore?.togglePinned(bldId, item.id)?.let { updated ->
                        AnnouncementExtrasCloudSync.pushExtras(context, bldId, updated)
                        viewModel.showMessage(if (updated.isPinned) "اطلاعیه در بالای تابلو سنجاق شد." else "سنجاق اطلاعیه برداشته شد.")
                    }
                },
                serviceOffers = serviceOffers,
                formatCurrency = { viewModel.formatCurrency(it) },
                onBookOfferClick = { onDialogStateChange(dialogState.copy(bookingServiceOffer = it)) },
                onToggleOfferActive = { offer, active -> viewModel.toggleServiceOfferActive(offer, active) },
                onToggleOfferFeatured = { offer, featured -> viewModel.toggleServiceOfferFeatured(offer, featured) },
                onDeleteOfferClick = { viewModel.deleteServiceOffer(it) },
                onResendAnnouncementNotification = { item ->
                    val sent = AnnouncementNotificationHelper.showAnnouncementNotification(
                        context = context,
                        buildingName = building?.name.orEmpty(),
                        announcement = item
                    )
                    if (sent) {
                        viewModel.authPreferences.markAnnouncementNotified(
                            AnnouncementNotificationHelper.buildAnnouncementNotificationKey(item)
                        )
                        viewModel.showMessage("اعلان فوری برای اطلاعیه «${item.title}» مجدداً ارسال شد.")
                    } else {
                        viewModel.showMessage("مجوز اعلان گوشی فعال نیست؛ ابتدا اعلان‌ها را در داشبورد مدیر فعال کنید.")
                    }
                },
                initialBoardMode = communityBoardMode,
                polls = polls,
                units = units,
                directMessages = directMessages,
                threadSummaries = threadSummaries,
                onCreatePollClick = { onDialogStateChange(dialogState.copy(showNewPollDialog = true)) },
                onTogglePollClosed = { pollId, closed ->
                    val bldId = building?.id.orEmpty()
                    communityHubStore?.setPollClosed(bldId, pollId, closed)
                    CommunityAndFinanceCloudSync.pushPollClosed(context, bldId, pollId, closed)
                    viewModel.showMessage(if (closed) "رأی‌گیری بسته شد." else "رأی‌گیری مجدداً بازگشایی شد.")
                },
                onDeletePoll = { pollId ->
                    val bldId = building?.id.orEmpty()
                    communityHubStore?.deletePoll(bldId, pollId)
                    CommunityAndFinanceCloudSync.deleteRemotePoll(context, bldId, pollId)
                    viewModel.showMessage("نظرسنجی حذف شد.")
                },
                onMarkThreadRead = { unitId ->
                    val bldId = building?.id.orEmpty()
                    val unreadIds = directMessages.filter { it.unitId == unitId && !it.isReadByManager }.map { it.id }
                    communityHubStore?.markThreadRead(bldId, unitId, "MANAGER")
                    CommunityAndFinanceCloudSync.markRemoteThreadRead(context, bldId, unreadIds, "MANAGER")
                },
                onSendDirectMessage = { unitId, unitNum, resName, body ->
                    val bldId = building?.id.orEmpty()
                    communityHubStore?.sendMessage(
                        buildingId = bldId,
                        unitId = unitId,
                        unitNumber = unitNum,
                        residentName = resName,
                        senderRole = "MANAGER",
                        body = body
                    )?.let { sent ->
                        CommunityAndFinanceCloudSync.pushDirectMessage(context, bldId, sent)
                    }
                }
            )
            ManagerTab.BUILDING_MGMT -> BuildingManagementScreen(
                building = building,
                chargeRule = chargeRule,
                qrState = managerQrState ?: building?.takeIf { it.id.isNotBlank() }?.let { viewModel.getOrGenerateManagerQr() },
                auditLogs = auditLogs,
                isManagerOnline = isManagerOnline,
                lastSyncTimestamp = lastSyncTimestamp,
                relay = viewModel.relay,
                onSaveBuildingSettings = { name, addr, totalUnits, area, phone, rules, formula, base, rateSqm, ratePers, cycle, mgrName, floors, lat, lng ->
                    viewModel.saveBuildingSettings(name, addr, totalUnits, area, phone, rules, formula, base, rateSqm, ratePers, cycle, mgrName, floors, lat, lng)
                },
                onRegenerateQr = { days -> viewModel.getOrGenerateManagerQr(forceRegenerate = true, validDays = days) },
                onTriggerManualSync = { viewModel.triggerManualSync() },
                onShowMessage = { viewModel.showMessage(it) },
                onBack = { viewModel.selectManagerTab(ManagerTab.DASHBOARD) },
                isCloudConnected = isCloudConnected,
                onSaveBuildingLocation = { lat, lng -> viewModel.updateBuildingGpsLocation(lat, lng) },
                onReopenInitialSetup = { viewModel.reopenInitialBuildingSetup() },
                onOpenPeriodSettings = {
                    onDialogStateChange(dialogState.copy(showBuildingSettingsDialog = true, buildingSettingsInitialTab = 2))
                },
                onOpenBankSettings = {
                    onDialogStateChange(dialogState.copy(showBuildingSettingsDialog = true, buildingSettingsInitialTab = 3))
                }
            )
        }

        UserRole.RESIDENT -> when (target.residentTab) {
            ResidentTab.HOME -> ResidentDashboardScreen(
                building = building,
                currentUnit = currentResidentUnit,
                allUnits = units,
                payments = currentResidentPayments,
                tickets = currentResidentTickets,
                announcements = residentVisibleActiveAnnouncements,
                isManagerOnline = isManagerOnline,
                lastSyncTimestamp = lastSyncTimestamp,
                syncState = syncState,
                unsyncedRecordsCount = unsyncedRecordsCount,
                onSelectUnit = { viewModel.selectResidentUnit(it) },
                onNewPaymentClick = { onDialogStateChange(dialogState.copy(showNewPaymentDialog = true)) },
                onNewTicketClick = { onDialogStateChange(dialogState.copy(showNewTicketDialog = true)) },
                onViewAllPayments = { viewModel.selectResidentTab(ResidentTab.MY_PAYMENTS) },
                onViewAllTickets = { viewModel.selectResidentTab(ResidentTab.MY_TICKETS) },
                onVisitorManagementClick = { onDialogStateChange(dialogState.copy(showVisitorManagementDialog = true)) },
                onGenerateVisitorPassClick = { onDialogStateChange(dialogState.copy(showVisitorPassQrDialog = true)) },
                onTriggerSync = { viewModel.triggerBidirectionalSync() },
                onOpenSyncDashboard = { onDialogStateChange(dialogState.copy(showServerStatusDialog = true)) },
                firestoreSummary = firestoreSyncSummary,
                isFirestoreSyncing = isFirestoreSyncing,
                onTriggerFirestoreSync = { viewModel.triggerFirestoreSync() },
                onOpenNetworkDiagnostics = { onDialogStateChange(dialogState.copy(showNetworkDiagnosticsDialog = true)) },
                offlineQueueCount = pendingOfflineQueueCount,
                activeSyncError = activeSyncError,
                isRetryingQueue = isOfflineQueueFlushing,
                onRetryOfflineQueue = { viewModel.retryOfflineSyncQueue(context) },
                formatCurrency = { viewModel.formatCurrency(it) },
                formatMonthlyCharge = { viewModel.formatMonthlyChargeForUnit(it) },
                onShowResidentQrClick = { onDialogStateChange(dialogState.copy(showResidentPersonalQrDialog = true)) },
                repairOrders = currentResidentRepairOrders,
                onNewRepairOrderClick = { onDialogStateChange(dialogState.copy(showCreateRepairOrderDialog = true)) },
                presenceMapSnapshot = presenceMapSnapshot,
                onOpenPresenceMap = onOpenPresenceMap,
                onOpenDiscountBulletin = {
                    communityBoardMode = 1
                    viewModel.selectResidentTab(ResidentTab.ANNOUNCEMENTS)
                },
                onViewAllAnnouncements = {
                    communityBoardMode = 0
                    viewModel.selectResidentTab(ResidentTab.ANNOUNCEMENTS)
                },
                allowUnitSwitching = viewModel.isUserSwitchingAllowed,
                financePolicy = financePolicy,
                onCopiedFeedback = { msg -> viewModel.showMessage(msg) },
                activePollsCount = activePollsCount,
                unreadMessagesCount = unreadResidentMessages,
                onOpenPolls = {
                    communityBoardMode = 2
                    viewModel.selectResidentTab(ResidentTab.ANNOUNCEMENTS)
                },
                onOpenMessages = {
                    communityBoardMode = 3
                    viewModel.selectResidentTab(ResidentTab.ANNOUNCEMENTS)
                },
                onOpenEmergencyContacts = if (operationsStore != null) {
                    { onDialogStateChange(dialogState.copy(showEmergencyContactsDialog = true)) }
                } else null,
                onOpenHandoverChecklist = if (operationsStore != null && currentResidentUnit != null) {
                    { onDialogStateChange(dialogState.copy(handoverUnit = currentResidentUnit)) }
                } else null,
                onOpenDocumentsArchive = if (operationsStore != null) {
                    { onDialogStateChange(dialogState.copy(showDocumentsArchiveDialog = true)) }
                } else null,
                onOpenUnitStatement = currentResidentUnit?.let { unit ->
                    { onDialogStateChange(dialogState.copy(statementUnit = unit)) }
                },
                reserveFund = reserveFund,
                totalBuildingBalance = financialSummary.totalBalance,
                onOpenProfileUpdateRequest = if (communityHubStore != null && currentResidentUnit != null) {
                    { onDialogStateChange(dialogState.copy(showResidentProfileRequestDialog = true)) }
                } else null,
                overdueExpenseHighlights = residentExpenseHighlights,
                showOverdueReminderBanner = showResidentOverdueBanner,
                overdueReminderLateFee = residentOverdueLateFee,
                overdueReminderDays = residentOverdueDays,
                onOpenSuperappCatalog = { onDialogStateChange(dialogState.copy(showSuperappCatalogDialog = true)) }
            )
            ResidentTab.MY_PAYMENTS, ResidentTab.NEW_PAYMENT -> ResidentPaymentsScreen(
                payments = currentResidentPayments,
                onNewPaymentClick = {
                    onDialogStateChange(
                        dialogState.copy(
                            showNewPaymentDialog = true,
                            preselectedPaymentUnitId = null
                        )
                    )
                },
                formatCurrency = { viewModel.formatCurrency(it) },
                currentUnit = currentResidentUnit,
                monthlyChargeAmount = currentResidentUnit?.let { viewModel.calculateMonthlyChargeAmount(it) } ?: 0L,
                financePolicy = financePolicy,
                onCopiedFeedback = { msg -> viewModel.showMessage(msg) },
                onOpenUnitStatement = currentResidentUnit?.let { unit ->
                    { onDialogStateChange(dialogState.copy(statementUnit = unit)) }
                },
                reserveFund = reserveFund,
                totalBuildingBalance = financialSummary.totalBalance,
                overdueExpenseHighlights = residentExpenseHighlights,
                showOverdueReminderBanner = showResidentOverdueBanner,
                overdueReminderLateFee = residentOverdueLateFee,
                overdueReminderDays = residentOverdueDays
            )
            ResidentTab.MY_TICKETS -> ResidentTicketsScreen(
                tickets = currentResidentTickets,
                sharedBuildingTickets = sharedBuildingTickets,
                repairOrders = currentResidentRepairOrders,
                scheduledServices = scheduledServices,
                warranties = warranties,
                formatCurrency = { viewModel.formatCurrency(it) },
                onNewTicketClick = { onDialogStateChange(dialogState.copy(showNewTicketDialog = true)) },
                onNewRepairOrderClick = { onDialogStateChange(dialogState.copy(showCreateRepairOrderDialog = true)) },
                onResidentRepairOrderClick = { onDialogStateChange(dialogState.copy(activeResidentRepairOrder = it)) },
                onRateTechnicianForOrderClick = if (maintenanceEnhancementsStore != null) {
                    { order -> onDialogStateChange(dialogState.copy(ratingRepairOrder = order)) }
                } else null,
                onEndorseTicket = { viewModel.endorseTicket(it) },
                technicians = technicians,
                directoryTechnicians = directoryTechnicians,
                directoryTotalCount = technicians.size,
                directoryOnlineCount = directoryOnlineCount,
                directoryFilteredCount = directoryFilteredCount,
                onDirectoryQueryChanged = { query, category, limit ->
                    dirQuery = query
                    dirCategory = category
                    dirLimit = limit
                },
                technicianResumes = technicianResumes,
                technicianReviews = technicianReviews,
                onOpenTechnicianProfile = { tech ->
                    onDialogStateChange(dialogState.copy(viewingTechnicianProfile = tech))
                },
                onRateTechnicianClick = if (maintenanceEnhancementsStore != null) {
                    { tech -> onDialogStateChange(dialogState.copy(ratingTechnician = tech)) }
                } else null,
                initialSection = effectiveTicketsSection,
                onConsumeInitialSection = {
                    localTicketsSection = 0
                    onConsumeTicketsSection()
                },
                onOpenSuperappCatalog = { onDialogStateChange(dialogState.copy(showSuperappCatalogDialog = true)) },
                onRepeatOrderClick = { order -> onDialogStateChange(dialogState.copy(repeatingRepairOrder = order)) },
                currentUnit = currentResidentUnit
            )
            ResidentTab.ANNOUNCEMENTS -> ManagerAnnouncementsScreen(
                announcements = announcements,
                onNewAnnouncementClick = {},
                onDeleteAnnouncement = {},
                isReadOnly = true,
                buildingName = building?.name.orEmpty(),
                announcementExtras = announcementExtras,
                debtSplits = debtSplits,
                onMarkAnnouncementRead = { item ->
                    val bldId = building?.id.orEmpty()
                    val unitId = currentResidentUnit?.id.orEmpty()
                    if (unitId.isNotBlank()) {
                        announcementExtrasStore?.markUnitRead(bldId, item.id, unitId)?.let { updated ->
                            val ts = updated.readByUnitIds[unitId] ?: System.currentTimeMillis()
                            AnnouncementExtrasCloudSync.pushReadReceipt(context, bldId, item.id, unitId, ts)
                            viewModel.showMessage("مطالعه اطلاعیه ثبت شد.")
                        }
                    }
                },
                serviceOffers = serviceOffers,
                formatCurrency = { viewModel.formatCurrency(it) },
                currentUnitNumber = currentResidentUnit?.unitNumber,
                onBookOfferClick = { onDialogStateChange(dialogState.copy(bookingServiceOffer = it)) },
                initialBoardMode = communityBoardMode,
                polls = polls,
                currentUnit = currentResidentUnit,
                directMessages = directMessages,
                onVotePoll = { pollId, optionId ->
                    val bldId = building?.id.orEmpty()
                    val unitId = currentResidentUnit?.id.orEmpty()
                    if (communityHubStore?.castVote(bldId, pollId, unitId, optionId) == true) {
                        CommunityAndFinanceCloudSync.pushPollVote(context, bldId, pollId, unitId, optionId)
                        viewModel.showMessage("رأی شما با موفقیت ثبت شد.")
                    }
                },
                onMarkThreadRead = { unitId ->
                    val bldId = building?.id.orEmpty()
                    val unreadIds = directMessages.filter { it.unitId == unitId && !it.isReadByResident }.map { it.id }
                    communityHubStore?.markThreadRead(bldId, unitId, "RESIDENT")
                    CommunityAndFinanceCloudSync.markRemoteThreadRead(context, bldId, unreadIds, "RESIDENT")
                },
                onSendDirectMessage = { unitId, unitNum, resName, body ->
                    val bldId = building?.id.orEmpty()
                    communityHubStore?.sendMessage(
                        buildingId = bldId,
                        unitId = unitId,
                        unitNumber = unitNum,
                        residentName = resName,
                        senderRole = "RESIDENT",
                        body = body
                    )?.let { sent ->
                        CommunityAndFinanceCloudSync.pushDirectMessage(context, bldId, sent)
                    }
                }
            )
        }

        UserRole.TECHNICIAN -> TechnicianDashboardScreen(
            technicians = technicians,
            currentTechnician = currentTechnician,
            pendingOffers = pendingTechnicianOffers,
            allNotifications = currentTechnicianNotifications,
            activeOrders = activeTechnicianOrders,
            allRepairOrders = repairOrders,
            selectedTab = target.technicianTab,
            formatCurrency = { viewModel.formatCurrency(it) },
            onSelectTechnician = { viewModel.selectTechnician(it) },
            onToggleOnline = { techId, online -> viewModel.toggleTechnicianOnline(techId, online) },
            onOpenRegisterDialog = { onDialogStateChange(dialogState.copy(showTechnicianRegistrationDialog = true)) },
            onOpenEditProfileDialog = { tech -> onDialogStateChange(dialogState.copy(editingTechnician = tech)) },
            onAcceptOffer = { offer, techId, eta -> viewModel.acceptRepairOffer(offer, techId, eta) },
            onDeclineOffer = { offerId, techId -> viewModel.declineRepairOffer(offerId, techId) },
            onStartOrderWork = { order ->
                viewModel.updateRepairOrderProgress(
                    orderId = order.id,
                    status = RepairOrderStatus.IN_PROGRESS,
                    finalCost = order.finalCost,
                    partsSummary = order.partsSummary,
                    managerNote = order.managerNote
                )
            },
            onCompleteOrder = { orderId, techId, cost, parts, note ->
                viewModel.completeOrderAsTechnician(orderId, techId, cost, parts, note)
            },
            onSendTestNotification = { order, tech ->
                viewModel.sendTestOfferNotification(order, tech)
            },
            presenceMapSnapshot = presenceMapSnapshot,
            onOpenPresenceMap = onOpenPresenceMap,
            allowUserSwitching = viewModel.isUserSwitchingAllowed,
            serviceOffers = serviceOffers,
            onCreateOfferClick = {
                onDialogStateChange(dialogState.copy(showServiceOfferEditorDialog = true, editingServiceOffer = null))
            },
            onEditOfferClick = { offer ->
                onDialogStateChange(dialogState.copy(showServiceOfferEditorDialog = true, editingServiceOffer = offer))
            },
            onToggleOfferActiveClick = { offer, active ->
                viewModel.toggleServiceOfferActive(offer, active)
            },
            onDeleteOfferClick = { offer ->
                viewModel.deleteServiceOffer(offer)
            },
            buildingName = building?.name.orEmpty(),
            buildingAddress = building?.address.orEmpty(),
            buildingLat = building?.latitude,
            buildingLng = building?.longitude,
            deviceLocation = deviceLocation,
            isLiveGpsSharingEnabled = isLiveGpsSharingEnabled,
            onToggleLiveGpsSharing = { viewModel.toggleLiveGpsSharing(it) },
            onLiveDeviceLocation = { point -> viewModel.updateLiveDeviceLocation(point) },
            technicianReviews = technicianReviews,
            scheduledServices = scheduledServices,
            serviceReminderDaysBefore = maintenanceSettings.serviceReminderDaysBefore,
            technicianResumes = technicianResumes,
            jobPhotos = jobPhotos,
            onSaveJobPhoto = if (maintenanceEnhancementsStore != null) {
                { orderId, isBefore, uri ->
                    maintenanceEnhancementsStore.saveJobPhoto(building?.id.orEmpty(), orderId, isBefore, uri)
                    if (uri.isNotBlank()) {
                        viewModel.showMessage(if (isBefore) "عکس قبل از کار ذخیره شد." else "عکس بعد از کار ذخیره شد.")
                    }
                }
            } else null,
            onOpenEditResumeDialog = if (maintenanceEnhancementsStore != null) {
                { tech -> onDialogStateChange(dialogState.copy(editingTechnicianResume = tech)) }
            } else null,
            onAddWarrantyForOrderClick = if (maintenanceEnhancementsStore != null) {
                { order ->
                    onDialogStateChange(
                        dialogState.copy(
                            showAddEditWarrantyDialog = true,
                            editingWarranty = null,
                            warrantyPrefillOrder = order
                        )
                    )
                }
            } else null,
            onOpenProfileTab = { viewModel.selectTechnicianTab(com.example.ui.viewmodel.TechnicianTab.PROFILE) },
            offlineQueueCount = pendingOfflineQueueCount,
            activeSyncError = activeSyncError,
            isRetryingQueue = isOfflineQueueFlushing,
            onRetryOfflineQueue = { viewModel.retryOfflineSyncQueue(context) },
            onFeedbackMessage = { msg -> viewModel.showMessage(msg) }
        )
        }
    }
}
