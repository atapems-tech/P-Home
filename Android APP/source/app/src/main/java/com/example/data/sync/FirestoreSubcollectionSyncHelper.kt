package com.example.data.sync

import com.example.data.dao.BuildingDao
import com.example.data.dao.ResidentDao
import com.example.data.dao.VisitorLogDao
import com.example.data.model.AnnouncementEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * دستیار همگام‌سازی زیرکالکشن‌های Firestore با رعایت قوانین مالکیت/مدیریت، دسته‌بندی ۴۰۰تایی Batch و حل تعارض مبتنی بر زمان
 */
internal object FirestoreSubcollectionSyncHelper {

    private const val MAX_BATCH_WRITES = 400

    suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { if (cont.isActive) cont.resume(it) }
        addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
        addOnCanceledListener { if (cont.isActive) cont.cancel() }
    }

    suspend fun commitBatchedWrites(
        firestore: FirebaseFirestore,
        writeOps: List<(WriteBatch) -> Unit>
    ) {
        if (writeOps.isEmpty()) return
        writeOps.chunked(MAX_BATCH_WRITES).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { op -> op(batch) }
            batch.commit().awaitTask()
        }
    }

    suspend fun checkCanManageBuilding(
        firestore: FirebaseFirestore,
        buildingId: String,
        uid: String
    ): Boolean {
        return try {
            val snap = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .get()
                .awaitTask()
            if (!snap.exists()) return true
            val ownerId = snap.getString("ownerId").orEmpty()
            val managers = (snap.get("managerUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
            uid == ownerId || uid in managers
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
    }

    private inline fun <T> syncStep(
        path: String,
        errors: MutableList<String>,
        fallback: T,
        block: () -> T
    ): T {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val formatted = handleFirestoreError(e, OperationType.WRITE, path)
            errors.add(formatted)
            fallback
        } catch (t: Throwable) {
            errors.add("خطا در $path: ${t.localizedMessage ?: "نامشخص"}")
            fallback
        }
    }

    suspend fun syncResidents(
        firestore: FirebaseFirestore,
        residentDao: ResidentDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Pair<Int, Int> {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_RESIDENTS}"
        return syncStep(path, errors, Pair(0, 0)) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_RESIDENTS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteResidents = remoteDocs.mapNotNull { FirestoreSyncMappers.mapDocToResident(it) }
            val remoteById = remoteResidents.associateBy { it.id }

            val localResidents = residentDao.getAllCachedResidents()
            val localById = localResidents.associateBy { it.id }

            var uploadedCount = 0
            if (canManageBuilding && localResidents.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<ResidentInfoEntity>()
                localResidents.forEach { res ->
                    val remote = remoteById[res.id]
                    val docRef = col.document(res.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, FirestoreSyncMappers.mapResidentToCreateMap(res, buildingId, uid, acl)) }
                        syncedLocal.add(res.copy(syncStatus = "SYNCED", isOfflineAvailable = true))
                    } else if (res.syncStatus != "SYNCED" || res.updatedAt > remote.updatedAt) {
                        writeOps.add { it.update(docRef, FirestoreSyncMappers.mapResidentToUpdateMap(res)) }
                        syncedLocal.add(res.copy(syncStatus = "SYNCED", isOfflineAvailable = true))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    residentDao.insertResidentsInfo(syncedLocal)
                    uploadedCount = syncedLocal.size
                }
            }

            val remoteToApply = remoteResidents.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                val now = System.currentTimeMillis()
                residentDao.insertResidentsInfo(
                    remoteToApply.map {
                        it.copy(lastCachedTimestamp = now, isOfflineAvailable = true, syncStatus = "SYNCED")
                    }
                )
            }
            Pair(uploadedCount, remoteToApply.size)
        }
    }

    suspend fun syncVisitorLogs(
        firestore: FirebaseFirestore,
        visitorLogDao: VisitorLogDao,
        buildingId: String,
        uid: String,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Pair<Int, Int> {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_VISITOR_LOGS}"
        return syncStep(path, errors, Pair(0, 0)) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_VISITOR_LOGS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteIds = remoteDocs.map { it.id }.toSet()

            val unsyncedLogs = visitorLogDao.getUnsyncedVisitorLogs()
            var uploadedCount = 0
            if (unsyncedLogs.isNotEmpty()) {
                val writeOps: List<(WriteBatch) -> Unit> = unsyncedLogs.map { log ->
                    val synced = log.copy(isSyncedWithServer = true, syncStatus = "SYNCED")
                    val docRef = col.document(log.id)
                    if (log.id in remoteIds) {
                        { batch: WriteBatch -> batch.update(docRef, FirestoreSyncMappers.mapVisitorLogToUpdateMap(synced)) }
                    } else {
                        { batch: WriteBatch -> batch.set(docRef, FirestoreSyncMappers.mapVisitorLogToCreateMap(synced, buildingId, uid, acl)) }
                    }
                }
                commitBatchedWrites(firestore, writeOps)
                visitorLogDao.markVisitorLogsAsSynced(unsyncedLogs.map { it.id })
                uploadedCount = unsyncedLogs.size
            }

            val remoteLogs = remoteDocs.mapNotNull { FirestoreSyncMappers.mapDocToVisitorLog(it) }
            var downloadedCount = 0
            if (remoteLogs.isNotEmpty()) {
                val localById = visitorLogDao.getAllVisitorLogs().associateBy { it.id }
                val logsToUpsert = remoteLogs.filter { remote ->
                    val local = localById[remote.id]
                    when {
                        local == null -> true
                        !local.isSyncedWithServer -> false
                        remote.updatedAt > local.updatedAt -> true
                        (remote.exitTimestamp ?: 0L) > (local.exitTimestamp ?: 0L) -> true
                        remote.status == "EXITED" && local.status != "EXITED" -> true
                        else -> false
                    }
                }
                if (logsToUpsert.isNotEmpty()) {
                    visitorLogDao.insertVisitorLogs(
                        logsToUpsert.map { it.copy(isSyncedWithServer = true, syncStatus = "SYNCED") }
                    )
                    downloadedCount = logsToUpsert.size
                }
            }
            Pair(uploadedCount, downloadedCount)
        }
    }

    suspend fun syncUnits(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_UNITS}"
        return syncStep(path, errors, 0) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_UNITS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteUnits = remoteDocs.mapNotNull { FirestoreSyncMappers.mapDocToUnit(it) }
            val remoteById = remoteUnits.associateBy { it.id }

            val localUnits = buildingDao.getAllUnits()
            val localById = localUnits.associateBy { it.id }

            if (canManageBuilding && localUnits.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<UnitEntity>()
                localUnits.forEach { unit ->
                    val remote = remoteById[unit.id]
                    val docRef = col.document(unit.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, FirestoreSyncMappers.mapUnitToCreateMap(unit, buildingId, uid, acl)) }
                        syncedLocal.add(unit.copy(syncStatus = "SYNCED"))
                    } else if (unit.syncStatus != "SYNCED" || unit.updatedAt > remote.updatedAt) {
                        writeOps.add { it.update(docRef, FirestoreSyncMappers.mapUnitToUpdateMap(unit)) }
                        syncedLocal.add(unit.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertUnits(syncedLocal)
                }
            }

            val remoteToApply = remoteUnits.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertUnits(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteUnits.size, localUnits.size)
        }
    }

    suspend fun syncPayments(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_PAYMENTS}"
        return syncStep(path, errors, 0) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_PAYMENTS)
            val remoteDocs = if (canManageBuilding) {
                col.whereArrayContains("managerUids", uid).get().awaitTask().documents
            } else {
                col.whereEqualTo("userId", uid).get().awaitTask().documents
            }
            val remotePayments = remoteDocs.mapNotNull { FirestoreSyncMappers.mapDocToPayment(it) }
            val remoteById = remotePayments.associateBy { it.id }

            val localPayments = buildingDao.getAllPayments()
            val localById = localPayments.associateBy { it.id }

            if (localPayments.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<PaymentReceiptEntity>()
                localPayments.forEach { payment ->
                    val remote = remoteById[payment.id]
                    val docRef = col.document(payment.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, FirestoreSyncMappers.mapPaymentToCreateMap(payment, buildingId, uid, acl)) }
                        syncedLocal.add(payment.copy(syncStatus = "SYNCED"))
                    } else if (canManageBuilding && (payment.syncStatus != "SYNCED" || payment.updatedAt > remote.updatedAt)) {
                        writeOps.add { it.update(docRef, FirestoreSyncMappers.mapPaymentToUpdateMap(payment)) }
                        syncedLocal.add(payment.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertPayments(syncedLocal)
                }
            }

            val remoteToApply = remotePayments.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertPayments(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remotePayments.size, localPayments.size)
        }
    }

    suspend fun syncExpenses(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_EXPENSES}"
        return syncStep(path, errors, 0) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_EXPENSES)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteExpenses = remoteDocs.mapNotNull { FirestoreSyncMappers.mapDocToExpense(it) }
            val remoteById = remoteExpenses.associateBy { it.id }

            val localExpenses = buildingDao.getAllExpenses()
            val localById = localExpenses.associateBy { it.id }

            if (canManageBuilding && localExpenses.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<ExpenseEntity>()
                localExpenses.forEach { exp ->
                    val remote = remoteById[exp.id]
                    val docRef = col.document(exp.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, FirestoreSyncMappers.mapExpenseToCreateMap(exp, buildingId, uid, acl)) }
                        syncedLocal.add(exp.copy(syncStatus = "SYNCED"))
                    } else if (exp.syncStatus != "SYNCED" || exp.updatedAt > remote.updatedAt) {
                        writeOps.add { it.update(docRef, FirestoreSyncMappers.mapExpenseToUpdateMap(exp)) }
                        syncedLocal.add(exp.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertExpenses(syncedLocal)
                }
            }

            val remoteToApply = remoteExpenses.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertExpenses(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteExpenses.size, localExpenses.size)
        }
    }

    suspend fun syncTickets(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_TICKETS}"
        return syncStep(path, errors, 0) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_TICKETS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteTickets = remoteDocs.mapNotNull { FirestoreSyncMappers.mapDocToTicket(it) }
            val remoteById = remoteTickets.associateBy { it.id }

            val localTickets = buildingDao.getAllTickets()
            val localById = localTickets.associateBy { it.id }

            if (localTickets.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<MaintenanceTicketEntity>()
                localTickets.forEach { ticket ->
                    val remote = remoteById[ticket.id]
                    val docRef = col.document(ticket.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, FirestoreSyncMappers.mapTicketToCreateMap(ticket, buildingId, uid, acl)) }
                        syncedLocal.add(ticket.copy(syncStatus = "SYNCED"))
                    } else if (canManageBuilding && (ticket.syncStatus != "SYNCED" || ticket.updatedAt > remote.updatedAt)) {
                        writeOps.add { it.update(docRef, FirestoreSyncMappers.mapTicketToUpdateMap(ticket)) }
                        syncedLocal.add(ticket.copy(syncStatus = "SYNCED"))
                    } else if (!canManageBuilding && ticket.supporterCount == remote.supporterCount + 1 && ticket.supporterUnitsCsv.startsWith(remote.supporterUnitsCsv)) {
                        writeOps.add { it.update(docRef, FinanceAndTicketsSyncMappers.mapTicketToEndorseMap(ticket)) }
                        syncedLocal.add(ticket.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertTickets(syncedLocal)
                }
            }

            val remoteToApply = remoteTickets.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertTickets(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteTickets.size, localTickets.size)
        }
    }

    suspend fun syncAnnouncements(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_ANNOUNCEMENTS}"
        return syncStep(path, errors, 0) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_ANNOUNCEMENTS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteAnnouncements = remoteDocs.mapNotNull { FirestoreSyncMappers.mapDocToAnnouncement(it) }
            val remoteById = remoteAnnouncements.associateBy { it.id }

            val localAnnouncements = buildingDao.getAllAnnouncements()
            val localById = localAnnouncements.associateBy { it.id }

            if (canManageBuilding && localAnnouncements.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<AnnouncementEntity>()
                localAnnouncements.forEach { ann ->
                    val remote = remoteById[ann.id]
                    val docRef = col.document(ann.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, FirestoreSyncMappers.mapAnnouncementToCreateMap(ann, buildingId, uid, acl)) }
                        syncedLocal.add(ann.copy(syncStatus = "SYNCED"))
                    } else if (ann.syncStatus != "SYNCED" || ann.updatedAt > remote.updatedAt) {
                        writeOps.add { it.update(docRef, FirestoreSyncMappers.mapAnnouncementToUpdateMap(ann)) }
                        syncedLocal.add(ann.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertAnnouncements(syncedLocal)
                }
            }

            val remoteToApply = remoteAnnouncements.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertAnnouncements(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteAnnouncements.size, localAnnouncements.size)
        }
    }

    suspend fun syncRepairOrders(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_REPAIR_ORDERS}"
        return syncStep(path, errors, 0) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_REPAIR_ORDERS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteOrders = remoteDocs.mapNotNull { FirestoreSyncMappers.mapDocToRepairOrder(it) }
            val remoteById = remoteOrders.associateBy { it.id }

            val localOrders = buildingDao.getAllRepairOrders()
            val localById = localOrders.associateBy { it.id }

            if (localOrders.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<RepairOrderEntity>()
                localOrders.forEach { order ->
                    val remote = remoteById[order.id]
                    val docRef = col.document(order.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, FirestoreSyncMappers.mapRepairOrderToCreateMap(order, buildingId, uid, acl)) }
                        syncedLocal.add(order.copy(syncStatus = "SYNCED"))
                    } else if (canManageBuilding && (order.syncStatus != "SYNCED" || order.updatedTimestamp > remote.updatedTimestamp)) {
                        writeOps.add { it.update(docRef, FirestoreSyncMappers.mapRepairOrderToUpdateMap(order)) }
                        syncedLocal.add(order.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertRepairOrders(syncedLocal)
                }
            }

            val remoteToApply = remoteOrders.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedTimestamp > local.updatedTimestamp)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertRepairOrders(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteOrders.size, localOrders.size)
        }
    }

    suspend fun syncTechnicians(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_TECHNICIANS}"
        return syncStep(path, errors, 0) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_TECHNICIANS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteTechs = remoteDocs.mapNotNull { FirestoreSyncMappers.mapDocToTechnician(it) }
            val remoteById = remoteTechs.associateBy { it.id }

            val localTechs = buildingDao.getAllTechnicians()
            val localById = localTechs.associateBy { it.id }

            if (localTechs.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<TechnicianEntity>()
                localTechs.forEach { tech ->
                    val remote = remoteById[tech.id]
                    val docRef = col.document(tech.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, FirestoreSyncMappers.mapTechnicianToCreateMap(tech, buildingId, uid, acl)) }
                        syncedLocal.add(tech.copy(syncStatus = "SYNCED"))
                    } else if (tech.syncStatus != "SYNCED" || tech.updatedTimestamp > remote.updatedTimestamp) {
                        if (canManageBuilding) {
                            writeOps.add { it.update(docRef, FirestoreSyncMappers.mapTechnicianToUpdateMap(tech)) }
                            syncedLocal.add(tech.copy(syncStatus = "SYNCED"))
                        } else if (tech.userId == uid || remote.userId == uid) {
                            writeOps.add { it.update(docRef, FirestoreSyncMappers.mapTechnicianToSelfUpdateMap(tech)) }
                            syncedLocal.add(tech.copy(syncStatus = "SYNCED"))
                        }
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertTechnicians(syncedLocal)
                }
            }

            val remoteToApply = remoteTechs.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedTimestamp > local.updatedTimestamp)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertTechnicians(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteTechs.size, localTechs.size)
        }
    }
}
