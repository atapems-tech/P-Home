package com.example.ui.viewmodel

import com.example.data.model.BuildingEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.NetworkDiagnosticReport
import com.example.data.sync.ParsedSyncErrorDetail
import com.example.data.sync.SyncErrorParser
import com.example.data.sync.SyncState
import com.example.util.DeviceGeoPoint
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * تجمیع جریان‌های زنده نقشه (تعمیرکاران، خانه‌های فعال، تیکت‌ها، سرویس‌ها و تخفیف‌ها) و گوش‌دادن زنده Firestore
 */
object PresenceSnapshotFlowHelper {

    fun buildFinancialSummaryState(
        scope: CoroutineScope,
        units: Flow<List<UnitEntity>>,
        expenses: Flow<List<ExpenseEntity>>,
        payments: Flow<List<PaymentReceiptEntity>>
    ): StateFlow<FinancialSummary> = combine(units, expenses, payments) { unitList, expenseList, paymentList ->
        val totalApprovedIncome = paymentList.filter { it.status.equals("APPROVED", ignoreCase = true) }.sumOf { it.amount }
        val totalExpenses = expenseList.sumOf { it.amount }
        val totalDebt = unitList.filter { it.currentDebt > 0 }.sumOf { it.currentDebt }
        val pendingCount = paymentList.count { it.status.contains("PENDING", ignoreCase = true) }
        FinancialSummary(totalApprovedIncome - totalExpenses, totalApprovedIncome, totalExpenses, totalDebt, pendingCount)
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), FinancialSummary(0L, 0L, 0L, 0L, 0))

    fun buildSyncErrorDetailsState(
        scope: CoroutineScope,
        syncState: StateFlow<SyncState>,
        firestoreSummary: StateFlow<FirestoreSyncSummary?>,
        diagnosticReport: StateFlow<NetworkDiagnosticReport?>
    ): StateFlow<List<ParsedSyncErrorDetail>> = combine(syncState, firestoreSummary, diagnosticReport) { localSync, summary, report ->
        val items = mutableListOf<ParsedSyncErrorDetail>()
        if (localSync is SyncState.Error) {
            items += SyncErrorParser.parse(localSync.message, localSync.timestamp)
        }
        summary?.let { s ->
            items += if (s.detailedErrors.isNotEmpty()) s.detailedErrors
            else s.errors.map { SyncErrorParser.parse(it, s.timestamp) }
        }
        report?.let { items += it.parsedSyncErrors }
        items.distinctBy { "${it.code}|${it.path}|${it.userFriendlyTitle}" }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun buildPresenceSnapshotState(
        scope: CoroutineScope,
        building: Flow<BuildingEntity?>,
        units: Flow<List<UnitEntity>>,
        activeInsideVisitors: Flow<List<VisitorLogEntity>>,
        technicians: Flow<List<TechnicianEntity>>,
        repairOrders: Flow<List<RepairOrderEntity>>,
        deviceLocation: Flow<DeviceGeoPoint?>,
        tickets: Flow<List<MaintenanceTicketEntity>>,
        scheduledServices: Flow<List<ScheduledServiceEntity>>,
        serviceOffers: Flow<List<ServiceOfferEntity>>
    ): StateFlow<PresenceMapSnapshot> {
        val spatialBase = combine(building, units, activeInsideVisitors) { b, u, v -> Triple(b, u, v) }
        val fieldBase = combine(technicians, repairOrders, deviceLocation) { t, o, loc -> Triple(t, o, loc) }
        val serviceBase = combine(tickets, scheduledServices, serviceOffers) { tk, sc, of -> Triple(tk, sc, of) }
        return combine(spatialBase, fieldBase, serviceBase) { (b, u, v), (t, o, loc), (tk, sc, of) ->
            PresenceMapStateBuilder.buildSnapshot(
                building = b,
                units = u,
                activeInsideVisitors = v,
                technicians = t,
                repairOrders = o,
                deviceLocation = loc,
                tickets = tk,
                scheduledServices = sc,
                serviceOffers = of
            )
        }.stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PresenceMapStateBuilder.buildSnapshot(
                building = null,
                units = emptyList(),
                activeInsideVisitors = emptyList(),
                technicians = emptyList(),
                repairOrders = emptyList(),
                deviceLocation = null
            )
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeCloudLiveUpdates(
        scope: CoroutineScope,
        repository: BuildingRepository,
        firebaseUser: StateFlow<FirebaseUser?>,
        building: StateFlow<BuildingEntity?>
    ) {
        scope.launch {
            combine(firebaseUser, building) { user, bld ->
                if (user != null && bld != null && bld.id.isNotBlank()) bld.id else ""
            }.flatMapLatest { bId ->
                if (bId.isBlank()) flowOf(emptyList())
                else repository.observeFirestoreTechnicians(bId).catch { emit(emptyList()) }
            }.collect { remoteTechs ->
                if (remoteTechs.isNotEmpty()) {
                    repository.cacheRemoteTechnicians(remoteTechs)
                }
            }
        }
        scope.launch {
            combine(firebaseUser, building) { user, bld ->
                if (user != null && bld != null && bld.id.isNotBlank()) bld.id else ""
            }.flatMapLatest { bId ->
                if (bId.isBlank()) flowOf(emptyList())
                else repository.observeFirestoreServiceOffers(bId).catch { emit(emptyList()) }
            }.collect { remoteOffers ->
                if (remoteOffers.isNotEmpty()) {
                    repository.cacheRemoteServiceOffers(remoteOffers)
                }
            }
        }
        scope.launch {
            combine(firebaseUser, building, repository.allTechnicians) { user, bld, techs ->
                if (user != null && bld != null && bld.id.isNotBlank()) {
                    val activeIds = techs
                        .filter { it.isOnline }
                        .sortedByDescending { it.completedJobsCount }
                        .map { it.id }
                        .distinct()
                        .take(com.example.data.sync.FirestoreRealtimeObserversHelper.MAX_LIVE_LOCATION_LISTENERS)
                    bld.id to activeIds
                } else {
                    "" to emptyList()
                }
            }.flatMapLatest { (bId, activeIds) ->
                if (bId.isBlank() || activeIds.isEmpty()) flowOf(emptyList())
                else repository.observeFirestoreLiveLocations(bId, activeIds).catch { emit(emptyList()) }
            }.collect { liveLocations ->
                if (liveLocations.isNotEmpty()) {
                    repository.cacheRemoteLiveLocations(liveLocations)
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeCrossDeviceMembershipUpdates(
        scope: CoroutineScope,
        repository: BuildingRepository,
        firebaseUser: StateFlow<FirebaseUser?>,
        building: StateFlow<BuildingEntity?>,
        currentRole: StateFlow<UserRole>,
        units: StateFlow<List<UnitEntity>>,
        selectedUnitId: StateFlow<String>,
        onMessage: (String) -> Unit = {}
    ) {
        // شنود لحظه‌ای درخواست‌های عضویت از Firestore برای کارتابل مدیر ساختمان
        scope.launch {
            combine(firebaseUser, building, currentRole) { user, bld, role ->
                if (user != null && bld != null && bld.id.isNotBlank() && role == UserRole.MANAGER) bld.id else ""
            }.flatMapLatest { bId ->
                if (bId.isBlank()) flowOf(emptyList())
                else repository.crossDevice.observeFirestoreJoinRequests(bId).catch { emit(emptyList()) }
            }.collect { requests ->
                val bId = building.value?.id.orEmpty()
                if (bId.isNotBlank() && requests.isNotEmpty()) {
                    runCatching {
                        repository.crossDevice.applyRemoteJoinRequests(bId, requests)
                    }
                }
            }
        }

        // بازآزمایی دوره‌ای درخواست‌های معوق ساکن و همگام‌سازی پشتیبان عضویت
        scope.launch {
            combine(firebaseUser, building, currentRole) { user, bld, role ->
                if (user != null && bld != null && bld.id.isNotBlank()) Pair(bld.id, role) else null
            }.flatMapLatest { target ->
                if (target == null) flowOf(Unit)
                else kotlinx.coroutines.flow.flow {
                    while (true) {
                        val (bId, role) = target
                        runCatching {
                            when (role) {
                                UserRole.MANAGER -> repository.crossDevice.syncPendingJoinRequests(bId)
                                UserRole.RESIDENT -> {
                                    val draft = repository.authPreferences.getPendingCloudJoinRequest()
                                    if (draft != null) {
                                        val retryResult = repository.crossDevice.submitCloudJoinRequest(
                                            buildingId = draft.buildingId,
                                            inviteToken = draft.inviteToken,
                                            residentName = draft.residentName,
                                            residentPhone = draft.residentPhone,
                                            unitNumber = draft.unitNumber,
                                            requestedRole = draft.requestedRole
                                        )
                                        if (retryResult.isSuccess) {
                                            repository.authPreferences.clearPendingCloudJoinRequest()
                                            onMessage("درخواست عضویت واحد ${draft.unitNumber} با موفقیت به کارتابل مدیر ارسال شد.")
                                        }
                                    }
                                    val unit = units.value.find { it.id == selectedUnitId.value }
                                    if (unit == null || !unit.membershipStatus.equals("Active", ignoreCase = true)) {
                                        val req = repository.crossDevice.checkJoinRequestApprovalInCloud(bId)
                                        if (req != null && req.status.equals("APPROVED", ignoreCase = true)) {
                                            repository.performFirestoreSync(bId)
                                        } else if (req != null && req.status.equals("REJECTED", ignoreCase = true) &&
                                            unit != null && unit.membershipStatus.equals("Pending", ignoreCase = true)
                                        ) {
                                            repository.updateUnit(
                                                unit.copy(
                                                    membershipStatus = "Suspended",
                                                    updatedAt = System.currentTimeMillis(),
                                                    syncStatus = "SYNCED"
                                                )
                                            )
                                            onMessage("درخواست عضویت واحد ${unit.unitNumber} توسط مدیر تأیید نشد.")
                                        }
                                    }
                                }
                                else -> Unit
                            }
                        }
                        emit(Unit)
                        kotlinx.coroutines.delay(20_000L)
                    }
                }
            }.collect { }
        }
    }
}
