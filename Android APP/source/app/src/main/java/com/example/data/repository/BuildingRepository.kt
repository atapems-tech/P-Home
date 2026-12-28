package com.example.data.repository

import android.content.Context
import com.example.data.dao.BuildingDao
import com.example.data.model.AnnouncementEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.BuildingWithDetails
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.FirestoreBuilding
import com.example.data.model.FirestoreBuildingUnit
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.ManagerEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianLiveLocationEntity
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.model.UnitEntity
import com.example.data.model.UnitWithResidents
import com.example.data.model.VisitorLogEntity
import com.example.data.security.AuthPreferences
import com.example.data.security.FirebaseAuthManager
import com.example.data.sync.CloudBuildingService
import com.example.data.sync.DefaultRoomFirestoreSyncService
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.NetworkDiagnosticReport
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.data.sync.SyncResult
import com.example.util.PersianDateUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.UUID

class BuildingRepository(
    private val dao: BuildingDao,
    val relay: StoreAndForwardRelay,
    val authPreferences: AuthPreferences,
    private val repositoryScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    val firestoreSyncService: RoomFirestoreSyncService = DefaultRoomFirestoreSyncService(
        buildingDao = dao,
        residentDao = dao,
        visitorLogDao = dao,
        authPreferences = authPreferences
    ),
    val syncManager: SyncManager = SyncManager(
        buildingDao = dao,
        residentDao = dao,
        visitorLogDao = dao,
        cloudService = (firestoreSyncService as? CloudBuildingService)
            ?: DefaultRoomFirestoreSyncService(
                buildingDao = dao,
                residentDao = dao,
                visitorLogDao = dao,
                authPreferences = authPreferences
            ),
        relay = relay,
        scope = repositoryScope
    ),
    val firebaseAuthManager: FirebaseAuthManager = FirebaseAuthManager(context = authPreferences.context),
    val firestoreBuildingRepo: FirestoreBuildingRepository = FirestoreBuildingRepository(context = authPreferences.context)
) {
    private fun scheduleCloudSubcollectionSync(
        buildingId: String = "",
        syncBlock: suspend (String) -> Unit
    ) {
        if (firebaseAuthManager.currentUser == null) return
        repositoryScope.launch {
            val targetId = buildingId.ifBlank { dao.getPrimaryBuilding()?.id.orEmpty() }
            if (targetId.isBlank()) return@launch
            runCatching { syncBlock(targetId) }
                .onFailure { android.util.Log.w("BuildingRepository", "Opportunistic sync failed: ${it.message}") }
        }
    }
    val crossDevice = CrossDeviceRepositoryDelegate(
        dao = dao,
        firestoreSyncService = firestoreSyncService,
        firestoreBuildingRepo = firestoreBuildingRepo,
        firebaseAuthManager = firebaseAuthManager
    )
    private lateinit var scheduledServiceDelegate: ScheduledServiceDelegate
    private val technicianDelegate = TechnicianRepositoryDelegate(dao) { orderId, code, cost, at ->
        scheduledServiceDelegate.onLinkedOrderCompleted(orderId, code, cost, at)
    }
    private val repairOrderDelegate = RepairOrderRepositoryDelegate(
        dao = dao,
        context = authPreferences.context,
        technicianDelegate = technicianDelegate,
        onOrderTerminal = { orderId, code, cost, at ->
            scheduledServiceDelegate.onLinkedOrderCompleted(orderId, code, cost, at)
        },
        onOrderCancelled = { orderId ->
            scheduledServiceDelegate.onLinkedOrderCancelled(orderId)
        }
    )
    private val visitorResidentDelegate = VisitorAndResidentDelegate(dao, relay)
    private val managerStructureDelegate = ManagerAndStructureDelegate(dao)
    private val serviceOfferDelegate = ServiceOfferDelegate(dao) { offer ->
        val bId = offer.buildingId.ifBlank { dao.getPrimaryBuilding()?.id.orEmpty() }
        if (bId.isNotBlank() && firebaseAuthManager.currentUser != null) firestoreSyncService.pushServiceOffer(bId, offer)
    }

    init {
        scheduledServiceDelegate = ScheduledServiceDelegate(dao, repairOrderDelegate)
    }

    // --- Building Configuration & Active QR Code Persistence ---
    val buildingConfig: Flow<BuildingConfigEntity?> = dao.getPrimaryBuildingConfigFlow()
    suspend fun getBuildingConfig(): BuildingConfigEntity? = dao.getBuildingConfig()
    suspend fun getPrimaryBuildingSnapshot(): BuildingEntity? = dao.getPrimaryBuilding()
    suspend fun getChargeRuleSnapshot(buildingId: String): ChargeRuleEntity? = dao.getChargeRuleForBuilding(buildingId)

    suspend fun saveBuildingConfig(config: BuildingConfigEntity, preserveLat: Double? = null, preserveLng: Double? = null) {
        val existingBld = dao.getPrimaryBuilding()
        val resolvedBuilding = config.toBuildingEntity().copy(
            latitude = preserveLat ?: existingBld?.latitude ?: 35.7575,
            longitude = preserveLng ?: existingBld?.longitude ?: 51.4380
        )
        dao.insertOrUpdateBuildingConfig(config)
        dao.insertOrUpdateBuilding(resolvedBuilding)
        dao.insertOrUpdateChargeRule(config.toChargeRuleEntity())
        managerStructureDelegate.syncPrimaryManagerRecord(resolvedBuilding.id, resolvedBuilding.managerName, resolvedBuilding.managerPhone)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = config.id,
                actionType = "BUILDING_CONFIG_PERSISTED",
                description = "پیکربندی ساختمان «${config.buildingName}» و متادیتای QR فعال در پایگاه داده Room ذخیره شد.",
                performedBy = "مدیر ساختمان",
                details = "فرمول: ${config.chargeCalculationType} | انقضای QR: ${if (config.qrExpiresAt > 0) relay.formatPersianTimestamp(config.qrExpiresAt) else "ندارد"}"
            )
        )
        if (firebaseAuthManager.currentUser != null) {
            firestoreBuildingRepo.saveBuilding(FirestoreBuilding.fromBuildingEntity(resolvedBuilding))
        }
    }

    suspend fun updateActiveQrCode(payload: String, generatedAt: Long, expiresAt: Long, relayToken: String) {
        dao.updateActiveQrMetadata("primary_building", payload, generatedAt, expiresAt, relayToken)
        dao.getPrimaryBuilding()?.let { existing ->
            val updated = existing.copy(
                activeQrPayload = payload,
                qrGeneratedAt = generatedAt,
                qrExpiresAt = expiresAt,
                qrRelayToken = relayToken
            )
            dao.insertOrUpdateBuilding(updated)
            crossDevice.publishQrToCloudIfSignedIn(updated, payload, expiresAt, relayToken)
        }
    }

    // --- Building ---
    val primaryBuilding: Flow<BuildingEntity?> = dao.getPrimaryBuildingFlow()

    suspend fun updateBuilding(building: BuildingEntity) {
        dao.insertOrUpdateBuilding(building)
        managerStructureDelegate.syncPrimaryManagerRecord(building.id, building.managerName, building.managerPhone)
        managerStructureDelegate.syncConfigFromBuilding(building)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = building.id,
                actionType = "BUILDING_UPDATED",
                description = "مشخصات و قوانین ساختمان «${building.name}» به‌روزرسانی شد.",
                performedBy = "مدیر ساختمان",
                details = "متراژ کل: ${building.totalAreaSqm} متر - واحدها: ${building.totalUnits}"
            )
        )
        if (firebaseAuthManager.currentUser != null) {
            firestoreBuildingRepo.saveBuilding(FirestoreBuilding.fromBuildingEntity(building))
        }
    }

    // --- Managers & Relational Building Data Model (Delegated) ---
    val allManagers: Flow<List<ManagerEntity>> = managerStructureDelegate.allManagers
    val primaryBuildingWithDetails: Flow<BuildingWithDetails?> = managerStructureDelegate.primaryBuildingWithDetails
    fun getManagersForBuilding(buildingId: String): Flow<List<ManagerEntity>> = managerStructureDelegate.getManagersForBuilding(buildingId)
    fun getBuildingWithDetails(buildingId: String): Flow<BuildingWithDetails?> = managerStructureDelegate.getBuildingWithDetails(buildingId)
    fun getUnitsWithResidents(buildingId: String): Flow<List<UnitWithResidents>> = managerStructureDelegate.getUnitsWithResidents(buildingId)
    suspend fun insertManager(manager: ManagerEntity) = managerStructureDelegate.insertManager(manager)
    suspend fun updateManager(manager: ManagerEntity) = managerStructureDelegate.updateManager(manager)
    suspend fun deleteManagerById(managerId: String) = managerStructureDelegate.deleteManagerById(managerId)
    suspend fun saveOrUpdatePrimaryManager(buildingId: String, fullName: String, phoneNumber: String, email: String = "", userId: String = ""): ManagerEntity? =
        managerStructureDelegate.syncPrimaryManagerRecord(buildingId, fullName, phoneNumber, email, userId)

    suspend fun syncBuildingToFirestore(building: BuildingEntity): Result<Unit> =
        if (firebaseAuthManager.currentUser == null) Result.failure(IllegalStateException("LOCAL_OFFLINE_MODE"))
        else firestoreBuildingRepo.saveBuilding(FirestoreBuilding.fromBuildingEntity(building))

    fun observeFirestoreBuilding(buildingId: String): Flow<FirestoreBuilding?> =
        firestoreBuildingRepo.observeBuilding(buildingId)

    // --- Charge Rules ---
    val primaryChargeRule: Flow<ChargeRuleEntity?> = dao.getPrimaryChargeRuleFlow()

    suspend fun updateChargeRule(rule: ChargeRuleEntity) {
        dao.insertOrUpdateChargeRule(rule)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = rule.buildingId,
                actionType = "CHARGE_RULE_UPDATED",
                description = "قاعده و فرمول محاسبه شارژ تغییر کرد: ${rule.calculationFormula} با مبلغ پایه ${rule.baseAmount} تومان",
                performedBy = "مدیر ساختمان",
                details = "نرخ متری: ${rule.ratePerSqm} | نرخ نفری: ${rule.ratePerPerson} | دوره: ${rule.billingCycle}"
            )
        )
        scheduleCloudSubcollectionSync(rule.buildingId) { firestoreSyncService.syncChargeRules(it) }
    }

    // --- Financial Periods ---
    val allFinancialPeriods: Flow<List<FinancialPeriodEntity>> = dao.getAllFinancialPeriodsFlow()
    val currentFinancialPeriod: Flow<FinancialPeriodEntity?> = dao.getCurrentOpenFinancialPeriodFlow()

    suspend fun createFinancialPeriod(period: FinancialPeriodEntity) {
        dao.insertFinancialPeriod(period)
        recordAuditLog(period.buildingId, "FINANCIAL_PERIOD_CREATED", "دوره مالی جدید «${period.periodName}» ایجاد شد (${period.startDate} تا ${period.endDate}).", "مدیر ساختمان")
        scheduleCloudSubcollectionSync(period.buildingId) { firestoreSyncService.syncFinancialPeriods(it) }
    }

    suspend fun updateFinancialPeriod(period: FinancialPeriodEntity) {
        dao.updateFinancialPeriod(period.copy(updatedAt = System.currentTimeMillis(), syncStatus = "PENDING_SYNC"))
        recordAuditLog(period.buildingId, "FINANCIAL_PERIOD_UPDATED", "وضعیت دوره مالی «${period.periodName}» به ${period.status} تغییر کرد.", "مدیر ساختمان")
        scheduleCloudSubcollectionSync(period.buildingId) { firestoreSyncService.syncFinancialPeriods(it) }
    }

    // --- Units ---
    val allUnits: Flow<List<UnitEntity>> = dao.getAllUnitsFlow()
    val pendingUnits: Flow<List<UnitEntity>> = dao.getPendingUnitsFlow()

    suspend fun getUnitById(unitId: String): UnitEntity? = dao.getUnitById(unitId)
    suspend fun getUnitByNumber(unitNumber: Int): UnitEntity? = dao.getUnitByNumber(unitNumber)

    suspend fun insertUnit(unit: UnitEntity) {
        dao.insertUnit(unit)
        recordAuditLog(unit.buildingId, "UNIT_CREATED", "واحد شماره ${unit.unitNumber} با نام ساکن/مالک ${unit.residentName} و متراژ ${unit.areaSqm} متر ثبت شد.", "مدیر ساختمان")
    }

    suspend fun addUnitWithFirestoreSync(unit: UnitEntity, buildingId: String, creatorId: String = "Manager"): Result<Unit> {
        dao.insertUnit(unit)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = buildingId,
                actionType = "UNIT_CREATED_FIRESTORE",
                description = "واحد شماره ${unit.unitNumber} (${unit.residentName}) در دیتابیس محلی و ابری ثبت گردید.",
                performedBy = creatorId
            )
        )
        if (firebaseAuthManager.currentUser == null) {
            return Result.failure(IllegalStateException("LOCAL_OFFLINE_MODE"))
        }
        val remoteBuilding = firestoreBuildingRepo.getBuilding(buildingId).getOrNull()
        if (remoteBuilding == null) {
            val localBuilding = dao.getPrimaryBuilding() ?: BuildingEntity(
                id = buildingId, name = "", address = "", totalUnits = 1, managerPhone = ""
            )
            val ensureParent = firestoreBuildingRepo.saveBuilding(FirestoreBuilding.fromBuildingEntity(localBuilding.copy(id = buildingId)))
            if (ensureParent.isFailure) return ensureParent
        }
        return firestoreBuildingRepo.saveUnit(buildingId, FirestoreBuildingUnit.fromUnitEntity(unit, creatorId))
    }

    fun observeFirestoreUnits(buildingId: String): Flow<List<FirestoreBuildingUnit>> =
        firestoreBuildingRepo.observeUnits(buildingId)

    suspend fun deleteUnitWithFirestoreSync(buildingId: String, unitId: String) {
        if (firebaseAuthManager.currentUser != null) firestoreBuildingRepo.deleteUnit(buildingId, unitId)
    }

    suspend fun updateUnit(unit: UnitEntity) = dao.updateUnit(unit)

    suspend fun updateUnitAndSync(unit: UnitEntity, performedBy: String = "مدیر ساختمان") {
        dao.updateUnit(unit)
        recordAuditLog(
            buildingId = unit.buildingId,
            actionType = "UNIT_UPDATED",
            description = "مشخصات واحد ${unit.unitNumber} (${unit.residentName}) ویرایش شد.",
            performedBy = performedBy,
            details = "متراژ: ${unit.areaSqm.toInt()} | نفرات: ${unit.personCount} | مانده: ${unit.currentDebt} | وضعیت: ${unit.membershipStatus}"
        )
        if (firebaseAuthManager.currentUser != null) {
            firestoreBuildingRepo.saveUnit(unit.buildingId, FirestoreBuildingUnit.fromUnitEntity(unit, performedBy))
        }
    }

    suspend fun deleteUnitLocalAndFirestore(buildingId: String, unitId: String, unitNumber: Int) {
        dao.deleteUnit(unitId)
        recordAuditLog(
            buildingId = buildingId,
            actionType = "UNIT_DELETED",
            description = "واحد شماره $unitNumber توسط مدیر از فهرست ساختمان حذف شد.",
            performedBy = "مدیر ساختمان",
            details = "شناسه واحد: $unitId"
        )
        if (firebaseAuthManager.currentUser != null) {
            firestoreBuildingRepo.deleteUnit(buildingId, unitId)
        }
    }

    suspend fun ensureUnitsUpToCount(buildingId: String, targetUnits: Int, totalFloors: Int, totalAreaSqm: Double): Int =
        managerStructureDelegate.ensureUnitsUpToCount(buildingId, targetUnits, totalFloors, totalAreaSqm) { createdUnits ->
            if (firebaseAuthManager.currentUser != null) {
                createdUnits.forEach { u -> firestoreBuildingRepo.saveUnit(buildingId, FirestoreBuildingUnit.fromUnitEntity(u, "مدیر ساختمان")) }
            }
        }

    suspend fun issueCycleChargesForBuilding(buildingId: String, periodLabel: String = PersianDateUtil.todayJalali()): Pair<Int, Long> =
        managerStructureDelegate.issueCycleChargesForBuilding(buildingId, periodLabel) { updatedUnit ->
            if (firebaseAuthManager.currentUser != null) {
                firestoreBuildingRepo.saveUnit(buildingId, FirestoreBuildingUnit.fromUnitEntity(updatedUnit, "مدیر ساختمان"))
            }
        }

    suspend fun approveUnitMembership(unitId: String, unitNumber: Int, residentName: String) {
        dao.updateUnitMembershipStatus(unitId, "Active")
        val bId = dao.getPrimaryBuilding()?.id.orEmpty()
        recordAuditLog(bId, "MEMBERSHIP_APPROVED", "عضویت آقای/خانم $residentName در واحد $unitNumber توسط مدیر تأیید گردید (Active).", "مدیر ساختمان")
        scheduleCloudSubcollectionSync(bId) { firestoreSyncService.syncUnits(it) }
    }
    suspend fun rejectUnitMembership(unitId: String, unitNumber: Int, residentName: String) {
        dao.updateUnitMembershipStatus(unitId, "Suspended")
        val bId = dao.getPrimaryBuilding()?.id.orEmpty()
        recordAuditLog(bId, "MEMBERSHIP_REJECTED", "درخواست عضویت در واحد $unitNumber تعلیق شد (Suspended).", "مدیر ساختمان")
        scheduleCloudSubcollectionSync(bId) { firestoreSyncService.syncUnits(it) }
    }

    fun calculateUnitMonthlyCharge(building: BuildingEntity?, unit: UnitEntity, chargeRule: ChargeRuleEntity? = null): Long =
        managerStructureDelegate.calculateUnitMonthlyCharge(building, unit, chargeRule)

    // --- Expenses ---
    val allExpenses: Flow<List<ExpenseEntity>> = dao.getAllExpensesFlow()
    val publicExpenses: Flow<List<ExpenseEntity>> = dao.getPublicExpensesFlow()
    val totalExpensesSum: Flow<Long?> = dao.getTotalExpensesSumFlow()

    suspend fun recordExpense(expense: ExpenseEntity) {
        dao.insertExpense(expense)
        recordAuditLog(expense.buildingId, "EXPENSE_RECORDED", "ثبت هزینه «${expense.title}» (${expense.category}) به مبلغ ${expense.amount} تومان", expense.recordedBy, "پیوست/فاکتور: ${expense.invoiceAttachment.ifEmpty { "ندارد" }}")
        scheduleCloudSubcollectionSync(expense.buildingId) { firestoreSyncService.syncExpenses(it) }
    }

    suspend fun deleteExpense(expenseId: String, title: String) {
        dao.deleteExpense(expenseId)
        val bId = dao.getPrimaryBuilding()?.id.orEmpty()
        recordAuditLog(bId, "EXPENSE_DELETED", "حذف سند هزینه «$title» به شناسه $expenseId", "مدیر ساختمان")
        scheduleCloudSubcollectionSync(bId) { firestoreSyncService.syncExpenses(it) }
    }

    // --- Payments ---
    val allPayments: Flow<List<PaymentReceiptEntity>> = dao.getAllPaymentsFlow()
    val pendingPayments: Flow<List<PaymentReceiptEntity>> = dao.getPendingPaymentsFlow()
    val totalApprovedPaymentsSum: Flow<Long?> = dao.getTotalApprovedPaymentsSumFlow()
    fun getPaymentsForUnit(unitId: String): Flow<List<PaymentReceiptEntity>> = dao.getPaymentsByUnitFlow(unitId)

    suspend fun submitPaymentReceipt(
        buildingId: String,
        unitId: String,
        unitNumber: Int,
        residentName: String,
        amount: Long,
        paymentDate: String,
        trackingNumber: String,
        note: String,
        receiptImageUrl: String = "",
        paymentMethod: String = "CARD_TO_CARD",
        autoApprove: Boolean = false,
        submittedByLabel: String = "ساکن واحد $unitNumber"
    ): PaymentReceiptEntity {
        val payment = PaymentReceiptEntity(
            id = UUID.randomUUID().toString(),
            buildingId = buildingId,
            unitId = unitId,
            unitNumber = unitNumber,
            residentName = residentName,
            amount = amount,
            trackingNumber = trackingNumber,
            dateTime = paymentDate,
            receiptImageUrl = receiptImageUrl.take(480),
            status = "Pending",
            note = note,
            paymentMethod = paymentMethod.ifBlank { "CARD_TO_CARD" }.take(40),
            idempotencyKey = UUID.randomUUID().toString()
        )
        dao.insertPayment(payment)
        recordAuditLog(
            buildingId,
            "PAYMENT_SUBMITTED",
            "ثبت رسید بانکی جدید به مبلغ $amount تومان برای واحد $unitNumber (پیگیری: $trackingNumber)",
            submittedByLabel,
            "روش: $paymentMethod | شناسه تراکنش: ${payment.id}"
        )
        if (autoApprove) {
            dao.approvePaymentReceipt(payment.id, "تأیید و ثبت مستقیم توسط مدیر ساختمان")
            scheduleCloudSubcollectionSync(buildingId) { id ->
                firestoreSyncService.syncPayments(id)
                firestoreSyncService.syncUnits(id)
            }
            return dao.getPaymentById(payment.id) ?: payment.copy(status = "Approved")
        }
        scheduleCloudSubcollectionSync(buildingId) { firestoreSyncService.syncPayments(it) }
        return payment
    }

    suspend fun approvePaymentReceipt(paymentId: String, managerNote: String? = null) {
        dao.approvePaymentReceipt(paymentId, managerNote)
        val payment = dao.getPaymentById(paymentId)
        val bId = payment?.buildingId ?: dao.getPrimaryBuilding()?.id.orEmpty()
        scheduleCloudSubcollectionSync(bId) { id ->
            firestoreSyncService.syncPayments(id)
            firestoreSyncService.syncUnits(id)
        }
    }

    suspend fun rejectPaymentReceipt(paymentId: String, reason: String) {
        dao.updatePaymentStatus(paymentId, "Rejected", reason)
        val bId = dao.getPrimaryBuilding()?.id.orEmpty()
        recordAuditLog(bId, "PAYMENT_REJECTED", "فیش پرداختی $paymentId رد شد. دلیل: $reason", "مدیر ساختمان")
        scheduleCloudSubcollectionSync(bId) { firestoreSyncService.syncPayments(it) }
    }

    // --- Maintenance Tickets ---
    val allTickets: Flow<List<MaintenanceTicketEntity>> = dao.getAllTicketsFlow()
    fun getTicketsForUnit(unitId: String): Flow<List<MaintenanceTicketEntity>> = dao.getTicketsByUnitFlow(unitId)

    suspend fun createTicket(ticket: MaintenanceTicketEntity) {
        dao.insertTicket(ticket)
        recordAuditLog(ticket.buildingId, "TICKET_CREATED", "ثبت گزارش خرابی «${ticket.title}» (${ticket.category}) توسط واحد ${ticket.unitNumber}", "واحد ${ticket.unitNumber}", "اولویت: ${ticket.priority} | وضعیت: ${ticket.status}")
        scheduleCloudSubcollectionSync(ticket.buildingId) { firestoreSyncService.syncTickets(it) }
    }

    suspend fun updateTicketStatus(ticketId: String, status: String, response: String, resolvedDate: String? = null) {
        dao.updateTicketStatus(ticketId, status, response, resolvedDate)
        val bId = dao.getPrimaryBuilding()?.id.orEmpty()
        recordAuditLog(bId, "TICKET_UPDATED", "تغییر وضعیت تیکت $ticketId به $status با پاسخ مدیر: $response", "مدیر ساختمان")
        scheduleCloudSubcollectionSync(bId) { firestoreSyncService.syncTickets(it) }
    }

    // --- Announcements ---
    val allAnnouncements: Flow<List<AnnouncementEntity>> = dao.getAllAnnouncementsFlow()

    suspend fun publishAnnouncement(announcement: AnnouncementEntity) {
        dao.insertAnnouncement(announcement)
        recordAuditLog(announcement.buildingId, "ANNOUNCEMENT_PUBLISHED", "انتشار اطلاعیه عمومی «${announcement.title}» با فوریت ${announcement.priority}", "مدیر ساختمان", "بازه نمایش: ${announcement.displayRange}")
        scheduleCloudSubcollectionSync(announcement.buildingId) { firestoreSyncService.syncAnnouncements(it) }
    }

    suspend fun deleteAnnouncement(id: String) {
        dao.deleteAnnouncement(id)
        val bId = dao.getPrimaryBuilding()?.id.orEmpty()
        recordAuditLog(bId, "ANNOUNCEMENT_DELETED", "حذف اطلاعیه $id", "مدیر ساختمان")
        scheduleCloudSubcollectionSync(bId) { firestoreSyncService.syncAnnouncements(it) }
    }

    // --- Audit Logs ---
    val auditLogs: Flow<List<AuditLogEntity>> = dao.getAuditLogsFlow()
    suspend fun recordAuditLog(buildingId: String, actionType: String, description: String, performedBy: String, details: String = "") =
        dao.insertAuditLog(AuditLogEntity(buildingId = buildingId, actionType = actionType, description = description, performedBy = performedBy, details = details))

    // --- Cached Residents & Visitor Logs (Delegated) ---
    val allCachedResidents: Flow<List<ResidentInfoEntity>> = visitorResidentDelegate.allCachedResidents
    val allVisitorLogs: Flow<List<VisitorLogEntity>> = visitorResidentDelegate.allVisitorLogs
    val activeInsideVisitors: Flow<List<VisitorLogEntity>> = visitorResidentDelegate.activeInsideVisitors
    fun getCachedResidentsForUnit(unitId: String) = visitorResidentDelegate.getCachedResidentsForUnit(unitId)
    fun searchCachedResidents(query: String) = visitorResidentDelegate.searchCachedResidents(query)
    suspend fun saveResidentInfo(resident: ResidentInfoEntity) {
        visitorResidentDelegate.saveResidentInfo(resident)
        scheduleCloudSubcollectionSync(resident.buildingId) { firestoreSyncService.syncResidents(it) }
    }
    suspend fun deleteResidentInfo(id: String) = visitorResidentDelegate.deleteResidentInfo(id)
    fun getVisitorLogsForUnit(unitId: String) = visitorResidentDelegate.getVisitorLogsForUnit(unitId)
    suspend fun logVisitorEntry(buildingId: String, unitId: String, unitNumber: Int, visitorName: String, visitorPhone: String, vehiclePlate: String, visitPurpose: String, hostResidentName: String, entryMethod: String = "MANUAL_LOG", notes: String = ""): VisitorLogEntity {
        val log = visitorResidentDelegate.logVisitorEntry(buildingId, unitId, unitNumber, visitorName, visitorPhone, vehiclePlate, visitPurpose, hostResidentName, entryMethod, notes)
        scheduleCloudSubcollectionSync(buildingId) { firestoreSyncService.syncVisitorLogs(it) }
        return log
    }
    suspend fun recordVisitorExit(logId: String) {
        visitorResidentDelegate.recordVisitorExit(logId)
        scheduleCloudSubcollectionSync { firestoreSyncService.syncVisitorLogs(it) }
    }
    suspend fun preRegisterVisitor(buildingId: String, unitId: String, unitNumber: Int, visitorName: String, visitorPhone: String, vehiclePlate: String, visitPurpose: String, hostResidentName: String, notes: String = "", validHours: Int = 12): VisitorLogEntity {
        val log = visitorResidentDelegate.preRegisterVisitor(buildingId, unitId, unitNumber, visitorName, visitorPhone, vehiclePlate, visitPurpose, hostResidentName, notes, validHours)
        scheduleCloudSubcollectionSync(buildingId) { firestoreSyncService.syncVisitorLogs(it) }
        return log
    }

    // --- Sync ---
    suspend fun syncVisitorLogs(): SyncResult = syncManager.performBidirectionalSync()
    suspend fun triggerBidirectionalSync(): SyncResult = syncManager.performBidirectionalSync()

    suspend fun performFirestoreSync(buildingId: String = ""): FirestoreSyncSummary {
        var targetId = buildingId.ifBlank { dao.getPrimaryBuilding()?.id.orEmpty() }
        if (targetId.isBlank() && firebaseAuthManager.currentUser != null) {
            targetId = crossDevice.discoverUserBuildingFromCloud()?.building?.id.orEmpty()
        }
        if (targetId.isBlank()) return FirestoreSyncSummary(success = false, buildingId = "", message = "ابتدا اطلاعات ساختمان را ثبت کنید.", errors = listOf("ابتدا اطلاعات ساختمان را ثبت کنید."))
        val summary = firestoreSyncService.performFullSync(targetId)
        recordAuditLog(targetId, "FIRESTORE_SYNC", "همگام‌سازی ابری Firebase Firestore انجام شد. آپلود: ${summary.uploadedCount}، دانلود: ${summary.downloadedCount}، کل زمان: ${summary.syncDurationMs} میلی‌ثانیه", "سامانه همگام‌سازی", if (summary.errors.isEmpty()) "موفق" else "خطاها: ${summary.errors.joinToString("; ")}")
        return summary
    }
    suspend fun runNetworkDiagnostics(context: Context, buildingId: String = "", existingErrors: List<String> = emptyList()): NetworkDiagnosticReport =
        firestoreSyncService.runNetworkDiagnostics(context, buildingId.ifBlank { dao.getPrimaryBuilding()?.id.orEmpty() }, relay, existingErrors)

    fun observeFirestoreResidents(buildingId: String = ""): Flow<List<ResidentInfoEntity>> = firestoreSyncService.observeFirestoreResidents(buildingId)
    fun observeFirestoreVisitorLogs(buildingId: String = ""): Flow<List<VisitorLogEntity>> = firestoreSyncService.observeFirestoreVisitorLogs(buildingId)

    fun startCoreRealtimeSync(
        context: Context,
        buildingId: String,
        scope: CoroutineScope
    ): com.example.data.sync.CoreRealtimeSyncCoordinator.SyncSubscriptionHandle =
        com.example.data.sync.CoreRealtimeSyncCoordinator.start(
            context = context,
            buildingId = buildingId,
            dao = dao,
            scope = scope
        )

    // --- Repair Orders (Delegated) ---
    val allRepairOrders: Flow<List<RepairOrderEntity>> = repairOrderDelegate.allRepairOrders
    fun getRepairOrdersForUnit(unitId: String): Flow<List<RepairOrderEntity>> = repairOrderDelegate.getRepairOrdersForUnit(unitId)
    suspend fun getRepairOrderById(orderId: String): RepairOrderEntity? = repairOrderDelegate.getRepairOrderById(orderId)
    suspend fun createRepairOrder(order: RepairOrderEntity) = repairOrderDelegate.createRepairOrder(order)
    suspend fun convertTicketToRepairOrder(ticket: MaintenanceTicketEntity, scope: String = RepairOrderScope.COMMON_AREA, preferredTimeSlot: String = "صبح (۹ تا ۱۳)", performedBy: String = "مدیر ساختمان") =
        repairOrderDelegate.convertTicketToRepairOrder(ticket, scope, preferredTimeSlot, performedBy)
    suspend fun updateRepairOrderQuote(orderId: String, estimatedCost: Long, vendorCompany: String, managerNote: String) =
        repairOrderDelegate.updateRepairOrderQuote(orderId, estimatedCost, vendorCompany, managerNote)
    suspend fun approveRepairOrderQuote(orderId: String, approvedBy: String = "ساکن/مدیر") =
        repairOrderDelegate.approveRepairOrderQuote(orderId, approvedBy)
    suspend fun dispatchRepairTechnician(orderId: String, technicianName: String, technicianPhone: String, vendorCompany: String, scheduledDate: String, managerNote: String, technicianId: String = "") =
        repairOrderDelegate.dispatchRepairTechnician(orderId, technicianName, technicianPhone, vendorCompany, scheduledDate, managerNote, technicianId)
    suspend fun updateRepairOrderProgress(orderId: String, status: String, finalCost: Long, partsSummary: String, managerNote: String) =
        repairOrderDelegate.updateRepairOrderProgress(orderId, status, finalCost, partsSummary, managerNote)
    suspend fun settleRepairOrderAsExpense(orderId: String, persianDate: String = PersianDateUtil.todayJalali()) =
        repairOrderDelegate.settleRepairOrderAsExpense(orderId, persianDate)
    suspend fun submitRepairOrderFeedback(orderId: String, rating: Int, feedback: String) =
        repairOrderDelegate.submitRepairOrderFeedback(orderId, rating, feedback)
    suspend fun cancelRepairOrder(orderId: String, reason: String = "", performedBy: String = "کاربر") =
        repairOrderDelegate.cancelOrder(orderId, reason, performedBy)

    // --- Technician Network (Delegated) ---
    val allTechnicians: Flow<List<TechnicianEntity>> = technicianDelegate.allTechnicians
    val allLiveLocations: Flow<List<TechnicianLiveLocationEntity>> = technicianDelegate.allLiveLocations
    val allTechnicianNotifications: Flow<List<TechnicianNotificationEntity>> = technicianDelegate.allTechnicianNotifications
    fun getOffersForTechnician(techId: String) = technicianDelegate.getOffersForTechnician(techId)
    fun searchTechniciansPagedFlow(query: String, statusFilter: String = "ALL", category: String = "ALL", limit: Int = 25, offset: Int = 0) =
        technicianDelegate.searchTechniciansPagedFlow(query, statusFilter, category, limit, offset)
    suspend fun searchTechniciansPaged(query: String, statusFilter: String = "ALL", category: String = "ALL", limit: Int = 25, offset: Int = 0) =
        technicianDelegate.searchTechniciansPaged(query, statusFilter, category, limit, offset)
    fun countTechniciansFilteredFlow(query: String, statusFilter: String = "ALL", category: String = "ALL") =
        technicianDelegate.countTechniciansFilteredFlow(query, statusFilter, category)
    suspend fun countTechnicians(): Int = technicianDelegate.countTechnicians()
    suspend fun getLiveLocationByTechId(techId: String): TechnicianLiveLocationEntity? = technicianDelegate.getLiveLocationByTechId(techId)
    suspend fun getTechnicianById(techId: String) = technicianDelegate.getTechnicianById(techId)
    suspend fun getTechnicianByUserId(userId: String) = technicianDelegate.getTechnicianByUserId(userId)
    suspend fun registerOrUpdateTechnician(tech: TechnicianEntity) = technicianDelegate.registerOrUpdateTechnician(tech)
    suspend fun dispatchSpecialtyNotificationsForOrder(order: RepairOrderEntity) = technicianDelegate.dispatchSpecialtyNotificationsForOrder(order)
    suspend fun reBroadcastOpenOrder(orderId: String) = technicianDelegate.reBroadcastOpenOrder(orderId)
    suspend fun acceptRepairOffer(offerId: String, technicianId: String, etaSlot: String = "") = technicianDelegate.acceptRepairOffer(offerId, technicianId, etaSlot)
    suspend fun declineRepairOffer(offerId: String, technicianId: String) = technicianDelegate.declineRepairOffer(offerId, technicianId)
    suspend fun toggleTechnicianOnline(techId: String, isOnline: Boolean) = technicianDelegate.toggleTechnicianOnline(techId, isOnline)
    suspend fun verifyTechnician(techId: String, verified: Boolean) = technicianDelegate.verifyTechnician(techId, verified)
    suspend fun updateTechnicianLocation(techId: String, latitude: Double?, longitude: Double?, currentZone: String) {
        val live = technicianDelegate.updateTechnicianLocation(techId, latitude, longitude, currentZone) ?: return
        val tech = technicianDelegate.getTechnicianById(techId) ?: return
        val bId = live.buildingId.ifBlank { dao.getPrimaryBuilding()?.id.orEmpty() }
        if (bId.isNotBlank() && firebaseAuthManager.currentUser != null) {
            firestoreSyncService.pushLiveTechnicianLocation(bId, tech.withLiveLocation(live))
        }
    }
    fun observeFirestoreTechnicians(buildingId: String): Flow<List<TechnicianEntity>> = firestoreSyncService.observeFirestoreTechnicians(buildingId)
    fun observeFirestoreLiveLocations(buildingId: String, technicianIds: List<String>): Flow<List<TechnicianLiveLocationEntity>> =
        firestoreSyncService.observeFirestoreLiveLocations(buildingId, technicianIds)
    suspend fun cacheRemoteTechnicians(items: List<TechnicianEntity>) { if (items.isNotEmpty()) dao.insertTechnicians(items) }
    suspend fun cacheRemoteLiveLocations(items: List<TechnicianLiveLocationEntity>) { if (items.isNotEmpty()) dao.upsertLiveLocations(items) }
    suspend fun markOrderCompletedByTechnician(orderId: String, technicianId: String, finalCost: Long, partsSummary: String, note: String) =
        technicianDelegate.markOrderCompletedByTechnician(orderId, technicianId, finalCost, partsSummary, note)

    // --- Discounted Service Offers Bulletin Board (Delegated) ---
    val allServiceOffers: Flow<List<ServiceOfferEntity>> = serviceOfferDelegate.allServiceOffers
    suspend fun saveServiceOffer(offer: ServiceOfferEntity) = serviceOfferDelegate.saveServiceOffer(offer)
    suspend fun toggleServiceOfferActive(offerId: String, isActive: Boolean) = serviceOfferDelegate.toggleServiceOfferActive(offerId, isActive)
    suspend fun toggleServiceOfferFeatured(offerId: String, featured: Boolean) = serviceOfferDelegate.toggleServiceOfferFeatured(offerId, featured)
    suspend fun deleteServiceOffer(offerId: String, performedBy: String) = serviceOfferDelegate.deleteServiceOffer(offerId, performedBy)
    suspend fun bookServiceOffer(offerId: String, buildingId: String, targetUnit: UnitEntity?, requesterName: String, requesterRole: String, preferredTimeSlot: String, note: String = "") =
        serviceOfferDelegate.bookServiceOffer(offerId, buildingId, targetUnit, requesterName, requesterRole, preferredTimeSlot, note)
    fun observeFirestoreServiceOffers(buildingId: String): Flow<List<ServiceOfferEntity>> = firestoreSyncService.observeFirestoreServiceOffers(buildingId)
    suspend fun cacheRemoteServiceOffers(items: List<ServiceOfferEntity>) { if (items.isNotEmpty()) dao.insertServiceOffers(items) }

    // --- Preventive Scheduled Services & Ticket Endorsement (Delegated) ---
    val allScheduledServices: Flow<List<ScheduledServiceEntity>> = dao.getAllScheduledServicesFlow()
    suspend fun saveScheduledService(service: ScheduledServiceEntity) = scheduledServiceDelegate.saveScheduledService(service)
    suspend fun addPresetScheduledServices(buildingId: String, presetKeys: Set<String>, dueImmediately: Boolean = false): Int =
        scheduledServiceDelegate.addPresetScheduledServices(buildingId, presetKeys, dueImmediately)
    suspend fun deleteScheduledService(serviceId: String) = scheduledServiceDelegate.deleteScheduledService(serviceId)
    suspend fun triggerScheduledServiceOrder(serviceId: String, performedBy: String = "مدیر ساختمان") =
        scheduledServiceDelegate.triggerScheduledServiceOrder(serviceId, performedBy)
    suspend fun triggerAllOverdueScheduledServices(performedBy: String = "مدیر ساختمان", dueSoonAsWell: Boolean = false) =
        scheduledServiceDelegate.triggerAllOverdueScheduledServices(performedBy, dueSoonAsWell)
    suspend fun endorseTicket(ticketId: String, unitNumber: Int, residentName: String): Boolean =
        scheduledServiceDelegate.endorseTicket(ticketId, unitNumber, residentName)
}
