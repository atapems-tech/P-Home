package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.security.BiometricAuthManager
import com.example.data.security.configureAppCheck
import com.example.ui.components.AdaptiveNavigationRail
import com.example.ui.components.AppModalDialogsHost
import com.example.ui.components.AppModalDialogsState
import com.example.ui.components.BiometricDashboardAuthDialog
import com.example.ui.components.BuildingTopBar
import androidx.compose.ui.graphics.Color
import com.example.ui.components.CompactBottomNavigationBar
import com.example.ui.components.FloatingChromeInsets
import com.example.ui.components.LiquidGlassAmbientBackground
import com.example.ui.components.LocalFloatingChromeInsets
import com.example.ui.navigation.AppRoleDashboardContent
import com.example.ui.navigation.MainAuthNavContainer
import com.example.ui.navigation.PresenceMapRoute
import com.example.ui.screens.ResidentQrScanScreen
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.LocalUiAppearance
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.ManagerTab
import com.example.ui.viewmodel.ResidentTab
import com.example.ui.viewmodel.TechnicianTab
import com.example.ui.viewmodel.UserRole
import com.example.data.security.DataAccessPolicyEngine
import com.example.data.security.DataGovernancePolicy
import com.example.data.sync.AnnouncementExtrasCloudSync
import com.example.data.sync.CommunityAndFinanceCloudSync
import com.example.data.sync.DataGovernanceCloudSync
import com.example.data.sync.OperationsAndAccountingCloudSync
import com.example.data.sync.OrderChatCloudSync
import com.example.ui.components.DataGovernanceUiState
import com.example.ui.components.LocalDataGovernanceContext
import com.example.util.AnnouncementNotificationHelper
import com.example.util.CommunityNotificationHelper
import com.example.util.ManagerNotificationHelper
import com.example.util.OverdueReminderEngine
import com.example.util.OverdueReminderNotificationHelper
import com.example.util.PersianDateUtil
import com.example.data.model.RepairOrderStatus
import com.example.data.repository.MaintenanceAutomationSettings
import com.example.data.repository.MaintenanceNotificationHelper
import com.example.data.repository.NotificationReadStateStore
import com.example.data.repository.OrderChatStore
import com.example.data.repository.ReminderTriggerType
import com.example.ui.components.NotificationSeverity
import com.example.ui.components.NotificationTargetAction
import com.example.ui.components.UnifiedNotificationAggregator
import com.example.ui.components.isReadIn
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : FragmentActivity() {

    private val deepLinkOfferFlow = MutableStateFlow<Pair<String, String>?>(null)
    private val deepLinkInviteFlow = MutableStateFlow<String?>(null)
    private val deepLinkManagerTabFlow = MutableStateFlow<String?>(null)
    private val deepLinkResidentTabFlow = MutableStateFlow<String?>(null)
    private val deepLinkCommunityModeFlow = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        captureDeepLinkIntent(intent)

        val app = application as ParmisApplication

        setContent {
            val viewModel: BuildingViewModel = viewModel(
                factory = BuildingViewModel.Factory(app.repository)
            )
            val uiAppearance by viewModel.uiAppearance.collectAsStateWithLifecycle()
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val isDarkTheme = when (uiAppearance.themeMode) {
                com.example.ui.theme.ThemeMode.DARK -> true
                com.example.ui.theme.ThemeMode.LIGHT -> false
                com.example.ui.theme.ThemeMode.SYSTEM -> systemDark
            }
            val pendingDeepLink by deepLinkOfferFlow.collectAsStateWithLifecycle()
            val pendingInviteDeepLink by deepLinkInviteFlow.collectAsStateWithLifecycle()
            val pendingManagerTab by deepLinkManagerTabFlow.collectAsStateWithLifecycle()
            val pendingResidentTab by deepLinkResidentTabFlow.collectAsStateWithLifecycle()

            LaunchedEffect(pendingDeepLink) {
                pendingDeepLink?.let { (orderId, techId) ->
                    viewModel.handleTechnicianOfferDeepLink(orderId, techId)
                    deepLinkOfferFlow.value = null
                }
            }

            LaunchedEffect(pendingInviteDeepLink) {
                pendingInviteDeepLink?.let { inviteUri ->
                    viewModel.handleInviteDeepLink(inviteUri)
                    deepLinkInviteFlow.value = null
                }
            }

            LaunchedEffect(pendingManagerTab) {
                when (pendingManagerTab) {
                    ManagerNotificationHelper.TAB_UNITS -> {
                        viewModel.openManagerUnitsFromNotification()
                        deepLinkManagerTabFlow.value = null
                    }
                    ManagerNotificationHelper.TAB_FINANCE -> {
                        viewModel.switchRole(UserRole.MANAGER)
                        viewModel.selectManagerTab(ManagerTab.FINANCE)
                        deepLinkManagerTabFlow.value = null
                    }
                    ManagerNotificationHelper.TAB_TICKETS -> {
                        viewModel.switchRole(UserRole.MANAGER)
                        viewModel.selectManagerTab(ManagerTab.TICKETS)
                        deepLinkManagerTabFlow.value = null
                    }
                }
            }

            val pendingCommunityMode by deepLinkCommunityModeFlow.collectAsStateWithLifecycle()

            LaunchedEffect(pendingResidentTab) {
                when (pendingResidentTab) {
                    AnnouncementNotificationHelper.TAB_ANNOUNCEMENTS -> {
                        viewModel.openResidentAnnouncementsFromNotification()
                        deepLinkResidentTabFlow.value = null
                    }
                    AnnouncementNotificationHelper.TAB_MY_PAYMENTS -> {
                        viewModel.switchRole(UserRole.RESIDENT)
                        viewModel.selectResidentTab(ResidentTab.MY_PAYMENTS)
                        deepLinkResidentTabFlow.value = null
                    }
                }
            }

            MyApplicationTheme(darkTheme = isDarkTheme, appearance = uiAppearance) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MainAuthNavContainer(
                        viewModel = viewModel,
                        initialCommunityBoardMode = pendingCommunityMode,
                        onConsumeCommunityBoardMode = { deepLinkCommunityModeFlow.value = 0 }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLinkIntent(intent)
    }

    private fun captureDeepLinkIntent(intent: Intent?) {
        if (intent == null) return
        val dataUri = intent.data?.toString().orEmpty()
        if (intent.action == Intent.ACTION_VIEW &&
            (dataUri.startsWith("parmishome://invite", ignoreCase = true) || dataUri.contains("/invite"))
        ) {
            deepLinkInviteFlow.value = dataUri
            intent.data = null
        }
        val orderId = intent.getStringExtra("extra_open_technician_offer_order_id").orEmpty()
        val techId = intent.getStringExtra("extra_technician_id").orEmpty()
        if (orderId.isNotBlank() || techId.isNotBlank()) {
            deepLinkOfferFlow.value = orderId to techId
            intent.removeExtra("extra_open_technician_offer_order_id")
            intent.removeExtra("extra_technician_id")
        }
        val requestedManagerTab = intent.getStringExtra(ManagerNotificationHelper.EXTRA_OPEN_MANAGER_TAB).orEmpty()
        if (requestedManagerTab == ManagerNotificationHelper.TAB_UNITS ||
            requestedManagerTab == ManagerNotificationHelper.TAB_FINANCE ||
            requestedManagerTab == ManagerNotificationHelper.TAB_TICKETS
        ) {
            deepLinkManagerTabFlow.value = requestedManagerTab
            intent.removeExtra(ManagerNotificationHelper.EXTRA_OPEN_MANAGER_TAB)
        }
        val requestedResidentTab = intent.getStringExtra(AnnouncementNotificationHelper.EXTRA_OPEN_RESIDENT_TAB).orEmpty()
        if (requestedResidentTab == AnnouncementNotificationHelper.TAB_ANNOUNCEMENTS ||
            requestedResidentTab == AnnouncementNotificationHelper.TAB_MY_PAYMENTS
        ) {
            deepLinkResidentTabFlow.value = requestedResidentTab
            intent.removeExtra(AnnouncementNotificationHelper.EXTRA_OPEN_RESIDENT_TAB)
        }
        val requestedCommunityMode = intent.getIntExtra(CommunityNotificationHelper.EXTRA_OPEN_COMMUNITY_MODE, 0)
        if (requestedCommunityMode > 0) {
            deepLinkCommunityModeFlow.value = requestedCommunityMode
            intent.removeExtra(CommunityNotificationHelper.EXTRA_OPEN_COMMUNITY_MODE)
        }
    }
}

@Composable
fun BuildingApp(
    viewModel: BuildingViewModel,
    accountDisplayName: String? = null,
    isCloudConnected: Boolean = false,
    onConnectGoogleAccount: () -> Unit = {},
    initialCommunityBoardMode: Int = 0,
    onConsumeCommunityBoardMode: () -> Unit = {}
) {
    val currentRole by viewModel.currentRole.collectAsStateWithLifecycle()
    val managerTab by viewModel.managerTab.collectAsStateWithLifecycle()
    val residentTab by viewModel.residentTab.collectAsStateWithLifecycle()
    val technicianTab by viewModel.technicianTab.collectAsStateWithLifecycle()

    val building by viewModel.building.collectAsStateWithLifecycle()
    val chargeRule by viewModel.chargeRule.collectAsStateWithLifecycle()
    val currentFinancialPeriod by viewModel.currentFinancialPeriod.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val pendingUnits by viewModel.pendingUnits.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val pendingPayments by viewModel.pendingPayments.collectAsStateWithLifecycle()
    val tickets by viewModel.tickets.collectAsStateWithLifecycle()
    val repairOrders by viewModel.repairOrders.collectAsStateWithLifecycle()
    val announcements by viewModel.announcements.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val financialSummary by viewModel.financialSummary.collectAsStateWithLifecycle()

    val currentResidentUnit by viewModel.currentResidentUnit.collectAsStateWithLifecycle()
    val currentResidentPayments by viewModel.currentResidentPayments.collectAsStateWithLifecycle()
    val currentResidentTickets by viewModel.currentResidentTickets.collectAsStateWithLifecycle()
    val currentResidentRepairOrders by viewModel.currentResidentRepairOrders.collectAsStateWithLifecycle()

    val technicians by viewModel.technicians.collectAsStateWithLifecycle()
    val currentTechnician by viewModel.currentTechnician.collectAsStateWithLifecycle()
    val currentTechnicianNotifications by viewModel.currentTechnicianNotifications.collectAsStateWithLifecycle()
    val pendingTechnicianOffers by viewModel.pendingTechnicianOffers.collectAsStateWithLifecycle()
    val activeTechnicianOrders by viewModel.activeTechnicianOrders.collectAsStateWithLifecycle()

    val isManagerOnline by viewModel.isManagerOnline.collectAsStateWithLifecycle()
    val lastSyncTimestamp by viewModel.lastSyncTimestamp.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val unsyncedRecordsCount by viewModel.unsyncedRecordsCount.collectAsStateWithLifecycle()
    val userMessage by viewModel.userMessage.collectAsStateWithLifecycle()
    val managerQrState by viewModel.managerQrState.collectAsStateWithLifecycle()

    val cachedResidents by viewModel.cachedResidents.collectAsStateWithLifecycle()
    val visitorLogs by viewModel.visitorLogs.collectAsStateWithLifecycle()
    val activeInsideVisitors by viewModel.activeInsideVisitors.collectAsStateWithLifecycle()
    val isFirestoreSyncing by viewModel.isFirestoreSyncing.collectAsStateWithLifecycle()
    val firestoreSyncSummary by viewModel.firestoreSyncSummary.collectAsStateWithLifecycle()
    val presenceMapSnapshot by viewModel.presenceMapSnapshot.collectAsStateWithLifecycle()
    val deviceLocation by viewModel.deviceLocation.collectAsStateWithLifecycle()

    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val isBiometricDashboardLockEnabled by viewModel.isBiometricDashboardLockEnabled.collectAsStateWithLifecycle()

    val contextForStores = LocalContext.current
    val parmisApp = contextForStores.applicationContext as? ParmisApplication
    val financePolicyStore = remember(parmisApp) { parmisApp?.financePolicyStore }
    val dataGovernanceStore = remember(parmisApp) { parmisApp?.dataGovernanceStore }
    val orderChatStore = remember(parmisApp) { parmisApp?.orderChatStore }
    val communityHubStore = remember(parmisApp) { parmisApp?.communityHubStore }
    val accountingStore = remember(parmisApp) { parmisApp?.accountingStore }
    val operationsStore = remember(parmisApp) { parmisApp?.operationsStore }
    val announcementExtrasStore = remember(parmisApp) { parmisApp?.announcementExtrasStore }
    val overdueReminderStore = remember(parmisApp) { parmisApp?.overdueReminderStore }
    val maintenanceEnhancementsStore = remember(parmisApp) { parmisApp?.maintenanceEnhancementsStore }

    LaunchedEffect(building?.id) {
        val bldId = building?.id.orEmpty()
        if (bldId.isNotBlank()) {
            viewModel.authPreferences.saveActiveBuildingId(bldId)
            financePolicyStore?.loadForBuilding(bldId)
            dataGovernanceStore?.loadForBuilding(bldId)
            orderChatStore?.loadForBuilding(bldId)
            communityHubStore?.loadForBuilding(bldId)
            accountingStore?.loadForBuilding(bldId)
            operationsStore?.loadForBuilding(bldId)
            announcementExtrasStore?.loadForBuilding(bldId)
            overdueReminderStore?.loadForBuilding(bldId)
            maintenanceEnhancementsStore?.loadForBuilding(bldId)
        } else {
            dataGovernanceStore?.clearSessionCache()
            orderChatStore?.clearSessionCache()
        }
    }

    DisposableEffect(building?.id, isCloudConnected, financePolicyStore, dataGovernanceStore, orderChatStore, communityHubStore, accountingStore, operationsStore, announcementExtrasStore) {
        val bldId = building?.id.orEmpty()
        if (bldId.isBlank() || !isCloudConnected) {
            onDispose { }
        } else {
            val policyReg = financePolicyStore?.let { store ->
                CommunityAndFinanceCloudSync.observeFinancePolicy(contextForStores, bldId) { remote ->
                    store.applyRemotePolicy(bldId, remote)
                }
            }
            val govPolicyReg = dataGovernanceStore?.let { store ->
                DataGovernanceCloudSync.observePolicy(contextForStores, bldId) { remote ->
                    store.applyRemotePolicy(bldId, remote)
                }
            }
            val entitlementsReg = dataGovernanceStore?.let { store ->
                DataGovernanceCloudSync.observeEntitlements(contextForStores, bldId) { remote ->
                    store.applyRemoteEntitlement(bldId, remote)
                }
            }
            val grantsReg = dataGovernanceStore?.let { store ->
                DataGovernanceCloudSync.observeContactGrants(contextForStores, bldId) { remote ->
                    store.applyRemoteContactGrant(bldId, remote)
                }
            }
            val orderChatReg = orderChatStore?.let { store ->
                OrderChatCloudSync.observeOrderMessages(contextForStores, bldId) { remoteMsgs ->
                    store.mergeRemoteMessages(bldId, remoteMsgs)
                }
            }
            val pollsReg = communityHubStore?.let { store ->
                CommunityAndFinanceCloudSync.observePolls(contextForStores, bldId) { remotePolls ->
                    store.mergeRemotePolls(bldId, remotePolls)
                }
            }
            val messagesReg = communityHubStore?.let { store ->
                CommunityAndFinanceCloudSync.observeDirectMessages(contextForStores, bldId) { remoteMsgs ->
                    store.mergeRemoteMessages(bldId, remoteMsgs)
                }
            }
            val reserveReg = accountingStore?.let { store ->
                OperationsAndAccountingCloudSync.observeReserveFund(contextForStores, bldId) { remote ->
                    store.applyRemoteReserveFund(bldId, remote)
                }
            }
            val templatesReg = accountingStore?.let { store ->
                OperationsAndAccountingCloudSync.observeRecurringTemplates(contextForStores, bldId) { remoteList ->
                    store.mergeRemoteTemplates(bldId, remoteList)
                }
            }
            val splitsReg = accountingStore?.let { store ->
                OperationsAndAccountingCloudSync.observeDebtSplits(contextForStores, bldId) { remoteMap ->
                    store.mergeRemoteDebtSplits(bldId, remoteMap)
                }
            }
            val contactsReg = operationsStore?.let { store ->
                OperationsAndAccountingCloudSync.observeEmergencyContacts(contextForStores, bldId) { remoteList ->
                    store.mergeRemoteCustomContacts(bldId, remoteList)
                }
            }
            val handoversReg = operationsStore?.let { store ->
                OperationsAndAccountingCloudSync.observeHandoverRecords(contextForStores, bldId) { remoteMap ->
                    store.mergeRemoteHandovers(bldId, remoteMap)
                }
            }
            val docsReg = operationsStore?.let { store ->
                OperationsAndAccountingCloudSync.observeDocuments(contextForStores, bldId) { remoteList ->
                    store.mergeRemoteDocuments(bldId, remoteList)
                }
            }
            val annExtrasReg = announcementExtrasStore?.let { store ->
                AnnouncementExtrasCloudSync.observeExtras(contextForStores, bldId) { remoteMap ->
                    store.mergeRemoteExtras(bldId, remoteMap)
                }
            }
            val coreRealtimeHandle = viewModel.startCoreRealtimeSync(contextForStores, bldId)
            onDispose {
                policyReg?.remove()
                govPolicyReg?.remove()
                entitlementsReg?.remove()
                grantsReg?.remove()
                orderChatReg?.remove()
                pollsReg?.remove()
                messagesReg?.remove()
                reserveReg?.remove()
                templatesReg?.remove()
                splitsReg?.remove()
                contactsReg?.remove()
                handoversReg?.remove()
                docsReg?.remove()
                annExtrasReg?.remove()
                coreRealtimeHandle.removeAll()
            }
        }
    }

    LaunchedEffect(building?.id, isCloudConnected, isManagerOnline) {
        com.example.data.sync.OfflineSyncQueueStore.ensureLoaded(contextForStores)
        val bldId = building?.id.orEmpty()
        if (bldId.isNotBlank() && isCloudConnected && isManagerOnline) {
            while (true) {
                com.example.data.sync.OfflineSyncQueueStore.flushQueue(contextForStores, bldId)
                kotlinx.coroutines.delay(45_000L)
            }
        }
    }

    LaunchedEffect(building) {
        val currentBuilding = building
        if (currentBuilding != null &&
            currentBuilding.id.isNotBlank() &&
            currentBuilding.name.isNotBlank() &&
            managerQrState == null
        ) {
            viewModel.getOrGenerateManagerQr()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(userMessage) {
        userMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.dismissUserMessage()
        }
    }

    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(pendingUnits, currentRole, building?.name) {
        if (currentRole == UserRole.MANAGER && pendingUnits.isNotEmpty()) {
            val notifiedKeys = viewModel.authPreferences.getNotifiedPendingUnitKeys()
            val newlyArrived = pendingUnits.filter {
                ManagerNotificationHelper.buildPendingUnitNotificationKey(it) !in notifiedKeys
            }
            if (newlyArrived.isNotEmpty()) {
                val buildingTitle = building?.name.orEmpty()
                newlyArrived.forEach { unit ->
                    ManagerNotificationHelper.showPendingJoinRequestNotification(
                        context = context,
                        buildingName = buildingTitle,
                        unit = unit
                    )
                    viewModel.authPreferences.markPendingUnitNotified(
                        ManagerNotificationHelper.buildPendingUnitNotificationKey(unit)
                    )
                }
                val alertMsg = if (newlyArrived.size == 1) {
                    val u = newlyArrived.first()
                    "درخواست عضویت جدید برای واحد ${u.unitNumber} (${u.residentName.ifBlank { "ساکن جدید" }}) وارد کارتابل مدیر شد."
                } else {
                    "${newlyArrived.size} درخواست عضویت جدید وارد کارتابل تأیید واحدها شد."
                }
                viewModel.showMessage(alertMsg)
            }
        }
    }

    LaunchedEffect(announcements, currentRole, building?.name) {
        if (currentRole == UserRole.RESIDENT && announcements.isNotEmpty()) {
            val notifiedKeys = viewModel.authPreferences.getNotifiedAnnouncementKeys()
            val newlyArrived = announcements.filter { item ->
                AnnouncementNotificationHelper.isInstantPushEnabled(item) &&
                    AnnouncementNotificationHelper.buildAnnouncementNotificationKey(item) !in notifiedKeys
            }
            if (newlyArrived.isNotEmpty()) {
                val buildingTitle = building?.name.orEmpty()
                newlyArrived.forEach { item ->
                    AnnouncementNotificationHelper.showAnnouncementNotification(
                        context = context,
                        buildingName = buildingTitle,
                        announcement = item
                    )
                    viewModel.authPreferences.markAnnouncementNotified(
                        AnnouncementNotificationHelper.buildAnnouncementNotificationKey(item)
                    )
                }
                val latest = newlyArrived.first()
                val alertMsg = if (newlyArrived.size == 1) {
                    "اعلان فوری ساختمان: «${latest.title}»"
                } else {
                    "${newlyArrived.size} اطلاعیه و خبر فوری جدید از مدیریت دریافت شد."
                }
                viewModel.showMessage(alertMsg)
            }
        }
    }

    val livePolls = if (communityHubStore != null) communityHubStore.polls.collectAsStateWithLifecycle().value else emptyList()
    val liveMessages = if (communityHubStore != null) communityHubStore.messages.collectAsStateWithLifecycle().value else emptyList()
    val livePolicy = if (financePolicyStore != null) financePolicyStore.policyFlow.collectAsStateWithLifecycle().value else null

    LaunchedEffect(livePolls, currentRole, building?.name) {
        if (currentRole == UserRole.RESIDENT && livePolls.isNotEmpty()) {
            val notified = viewModel.authPreferences.getNotifiedPollIds()
            livePolls.filter { !it.isClosed && it.id !in notified }.forEach { poll ->
                val shown = CommunityNotificationHelper.showNewPollNotification(context, building?.name.orEmpty(), poll)
                if (shown) viewModel.authPreferences.markPollNotified(poll.id)
            }
        }
    }

    LaunchedEffect(liveMessages, currentRole, currentResidentUnit?.id, building?.name) {
        if (liveMessages.isEmpty()) return@LaunchedEffect
        val notified = viewModel.authPreferences.getNotifiedDirectMessageIds()
        val activeUnit = currentResidentUnit
        val relevant = when (currentRole) {
            UserRole.MANAGER -> liveMessages.filter { !it.senderRole.equals("MANAGER", true) && !it.isReadByManager && it.id !in notified }
            UserRole.RESIDENT -> liveMessages.filter {
                it.senderRole.equals("MANAGER", true) && !it.isReadByResident &&
                    (activeUnit == null || it.unitId == activeUnit.id) &&
                    it.id !in notified
            }
            UserRole.TECHNICIAN -> emptyList()
        }
        relevant.forEach { msg ->
            val shown = CommunityNotificationHelper.showDirectMessageNotification(context, building?.name.orEmpty(), msg)
            if (shown) viewModel.authPreferences.markDirectMessageNotified(msg.id)
        }
    }

    LaunchedEffect(livePolicy, currentResidentUnit, currentRole, building?.name) {
        val unit = currentResidentUnit ?: return@LaunchedEffect
        val policy = livePolicy ?: return@LaunchedEffect
        if (currentRole != UserRole.RESIDENT) return@LaunchedEffect
        val key = CommunityNotificationHelper.buildDueReminderKey(unit.id)
        if (key in viewModel.authPreferences.getNotifiedDueReminderKeys()) return@LaunchedEffect
        if (CommunityNotificationHelper.shouldTriggerDueReminder(policy, unit.currentDebt)) {
            val shown = CommunityNotificationHelper.showChargeDueReminderNotification(
                context = context,
                buildingName = building?.name.orEmpty(),
                unit = unit,
                daysRemaining = policy.daysUntilDue(),
                policy = policy,
                formatCurrency = { viewModel.formatCurrency(it) }
            )
            if (shown) viewModel.authPreferences.markDueReminderNotified(key)
        }
    }

    val liveReminderRule = if (overdueReminderStore != null) {
        overdueReminderStore.rule.collectAsStateWithLifecycle().value
    } else {
        null
    }
    val liveDebtSplits = if (accountingStore != null) {
        accountingStore.debtSplits.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }

    LaunchedEffect(currentRole, building?.id, units, expenses, livePolicy, liveReminderRule, liveDebtSplits) {
        val store = overdueReminderStore ?: return@LaunchedEffect
        val rule = liveReminderRule ?: return@LaunchedEffect
        val bld = building ?: return@LaunchedEffect
        if (bld.id.isBlank() || !rule.enabled || !rule.isAnyAutoChannelEnabled) return@LaunchedEffect

        if (currentRole == UserRole.MANAGER && units.isNotEmpty()) {
            val candidates = OverdueReminderEngine.evaluateCandidates(
                buildingId = bld.id,
                buildingName = bld.name,
                units = units,
                expenses = expenses,
                policy = livePolicy,
                rule = rule,
                debtSplits = liveDebtSplits,
                store = store,
                formatCurrency = { viewModel.formatCurrency(it) }
            ).filter { it.isEligibleForAuto }

            if (candidates.isNotEmpty()) {
                val result = OverdueReminderEngine.dispatchReminders(
                    context = context,
                    buildingId = bld.id,
                    buildingName = bld.name,
                    candidates = candidates,
                    rule = rule,
                    triggerType = ReminderTriggerType.AUTO,
                    store = store,
                    communityHubStore = communityHubStore,
                    respectCooldown = true,
                    onDirectMessageSent = { msg ->
                        CommunityAndFinanceCloudSync.pushDirectMessage(context, bld.id, msg)
                    },
                    formatCurrency = { viewModel.formatCurrency(it) }
                )
                if (result.inAppSentCount > 0 || result.notificationSent) {
                    viewModel.showMessage(result.summaryMessage)
                }
            }
        } else if (currentRole == UserRole.RESIDENT && rule.sendLocalNotification) {
            val unit = currentResidentUnit ?: return@LaunchedEffect
            if (unit.currentDebt <= 0L || unit.currentDebt < rule.minDebtThreshold) return@LaunchedEffect
            val dueDay = livePolicy?.paymentDueDayOfMonth?.coerceIn(1, 29) ?: 10
            val todayDay = PersianDateUtil.currentJalaliDate().day
            if (todayDay < (dueDay + rule.startDaysAfterDue).coerceAtMost(30)) return@LaunchedEffect
            val key = "overdue_res_${bld.id}_${unit.id}_${PersianDateUtil.currentJalaliMonthKey()}"
            if (key in viewModel.authPreferences.getNotifiedDueReminderKeys()) return@LaunchedEffect
            val lateFee = if (rule.includeLateFeeEstimate && livePolicy != null) {
                livePolicy.calculateLateFee(unit.currentDebt, todayDay)
            } else 0L
            val shown = OverdueReminderNotificationHelper.showResidentOverdueNotification(
                context = context,
                buildingName = bld.name,
                unitNumber = unit.unitNumber,
                totalPayable = unit.currentDebt + lateFee,
                daysOverdue = (todayDay - dueDay).coerceAtLeast(0),
                includeExpensesHint = rule.includeRecentBuildingExpenses && expenses.isNotEmpty(),
                formatCurrency = { viewModel.formatCurrency(it) }
            )
            if (shown) viewModel.authPreferences.markDueReminderNotified(key)
        }
    }

    val scheduledServices by viewModel.scheduledServices.collectAsStateWithLifecycle()
    val liveWarranties = if (maintenanceEnhancementsStore != null) {
        maintenanceEnhancementsStore.warranties.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }
    val liveMaintenanceSettings = if (maintenanceEnhancementsStore != null) {
        maintenanceEnhancementsStore.settings.collectAsStateWithLifecycle().value
    } else {
        MaintenanceAutomationSettings()
    }
    var localCommunityBoardMode by remember { mutableStateOf(0) }
    val effectiveCommunityBoardMode = if (localCommunityBoardMode > 0) localCommunityBoardMode else initialCommunityBoardMode

    // Auto-post completed/paid repair order costs into building expense ledger (deduplicated)
    LaunchedEffect(repairOrders, building?.id, currentRole, liveMaintenanceSettings.autoPostRepairExpense) {
        val store = maintenanceEnhancementsStore ?: return@LaunchedEffect
        val bldId = building?.id.orEmpty()
        if (bldId.isBlank() || currentRole != UserRole.MANAGER || !liveMaintenanceSettings.autoPostRepairExpense) return@LaunchedEffect
        repairOrders.forEach { order ->
            val isCompleted = order.status in listOf(RepairOrderStatus.COMPLETED, RepairOrderStatus.PAID)
            if (isCompleted && order.finalCost > 0L && !order.isPaidFromFund && !store.isOrderExpensePosted(order.id)) {
                val existingSameExpense = expenses.any {
                    it.description.contains(order.orderCode) || it.title.contains(order.orderCode)
                }
                if (!existingSameExpense) {
                    viewModel.addExpense(
                        title = "تعمیر ${order.orderCode}: ${order.title}",
                        category = "تعمیرات و نگهداری",
                        amount = order.finalCost,
                        date = PersianDateUtil.todayJalali(),
                        description = "ثبت خودکار از سفارش تعمیر ${order.orderCode}${if (order.partsSummary.isNotBlank()) " • قطعات: ${order.partsSummary}" else ""}",
                        vendor = order.vendorCompany.ifBlank { order.technicianName },
                        receiptNo = ""
                    )
                    store.markOrderExpensePosted(bldId, order.id)
                    viewModel.showMessage("هزینه سفارش ${order.orderCode} به‌صورت خودکار در دفتر مالی ثبت شد.")
                } else {
                    store.markOrderExpensePosted(bldId, order.id)
                }
            }
        }
    }

    // Idempotent local notifications for due scheduled services & expiring warranties
    LaunchedEffect(
        building?.id,
        scheduledServices,
        liveWarranties,
        currentRole,
        liveMaintenanceSettings.serviceReminderDaysBefore,
        liveMaintenanceSettings.enableServiceDueNotifications
    ) {
        val store = maintenanceEnhancementsStore ?: return@LaunchedEffect
        val bld = building ?: return@LaunchedEffect
        if (bld.id.isBlank() || currentRole != UserRole.MANAGER) return@LaunchedEffect
        MaintenanceNotificationHelper.checkAndNotifyDueAlerts(
            context = context,
            buildingId = bld.id,
            buildingName = bld.name,
            services = scheduledServices,
            store = store
        )
    }

    val notificationReadStateStore = remember(context) { NotificationReadStateStore(context) }
    val notificationReadFingerprints by notificationReadStateStore.readFingerprints.collectAsStateWithLifecycle()
    LaunchedEffect(building?.id, currentRole, currentResidentUnit?.id) {
        notificationReadStateStore.loadForScope(
            buildingId = building?.id.orEmpty(),
            roleKey = currentRole.name,
            unitId = if (currentRole == UserRole.RESIDENT) currentResidentUnit?.id.orEmpty() else ""
        )
    }
    val liveAnnouncementExtras = if (announcementExtrasStore != null) {
        announcementExtrasStore.extrasMap.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }
    val allOrderChatMessages = if (orderChatStore != null) {
        orderChatStore.messagesFlow.collectAsStateWithLifecycle().value
    } else {
        emptyList()
    }
    val orderReadTimestamps = if (orderChatStore != null) {
        orderChatStore.readTimestampsFlow.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }
    val orderMessageCounts = remember(allOrderChatMessages) {
        allOrderChatMessages.groupingBy { it.orderId }.eachCount()
    }
    val orderUnreadCounts = remember(allOrderChatMessages, currentRole, orderReadTimestamps) {
        OrderChatStore.computeUnreadCounts(allOrderChatMessages, currentRole.name, orderReadTimestamps)
    }
    val orderLastSenderRoles = remember(allOrderChatMessages) {
        OrderChatStore.computeLastSenderRoleByOrder(allOrderChatMessages)
    }
    val totalUnreadOrderChatCount = remember(
        orderUnreadCounts,
        currentRole,
        repairOrders,
        currentResidentRepairOrders,
        currentTechnician?.id,
        currentTechnician?.fullName
    ) {
        val visibleOrderIds = when (currentRole) {
            UserRole.MANAGER -> repairOrders.map { it.id }.toSet()
            UserRole.RESIDENT -> currentResidentRepairOrders.map { it.id }.toSet()
            UserRole.TECHNICIAN -> {
                val tech = currentTechnician
                if (tech == null) emptySet()
                else repairOrders.filter {
                    com.example.util.TechnicianEarningsAnalytics.matchesTechnician(tech, it)
                }.map { it.id }.toSet()
            }
        }
        orderUnreadCounts.filterKeys { it in visibleOrderIds }.values.sum()
    }
    val notificationCenterItems = remember(
        currentRole, pendingUnits, pendingPayments, currentResidentPayments, units,
        currentResidentUnit, tickets, currentResidentTickets, repairOrders, currentResidentRepairOrders,
        scheduledServices, liveWarranties, announcements, liveAnnouncementExtras, livePolls, liveMessages,
        liveMaintenanceSettings.serviceReminderDaysBefore, liveMaintenanceSettings.warrantyAlertDaysBefore,
        totalUnreadOrderChatCount
    ) {
        val unreadMsgs = if (currentRole == UserRole.MANAGER) {
            liveMessages.count { !it.isReadByManager }
        } else {
            liveMessages.count { !it.isReadByResident && (currentResidentUnit == null || it.unitId == currentResidentUnit?.id) }
        }
        val residentUnitId = currentResidentUnit?.id.orEmpty()
        val unreadAnns = if (currentRole == UserRole.RESIDENT && residentUnitId.isNotBlank()) {
            announcements.count { ann ->
                val ext = liveAnnouncementExtras[ann.id]
                ext == null || residentUnitId !in ext.readByUnitIds
            }
        } else 0
        UnifiedNotificationAggregator.buildItems(
            role = currentRole,
            pendingUnits = pendingUnits,
            pendingPayments = if (currentRole == UserRole.MANAGER) pendingPayments else currentResidentPayments.filter { it.status.contains("PENDING", true) },
            debtorUnitsCount = units.count { it.currentDebt > 0L },
            residentUnitDebt = currentResidentUnit?.currentDebt ?: 0L,
            tickets = if (currentRole == UserRole.MANAGER) tickets else currentResidentTickets,
            repairOrders = if (currentRole == UserRole.MANAGER) repairOrders else currentResidentRepairOrders,
            scheduledServices = scheduledServices,
            warranties = liveWarranties,
            announcements = announcements,
            activePollsCount = livePolls.count { !it.isClosed },
            unreadMessagesCount = unreadMsgs,
            formatCurrency = { viewModel.formatCurrency(it) },
            serviceReminderDaysBefore = liveMaintenanceSettings.serviceReminderDaysBefore,
            warrantyAlertDaysBefore = liveMaintenanceSettings.warrantyAlertDaysBefore,
            unreadAnnouncementsCount = unreadAnns,
            unreadOrderChatCount = totalUnreadOrderChatCount
        )
    }
    val unreadNotificationCount = remember(notificationCenterItems, notificationReadFingerprints) {
        notificationCenterItems.count { !it.isReadIn(notificationReadFingerprints) }
    }
    val hasHighPriorityUnreadNotifications = remember(notificationCenterItems, notificationReadFingerprints) {
        notificationCenterItems.any { !it.isReadIn(notificationReadFingerprints) && it.severity == NotificationSeverity.HIGH }
    }

    var dialogState by remember { mutableStateOf(AppModalDialogsState()) }
    var localTicketsInitialSection by remember { mutableStateOf(0) }
    var showResidentScanner by remember { mutableStateOf(false) }
    var showPresenceMap by remember { mutableStateOf(false) }
    var isManagerLockedByBackground by remember { mutableStateOf(false) }
    var stoppedInBackgroundAt by remember { mutableStateOf(0L) }

    DisposableEffect(lifecycleOwner, currentRole, isBiometricDashboardLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            val canVerifyManagerIdentity =
                BiometricAuthManager.isBiometricAvailable(context) || viewModel.hasManagerPassword()
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (currentRole == UserRole.MANAGER && isBiometricDashboardLockEnabled && canVerifyManagerIdentity) {
                        stoppedInBackgroundAt = System.currentTimeMillis()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (stoppedInBackgroundAt > 0L &&
                        currentRole == UserRole.MANAGER &&
                        isBiometricDashboardLockEnabled &&
                        canVerifyManagerIdentity
                    ) {
                        stoppedInBackgroundAt = 0L
                        isManagerLockedByBackground = true
                    } else {
                        stoppedInBackgroundAt = 0L
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val pendingInviteInput by viewModel.pendingInviteInput.collectAsStateWithLifecycle()
    LaunchedEffect(pendingInviteInput) {
        pendingInviteInput?.let { invite ->
            dialogState = dialogState.copy(showQrJoinDialog = true, prefillJoinInvite = invite)
            viewModel.consumePendingInviteInput()
        }
    }

    val isSubTabActive = when (currentRole) {
        UserRole.MANAGER -> managerTab != ManagerTab.DASHBOARD
        UserRole.RESIDENT -> residentTab != ResidentTab.HOME
        UserRole.TECHNICIAN -> technicianTab != TechnicianTab.OFFERS
    }
    BackHandler(enabled = isSubTabActive) {
        when (currentRole) {
            UserRole.MANAGER -> viewModel.selectManagerTab(ManagerTab.DASHBOARD)
            UserRole.RESIDENT -> viewModel.selectResidentTab(ResidentTab.HOME)
            UserRole.TECHNICIAN -> viewModel.selectTechnicianTab(TechnicianTab.OFFERS)
        }
    }

    if (showResidentScanner) {
        BackHandler { showResidentScanner = false }
        ResidentQrScanScreen(
            building = building,
            units = units,
            relay = viewModel.relay,
            onLookupCloudInvite = viewModel::lookupCloudInviteCode,
            onNavigateBack = { showResidentScanner = false },
            onConfirmActivation = { qr, unitNum, name, phone ->
                showResidentScanner = false
                viewModel.processResidentFirstLoginWithQr(qr, unitNum, name, phone)
            }
        )
        return
    }

    val governancePolicy = if (dataGovernanceStore != null) {
        dataGovernanceStore.policyFlow.collectAsStateWithLifecycle().value
    } else {
        DataGovernancePolicy()
    }
    val governanceEntitlements = if (dataGovernanceStore != null) {
        dataGovernanceStore.entitlementsFlow.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }
    val governanceContactGrants = if (dataGovernanceStore != null) {
        dataGovernanceStore.contactGrantsFlow.collectAsStateWithLifecycle().value
    } else {
        emptyMap()
    }

    LaunchedEffect(building?.id, payments, currentRole) {
        val bldId = building?.id.orEmpty()
        if (bldId.isBlank() || dataGovernanceStore == null) return@LaunchedEffect
        if (currentRole == UserRole.MANAGER) {
            payments.filter {
                it.status.equals("Approved", ignoreCase = true) &&
                    DataAccessPolicyEngine.isRegistrationFeePayment(it) &&
                    governanceEntitlements[it.unitId]?.registrationFeePaid != true
            }.forEach { payment ->
                val granted = dataGovernanceStore.setEntitlement(
                    buildingId = bldId,
                    unitId = payment.unitId,
                    registrationFeePaid = true,
                    approvedBy = "مدیر ساختمان",
                    paymentReceiptId = payment.id
                )
                DataGovernanceCloudSync.pushEntitlement(contextForStores, bldId, granted)
            }
        }
    }

    LaunchedEffect(building?.id, repairOrders, technicians, governancePolicy, currentRole) {
        val bldId = building?.id.orEmpty()
        if (bldId.isBlank() || dataGovernanceStore == null) return@LaunchedEffect
        val changed = dataGovernanceStore.syncContactGrantsFromOrders(
            buildingId = bldId,
            orders = repairOrders,
            technicians = technicians,
            policy = governancePolicy
        )
        if (currentRole == UserRole.MANAGER && isCloudConnected) {
            changed.forEach { grant ->
                DataGovernanceCloudSync.pushContactGrant(contextForStores, bldId, grant)
            }
        }
    }

    val governanceUiState = remember(
        currentRole,
        currentResidentUnit?.id,
        currentResidentUnit?.unitNumber,
        currentTechnician?.id,
        governancePolicy,
        governanceEntitlements,
        governanceContactGrants,
        repairOrders,
        payments,
        orderMessageCounts,
        orderUnreadCounts,
        orderLastSenderRoles
    ) {
        DataGovernanceUiState(
            role = currentRole,
            currentUnitId = currentResidentUnit?.id.orEmpty(),
            currentUnitNumber = currentResidentUnit?.unitNumber,
            currentTechnicianId = currentTechnician?.id.orEmpty(),
            policy = governancePolicy,
            entitlements = governanceEntitlements,
            contactGrants = governanceContactGrants,
            repairOrders = repairOrders,
            payments = payments,
            onRequestUnlock = { eval, subject ->
                dialogState = dialogState.copy(
                    pendingUnlockEvaluation = eval,
                    pendingUnlockSubject = subject
                )
            },
            onPayRegistrationFee = {
                dialogState = dialogState.copy(
                    showNewPaymentDialog = true,
                    prefillRegistrationFeePayment = true
                )
            },
            onAuditManagerPhoneAccess = { subject ->
                viewModel.recordGovernanceAuditEvent(
                    actionType = "TECH_PHONE_ACCESSED_BY_MANAGER",
                    description = "مشاهده یا تماس با شماره حساس توسط مدیر: $subject"
                )
            },
            orderMessageCounts = orderMessageCounts,
            orderUnreadCounts = orderUnreadCounts,
            orderLastSenderRoles = orderLastSenderRoles,
            onOpenOrderChat = { order ->
                dialogState = dialogState.copy(activeChatOrder = order)
            }
        )
    }

    CompositionLocalProvider(LocalDataGovernanceContext provides governanceUiState) {
    if (showPresenceMap) {
        val mapDebtSplits = if (accountingStore != null) {
            accountingStore.debtSplits.collectAsStateWithLifecycle().value
        } else {
            emptyMap()
        }
        PresenceMapRoute(
            viewModel = viewModel,
            presenceMapSnapshot = presenceMapSnapshot,
            currentRole = currentRole,
            currentTechnician = currentTechnician,
            deviceLocation = deviceLocation,
            repairOrders = repairOrders,
            dialogState = dialogState,
            onDialogStateChange = { dialogState = it },
            debtSplits = mapDebtSplits,
            onBack = { showPresenceMap = false }
        )
        return@CompositionLocalProvider
    }

    LiquidGlassAmbientBackground(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavigationRail) {
                    AdaptiveNavigationRail(
                        currentRole = currentRole,
                        managerTab = managerTab,
                        residentTab = residentTab,
                        technicianTab = technicianTab,
                        pendingPaymentsCount = pendingPayments.size,
                        pendingUnitsCount = pendingUnits.size,
                        pendingTechnicianOffersCount = pendingTechnicianOffers.size,
                        unreadOrderChatCount = totalUnreadOrderChatCount,
                        onSelectManagerTab = { viewModel.selectManagerTab(it) },
                        onSelectResidentTab = { viewModel.selectResidentTab(it) },
                        onSelectTechnicianTab = { viewModel.selectTechnicianTab(it) },
                        isDarkTheme = isDarkTheme,
                        onToggleDarkTheme = { viewModel.toggleDarkTheme(!isDarkTheme) }
                    )
                }

                val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val floatingDockInset = if (useNavigationRail) 0.dp else (94.dp + navBarBottom)
                val glassColors = LocalGlassColors.current

                val activeSyncError by viewModel.activeSyncError.collectAsStateWithLifecycle()

                CompositionLocalProvider(
                    LocalFloatingChromeInsets provides FloatingChromeInsets(
                        topPadding = 0.dp,
                        bottomPadding = floatingDockInset
                    )
                ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    topBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    BuildingTopBar(
                        buildingName = building?.name ?: stringResource(R.string.app_name),
                        currentRole = currentRole,
                        isManagerOnline = isManagerOnline,
                        isCloudConnected = isCloudConnected,
                        pendingPaymentsCount = pendingPayments.size,
                        pendingUnitsCount = pendingUnits.size,
                        activeVisitorsCount = activeInsideVisitors.size,
                        isDarkTheme = isDarkTheme,
                        onToggleDarkTheme = { viewModel.toggleDarkTheme(!isDarkTheme) },
                        allowRoleSwitch = viewModel.isUserSwitchingAllowed,
                        onSelectRole = if (viewModel.isUserSwitchingAllowed) { targetRole ->
                            if (targetRole == UserRole.MANAGER && currentRole != UserRole.MANAGER && isBiometricDashboardLockEnabled) {
                                if (activity != null && BiometricAuthManager.isBiometricAvailable(activity)) {
                                    BiometricAuthManager.authenticateForDashboardAccess(
                                        activity = activity,
                                        dashboardTitle = "داشبورد مدیریت ساختمان",
                                        onSuccess = {
                                            viewModel.recordBiometricSuccess()
                                            viewModel.switchRole(UserRole.MANAGER)
                                            viewModel.showMessage("احراز هویت بیومتریک تأیید شد.")
                                        },
                                        onError = { code, _ ->
                                            if (code != androidx.biometric.BiometricPrompt.ERROR_USER_CANCELED) {
                                                dialogState = dialogState.copy(showBiometricAuthForManagerDashboard = true)
                                            }
                                        },
                                        onFailed = {
                                            dialogState = dialogState.copy(showBiometricAuthForManagerDashboard = true)
                                        }
                                    )
                                } else {
                                    dialogState = dialogState.copy(showBiometricAuthForManagerDashboard = true)
                                }
                            } else {
                                viewModel.switchRole(targetRole)
                            }
                        } else null,
                        onServerStatusClick = { dialogState = dialogState.copy(showServerStatusDialog = true) },
                        onQrActionClick = {
                            if (currentRole == UserRole.MANAGER) {
                                dialogState = dialogState.copy(showQrInviteDialog = true)
                            } else {
                                showResidentScanner = true
                            }
                        },
                        onPendingUnitsClick = { viewModel.openManagerUnitsFromNotification() },
                        onVisitorLogClick = { dialogState = dialogState.copy(showVisitorManagementDialog = true) },
                        onPresenceMapClick = { showPresenceMap = true },
                        livePresenceCount = presenceMapSnapshot.insideVisitorsCount + presenceMapSnapshot.onlineTechsCount,
                        onSecuritySettingsClick = { dialogState = dialogState.copy(showSecurityDialog = true) },
                        onBuildingSettingsClick = { viewModel.selectManagerTab(ManagerTab.BUILDING_MGMT) },
                        onAiAssistantClick = { dialogState = dialogState.copy(showAiAssistantDialog = true) },
                        notificationCount = notificationCenterItems.size,
                        unreadNotificationCount = unreadNotificationCount,
                        hasHighPriorityNotifications = hasHighPriorityUnreadNotifications,
                        onNotificationCenterClick = { dialogState = dialogState.copy(showUnifiedNotificationCenter = true) }
                    )
                    com.example.ui.components.SyncErrorTopBanner(
                        errorMessage = activeSyncError,
                        onRetry = {
                            viewModel.clearSyncError()
                            viewModel.triggerFirestoreSync()
                        },
                        onDismiss = { viewModel.clearSyncError() }
                    )
                    }
                },
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = if (useNavigationRail) 12.dp else 88.dp)
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding()),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 1120.dp)
                            .fillMaxWidth()
                            .fillMaxHeight()
                    ) {
                        AppRoleDashboardContent(
                            viewModel = viewModel,
                            currentRole = currentRole,
                            managerTab = managerTab,
                            residentTab = residentTab,
                            technicianTab = technicianTab,
                            building = building,
                            chargeRule = chargeRule,
                            units = units,
                            pendingUnits = pendingUnits,
                            expenses = expenses,
                            payments = payments,
                            pendingPayments = pendingPayments,
                            tickets = tickets,
                            repairOrders = repairOrders,
                            announcements = announcements,
                            auditLogs = auditLogs,
                            financialSummary = financialSummary,
                            currentResidentUnit = currentResidentUnit,
                            currentResidentPayments = currentResidentPayments,
                            currentResidentTickets = currentResidentTickets,
                            currentResidentRepairOrders = currentResidentRepairOrders,
                            technicians = technicians,
                            currentTechnician = currentTechnician,
                            currentTechnicianNotifications = currentTechnicianNotifications,
                            pendingTechnicianOffers = pendingTechnicianOffers,
                            activeTechnicianOrders = activeTechnicianOrders,
                            isManagerOnline = isManagerOnline,
                            syncState = syncState,
                            unsyncedRecordsCount = unsyncedRecordsCount,
                            lastSyncTimestamp = lastSyncTimestamp,
                            isBiometricDashboardLockEnabled = isBiometricDashboardLockEnabled,
                            isFirestoreSyncing = isFirestoreSyncing,
                            firestoreSyncSummary = firestoreSyncSummary,
                            managerQrState = managerQrState,
                            presenceMapSnapshot = presenceMapSnapshot,
                            onOpenPresenceMap = { showPresenceMap = true },
                            dialogState = dialogState,
                            onDialogStateChange = { dialogState = it },
                            currentFinancialPeriod = currentFinancialPeriod,
                            financePolicyStore = financePolicyStore,
                            communityHubStore = communityHubStore,
                            accountingStore = accountingStore,
                            operationsStore = operationsStore,
                            announcementExtrasStore = announcementExtrasStore,
                            overdueReminderStore = overdueReminderStore,
                            maintenanceEnhancementsStore = maintenanceEnhancementsStore,
                            initialCommunityBoardMode = effectiveCommunityBoardMode,
                            onConsumeCommunityBoardMode = {
                                localCommunityBoardMode = 0
                                onConsumeCommunityBoardMode()
                            },
                            initialTicketsSection = localTicketsInitialSection,
                            onConsumeTicketsSection = { localTicketsInitialSection = 0 }
                        )
                    }
                }
            }

            // True floating bottom Liquid Glass dock overlaid directly above scrolling content
            if (!useNavigationRail) {
                val hasCustomBg = LocalUiAppearance.current.hasCustomBackground
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(106.dp + navBarBottom)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    glassColors.dockScrim.copy(alpha = if (hasCustomBg) 0.22f else 0.42f),
                                    glassColors.dockScrim.copy(alpha = if (hasCustomBg) 0.48f else 0.80f)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    CompactBottomNavigationBar(
                        currentRole = currentRole,
                        managerTab = managerTab,
                        residentTab = residentTab,
                        technicianTab = technicianTab,
                        pendingPaymentsCount = pendingPayments.size,
                        pendingUnitsCount = pendingUnits.size,
                        pendingTechnicianOffersCount = pendingTechnicianOffers.size,
                        unreadOrderChatCount = totalUnreadOrderChatCount,
                        onSelectManagerTab = { viewModel.selectManagerTab(it) },
                        onSelectResidentTab = { viewModel.selectResidentTab(it) },
                        onSelectTechnicianTab = { viewModel.selectTechnicianTab(it) }
                    )
                }
            }
                }
                }
        }
    }
    }

    AppModalDialogsHost(
        state = dialogState,
        onStateChange = { dialogState = it },
        viewModel = viewModel,
        currentRole = currentRole,
        building = building,
        chargeRule = chargeRule,
        currentFinancialPeriod = currentFinancialPeriod,
        units = units,
        currentResidentUnit = currentResidentUnit,
        cachedResidents = cachedResidents,
        visitorLogs = visitorLogs,
        isManagerOnline = isManagerOnline,
        syncState = syncState,
        unsyncedRecordsCount = unsyncedRecordsCount,
        lastSyncTimestamp = lastSyncTimestamp,
        isFirestoreSyncing = isFirestoreSyncing,
        firestoreSyncSummary = firestoreSyncSummary,
        isDarkTheme = isDarkTheme,
        accountDisplayName = accountDisplayName,
        isCloudConnected = isCloudConnected,
        onConnectGoogleAccount = onConnectGoogleAccount,
        financePolicyStore = financePolicyStore,
        dataGovernanceStore = dataGovernanceStore,
        orderChatStore = orderChatStore,
        communityHubStore = communityHubStore,
        accountingStore = accountingStore,
        operationsStore = operationsStore,
        announcementExtrasStore = announcementExtrasStore,
        overdueReminderStore = overdueReminderStore,
        maintenanceEnhancementsStore = maintenanceEnhancementsStore,
        notificationCenterItems = notificationCenterItems,
        notificationReadFingerprints = notificationReadFingerprints,
        onMarkNotificationRead = { item ->
            notificationReadStateStore.markRead(item.id, item.fingerprint)
        },
        onMarkAllNotificationsRead = { allItems ->
            notificationReadStateStore.markAllRead(allItems.map { it.id to it.fingerprint })
            viewModel.showMessage("همه اعلان‌ها به‌عنوان خوانده‌شده علامت خوردند.")
        },
        onResetNotificationReadState = {
            notificationReadStateStore.clearAllRead()
            viewModel.showMessage("همه اعلان‌های فعال مجدداً به‌عنوان جدید نمایش داده می‌شوند.")
        },
        onNotificationCenterAction = { action ->
            when (action) {
                NotificationTargetAction.OPEN_FINANCE -> {
                    if (currentRole == UserRole.MANAGER) viewModel.selectManagerTab(ManagerTab.FINANCE)
                    else viewModel.selectResidentTab(ResidentTab.MY_PAYMENTS)
                }
                NotificationTargetAction.OPEN_OVERDUE_REMINDERS -> {
                    viewModel.selectManagerTab(ManagerTab.FINANCE)
                    dialogState = dialogState.copy(showOverdueReminderDispatchDialog = true)
                }
                NotificationTargetAction.OPEN_UNITS -> viewModel.selectManagerTab(ManagerTab.UNITS)
                NotificationTargetAction.OPEN_REPAIR_ORDERS -> {
                    localTicketsInitialSection = 0
                    when (currentRole) {
                        UserRole.MANAGER -> viewModel.selectManagerTab(ManagerTab.TICKETS)
                        UserRole.RESIDENT -> viewModel.selectResidentTab(ResidentTab.MY_TICKETS)
                        UserRole.TECHNICIAN -> viewModel.selectTechnicianTab(TechnicianTab.ACTIVE_JOBS)
                    }
                }
                NotificationTargetAction.OPEN_TICKETS -> {
                    localTicketsInitialSection = 1
                    if (currentRole == UserRole.MANAGER) viewModel.selectManagerTab(ManagerTab.TICKETS)
                    else viewModel.selectResidentTab(ResidentTab.MY_TICKETS)
                }
                NotificationTargetAction.OPEN_SCHEDULED_SERVICES -> {
                    localTicketsInitialSection = 2
                    if (currentRole == UserRole.MANAGER) viewModel.selectManagerTab(ManagerTab.TICKETS)
                    else viewModel.selectResidentTab(ResidentTab.MY_TICKETS)
                }
                NotificationTargetAction.OPEN_WARRANTIES -> {
                    localTicketsInitialSection = 3
                    if (currentRole == UserRole.MANAGER) viewModel.selectManagerTab(ManagerTab.TICKETS)
                    else viewModel.selectResidentTab(ResidentTab.MY_TICKETS)
                }
                NotificationTargetAction.OPEN_ANNOUNCEMENTS -> {
                    localCommunityBoardMode = 0
                    if (currentRole == UserRole.MANAGER) viewModel.selectManagerTab(ManagerTab.ANNOUNCEMENTS)
                    else viewModel.selectResidentTab(ResidentTab.ANNOUNCEMENTS)
                }
                NotificationTargetAction.OPEN_POLLS -> {
                    localCommunityBoardMode = 2
                    if (currentRole == UserRole.MANAGER) viewModel.selectManagerTab(ManagerTab.ANNOUNCEMENTS)
                    else viewModel.selectResidentTab(ResidentTab.ANNOUNCEMENTS)
                }
                NotificationTargetAction.OPEN_MESSAGES -> {
                    localCommunityBoardMode = 3
                    if (currentRole == UserRole.MANAGER) viewModel.selectManagerTab(ManagerTab.ANNOUNCEMENTS)
                    else viewModel.selectResidentTab(ResidentTab.ANNOUNCEMENTS)
                }
            }
        }
    )

    val canVerifyBackgroundLock = isManagerLockedByBackground &&
        currentRole == UserRole.MANAGER &&
        isBiometricDashboardLockEnabled &&
        (BiometricAuthManager.isBiometricAvailable(context) || viewModel.hasManagerPassword())
    if (canVerifyBackgroundLock) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("manager_background_lock_overlay"),
            color = MaterialTheme.colorScheme.background
        ) {
            BiometricDashboardAuthDialog(
                targetRole = UserRole.MANAGER,
                title = "بازگشایی قفل داشبورد مدیریت",
                subtitle = "برای محافظت از اطلاعات مالی پس از بازگشت از پس‌زمینه، هویت خود را تأیید کنید.",
                allowDismiss = false,
                dismissButtonText = "خروج از حساب کاربری",
                onAuthenticateSuccess = {
                    viewModel.recordBiometricSuccess()
                    isManagerLockedByBackground = false
                },
                onVerifyPassword = { entered -> viewModel.verifyManagerPassword(entered) },
                onDismiss = {
                    isManagerLockedByBackground = false
                    viewModel.logout()
                }
            )
        }
    }
    }
}
