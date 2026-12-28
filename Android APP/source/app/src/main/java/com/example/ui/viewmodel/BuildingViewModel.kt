package com.example.ui.viewmodel

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.model.AnnouncementEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.BuildingWithDetails
import com.example.data.model.ExpenseEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.ManagerEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.model.TechnicianOfferStatus
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.CloudInviteResolutionResult
import com.example.data.sync.DiscoveredBuildingResult
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.NetworkDiagnosticReport
import com.example.data.sync.ParsedSyncErrorDetail
import com.example.data.sync.SyncState
import com.example.util.DeviceGeoPoint
import com.example.util.PersianDateUtil
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BuildingViewModel(
    private val repository: BuildingRepository,
    private val allowUserSwitchingInSession: Boolean = BuildConfig.DEBUG
) : ViewModel() {

    val isUserSwitchingAllowed: Boolean get() = allowUserSwitchingInSession
    val relay = repository.relay
    val authPreferences = repository.authPreferences

    private fun <T> Flow<T>.uiState(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    private val _selectedTechnicianId = MutableStateFlow(authPreferences.getLoggedInTechnicianId())
    val selectedTechnicianId: StateFlow<String> = _selectedTechnicianId.asStateFlow()

    private val _isBuildingSetupCompleted = MutableStateFlow(authPreferences.isBuildingSetupCompleted())
    val isBuildingSetupCompleted: StateFlow<Boolean> = _isBuildingSetupCompleted.asStateFlow()

    private val authHelper = BuildingAuthHelper(repository, viewModelScope) { _userMessage.value = it }
    private val opsHelper = BuildingOperationsHelper(repository, viewModelScope) { _userMessage.value = it }
    private val setupHelper = BuildingSetupHelper(
        repository, viewModelScope, { _isBuildingSetupCompleted.value = it }
    ) { _userMessage.value = it }
    private val repairOpsHelper = RepairOrderOperationsHelper(repository, viewModelScope) { _userMessage.value = it }
    private val scheduledOpsHelper = ScheduledServiceOperationsHelper(repository, viewModelScope) { _userMessage.value = it }
    private val serviceOfferHelper = ServiceOfferOperationsHelper(repository, viewModelScope) { _userMessage.value = it }
    private val locationCoordinator = BuildingLocationCoordinator(repository, viewModelScope) { _userMessage.value = it }
    private val technicianHelper = TechnicianOperationsHelper(repository, viewModelScope, { _selectedTechnicianId.value = it }) { _userMessage.value = it }
    private val crossDeviceCoordinator = CrossDeviceSessionCoordinator(repository, viewModelScope) { _userMessage.value = it }

    private val _isLocallyAuthenticated = MutableStateFlow(authPreferences.isLoggedIn())
    val isLocallyAuthenticated: StateFlow<Boolean> = _isLocallyAuthenticated.asStateFlow()

    private val _authState = MutableStateFlow<AuthUiState>(
        if (authPreferences.isLoggedIn()) {
            AuthUiState.Authenticated(authPreferences.getLoggedInRole(), authPreferences.getLoggedInUnitId())
        } else {
            AuthUiState.LoggedOut
        }
    )
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _isSigningInGoogle = MutableStateFlow(false)
    val isSigningInGoogle: StateFlow<Boolean> = _isSigningInGoogle.asStateFlow()

    private val _authErrorMessage = MutableStateFlow<String?>(null)
    val authErrorMessage: StateFlow<String?> = _authErrorMessage.asStateFlow()

    private var hasAttemptedAutoSignIn = false
    private var activeSessionUid: String? = repository.firebaseAuthManager.currentUser?.uid
    private var pendingDeepLinkOffer: Pair<String, String>? = null
    private val _pendingInviteInput = MutableStateFlow<String?>(null)
    val pendingInviteInput: StateFlow<String?> = _pendingInviteInput.asStateFlow()

    private val _isBiometricEnabled = MutableStateFlow(authPreferences.isBiometricEnabled())
    val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()

    private val _isBiometricDashboardLockEnabled = MutableStateFlow(authPreferences.isBiometricDashboardLockEnabled())
    val isBiometricDashboardLockEnabled: StateFlow<Boolean> = _isBiometricDashboardLockEnabled.asStateFlow()

    private val _uiAppearance = MutableStateFlow(authPreferences.getUiAppearanceSettings())
    val uiAppearance: StateFlow<com.example.ui.theme.UiAppearanceSettings> = _uiAppearance.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(authPreferences.isDarkThemeEnabled())
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    val firebaseUser: StateFlow<FirebaseUser?> = repository.firebaseAuthManager.observeAuthState()
        .uiState(repository.firebaseAuthManager.currentUser)

    val isCloudConnected: StateFlow<Boolean> = firebaseUser.map { it != null }.uiState(repository.firebaseAuthManager.currentUser != null)

    private val _currentRole = MutableStateFlow(if (authPreferences.isLoggedIn()) authPreferences.getLoggedInRole() else UserRole.MANAGER)
    val currentRole: StateFlow<UserRole> = _currentRole.asStateFlow()

    private val _selectedResidentUnitId = MutableStateFlow(authPreferences.getLoggedInUnitId())
    val selectedResidentUnitId: StateFlow<String> = _selectedResidentUnitId.asStateFlow()

    private val _managerTab = MutableStateFlow(ManagerTab.DASHBOARD)
    val managerTab: StateFlow<ManagerTab> = _managerTab.asStateFlow()

    private val _residentTab = MutableStateFlow(ResidentTab.HOME)
    val residentTab: StateFlow<ResidentTab> = _residentTab.asStateFlow()

    private val _technicianTab = MutableStateFlow(TechnicianTab.OFFERS)
    val technicianTab: StateFlow<TechnicianTab> = _technicianTab.asStateFlow()

    private val _managerQrState = MutableStateFlow<ManagerQrState?>(null)
    val managerQrState: StateFlow<ManagerQrState?> = _managerQrState.asStateFlow()

    val buildingConfig = repository.buildingConfig.uiState(null)
    val building = repository.primaryBuilding.uiState(null)
    val buildingDetails: StateFlow<BuildingWithDetails?> = repository.primaryBuildingWithDetails.uiState(null)
    val managers: StateFlow<List<ManagerEntity>> = repository.allManagers.uiState(emptyList())
    val chargeRule = repository.primaryChargeRule.uiState(null)
    val currentFinancialPeriod = repository.currentFinancialPeriod.uiState(null)
    val allFinancialPeriods = repository.allFinancialPeriods.uiState(emptyList())
    val units = repository.allUnits.uiState(emptyList())
    val pendingUnits = repository.pendingUnits.uiState(emptyList())
    val expenses = repository.allExpenses.uiState(emptyList())
    val payments = repository.allPayments.uiState(emptyList())
    val pendingPayments = repository.pendingPayments.uiState(emptyList())
    val tickets = repository.allTickets.uiState(emptyList())
    val repairOrders = repository.allRepairOrders.uiState(emptyList())
    val scheduledServices: StateFlow<List<ScheduledServiceEntity>> = repository.allScheduledServices.uiState(emptyList())
    val serviceOffers: StateFlow<List<ServiceOfferEntity>> = repository.allServiceOffers.uiState(emptyList())
    val announcements = repository.allAnnouncements.uiState(emptyList())
    val auditLogs = repository.auditLogs.uiState(emptyList())

    val isManagerOnline: StateFlow<Boolean> = relay.isManagerOnline
    val lastSyncTimestamp: StateFlow<Long> = repository.syncManager.lastSyncTimestamp
    val syncState: StateFlow<SyncState> = repository.syncManager.syncState
    val unsyncedRecordsCount: StateFlow<Int> = repository.syncManager.unsyncedRecordsCount
    private val _firestoreSyncSummary = MutableStateFlow<FirestoreSyncSummary?>(null)
    val firestoreSyncSummary: StateFlow<FirestoreSyncSummary?> = _firestoreSyncSummary.asStateFlow()
    private val _isFirestoreSyncing = MutableStateFlow(false)
    val isFirestoreSyncing: StateFlow<Boolean> = _isFirestoreSyncing.asStateFlow()
    private val _isDiscoveringCloudBuilding = MutableStateFlow(false)
    val isDiscoveringCloudBuilding: StateFlow<Boolean> = _isDiscoveringCloudBuilding.asStateFlow()
    private val _networkDiagnosticReport = MutableStateFlow<NetworkDiagnosticReport?>(null)
    val networkDiagnosticReport: StateFlow<NetworkDiagnosticReport?> = _networkDiagnosticReport.asStateFlow()
    private val _isRunningDiagnostics = MutableStateFlow(false)
    val isRunningDiagnostics: StateFlow<Boolean> = _isRunningDiagnostics.asStateFlow()
    val syncErrorDetails: StateFlow<List<ParsedSyncErrorDetail>> = PresenceSnapshotFlowHelper.buildSyncErrorDetailsState(viewModelScope, syncState, _firestoreSyncSummary, _networkDiagnosticReport)

    val financialSummary: StateFlow<FinancialSummary> = PresenceSnapshotFlowHelper.buildFinancialSummaryState(viewModelScope, units, expenses, payments)

    val currentResidentUnit = combine(units, _selectedResidentUnitId) { list, id -> list.find { it.id == id } }.uiState(null)
    val currentResidentPayments = combine(payments, _selectedResidentUnitId) { list, id -> list.filter { it.unitId == id } }.uiState(emptyList())
    val currentResidentTickets = combine(tickets, _selectedResidentUnitId) { list, id -> list.filter { it.unitId == id } }.uiState(emptyList())
    val sharedBuildingTickets = combine(tickets, _selectedResidentUnitId) { list, unitId ->
        list.filter { it.unitId != unitId && it.status.trim().uppercase() in setOf("SUBMITTED", "INPROGRESS", "IN_PROGRESS", "REGISTERED") }
    }.uiState(emptyList())
    val currentResidentRepairOrders = combine(repairOrders, _selectedResidentUnitId) { list, id ->
        list.filter { it.unitId == id || it.scope == RepairOrderScope.COMMON_AREA }
    }.uiState(emptyList())

    val technicianLiveLocations = repository.allLiveLocations.uiState(emptyList())
    val technicians = combine(repository.allTechnicians, repository.allLiveLocations) { list, liveList ->
        if (liveList.isEmpty()) list
        else {
            val liveByTechId = liveList.associateBy { it.technicianId }
            list.map { tech -> tech.withLiveLocation(liveByTechId[tech.id]) }
        }
    }.uiState(emptyList())
    val technicianNotifications = repository.allTechnicianNotifications.uiState(emptyList())
    val currentTechnician = combine(technicians, _selectedTechnicianId) { list, id ->
        list.find { it.id == id } ?: list.firstOrNull()
    }.uiState(null)
    val currentTechnicianNotifications = combine(technicianNotifications, currentTechnician) { offers, tech ->
        if (tech == null) emptyList() else offers.filter { it.technicianId == tech.id }
    }.uiState(emptyList())
    val pendingTechnicianOffers = combine(currentTechnicianNotifications, currentTechnician) { offers, tech ->
        if (tech == null) emptyList()
        else offers.filter { it.status == TechnicianOfferStatus.PENDING && tech.matchesCategory(it.serviceCategory) }
    }.uiState(emptyList())
    val activeTechnicianOrders = combine(repairOrders, currentTechnician) { orders, tech ->
        if (tech == null) emptyList()
        else orders.filter { com.example.util.TechnicianEarningsAnalytics.matchesTechnician(tech, it) }
    }.uiState(emptyList())

    fun searchTechniciansPagedFlow(
        query: String,
        statusFilter: String = "ALL",
        category: String = "ALL",
        limit: Int = 25,
        offset: Int = 0
    ): Flow<List<TechnicianEntity>> = combine(
        repository.searchTechniciansPagedFlow(query, statusFilter, category, limit, offset),
        repository.allLiveLocations
    ) { paged, liveList ->
        if (liveList.isEmpty()) paged
        else {
            val liveByTechId = liveList.associateBy { it.technicianId }
            paged.map { it.withLiveLocation(liveByTechId[it.id]) }
        }
    }

    fun countTechniciansFilteredFlow(
        query: String,
        statusFilter: String = "ALL",
        category: String = "ALL"
    ): Flow<Int> = repository.countTechniciansFilteredFlow(query, statusFilter, category)

    val cachedResidents = repository.allCachedResidents.uiState(emptyList())
    val visitorLogs = repository.allVisitorLogs.uiState(emptyList())
    val activeInsideVisitors = repository.activeInsideVisitors.uiState(emptyList())
    val currentResidentVisitorLogs = combine(visitorLogs, _selectedResidentUnitId) { logs, id ->
        logs.filter { it.unitId == id }
    }.uiState(emptyList())

    private val _deviceLocation = MutableStateFlow<DeviceGeoPoint?>(null)
    val deviceLocation: StateFlow<DeviceGeoPoint?> = _deviceLocation.asStateFlow()
    private val _isLiveGpsSharingEnabled = MutableStateFlow(authPreferences.isTechLiveGpsSharingEnabled())
    val isLiveGpsSharingEnabled: StateFlow<Boolean> = _isLiveGpsSharingEnabled.asStateFlow()
    private val _isMissionOnlyGpsEnabled = MutableStateFlow(authPreferences.isTechMissionOnlyGpsEnabled())
    val isMissionOnlyGpsEnabled: StateFlow<Boolean> = _isMissionOnlyGpsEnabled.asStateFlow()
    private val _preferredMapLayer = MutableStateFlow(authPreferences.getPreferredMapLayer())
    val preferredMapLayer: StateFlow<String> = _preferredMapLayer.asStateFlow()

    val presenceMapSnapshot: StateFlow<PresenceMapSnapshot> = PresenceSnapshotFlowHelper.buildPresenceSnapshotState(
        viewModelScope, building, units, activeInsideVisitors, technicians, repairOrders, _deviceLocation, tickets, scheduledServices, serviceOffers
    )

    private var cachedBuilding: BuildingEntity? = null
    private fun currentBuildingId(): String = building.value?.id ?: cachedBuilding?.id ?: ""
    private fun recordDeniedAudit(bldId: String, details: String) { viewModelScope.launch { repository.recordAuditLog(bldId, "RBAC_ACCESS_DENIED", "تلاش غیرمجاز برای اجرای عملیات", _currentRole.value.name, details) } }
    private fun guardMgr(action: String) = RbacGuardHelper.requireManager(_currentRole.value, action, currentBuildingId(), { _userMessage.value = it }, ::recordDeniedAudit)
    private fun guardResidentOwner(targetUnit: UnitEntity?, action: String) = RbacGuardHelper.requireResidentUnitOwnerOrManager(_currentRole.value, _selectedResidentUnitId.value, targetUnit, action, currentBuildingId(), { _userMessage.value = it }, ::recordDeniedAudit)
    private fun guardResidentNumber(unitNumber: Int, action: String) = RbacGuardHelper.requireResidentUnitOrManagerByNumber(_currentRole.value, _selectedResidentUnitId.value, units.value, unitNumber, action, currentBuildingId(), { _userMessage.value = it }, ::recordDeniedAudit)
    private fun guardTech(techId: String, action: String) = RbacGuardHelper.requireVerifiedTechnicianOrManager(_currentRole.value, _selectedTechnicianId.value, techId, technicians.value, action, currentBuildingId(), { _userMessage.value = it }, ::recordDeniedAudit)

    init {
        viewModelScope.launch { repository.primaryBuilding.collect { cachedBuilding = it } }
        viewModelScope.launch {
            authHelper.reconcileEmptyDatabaseSession(_selectedResidentUnitId.value, _selectedTechnicianId.value) { resetAuth ->
                _isBuildingSetupCompleted.value = false; _selectedResidentUnitId.value = ""; _selectedTechnicianId.value = ""
                if (resetAuth) { _isLocallyAuthenticated.value = false; _authState.value = AuthUiState.LoggedOut; _currentRole.value = UserRole.MANAGER }
            }
        }
        viewModelScope.launch {
            repository.buildingConfig.collect { cfg -> authHelper.restoreQrFromConfig(cfg)?.let { _managerQrState.value = it } ?: if (cfg == null) _managerQrState.value = null else Unit }
        }
        PresenceSnapshotFlowHelper.observeCloudLiveUpdates(viewModelScope, repository, firebaseUser, building)
        PresenceSnapshotFlowHelper.observeCrossDeviceMembershipUpdates(
            scope = viewModelScope,
            repository = repository,
            firebaseUser = firebaseUser,
            building = building,
            currentRole = _currentRole,
            units = units,
            selectedUnitId = _selectedResidentUnitId,
            onMessage = { _userMessage.value = it }
        )
    }

    fun dismissUserMessage() { _userMessage.value = null }
    fun showMessage(msg: String) { _userMessage.value = msg }
    fun recordGovernanceAuditEvent(actionType: String, description: String, details: String = "") {
        val bldId = currentBuildingId()
        if (bldId.isBlank()) return
        viewModelScope.launch {
            repository.recordAuditLog(bldId, actionType, description, _currentRole.value.name, details)
        }
    }
    fun dismissAuthError() { _authErrorMessage.value = null }
    fun isResidentQrActivated(unitId: String): Boolean = authPreferences.isResidentQrActivated(unitId)
    fun getOrGenerateManagerQr(forceRegenerate: Boolean = false, validDays: Int = _managerQrState.value?.validDays ?: 1): ManagerQrState =
        authHelper.getOrGenerateManagerQr(building.value ?: cachedBuilding, _managerQrState.value, forceRegenerate, validDays) { _managerQrState.value = it }

    private fun onBuildingDiscovered(discovered: DiscoveredBuildingResult) {
        _isBuildingSetupCompleted.value = true
        if (!discovered.canManage && _currentRole.value == UserRole.MANAGER) _currentRole.value = UserRole.RESIDENT
        if (discovered.approvedUnitId.isNotBlank()) {
            _selectedResidentUnitId.value = discovered.approvedUnitId
            authPreferences.saveSession(_currentRole.value, discovered.approvedUnitId, _selectedTechnicianId.value, AuthPreferences.AUTH_MODE_GOOGLE)
        }
    }

    private fun resetTransientSessionState(clearDiagnostics: Boolean = true) {
        pendingDeepLinkOffer = null
        _pendingInviteInput.value = null
        _managerTab.value = ManagerTab.DASHBOARD
        _residentTab.value = ResidentTab.HOME
        _technicianTab.value = TechnicianTab.OFFERS
        _deviceLocation.value = null
        if (clearDiagnostics) {
            _firestoreSyncSummary.value = null
            _networkDiagnosticReport.value = null
        }
    }

    private fun finishGoogleLogin(user: FirebaseUser, role: UserRole, unitId: String) {
        if (activeSessionUid != null && activeSessionUid != user.uid) {
            resetTransientSessionState()
        }
        activeSessionUid = user.uid
        _authErrorMessage.value = null
        completeSuccessfulLogin(role, unitId, AuthPreferences.AUTH_MODE_GOOGLE)
        authHelper.syncUserProfileOnLogin(user, role, building.value, units.value.find { it.id == unitId })
        crossDeviceCoordinator.handlePostGoogleLogin(user, role, unitId, _isDiscoveringCloudBuilding, _isFirestoreSyncing, _firestoreSyncSummary, ::onBuildingDiscovered) { _selectedTechnicianId.value = it }
    }

    fun attemptAutoGoogleSignIn(activity: Activity) {
        if (hasAttemptedAutoSignIn) return
        hasAttemptedAutoSignIn = true
        authHelper.attemptAutoGoogleSignIn(activity) { user -> finishGoogleLogin(user, authPreferences.getLoggedInRole(), authPreferences.getLoggedInUnitId()) }
    }

    fun loginWithGoogle(activity: Activity, role: UserRole, targetUnitId: String) {
        _authErrorMessage.value = null
        authHelper.loginWithGoogle(activity, role, targetUnitId, { _isSigningInGoogle.value = it }, { _authErrorMessage.value = it }) { user, authRole, unitId ->
            finishGoogleLogin(user, authRole, unitId)
            _userMessage.value = "ورود ابری با حساب گوگل انجام شد (${user.displayName ?: user.email ?: "کاربر حساب گوگل"})."
        }
    }

    fun recoverBuildingFromCloud() = crossDeviceCoordinator.recoverBuildingFromCloud(_isDiscoveringCloudBuilding, _firestoreSyncSummary, ::onBuildingDiscovered)
    fun lookupCloudInviteCode(code: String, onResult: (CloudInviteResolutionResult) -> Unit) = crossDeviceCoordinator.lookupCloudInviteCode(code, onResult)
    fun runNetworkDiagnostics(context: Context) = crossDeviceCoordinator.runNetworkDiagnostics(context, currentBuildingId(), _firestoreSyncSummary, _isRunningDiagnostics, _networkDiagnosticReport)

    fun loginLocally(role: UserRole, targetUnitId: String, password: String) {
        _authErrorMessage.value = null
        authHelper.verifyAndLoginLocally(
            role = role, targetUnitId = targetUnitId, password = password,
            onError = { _authErrorMessage.value = it },
            onRequirePasswordChange = { authRole, unitId ->
                val unit = units.value.find { it.id == unitId }
                _authState.value = AuthUiState.ForceChangePassword(authRole, unitId, unit?.unitNumber ?: 0, unit?.residentName ?: "")
                _userMessage.value = "برای امنیت حساب، لطفاً در اولین ورود رمز عبور اختصاصی تنظیم کنید."
            },
            onSuccess = { authRole, unitId ->
                completeSuccessfulLogin(authRole, unitId, AuthPreferences.AUTH_MODE_LOCAL)
                _userMessage.value = "ورود محلی (حالت آفلاین) با موفقیت انجام شد."
            },
            hasExistingBuilding = building.value != null
        )
    }

    fun loginWithBiometricLocal(activity: Activity, role: UserRole, targetUnitId: String) {
        _authErrorMessage.value = null
        val unit = units.value.find { it.id == targetUnitId }
        authHelper.loginWithBiometricLocal(activity, role, targetUnitId, unit, { _authErrorMessage.value = it }) { authRole, unitId ->
            completeSuccessfulLogin(authRole, unitId, AuthPreferences.AUTH_MODE_LOCAL)
            _userMessage.value = "ورود بیومتریک محلی با موفقیت انجام شد."
        }
    }

    fun submitFirstTimePasswordChange(role: UserRole, unitId: String, newPassword: String, confirmPassword: String, enableBiometrics: Boolean): Boolean {
        if (!authHelper.submitFirstTimePasswordChange(role, unitId, newPassword, confirmPassword, enableBiometrics)) return false
        _isBiometricEnabled.value = enableBiometrics
        completeSuccessfulLogin(role, unitId, AuthPreferences.AUTH_MODE_LOCAL)
        _userMessage.value = "رمز جدید با موفقیت ذخیره شد."
        return true
    }

    fun changePasswordFromSettings(currentEntered: String, newPassword: String, confirmPassword: String): Boolean =
        authHelper.changePasswordForRole(_currentRole.value, _selectedResidentUnitId.value, currentEntered, newPassword, confirmPassword)

    fun resetUnitLocalPassword(unit: UnitEntity) {
        if (!guardMgr("بازنشانی رمز ورود محلی واحد")) return
        authPreferences.resetResidentPassword(unit.id)
        viewModelScope.launch {
            repository.recordAuditLog(currentBuildingId(), "UNIT_PASSWORD_RESET", "رمز عبور محلی واحد ${unit.unitNumber} بازنشانی شد.", "مدیر ساختمان")
        }
        _userMessage.value = "رمز ورود محلی واحد ${unit.unitNumber} به حالت اولیه بازنشانی شد؛ در ورود بعدی تغییر رمز اجباری است."
    }

    fun hasManagerPassword(): Boolean = authPreferences.hasManagerPassword()

    fun toggleBiometricSetting(enabled: Boolean) { authPreferences.setBiometricEnabled(enabled); _isBiometricEnabled.value = enabled; _userMessage.value = if (enabled) "ورود با اثر انگشت فعال شد." else "ورود با اثر انگشت غیرفعال گردید." }
    fun toggleBiometricDashboardLock(enabled: Boolean) {
        if (!guardMgr("تنظیم قفل بیومتریک داشبورد")) return
        authPreferences.setBiometricDashboardLockEnabled(enabled)
        _isBiometricDashboardLockEnabled.value = enabled
        _userMessage.value = when {
            enabled && !authPreferences.hasManagerPassword() ->
                "قفل بیومتریک داشبورد فعال شد. برای بازگشایی با رمز در نبود اثر انگشت، یک رمز اختصاصی مدیر در همین پنجره تنظیم کنید."
            enabled -> "حفاظت بیومتریک از داشبورد مدیریت فعال شد."
            else -> "حفاظت بیومتریک غیرفعال گردید."
        }
    }
    fun toggleDarkTheme(enabled: Boolean) {
        authPreferences.setDarkThemeEnabled(enabled)
        _isDarkTheme.value = enabled
        _uiAppearance.value = _uiAppearance.value.copy(
            themeMode = if (enabled) com.example.ui.theme.ThemeMode.DARK else com.example.ui.theme.ThemeMode.LIGHT
        )
        _userMessage.value = if (enabled) "حالت تاریک (شب) فعال شد." else "حالت روشن (روز) فعال شد."
    }

    fun updateUiAppearance(settings: com.example.ui.theme.UiAppearanceSettings) {
        val previousPath = _uiAppearance.value.backgroundImagePath
        val normalized = if (settings.backgroundImagePath.isNullOrBlank()) {
            settings.copy(
                backgroundImagePath = null,
                backgroundBlurDp = com.example.ui.theme.UiAppearanceSettings.DEFAULT_BACKGROUND_BLUR_DP
            )
        } else {
            settings.copy(
                backgroundBlurDp = settings.backgroundBlurDp.coerceIn(
                    com.example.ui.theme.UiAppearanceSettings.MIN_BACKGROUND_BLUR_DP,
                    com.example.ui.theme.UiAppearanceSettings.MAX_BACKGROUND_BLUR_DP
                )
            )
        }
        if (!previousPath.isNullOrBlank() && previousPath != normalized.backgroundImagePath) {
            com.example.ui.theme.LocalBackgroundImageStorage.deleteBackgroundImage(
                authPreferences.context,
                previousPath
            )
        }
        authPreferences.saveUiAppearanceSettings(normalized)
        _uiAppearance.value = normalized
        _isDarkTheme.value = normalized.themeMode == com.example.ui.theme.ThemeMode.DARK
    }

    fun resetUiAppearance() {
        val previousPath = _uiAppearance.value.backgroundImagePath
        if (!previousPath.isNullOrBlank()) {
            com.example.ui.theme.LocalBackgroundImageStorage.deleteBackgroundImage(
                authPreferences.context,
                previousPath
            )
        }
        val defaults = com.example.ui.theme.UiAppearanceSettings.Default
        authPreferences.saveUiAppearanceSettings(defaults)
        _uiAppearance.value = defaults
        _isDarkTheme.value = false
        _userMessage.value = "تنظیمات نمای کاربری به حالت پیش‌فرض بازگشت."
    }

    fun verifyManagerPassword(password: String): Boolean {
        val lockKey = authPreferences.lockoutKey(UserRole.MANAGER)
        if (authPreferences.isLockedOut(lockKey)) return false
        val ok = authPreferences.verifyManagerPassword(password)
        if (ok) authPreferences.resetLoginAttempts(lockKey) else authPreferences.recordFailedLoginAttempt(lockKey)
        return ok
    }

    fun recordBiometricSuccess() { authPreferences.setLastBiometricAuthTime() }

    private fun completeSuccessfulLogin(role: UserRole, unitId: String, authMode: String = AuthPreferences.AUTH_MODE_GOOGLE) {
        authPreferences.saveSession(role, unitId, _selectedTechnicianId.value, authMode)
        _isLocallyAuthenticated.value = true
        _currentRole.value = role
        if (role == UserRole.RESIDENT && unitId.isNotEmpty()) _selectedResidentUnitId.value = unitId
        _authState.value = AuthUiState.Authenticated(role, unitId)
        pendingDeepLinkOffer?.let { (orderId, techId) ->
            pendingDeepLinkOffer = null
            if (allowUserSwitchingInSession || role == UserRole.TECHNICIAN) applyTechnicianOfferDeepLink(orderId, techId)
        }
    }

    fun cancelFirstLoginChangePassword() { _isLocallyAuthenticated.value = false; _authState.value = AuthUiState.LoggedOut }

    fun logout() {
        hasAttemptedAutoSignIn = true
        activeSessionUid = null
        _authErrorMessage.value = null
        authPreferences.clearSession()
        _isLocallyAuthenticated.value = false
        _selectedResidentUnitId.value = ""
        _selectedTechnicianId.value = ""
        _managerQrState.value = null
        resetTransientSessionState()
        _authState.value = AuthUiState.LoggedOut
        repository.firebaseAuthManager.signOut(viewModelScope) { _userMessage.value = "با موفقیت از سامانه خارج شدید." }
    }

    private fun hasActiveSession(): Boolean = firebaseUser.value != null || _isLocallyAuthenticated.value

    fun handleInviteDeepLink(uriOrPayload: String) {
        val activePayload = buildingConfig.value?.activeQrPayload ?: _managerQrState.value?.payload
        val prepared = authHelper.prepareInviteDeepLink(uriOrPayload, allowUserSwitchingInSession, hasActiveSession(), _currentRole.value, activePayload) ?: return
        _pendingInviteInput.value = prepared
    }

    fun consumePendingInviteInput() { _pendingInviteInput.value = null }

    fun handleTechnicianOfferDeepLink(orderId: String, technicianId: String) {
        if (orderId.isBlank() && technicianId.isBlank()) return
        if (!hasActiveSession()) {
            pendingDeepLinkOffer = orderId to technicianId
            return
        }
        if (!allowUserSwitchingInSession && _currentRole.value != UserRole.TECHNICIAN) {
            _userMessage.value = "برای مشاهده پیشنهاد کار، با حساب تعمیرکار وارد شوید."
            return
        }
        applyTechnicianOfferDeepLink(orderId, technicianId)
    }

    private fun applyTechnicianOfferDeepLink(orderId: String, technicianId: String) {
        if (technicianId.isNotBlank()) selectTechnician(technicianId)
        _currentRole.value = UserRole.TECHNICIAN
        _technicianTab.value = TechnicianTab.OFFERS
        _userMessage.value = "پیشنهاد کار جدید آماده بررسی در پنل تعمیرکار است."
    }

    fun switchRole(role: UserRole) { if (authHelper.canSwitchRole(allowUserSwitchingInSession, _currentRole.value, role)) _currentRole.value = role }
    fun selectResidentUnit(unitId: String) { if (authHelper.canSwitchResidentUnit(allowUserSwitchingInSession, hasActiveSession(), _currentRole.value, _selectedResidentUnitId.value, unitId)) _selectedResidentUnitId.value = unitId }
    fun selectTechnician(techId: String) { if (authHelper.canSwitchTechnician(allowUserSwitchingInSession, hasActiveSession(), _currentRole.value, _selectedTechnicianId.value, techId)) { _selectedTechnicianId.value = techId; authPreferences.setLoggedInTechnicianId(techId) } }
    fun selectManagerTab(tab: ManagerTab) { _managerTab.value = tab }
    fun openManagerUnitsFromNotification() {
        if (allowUserSwitchingInSession || _currentRole.value == UserRole.MANAGER) {
            if (allowUserSwitchingInSession) _currentRole.value = UserRole.MANAGER
            _managerTab.value = ManagerTab.UNITS
        }
    }
    fun openResidentAnnouncementsFromNotification() {
        if (allowUserSwitchingInSession || _currentRole.value == UserRole.RESIDENT) {
            if (allowUserSwitchingInSession) _currentRole.value = UserRole.RESIDENT
            _residentTab.value = ResidentTab.ANNOUNCEMENTS
        }
    }
    fun selectResidentTab(tab: ResidentTab) { _residentTab.value = tab }
    fun selectTechnicianTab(tab: TechnicianTab) { _technicianTab.value = tab }
    val activeSyncError: StateFlow<String?> = com.example.data.sync.OfflineSyncQueueStore.activeSyncError
    val pendingOfflineSyncCount: StateFlow<Int> = com.example.data.sync.OfflineSyncQueueStore.pendingCount
    val isOfflineQueueFlushing: StateFlow<Boolean> = com.example.data.sync.OfflineSyncQueueStore.isFlushing
    val lastOfflineFlushResult: StateFlow<com.example.data.sync.SyncFlushResult?> = com.example.data.sync.OfflineSyncQueueStore.lastFlushResult
    fun clearSyncError() = com.example.data.sync.OfflineSyncQueueStore.clearSyncError()
    fun getPendingOfflineSyncOps(context: android.content.Context): List<com.example.data.sync.PendingSyncOperation> =
        com.example.data.sync.OfflineSyncQueueStore.getPendingOps(context, currentBuildingId())
    fun retryOfflineSyncQueue(context: android.content.Context) {
        val bldId = currentBuildingId()
        viewModelScope.launch {
            val res = com.example.data.sync.OfflineSyncQueueStore.flushQueue(context, bldId.ifBlank { null })
            val msg = when {
                res.flushedCount > 0 && res.remainingCount == 0 ->
                    "همه ${PersianDateUtil.formatInt(res.flushedCount)} تغییر صف آفلاین با موفقیت ارسال شد."
                res.flushedCount > 0 && res.remainingCount > 0 ->
                    "${PersianDateUtil.formatInt(res.flushedCount)} تغییر ارسال شد و ${PersianDateUtil.formatInt(res.remainingCount)} مورد در صف باقی ماند."
                res.remainingCount == 0 ->
                    "صف تغییرات آفلاین خالی است."
                res.failedCount > 0 ->
                    res.lastError ?: "خطا در ارسال مجدد صف آفلاین؛ ${PersianDateUtil.formatInt(res.remainingCount)} مورد باقی ماند."
                else ->
                    "اتصال ابری در دسترس نیست؛ ${PersianDateUtil.formatInt(res.remainingCount)} تغییر در صف محفوظ است."
            }
            showMessage(msg)
        }
    }
    fun startCoreRealtimeSync(context: android.content.Context, buildingId: String) =
        repository.startCoreRealtimeSync(context, buildingId, viewModelScope)
    fun triggerManualSync() = triggerBidirectionalSync()
    fun triggerFirestoreSync(buildingId: String = currentBuildingId()) =
        opsHelper.triggerUnifiedSync(buildingId.ifBlank { currentBuildingId() }, _isFirestoreSyncing, _firestoreSyncSummary)
    fun saveBuildingSettings(name: String, address: String, totalUnits: Int, totalAreaSqm: Double, managerPhone: String, rules: String, calculationFormula: String, baseAmount: Long, ratePerSqm: Long, ratePerPerson: Long, billingCycle: String, managerName: String = "", totalFloors: Int = 4, latitude: Double? = null, longitude: Double? = null) {
        if (guardMgr("ویرایش مشخصات ساختمان")) opsHelper.saveBuildingSettings(building.value, buildingConfig.value, chargeRule.value, _managerQrState.value, name, address, totalUnits, totalAreaSqm, managerPhone, rules, calculationFormula, baseAmount, ratePerSqm, ratePerPerson, billingCycle, managerName, totalFloors, latitude, longitude) { _isBuildingSetupCompleted.value = true }
    }

    fun completeInitialBuildingSetup(input: InitialBuildingSetupInput) { if (guardMgr("ثبت اولیه اطلاعات ساختمان")) setupHelper.completeInitialBuildingSetup(building.value, buildingConfig.value, chargeRule.value, currentFinancialPeriod.value, _managerQrState.value, input) }
    fun reopenInitialBuildingSetup() { if (guardMgr("بازگشایی فرم راه‌اندازی ساختمان")) { authPreferences.setBuildingSetupCompleted(false); _isBuildingSetupCompleted.value = false } }
    fun updateBuildingGpsLocation(latitude: Double, longitude: Double) { if (guardMgr("به‌روزرسانی موقعیت GPS ساختمان")) setupHelper.updateBuildingGpsLocation(building.value, latitude, longitude) }
    fun updateUnitDetails(unit: UnitEntity) { if (guardMgr("ویرایش مشخصات واحد")) setupHelper.updateUnitDetails(unit) }
    fun deleteUnit(unit: UnitEntity) { if (guardMgr("حذف واحد")) setupHelper.deleteUnit(currentBuildingId(), unit) }
    fun issueCycleCharges(periodLabel: String = currentFinancialPeriod.value?.periodName ?: PersianDateUtil.todayJalali()) { if (guardMgr("صدور شارژ دوره‌ای")) setupHelper.issueCycleCharges(currentBuildingId(), periodLabel) }
    fun saveFinancialPeriod(periodName: String, startDate: String, endDate: String, status: String) { if (guardMgr("تنظیم دوره مالی")) opsHelper.saveFinancialPeriod(currentBuildingId(), currentFinancialPeriod.value, periodName, startDate, endDate, status) }
    fun approveMembership(unitId: String, unitNumber: Int, residentName: String) { if (guardMgr("تأیید عضویت واحد")) opsHelper.approveMembership(unitId, unitNumber, residentName) }
    fun rejectMembership(unitId: String, unitNumber: Int, residentName: String) { if (guardMgr("رد عضویت واحد")) opsHelper.rejectMembership(unitId, unitNumber, residentName) }
    fun addExpense(title: String, category: String, amount: Long, date: String, description: String, vendor: String, receiptNo: String) { if (guardMgr("ثبت هزینه جدید")) opsHelper.addExpense(currentBuildingId(), title, category, amount, date, description, vendor, receiptNo) }
    fun deleteExpense(expense: ExpenseEntity) { if (guardMgr("حذف سند هزینه")) opsHelper.deleteExpense(expense) }
    fun approvePayment(paymentId: String, managerNote: String? = null) {
        if (guardMgr("تأیید فیش پرداختی")) {
            val matched = payments.value.firstOrNull { it.id == paymentId }
            opsHelper.approvePayment(paymentId, managerNote)
            if (matched != null && com.example.data.security.DataAccessPolicyEngine.isRegistrationFeePayment(matched)) {
                recordGovernanceAuditEvent(
                    actionType = "ENTITLEMENT_APPROVED",
                    description = "تأیید هزینه ثبت‌نام اولیه واحد ${matched.unitNumber} (${matched.residentName})",
                    details = "رسید: ${matched.id} | مبلغ: ${matched.amount}"
                )
            }
        }
    }
    fun rejectPayment(paymentId: String, reason: String) { if (guardMgr("رد فیش پرداختی")) opsHelper.rejectPayment(paymentId, reason) }
    fun respondToTicket(ticketId: String, status: String, response: String) { if (guardMgr("پاسخ به تیکت")) opsHelper.respondToTicket(ticketId, status, response) }
    fun publishAnnouncement(
        title: String,
        content: String,
        priority: String,
        displayRange: String = "",
        sendInstantNotification: Boolean = priority.equals("CRITICAL", true) || priority.equals("URGENT", true),
        onPublished: (AnnouncementEntity) -> Unit = {}
    ) {
        if (guardMgr("انتشار اطلاعیه")) {
            opsHelper.publishAnnouncement(
                buildingId = currentBuildingId(),
                title = title,
                content = content,
                priority = priority,
                displayRange = displayRange,
                sendInstantNotification = sendInstantNotification,
                onPublished = onPublished
            )
        }
    }
    fun updateAnnouncement(
        existing: AnnouncementEntity,
        title: String,
        content: String,
        priority: String,
        displayRange: String = "",
        sendInstantNotification: Boolean = false,
        onUpdated: (AnnouncementEntity) -> Unit = {}
    ) {
        if (guardMgr("ویرایش اطلاعیه")) {
            opsHelper.updateAnnouncement(
                existing = existing,
                title = title,
                content = content,
                priority = priority,
                displayRange = displayRange,
                sendInstantNotification = sendInstantNotification,
                onUpdated = onUpdated
            )
        }
    }
    fun deleteAnnouncement(id: String) { if (guardMgr("حذف اطلاعیه")) opsHelper.deleteAnnouncement(id) }

    fun submitResidentPayment(
        amount: Long,
        trackingNumber: String,
        date: String,
        note: String,
        receiptImageUrl: String = "",
        paymentMethod: String = "CARD_TO_CARD"
    ) {
        if (guardResidentOwner(currentResidentUnit.value, "ثبت فیش پرداختی")) {
            opsHelper.submitResidentPayment(
                bldId = currentBuildingId(),
                unit = currentResidentUnit.value,
                amount = amount,
                trackingNumber = trackingNumber,
                date = date,
                note = note,
                receiptImageUrl = receiptImageUrl,
                paymentMethod = paymentMethod
            ) { _residentTab.value = ResidentTab.MY_PAYMENTS }
        }
    }

    fun submitManagerPaymentForUnit(
        unitId: String,
        amount: Long,
        trackingNumber: String,
        date: String,
        note: String,
        receiptImageUrl: String = "",
        paymentMethod: String = "CARD_TO_CARD",
        autoApprove: Boolean = true
    ) {
        if (guardMgr("ثبت رسید بانکی واحد")) {
            val targetUnit = units.value.firstOrNull { it.id == unitId }
            opsHelper.submitManagerPaymentForUnit(
                bldId = currentBuildingId(),
                unit = targetUnit,
                amount = amount,
                trackingNumber = trackingNumber,
                date = date,
                note = note,
                receiptImageUrl = receiptImageUrl,
                paymentMethod = paymentMethod,
                autoApprove = autoApprove
            )
        }
    }
    fun submitResidentTicket(title: String, category: String, description: String, priority: String, attachmentImageUrl: String = "") { if (guardResidentOwner(currentResidentUnit.value, "ثبت گزارش خرابی")) opsHelper.submitResidentTicket(currentBuildingId(), currentResidentUnit.value, title, category, description, priority, attachmentImageUrl) { _residentTab.value = ResidentTab.MY_TICKETS } }
    fun endorseTicket(ticketId: String) { if (guardResidentOwner(currentResidentUnit.value, "تأیید گزارش خرابی")) scheduledOpsHelper.endorseTicket(ticketId, currentResidentUnit.value) }

    fun processResidentFirstLoginWithQr(qrContent: String, unitNumber: Int, residentName: String, phone: String) =
        authHelper.processResidentQrActivation(qrContent, building.value ?: cachedBuilding, unitNumber, residentName, phone, onSuccess = { unitId ->
            _selectedResidentUnitId.value = unitId; _currentRole.value = UserRole.RESIDENT
            if (firebaseUser.value != null || _isLocallyAuthenticated.value) completeSuccessfulLogin(UserRole.RESIDENT, unitId, if (firebaseUser.value != null) AuthPreferences.AUTH_MODE_GOOGLE else AuthPreferences.AUTH_MODE_LOCAL)
        })

    fun formatCurrency(amount: Long): String = com.example.util.PersianDateUtil.formatCurrencyToman(amount)
    fun calculateMonthlyChargeAmount(unit: UnitEntity): Long = repository.calculateUnitMonthlyCharge(building.value, unit, chargeRule.value)
    fun calculatePreviewMonthlyCharge(areaSqm: Double, personCount: Int): Long {
        val previewUnit = UnitEntity(
            id = "__preview__",
            buildingId = currentBuildingId(),
            unitNumber = 0,
            residentName = "",
            residentPhone = "",
            areaSqm = areaSqm.coerceAtLeast(0.0),
            personCount = personCount.coerceAtLeast(0),
            membershipStatus = "Active",
            floorNumber = 1,
            currentDebt = 0L,
            secretAccessKey = ""
        )
        return repository.calculateUnitMonthlyCharge(building.value, previewUnit, chargeRule.value)
    }
    fun formatMonthlyChargeForUnit(unit: UnitEntity): String = formatCurrency(calculateMonthlyChargeAmount(unit))
    fun logVisitorEntry(unitNumber: Int, visitorName: String, visitorPhone: String, vehiclePlate: String, visitPurpose: String, hostResidentName: String, notes: String = "") { if (guardMgr("ثبت ورود مراجع")) opsHelper.logVisitorEntry(currentBuildingId(), units.value, unitNumber, visitorName, visitorPhone, vehiclePlate, visitPurpose, hostResidentName, notes) }
    fun recordVisitorExit(logId: String) { if (guardMgr("ثبت خروج مراجع")) opsHelper.recordVisitorExit(logId) }
    fun saveResidentInfo(unitNumber: Int, fullName: String, phone: String, nationalId: String = "", emergencyContact: String = "", vehiclePlate: String = "", residencyType: String = "OWNER", occupants: Int = 3) { if (guardResidentNumber(unitNumber, "ذخیره اطلاعات ساکن")) opsHelper.saveResidentInfo(currentBuildingId(), units.value, unitNumber, fullName, phone, nationalId, emergencyContact, vehiclePlate, residencyType, occupants) }
    fun triggerBidirectionalSync() =
        opsHelper.triggerUnifiedSync(currentBuildingId(), _isFirestoreSyncing, _firestoreSyncSummary)
    fun generateVisitorAccessPass(unitNumber: Int, visitorName: String, visitorPhone: String, vehiclePlate: String, visitPurpose: String, validHours: Int = 12, notes: String = "", onPassGenerated: (VisitorLogEntity, String) -> Unit = { _, _ -> }) { if (guardResidentNumber(unitNumber, "صدور مجوز تردد مهمان")) opsHelper.generateVisitorAccessPass(currentBuildingId(), units.value, unitNumber, visitorName, visitorPhone, vehiclePlate, visitPurpose, validHours, notes, onPassGenerated) }
    fun addBuildingUnit(unitNumber: Int, floorNumber: Int, residentName: String, residentPhone: String, areaSqm: Double, personCount: Int, initialDebt: Long, onUnitCreated: (UnitEntity) -> Unit = {}) { if (guardMgr("افزودن واحد جدید")) opsHelper.addBuildingUnit(currentBuildingId(), currentRole.value, unitNumber, floorNumber, residentName, residentPhone, areaSqm, personCount, initialDebt, onUnitCreated) }
    fun addBuildingUnitsBatch(specs: List<com.example.ui.components.BulkUnitSpec>, onUnitCreated: (UnitEntity, com.example.ui.components.BulkUnitSpec) -> Unit = { _, _ -> }) { if (guardMgr("ساخت گروهی واحدها")) opsHelper.addBuildingUnitsBatch(currentBuildingId(), currentRole.value, specs, onUnitCreated) }
    fun getOrGenerateResidentQr(unit: UnitEntity): String = authHelper.getOrGenerateResidentQr(building.value, unit)
    fun regenerateResidentQr(unit: UnitEntity, onComplete: (String) -> Unit) = authHelper.regenerateResidentQr(building.value, unit, onComplete)
    fun logResidentArrival(unitNumber: Int, residentName: String) = logVisitorEntry(unitNumber, residentName, "", "", "RESIDENT", residentName, "ورود از طریق اسکن QR ساکن")
    fun logVisitorArrivalFromQr(unitNumber: Int, visitorName: String, passCode: String) = logVisitorEntry(unitNumber, visitorName, "", "", "GUEST", "واحد $unitNumber", "ورود با مجوز تردد QR ($passCode)")

    fun createRepairOrder(
        targetUnitId: String?,
        scope: String,
        serviceCategory: String,
        title: String,
        description: String,
        preferredTimeSlot: String,
        urgency: String,
        estimatedCost: Long = 0L
    ) {
        val targetUnit = targetUnitId?.let { id -> units.value.find { it.id == id } } ?: currentResidentUnit.value
        if (guardResidentOwner(targetUnit, "ثبت سفارش تعمیر")) repairOpsHelper.createRepairOrder(currentBuildingId(), currentRole.value, currentResidentUnit.value, units.value, targetUnitId, scope, serviceCategory, title, description, preferredTimeSlot, urgency, estimatedCost)
    }

    fun convertTicketToRepairOrder(ticket: MaintenanceTicketEntity, scope: String = RepairOrderScope.COMMON_AREA, preferredTimeSlot: String = "صبح (۹ تا ۱۳)") { if (guardMgr("تبدیل تیکت به سفارش تعمیر")) repairOpsHelper.convertTicketToOrder(ticket, scope, preferredTimeSlot) }
    fun submitRepairOrderQuote(orderId: String, estimatedCost: Long, vendorCompany: String, managerNote: String) { if (guardMgr("ثبت برآورد هزینه تعمیر")) repairOpsHelper.submitQuote(orderId, estimatedCost, vendorCompany, managerNote) }
    fun approveRepairOrderQuote(orderId: String) { if (guardResidentOwner(currentResidentUnit.value, "تأیید هزینه سفارش تعمیر")) repairOpsHelper.approveQuote(orderId, if (currentRole.value == UserRole.MANAGER) "مدیر ساختمان" else (currentResidentUnit.value?.residentName ?: "ساکن")) }
    fun dispatchRepairTechnician(orderId: String, technicianName: String, technicianPhone: String, vendorCompany: String, scheduledDate: String, managerNote: String, technicianId: String = "") { if (guardMgr("اعزام تکنسین")) repairOpsHelper.dispatchTechnician(orderId, technicianName, technicianPhone, vendorCompany, scheduledDate, managerNote, technicianId) }
    fun updateRepairOrderProgress(orderId: String, status: String, finalCost: Long, partsSummary: String, managerNote: String) { if (currentRole.value == UserRole.MANAGER || guardTech(_selectedTechnicianId.value, "به‌روزرسانی پیشرفت تعمیر")) repairOpsHelper.updateProgress(orderId, status, finalCost, partsSummary, managerNote) }
    fun settleRepairOrderAsExpense(orderId: String, persianDate: String = PersianDateUtil.todayJalali()) {
        if (guardMgr("تسویه مالی سفارش تعمیر")) repairOpsHelper.settleToExpense(orderId, persianDate)
    }
    fun settleTechnicianPendingOrders(orderIds: List<String>, technicianName: String, persianDate: String = PersianDateUtil.todayJalali()) {
        if (guardMgr("تسویه گروهی صورت‌حساب تکنسین")) repairOpsHelper.settleTechnicianOrders(orderIds, technicianName, persianDate)
    }
    fun submitRepairOrderFeedback(orderId: String, rating: Int, feedback: String) { if (guardResidentOwner(currentResidentUnit.value, "ثبت نظر و امتیاز تعمیر")) repairOpsHelper.submitFeedback(orderId, rating, feedback) }
    fun cancelRepairOrder(orderId: String, reason: String = "") { if (guardResidentOwner(currentResidentUnit.value, "لغو سفارش تعمیر")) repairOpsHelper.cancelOrder(orderId, reason, if (currentRole.value == UserRole.MANAGER) "مدیر ساختمان" else (currentResidentUnit.value?.residentName ?: "ساکن")) }

    fun registerOrUpdateTechnician(existingId: String?, fullName: String, phoneNumber: String, companyName: String, specialties: List<String>, isOnline: Boolean = true, onRegistered: (TechnicianEntity) -> Unit = {}) =
        technicianHelper.registerOrUpdateTechnician(currentBuildingId(), existingId, firebaseUser.value?.uid ?: "", fullName, phoneNumber, companyName, specialties, isOnline, onRegistered)

    fun toggleTechnicianOnline(techId: String, isOnline: Boolean) { if (guardTech(techId, "تغییر وضعیت آنلاین تعمیرکار")) technicianHelper.toggleOnline(techId, isOnline) }
    fun acceptRepairOffer(offer: TechnicianNotificationEntity, technicianId: String, etaSlot: String) { if (guardTech(technicianId, "پذیرش پیشنهاد تعمیر")) technicianHelper.acceptOffer(offer, technicianId, etaSlot) }
    fun declineRepairOffer(offerId: String, technicianId: String) { if (guardTech(technicianId, "رد پیشنهاد تعمیر")) technicianHelper.declineOffer(offerId, technicianId) }
    fun completeOrderAsTechnician(orderId: String, technicianId: String, finalCost: Long, partsSummary: String, note: String) { if (guardTech(technicianId, "تکمیل عملیات تعمیر")) technicianHelper.completeAssignedOrder(orderId, technicianId, finalCost, partsSummary, note) }
    fun reBroadcastRepairOrder(order: RepairOrderEntity) { if (guardMgr("ارسال مجدد اعلان سفارش")) technicianHelper.reBroadcastOrder(order) }
    fun verifyTechnician(techId: String, verified: Boolean) { if (guardMgr("تأیید صلاحیت تعمیرکار")) technicianHelper.verifyTechnician(techId, verified) }
    fun sendTestOfferNotification(order: RepairOrderEntity, tech: TechnicianEntity) = technicianHelper.sendTestNotification(order, tech)
    fun toggleLiveGpsSharing(enabled: Boolean) { authPreferences.setTechLiveGpsSharingEnabled(enabled); _isLiveGpsSharingEnabled.value = enabled; _userMessage.value = if (enabled) "اشتراک‌گذاری زنده GPS روی نقشه فعال شد." else "اشتراک‌گذاری خودکار GPS متوقف گردید." }
    fun toggleMissionOnlyGps(enabled: Boolean) {
        authPreferences.setTechMissionOnlyGpsEnabled(enabled)
        _isMissionOnlyGpsEnabled.value = enabled
        _userMessage.value = if (enabled) {
            "اشتراک مکان فقط برای زمان انجام ماموریت فعال شد."
        } else {
            "اشتراک مکان در تمام زمان‌های آنلاین بودن فعال است."
        }
    }
    fun setPreferredMapLayer(layerName: String) {
        authPreferences.setPreferredMapLayer(layerName)
        _preferredMapLayer.value = layerName
    }
    fun updateLiveDeviceLocation(point: DeviceGeoPoint) {
        _deviceLocation.value = point
        if (_currentRole.value == UserRole.TECHNICIAN) {
            val tech = currentTechnician.value
            val hasActiveMission = tech != null && repairOrders.value.any { order ->
                order.status in setOf(
                    com.example.data.model.RepairOrderStatus.DISPATCHED,
                    com.example.data.model.RepairOrderStatus.IN_PROGRESS
                ) &&
                    com.example.util.TechnicianEarningsAnalytics.matchesTechnician(tech, order)
            }
            locationCoordinator.pushLiveLocationIfNeeded(
                point = point,
                building = building.value,
                currentTechnician = tech,
                isSharingEnabled = _isLiveGpsSharingEnabled.value,
                missionOnlyGps = _isMissionOnlyGpsEnabled.value,
                hasActiveMission = hasActiveMission
            )
        }
    }
    fun refreshDeviceLocation(context: Context, pinCurrentTechnicianToGps: Boolean = false) = locationCoordinator.refreshDeviceLocation(context, building.value, currentTechnician.value, pinCurrentTechnicianToGps) { _deviceLocation.value = it }
    fun updateTechnicianZone(techId: String, zoneLabel: String, latitude: Double? = null, longitude: Double? = null) = locationCoordinator.updateTechnicianZone(techId, zoneLabel, latitude, longitude, building.value)

    fun publishServiceOffer(existing: ServiceOfferEntity?, title: String, description: String, serviceCategory: String, originalPrice: Long, discountedPrice: Long, discountPercent: Int, promoCode: String, termsNote: String, maxRedemptions: Int, validDays: Int) { if (guardTech(_selectedTechnicianId.value, "انتشار آگهی تخفیف‌دار")) serviceOfferHelper.publishOrUpdateOffer(currentBuildingId(), existing, currentTechnician.value, firebaseUser.value?.uid.orEmpty(), title, description, serviceCategory, originalPrice, discountedPrice, discountPercent, promoCode, termsNote, maxRedemptions, validDays) }
    fun toggleServiceOfferActive(offer: ServiceOfferEntity, isActive: Boolean) { if (_currentRole.value == UserRole.MANAGER || guardTech(offer.technicianId, "تغییر وضعیت آگهی تخفیف‌دار")) serviceOfferHelper.toggleOfferActive(offer.id, isActive) }
    fun toggleServiceOfferFeatured(offer: ServiceOfferEntity, featured: Boolean) { if (guardMgr("پین کردن پیشنهاد ویژه")) serviceOfferHelper.toggleOfferFeatured(offer.id, featured) }
    fun deleteServiceOffer(offer: ServiceOfferEntity) { val actor = if (_currentRole.value == UserRole.MANAGER) "مدیر ساختمان" else (currentTechnician.value?.fullName ?: "سرویس‌کار"); if (_currentRole.value == UserRole.MANAGER || guardTech(offer.technicianId, "حذف آگهی تخفیف‌دار")) serviceOfferHelper.deleteOffer(offer.id, actor) }
    fun bookServiceOffer(offer: ServiceOfferEntity, targetUnit: UnitEntity?, preferredTimeSlot: String, note: String, onBooked: () -> Unit = {}) { val unit = targetUnit ?: currentResidentUnit.value; val actor = if (_currentRole.value == UserRole.MANAGER) "مدیر ساختمان" else (unit?.residentName ?: "ساکن"); if (_currentRole.value == UserRole.MANAGER || guardResidentOwner(unit, "رزرو خدمت تخفیف‌دار")) serviceOfferHelper.bookOffer(offer.id, currentBuildingId(), unit, actor, _currentRole.value.name, preferredTimeSlot, note, onBooked) }

    fun saveScheduledService(existing: ScheduledServiceEntity?, title: String, category: String, intervalDays: Int, vendorName: String, vendorPhone: String, estimatedBudget: Long, notes: String, dueImmediately: Boolean) { if (guardMgr("ثبت سرویس دوره‌ای ساختمان")) scheduledOpsHelper.saveScheduledService(currentBuildingId(), existing, title, category, intervalDays, vendorName, vendorPhone, estimatedBudget, notes, dueImmediately) }
    fun addPresetScheduledServices(presetKeys: Set<String>, dueImmediately: Boolean = false) { if (guardMgr("افزودن بسته سرویس‌های استاندارد")) scheduledOpsHelper.addPresetServices(currentBuildingId(), presetKeys, dueImmediately) }
    fun deleteScheduledService(service: ScheduledServiceEntity) { if (guardMgr("حذف سرویس دوره‌ای")) scheduledOpsHelper.deleteScheduledService(service) }
    fun triggerScheduledServiceOrder(service: ScheduledServiceEntity) { if (guardMgr("صدور دستور کار سرویس دوره‌ای")) scheduledOpsHelper.triggerScheduledServiceOrder(service) }
    fun triggerAllOverdueScheduledServices(dueSoonAsWell: Boolean = false) { if (guardMgr("صدور دستور کار برای سرویس‌های معوق")) scheduledOpsHelper.triggerAllOverdueScheduledServices(dueSoonAsWell) }

    class Factory(private val repository: BuildingRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = BuildingViewModel(repository) as T
    }
}
