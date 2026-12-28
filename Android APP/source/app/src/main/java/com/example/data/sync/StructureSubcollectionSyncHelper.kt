package com.example.data.sync

import com.example.data.dao.BuildingDao
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.ManagerEntity
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.sync.FirestoreSubcollectionSyncHelper.awaitTask
import com.example.data.sync.FirestoreSubcollectionSyncHelper.commitBatchedWrites
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.CancellationException

/**
 * دستیار همگام‌سازی زیرکالکشن‌های ساختاری و اعلان‌های تعمیرکاران در Firestore
 * با دسته‌بندی ۴۰۰تایی Batch و حل تعارض مبتنی بر برچسب زمانی updatedAt
 */
internal object StructureSubcollectionSyncHelper {

    private inline fun syncStep(
        path: String,
        errors: MutableList<String>,
        block: () -> Int
    ): Int {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errors.add(handleFirestoreError(e, OperationType.WRITE, path))
            0
        } catch (t: Throwable) {
            errors.add("خطا در $path: ${t.localizedMessage ?: "نامشخص"}")
            0
        }
    }

    suspend fun syncManagers(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_MANAGERS}"
        return syncStep(path, errors) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_MANAGERS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteById = remoteDocs.mapNotNull { doc ->
                StructureSyncMappers.mapDocToManager(doc)?.let { doc.id to it }
            }.toMap()

            val localManagers = buildingDao.getAllManagers().filter { it.buildingId == buildingId || it.buildingId.isBlank() }
            val localById = localManagers.associateBy { it.id }

            if (canManageBuilding && localManagers.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<ManagerEntity>()
                localManagers.forEach { mgr ->
                    val normalized = if (mgr.buildingId.isBlank()) mgr.copy(buildingId = buildingId) else mgr
                    val remote = remoteById[normalized.id]
                    val docRef = col.document(normalized.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, StructureSyncMappers.mapManagerToCreateMap(normalized, buildingId, uid, acl)) }
                        syncedLocal.add(normalized.copy(syncStatus = "SYNCED"))
                    } else if (normalized.syncStatus != "SYNCED" || normalized.updatedAt > remote.updatedAt) {
                        writeOps.add { it.update(docRef, StructureSyncMappers.mapManagerToUpdateMap(normalized)) }
                        syncedLocal.add(normalized.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertManagers(syncedLocal)
                }
            }

            val remoteToApply = remoteById.values.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertManagers(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteById.size, localManagers.size)
        }
    }

    suspend fun syncChargeRules(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_CHARGE_RULES}"
        return syncStep(path, errors) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_CHARGE_RULES)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteById = remoteDocs.mapNotNull { doc ->
                StructureSyncMappers.mapDocToChargeRule(doc)?.let { doc.id to it }
            }.toMap()

            val localRules = buildingDao.getAllChargeRules().filter { it.buildingId == buildingId || it.buildingId.isBlank() }
            val localById = localRules.associateBy { it.id }

            if (canManageBuilding && localRules.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<ChargeRuleEntity>()
                localRules.forEach { rule ->
                    val normalized = if (rule.buildingId.isBlank()) rule.copy(buildingId = buildingId) else rule
                    val remote = remoteById[normalized.id]
                    val docRef = col.document(normalized.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, StructureSyncMappers.mapChargeRuleToCreateMap(normalized, buildingId, uid, acl)) }
                        syncedLocal.add(normalized.copy(syncStatus = "SYNCED"))
                    } else if (normalized.syncStatus != "SYNCED" || normalized.updatedAt > remote.updatedAt) {
                        writeOps.add { it.update(docRef, StructureSyncMappers.mapChargeRuleToUpdateMap(normalized)) }
                        syncedLocal.add(normalized.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertChargeRules(syncedLocal)
                }
            }

            val remoteToApply = remoteById.values.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertChargeRules(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteById.size, localRules.size)
        }
    }

    suspend fun syncFinancialPeriods(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_FINANCIAL_PERIODS}"
        return syncStep(path, errors) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_FINANCIAL_PERIODS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteById = remoteDocs.mapNotNull { doc ->
                StructureSyncMappers.mapDocToFinancialPeriod(doc)?.let { doc.id to it }
            }.toMap()

            val localPeriods = buildingDao.getAllFinancialPeriods().filter { it.buildingId == buildingId || it.buildingId.isBlank() }
            val localById = localPeriods.associateBy { it.id }

            if (canManageBuilding && localPeriods.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<FinancialPeriodEntity>()
                localPeriods.forEach { period ->
                    val normalized = if (period.buildingId.isBlank()) period.copy(buildingId = buildingId) else period
                    val remote = remoteById[normalized.id]
                    val docRef = col.document(normalized.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, StructureSyncMappers.mapFinancialPeriodToCreateMap(normalized, buildingId, uid, acl)) }
                        syncedLocal.add(normalized.copy(syncStatus = "SYNCED"))
                    } else if (normalized.syncStatus != "SYNCED" || normalized.updatedAt > remote.updatedAt) {
                        writeOps.add { it.update(docRef, StructureSyncMappers.mapFinancialPeriodToUpdateMap(normalized)) }
                        syncedLocal.add(normalized.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertFinancialPeriods(syncedLocal)
                }
            }

            val remoteToApply = remoteById.values.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertFinancialPeriods(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteById.size, localPeriods.size)
        }
    }

    suspend fun syncTechnicianNotifications(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_TECH_NOTIFICATIONS}"
        return syncStep(path, errors) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_TECH_NOTIFICATIONS)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteById = remoteDocs.mapNotNull { doc ->
                StructureSyncMappers.mapDocToTechnicianNotification(doc)?.let { doc.id to it }
            }.toMap()

            val localNotifs = buildingDao.getAllTechnicianNotifications().filter { it.buildingId == buildingId || it.buildingId.isBlank() }
            val localById = localNotifs.associateBy { it.id }

            if (localNotifs.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<TechnicianNotificationEntity>()
                localNotifs.forEach { notif ->
                    val normalized = if (notif.buildingId.isBlank()) notif.copy(buildingId = buildingId) else notif
                    val remote = remoteById[normalized.id]
                    val docRef = col.document(normalized.id)
                    if (remote == null && canManageBuilding) {
                        writeOps.add { it.set(docRef, StructureSyncMappers.mapNotificationToCreateMap(normalized, buildingId, uid, acl)) }
                        syncedLocal.add(normalized.copy(syncStatus = "SYNCED"))
                    } else if (remote != null && (normalized.syncStatus != "SYNCED" || normalized.updatedAt > remote.updatedAt)) {
                        writeOps.add { it.update(docRef, StructureSyncMappers.mapNotificationToUpdateMap(normalized)) }
                        syncedLocal.add(normalized.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertTechnicianNotifications(syncedLocal)
                }
            }

            val remoteToApply = remoteById.values.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertTechnicianNotifications(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteById.size, localNotifs.size)
        }
    }

    suspend fun syncScheduledServices(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        buildingId: String,
        uid: String,
        canManageBuilding: Boolean,
        errors: MutableList<String>,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Int {
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/${DefaultRoomFirestoreSyncService.SUBCOLLECTION_SCHEDULED_SERVICES}"
        return syncStep(path, errors) {
            val col = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_SCHEDULED_SERVICES)
            val remoteDocs = col.whereArrayContains("memberUids", uid).get().awaitTask().documents
            val remoteById = remoteDocs.mapNotNull { doc ->
                StructureSyncMappers.mapDocToScheduledService(doc)?.let { doc.id to it }
            }.toMap()

            val localServices = buildingDao.getAllScheduledServices().filter { it.buildingId == buildingId || it.buildingId.isBlank() }
            val localById = localServices.associateBy { it.id }

            if (canManageBuilding && localServices.isNotEmpty()) {
                val writeOps = mutableListOf<(WriteBatch) -> Unit>()
                val syncedLocal = mutableListOf<ScheduledServiceEntity>()
                localServices.forEach { service ->
                    val normalized = if (service.buildingId.isBlank()) service.copy(buildingId = buildingId) else service
                    val remote = remoteById[normalized.id]
                    val docRef = col.document(normalized.id)
                    if (remote == null) {
                        writeOps.add { it.set(docRef, StructureSyncMappers.mapScheduledServiceToCreateMap(normalized, buildingId, uid, acl)) }
                        syncedLocal.add(normalized.copy(syncStatus = "SYNCED"))
                    } else if (normalized.syncStatus != "SYNCED" || normalized.updatedAt > remote.updatedAt) {
                        writeOps.add { it.update(docRef, StructureSyncMappers.mapScheduledServiceToUpdateMap(normalized)) }
                        syncedLocal.add(normalized.copy(syncStatus = "SYNCED"))
                    }
                }
                if (writeOps.isNotEmpty()) {
                    commitBatchedWrites(firestore, writeOps)
                    buildingDao.insertScheduledServices(syncedLocal)
                }
            }

            val remoteToApply = remoteById.values.filter { remote ->
                val local = localById[remote.id]
                local == null || (local.syncStatus == "SYNCED" && remote.updatedAt > local.updatedAt)
            }
            if (remoteToApply.isNotEmpty()) {
                buildingDao.insertScheduledServices(remoteToApply.map { it.copy(syncStatus = "SYNCED") })
            }
            maxOf(remoteById.size, localServices.size)
        }
    }
}
