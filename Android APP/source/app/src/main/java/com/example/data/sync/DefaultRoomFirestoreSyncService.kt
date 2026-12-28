package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.data.dao.BuildingDao
import com.example.data.dao.ResidentDao
import com.example.data.dao.VisitorLogDao
import com.example.data.model.BuildingEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.security.AuthPreferences
import com.example.data.sync.FirestoreSubcollectionSyncHelper.awaitTask
import com.example.data.sync.FirestoreSubcollectionSyncHelper.commitBatchedWrites
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Collections

/**
 * سرویس همگام‌سازی دوطرفه بین Room و Firebase Firestore با پشتیبانی از کشف ابری و اشتراک چندگوشی
 */
class DefaultRoomFirestoreSyncService(
    private val buildingDao: BuildingDao,
    private val residentDao: ResidentDao,
    private val visitorLogDao: VisitorLogDao,
    private val authPreferences: AuthPreferences? = null,
    private val customFirestore: FirebaseFirestore? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val authProvider: () -> String? = {
        try { FirebaseAuth.getInstance().currentUser?.uid } catch (_: Throwable) { null }
    }
) : RoomFirestoreSyncService, CloudBuildingService {

    companion object {
        private const val TAG = "RoomFirestoreSync"
        const val COLLECTION_BUILDINGS = "buildings"
        const val SUBCOLLECTION_RESIDENTS = "residents"
        const val SUBCOLLECTION_VISITOR_LOGS = "visitor_logs"
        const val SUBCOLLECTION_UNITS = "units"
        const val SUBCOLLECTION_EXPENSES = "expenses"
        const val SUBCOLLECTION_PAYMENTS = "payments"
        const val SUBCOLLECTION_TICKETS = "tickets"
        const val SUBCOLLECTION_ANNOUNCEMENTS = "announcements"
        const val SUBCOLLECTION_REPAIR_ORDERS = "repair_orders"
        const val SUBCOLLECTION_TECHNICIANS = "technicians"
        const val SUBCOLLECTION_MANAGERS = "managers"
        const val SUBCOLLECTION_CHARGE_RULES = "charge_rules"
        const val SUBCOLLECTION_FINANCIAL_PERIODS = "financial_periods"
        const val SUBCOLLECTION_TECH_NOTIFICATIONS = "technician_notifications"
        const val SUBCOLLECTION_SCHEDULED_SERVICES = "scheduled_services"
        const val SUBCOLLECTION_SERVICE_OFFERS = "service_offers"
    }

    private fun getFirestoreInstance(): FirebaseFirestore? {
        if (customFirestore != null) return customFirestore
        return try {
            val app = FirebaseApp.getInstance()
            val dbId = app.applicationContext.getString(com.example.R.string.firestore_database_id)
            FirebaseFirestore.getInstance(app, dbId)
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun checkServerReachability(): Boolean = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext false
        val uid = authProvider() ?: return@withContext false
        return@withContext try {
            firestore.collection(COLLECTION_BUILDINGS).whereArrayContains("memberUids", uid).limit(1).get().awaitTask()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, handleFirestoreError(e, OperationType.LIST, COLLECTION_BUILDINGS))
            false
        } catch (t: Throwable) {
            Log.w(TAG, "Reachability check failed: ${t.message}")
            false
        }
    }

    override suspend fun fetchServerResidents(buildingId: String): List<ResidentInfoEntity> = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext emptyList()
        val uid = authProvider() ?: return@withContext emptyList()
        val path = "$COLLECTION_BUILDINGS/$buildingId/$SUBCOLLECTION_RESIDENTS"
        try {
            firestore.collection(COLLECTION_BUILDINGS).document(buildingId).collection(SUBCOLLECTION_RESIDENTS)
                .whereArrayContains("memberUids", uid).get().awaitTask().documents
                .mapNotNull { FirestoreSyncMappers.mapDocToResident(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, handleFirestoreError(e, OperationType.LIST, path))
            emptyList()
        }
    }

    override suspend fun fetchServerUnits(buildingId: String): List<UnitEntity> = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext emptyList()
        val uid = authProvider() ?: return@withContext emptyList()
        val path = "$COLLECTION_BUILDINGS/$buildingId/$SUBCOLLECTION_UNITS"
        try {
            firestore.collection(COLLECTION_BUILDINGS).document(buildingId).collection(SUBCOLLECTION_UNITS)
                .whereArrayContains("memberUids", uid).get().awaitTask().documents
                .mapNotNull { FirestoreSyncMappers.mapDocToUnit(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, handleFirestoreError(e, OperationType.LIST, path))
            emptyList()
        }
    }

    override suspend fun fetchServerVisitorLogs(buildingId: String): List<VisitorLogEntity> = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext emptyList()
        val uid = authProvider() ?: return@withContext emptyList()
        val path = "$COLLECTION_BUILDINGS/$buildingId/$SUBCOLLECTION_VISITOR_LOGS"
        try {
            firestore.collection(COLLECTION_BUILDINGS).document(buildingId).collection(SUBCOLLECTION_VISITOR_LOGS)
                .whereArrayContains("memberUids", uid).get().awaitTask().documents
                .mapNotNull { FirestoreSyncMappers.mapDocToVisitorLog(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, handleFirestoreError(e, OperationType.LIST, path))
            emptyList()
        }
    }

    override suspend fun pushVisitorLogs(buildingId: String, logs: List<VisitorLogEntity>): List<String> = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext emptyList()
        val uid = authProvider() ?: return@withContext emptyList()
        val logsCollection = firestore.collection(COLLECTION_BUILDINGS).document(buildingId).collection(SUBCOLLECTION_VISITOR_LOGS)
        val path = "$COLLECTION_BUILDINGS/$buildingId/$SUBCOLLECTION_VISITOR_LOGS"
        try {
            val acl = CloudBuildingDiscoveryHelper.resolveBuildingAcl(firestore, buildingId, uid)
            val remoteIds = logsCollection.whereArrayContains("memberUids", uid).get().awaitTask().documents.map { it.id }.toSet()
            val acceptedIds = mutableListOf<String>()
            val writeOps: List<(WriteBatch) -> Unit> = logs.map { log ->
                val syncedLog = log.copy(isSyncedWithServer = true, syncStatus = "SYNCED")
                val docRef = logsCollection.document(log.id)
                acceptedIds.add(log.id)
                if (log.id in remoteIds) {
                    { batch: WriteBatch -> batch.update(docRef, FirestoreSyncMappers.mapVisitorLogToUpdateMap(syncedLog)) }
                } else {
                    { batch: WriteBatch -> batch.set(docRef, FirestoreSyncMappers.mapVisitorLogToCreateMap(syncedLog, buildingId, uid, acl)) }
                }
            }
            commitBatchedWrites(firestore, writeOps)
            acceptedIds
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, handleFirestoreError(e, OperationType.WRITE, path))
            emptyList()
        }
    }

    override suspend fun pushResidentUpdates(buildingId: String, residents: List<ResidentInfoEntity>): Boolean = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext false
        val uid = authProvider() ?: return@withContext false
        val residentsCollection = firestore.collection(COLLECTION_BUILDINGS).document(buildingId).collection(SUBCOLLECTION_RESIDENTS)
        val path = "$COLLECTION_BUILDINGS/$buildingId/$SUBCOLLECTION_RESIDENTS"
        try {
            val acl = CloudBuildingDiscoveryHelper.resolveBuildingAcl(firestore, buildingId, uid)
            val remoteIds = residentsCollection.whereArrayContains("memberUids", uid).get().awaitTask().documents.map { it.id }.toSet()
            val writeOps: List<(WriteBatch) -> Unit> = residents.map { res ->
                val docRef = residentsCollection.document(res.id)
                if (res.id in remoteIds) {
                    { batch: WriteBatch -> batch.update(docRef, FirestoreSyncMappers.mapResidentToUpdateMap(res)) }
                } else {
                    { batch: WriteBatch -> batch.set(docRef, FirestoreSyncMappers.mapResidentToCreateMap(res, buildingId, uid, acl)) }
                }
            }
            commitBatchedWrites(firestore, writeOps)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, handleFirestoreError(e, OperationType.WRITE, path))
            false
        }
    }

    override suspend fun performFullSync(buildingId: String): FirestoreSyncSummary = withContext(ioDispatcher) {
        val startTime = System.currentTimeMillis()
        val firestore = getFirestoreInstance()
        val uid = authProvider()
        if (firestore == null || uid.isNullOrBlank()) {
            val msg = if (uid.isNullOrBlank()) "برای همگام‌سازی ابری ابتدا با حساب گوگل وارد شوید." else "سرویس ابری Firebase Firestore در دسترس نیست."
            val errList = listOf(msg)
            return@withContext FirestoreSyncSummary(
                success = false, buildingId = buildingId, syncDurationMs = System.currentTimeMillis() - startTime,
                errors = errList, detailedErrors = errList.map { SyncErrorParser.parse(it) }, message = msg
            )
        }
        val errors = Collections.synchronizedList(mutableListOf<String>())
        try {
            val buildingOk = syncBuildingInfoInternal(firestore, buildingId, uid, errors)
            val acl = CloudBuildingDiscoveryHelper.resolveBuildingAcl(firestore, buildingId, uid)
            val canManageBuilding = uid == acl.ownerId || uid in acl.managerUids
            if (!buildingOk && errors.isEmpty()) errors.add("همگام‌سازی مشخصات اصلی ساختمان انجام نشد.")
            if (canManageBuilding) CloudJoinRequestHelper.syncJoinRequestsIntoLocalPendingUnits(firestore, buildingDao, authPreferences, buildingId)

            coroutineScope {
                val unitsDef = async { FirestoreSubcollectionSyncHelper.syncUnits(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val resDef = async { FirestoreSubcollectionSyncHelper.syncResidents(firestore, residentDao, buildingId, uid, canManageBuilding, errors, acl) }
                val visDef = async { FirestoreSubcollectionSyncHelper.syncVisitorLogs(firestore, visitorLogDao, buildingId, uid, errors, acl) }
                val payDef = async { FirestoreSubcollectionSyncHelper.syncPayments(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val expDef = async { FirestoreSubcollectionSyncHelper.syncExpenses(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val tickDef = async { FirestoreSubcollectionSyncHelper.syncTickets(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val annDef = async { FirestoreSubcollectionSyncHelper.syncAnnouncements(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val repDef = async { FirestoreSubcollectionSyncHelper.syncRepairOrders(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val techDef = async { FirestoreSubcollectionSyncHelper.syncTechnicians(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val mgrDef = async { StructureSubcollectionSyncHelper.syncManagers(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val ruleDef = async { StructureSubcollectionSyncHelper.syncChargeRules(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val fpDef = async { StructureSubcollectionSyncHelper.syncFinancialPeriods(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val notifDef = async { StructureSubcollectionSyncHelper.syncTechnicianNotifications(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val schedDef = async { StructureSubcollectionSyncHelper.syncScheduledServices(firestore, buildingDao, buildingId, uid, canManageBuilding, errors, acl) }
                val offerDef = async { ServiceOfferSyncHelper.syncServiceOffers(firestore, buildingDao, buildingId, uid, canManageBuilding, errors) }

                val unitsCount = unitsDef.await()
                val (resUp, resDown) = resDef.await()
                val (visUp, visDown) = visDef.await()
                val paymentsCount = payDef.await()
                val expensesCount = expDef.await()
                val ticketsCount = tickDef.await()
                val announcementsCount = annDef.await()
                val repairOrdersCount = repDef.await()
                val techniciansCount = techDef.await()
                val managersCount = mgrDef.await()
                val chargeRulesCount = ruleDef.await()
                val financialPeriodsCount = fpDef.await()
                val techNotifsCount = notifDef.await()
                val scheduledServicesCount = schedDef.await()
                val serviceOffersCount = offerDef.await()

                val snapshotErrors = synchronized(errors) { errors.toList() }
                val allSucceeded = snapshotErrors.isEmpty()
                val parsedErrors = snapshotErrors.map { SyncErrorParser.parse(it) }
                FirestoreSyncSummary(
                    success = allSucceeded, buildingId = buildingId, residentsUploaded = resUp, residentsDownloaded = resDown,
                    visitorLogsUploaded = visUp, visitorLogsDownloaded = visDown, unitsSynced = unitsCount, expensesUploaded = expensesCount,
                    paymentsUploaded = paymentsCount, ticketsSynced = ticketsCount, announcementsSynced = announcementsCount,
                    repairOrdersSynced = repairOrdersCount, techniciansSynced = techniciansCount, managersSynced = managersCount,
                    chargeRulesSynced = chargeRulesCount, financialPeriodsSynced = financialPeriodsCount, technicianNotificationsSynced = techNotifsCount,
                    scheduledServicesSynced = scheduledServicesCount, serviceOffersSynced = serviceOffersCount,
                    syncDurationMs = System.currentTimeMillis() - startTime, errors = snapshotErrors, detailedErrors = parsedErrors,
                    message = if (allSucceeded) "همگام‌سازی کامل پایگاه محلی Room با Firestore با موفقیت انجام شد." else parsedErrors.first().userFriendlyTitle
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val formatted = handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_BUILDINGS/$buildingId")
            errors.add(formatted)
            val snapshotErrors = synchronized(errors) { errors.toList() }
            val parsedErrors = snapshotErrors.map { SyncErrorParser.parse(it) }
            FirestoreSyncSummary(
                success = false, buildingId = buildingId, syncDurationMs = System.currentTimeMillis() - startTime,
                errors = snapshotErrors, detailedErrors = parsedErrors, message = parsedErrors.lastOrNull()?.userFriendlyTitle ?: formatted
            )
        }
    }

    private suspend fun <T> withAclAndManage(
        buildingId: String,
        block: suspend (FirebaseFirestore, String, Boolean, BuildingAclScope) -> T,
        fallback: T
    ): T = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext fallback
        val uid = authProvider() ?: return@withContext fallback
        val acl = CloudBuildingDiscoveryHelper.resolveBuildingAcl(firestore, buildingId, uid)
        val canManage = uid == acl.ownerId || uid in acl.managerUids
        block(firestore, uid, canManage, acl)
    }

    override suspend fun syncResidents(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> FirestoreSubcollectionSyncHelper.syncResidents(f, residentDao, buildingId, u, m, mutableListOf(), a) }, Pair(0, 0))
    override suspend fun syncVisitorLogs(buildingId: String) = withAclAndManage(buildingId, { f, u, _, a -> FirestoreSubcollectionSyncHelper.syncVisitorLogs(f, visitorLogDao, buildingId, u, mutableListOf(), a) }, Pair(0, 0))
    override suspend fun syncUnits(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> FirestoreSubcollectionSyncHelper.syncUnits(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncPayments(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> FirestoreSubcollectionSyncHelper.syncPayments(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncExpenses(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> FirestoreSubcollectionSyncHelper.syncExpenses(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncTickets(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> FirestoreSubcollectionSyncHelper.syncTickets(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncAnnouncements(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> FirestoreSubcollectionSyncHelper.syncAnnouncements(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncRepairOrders(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> FirestoreSubcollectionSyncHelper.syncRepairOrders(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncTechnicians(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> FirestoreSubcollectionSyncHelper.syncTechnicians(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncManagers(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> StructureSubcollectionSyncHelper.syncManagers(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncChargeRules(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> StructureSubcollectionSyncHelper.syncChargeRules(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncFinancialPeriods(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> StructureSubcollectionSyncHelper.syncFinancialPeriods(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncTechnicianNotifications(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> StructureSubcollectionSyncHelper.syncTechnicianNotifications(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncScheduledServices(buildingId: String) = withAclAndManage(buildingId, { f, u, m, a -> StructureSubcollectionSyncHelper.syncScheduledServices(f, buildingDao, buildingId, u, m, mutableListOf(), a) }, 0)
    override suspend fun syncServiceOffers(buildingId: String) = withAclAndManage(buildingId, { f, u, m, _ -> ServiceOfferSyncHelper.syncServiceOffers(f, buildingDao, buildingId, u, m, mutableListOf()) }, 0)

    override suspend fun pushLiveTechnicianLocation(buildingId: String, technician: TechnicianEntity) = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext
        val uid = authProvider() ?: return@withContext
        ServiceOfferSyncHelper.pushLiveTechnicianLocation(firestore, buildingId, uid, technician)
    }

    override suspend fun pushServiceOffer(buildingId: String, offer: ServiceOfferEntity) = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext
        val uid = authProvider() ?: return@withContext
        ServiceOfferSyncHelper.pushServiceOffer(firestore, buildingId, uid, offer)
    }

    override suspend fun syncBuildingInfo(buildingId: String): Boolean = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext false
        val uid = authProvider() ?: return@withContext false
        syncBuildingInfoInternal(firestore, buildingId, uid, mutableListOf())
    }

    private suspend fun syncBuildingInfoInternal(firestore: FirebaseFirestore, buildingId: String, uid: String, errors: MutableList<String>): Boolean {
        val path = "$COLLECTION_BUILDINGS/$buildingId"
        return try {
            val buildingDoc = firestore.collection(COLLECTION_BUILDINGS).document(buildingId)
            val remoteSnap = buildingDoc.get().awaitTask()
            val primaryBuilding = buildingDao.getPrimaryBuilding()
            if (remoteSnap.exists()) {
                val existingOwner = remoteSnap.getString("ownerId").orEmpty()
                val existingManagers = (remoteSnap.get("managerUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                val existingMembers = (remoteSnap.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                val canManage = uid == existingOwner || uid in existingManagers
                if (primaryBuilding != null && canManage) {
                    buildingDoc.update(FirestoreSyncMappers.mapBuildingToUpdateMap(primaryBuilding, uid, existingManagers, existingMembers)).awaitTask()
                    publishActiveInviteIfPresent(firestore, primaryBuilding, uid)
                } else {
                    FirestoreSyncMappers.mapDocToBuilding(remoteSnap)?.let {
                        CloudBuildingDiscoveryHelper.hydrateLocalBuildingFromRemote(buildingDao, authPreferences, it)
                    }
                }
            } else if (primaryBuilding != null) {
                buildingDoc.set(FirestoreSyncMappers.mapBuildingToCreateMap(primaryBuilding, uid)).awaitTask()
                publishActiveInviteIfPresent(firestore, primaryBuilding, uid)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errors.add(handleFirestoreError(e, OperationType.WRITE, path))
            false
        }
    }

    private suspend fun publishActiveInviteIfPresent(firestore: FirebaseFirestore, b: BuildingEntity, uid: String) {
        val payload = b.activeQrPayload.orEmpty()
        val token = b.qrRelayToken
        if (payload.isNotBlank() && token.length >= 8 && b.qrExpiresAt > System.currentTimeMillis()) {
            runCatching { CloudJoinRequestHelper.publishBuildingInviteCode(firestore, b, payload, b.qrExpiresAt, token, uid) }
        }
    }

    override suspend fun discoverUserBuildingFromCloud(): DiscoveredBuildingResult? = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext null
        val uid = authProvider() ?: return@withContext null
        CloudBuildingDiscoveryHelper.discoverAndHydrateUserBuildings(firestore, buildingDao, authPreferences, uid)
    }

    override suspend fun lookupCloudInviteCode(code: String): CloudInviteResolutionResult = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext CloudInviteResolutionResult(false, errorMessage = "سرویس ابری آماده نیست.")
        CloudJoinRequestHelper.lookupInviteCodeFromCloud(firestore, code)
    }

    override suspend fun publishBuildingInviteToCloud(building: BuildingEntity, qrPayload: String, expiresAt: Long, relayToken: String) = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext
        val uid = authProvider() ?: return@withContext
        CloudJoinRequestHelper.publishBuildingInviteCode(firestore, building, qrPayload, expiresAt, relayToken, uid)
    }

    override suspend fun submitCloudJoinRequest(buildingId: String, inviteToken: String, residentName: String, residentPhone: String, unitNumber: Int, requestedRole: String): Result<Unit> =
        withContext(ioDispatcher) {
            val firestore = getFirestoreInstance() ?: return@withContext Result.failure(IllegalStateException("FIRESTORE_UNAVAILABLE"))
            val uid = authProvider() ?: return@withContext Result.failure(SecurityException("AUTH_REQUIRED"))
            CloudJoinRequestHelper.submitCloudJoinRequest(firestore, uid, buildingId, inviteToken, residentName, residentPhone, unitNumber, requestedRole)
        }

    override suspend fun syncPendingJoinRequests(buildingId: String): Int = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext 0
        val uid = authProvider() ?: return@withContext 0
        if (!FirestoreSubcollectionSyncHelper.checkCanManageBuilding(firestore, buildingId, uid)) return@withContext 0
        CloudJoinRequestHelper.syncJoinRequestsIntoLocalPendingUnits(firestore, buildingDao, authPreferences, buildingId)
    }

    override fun observeFirestoreJoinRequests(buildingId: String): Flow<List<CloudJoinRequestItem>> =
        FirestoreRealtimeObserversHelper.observeJoinRequests(::getFirestoreInstance, authProvider, buildingId, ioDispatcher)

    override suspend fun applyRemoteJoinRequests(buildingId: String, requests: List<CloudJoinRequestItem>): Int =
        withContext(ioDispatcher) {
            CloudJoinRequestHelper.applyJoinRequestsToLocalUnits(buildingDao, authPreferences, buildingId, requests)
        }

    override suspend fun approveMemberInCloud(buildingId: String, unitId: String, unitNumber: Int) = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext
        val uid = authProvider() ?: return@withContext
        CloudJoinRequestHelper.approveMemberAcrossBuilding(firestore, buildingDao, authPreferences, buildingId, unitId, unitNumber, uid)
    }

    override suspend fun rejectMemberInCloud(buildingId: String, unitId: String, unitNumber: Int) = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext
        val uid = authProvider() ?: return@withContext
        CloudJoinRequestHelper.rejectMemberAcrossBuilding(firestore, buildingDao, authPreferences, buildingId, unitId, unitNumber, uid)
    }

    override suspend fun checkJoinRequestApprovalInCloud(buildingId: String): CloudJoinRequestItem? = withContext(ioDispatcher) {
        val firestore = getFirestoreInstance() ?: return@withContext null
        val uid = authProvider() ?: return@withContext null
        CloudJoinRequestHelper.checkOwnJoinRequestStatus(firestore, buildingId, uid)
    }

    override fun observeFirestoreResidents(buildingId: String): Flow<List<ResidentInfoEntity>> =
        FirestoreRealtimeObserversHelper.observeSubcollection(::getFirestoreInstance, authProvider, buildingId, SUBCOLLECTION_RESIDENTS, ioDispatcher) { FirestoreSyncMappers.mapDocToResident(it) }

    override fun observeFirestoreVisitorLogs(buildingId: String): Flow<List<VisitorLogEntity>> =
        FirestoreRealtimeObserversHelper.observeSubcollection(::getFirestoreInstance, authProvider, buildingId, SUBCOLLECTION_VISITOR_LOGS, ioDispatcher) { FirestoreSyncMappers.mapDocToVisitorLog(it) }

    override fun observeFirestoreTechnicians(buildingId: String): Flow<List<TechnicianEntity>> =
        FirestoreRealtimeObserversHelper.observeSubcollection(::getFirestoreInstance, authProvider, buildingId, SUBCOLLECTION_TECHNICIANS, ioDispatcher) { RepairFirestoreSyncMappers.mapDocToTechnician(it) }

    override fun observeFirestoreLiveLocations(
        buildingId: String,
        technicianIds: List<String>
    ): Flow<List<com.example.data.model.TechnicianLiveLocationEntity>> =
        FirestoreRealtimeObserversHelper.observeLiveTechnicianLocations(
            ::getFirestoreInstance,
            authProvider,
            buildingId,
            technicianIds,
            ioDispatcher
        )

    override fun observeFirestoreServiceOffers(buildingId: String): Flow<List<ServiceOfferEntity>> =
        FirestoreRealtimeObserversHelper.observeSubcollection(::getFirestoreInstance, authProvider, buildingId, SUBCOLLECTION_SERVICE_OFFERS, ioDispatcher) { ServiceOfferSyncHelper.mapDocToServiceOffer(it) }

    override suspend fun runNetworkDiagnostics(
        context: Context,
        buildingId: String,
        relay: StoreAndForwardRelay,
        existingErrors: List<String>
    ): NetworkDiagnosticReport = withContext(ioDispatcher) {
        NetworkDiagnosticsEngine.runFullDiagnostics(
            context = context,
            buildingId = buildingId,
            firestore = getFirestoreInstance(),
            buildingDao = buildingDao,
            visitorLogDao = visitorLogDao,
            relay = relay,
            authPreferences = authPreferences,
            uidOverride = authProvider(),
            existingErrors = existingErrors
        )
    }
}
