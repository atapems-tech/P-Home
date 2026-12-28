package com.example.data.sync

import com.example.data.dao.BuildingDao
import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.security.AuthPreferences
import com.example.data.sync.FirestoreSubcollectionSyncHelper.awaitTask
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException

data class BuildingAclScope(
    val ownerId: String,
    val managerUids: List<String>,
    val memberUids: List<String>
) {
    companion object {
        fun single(uid: String): BuildingAclScope = BuildingAclScope(
            ownerId = uid,
            managerUids = listOf(uid),
            memberUids = listOf(uid)
        )
    }
}

data class CloudInviteResolutionResult(
    val found: Boolean,
    val invitation: QrInvitationData? = null,
    val errorMessage: String? = null
)

data class DiscoveredBuildingResult(
    val building: BuildingEntity,
    val canManage: Boolean,
    val approvedUnitId: String = ""
)

data class CloudJoinRequestItem(
    val userId: String,
    val buildingId: String,
    val inviteToken: String,
    val residentName: String,
    val residentPhone: String,
    val unitNumber: Int,
    val requestedRole: String,
    val status: String,
    val unitId: String,
    val updatedAtMs: Long = 0L
)

/**
 * دستیار کشف ساختمان ابری، بازسازی داده‌های پایه در Room برای ورود هم‌حساب بین دو گوشی
 * و استخراج فهرست دسترسی‌های ساختمان (ACL) برای رعایت قوانین Zero-Trust.
 */
object CloudBuildingDiscoveryHelper {

    suspend fun resolveBuildingAcl(
        firestore: FirebaseFirestore,
        buildingId: String,
        uid: String
    ): BuildingAclScope {
        if (buildingId.isBlank() || uid.isBlank()) return BuildingAclScope.single(uid)
        return try {
            val snap = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .get()
                .awaitTask()
            if (!snap.exists()) return BuildingAclScope.single(uid)
            val ownerId = snap.getString("ownerId")?.takeIf { it.isNotBlank() } ?: uid
            val managers = ((snap.get("managerUids") as? List<*>)?.filterIsInstance<String>().orEmpty() + ownerId)
                .filter { it.isNotBlank() }
                .distinct()
            val members = ((snap.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty() + managers + uid)
                .filter { it.isNotBlank() }
                .distinct()
            BuildingAclScope(ownerId = ownerId, managerUids = managers, memberUids = members)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            BuildingAclScope.single(uid)
        }
    }

    suspend fun hydrateLocalBuildingFromRemote(
        buildingDao: BuildingDao,
        authPreferences: AuthPreferences?,
        remoteBuilding: BuildingEntity
    ) {
        if (remoteBuilding.id.isBlank()) return
        buildingDao.insertOrUpdateBuilding(remoteBuilding)
        val existingConfig = buildingDao.getBuildingConfig()
        val updatedConfig = (existingConfig ?: BuildingConfigEntity(id = "primary_building")).copy(
            domainBuildingId = remoteBuilding.id,
            buildingName = remoteBuilding.name.ifBlank { existingConfig?.buildingName ?: "ساختمان مسکونی" },
            address = remoteBuilding.address,
            totalFloors = remoteBuilding.totalFloors.coerceAtLeast(1),
            totalUnits = remoteBuilding.totalUnits.coerceAtLeast(1),
            totalAreaSqm = remoteBuilding.totalAreaSqm,
            managerName = remoteBuilding.managerName,
            managerPhone = remoteBuilding.managerPhone,
            rules = remoteBuilding.rules,
            chargeCalculationType = remoteBuilding.chargeCalculationType.ifBlank { "BY_AREA" },
            baseCharge = remoteBuilding.baseCharge,
            ratePerSqm = remoteBuilding.ratePerSqm,
            ratePerPerson = remoteBuilding.ratePerPerson,
            relaySyncToken = remoteBuilding.relaySyncToken,
            activeQrPayload = remoteBuilding.activeQrPayload ?: existingConfig?.activeQrPayload,
            qrGeneratedAt = if (remoteBuilding.qrGeneratedAt > 0L) remoteBuilding.qrGeneratedAt else (existingConfig?.qrGeneratedAt ?: 0L),
            qrExpiresAt = if (remoteBuilding.qrExpiresAt > 0L) remoteBuilding.qrExpiresAt else (existingConfig?.qrExpiresAt ?: 0L),
            qrRelayToken = remoteBuilding.qrRelayToken.ifBlank { existingConfig?.qrRelayToken ?: "" },
            lastSyncTimestamp = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        buildingDao.insertOrUpdateBuildingConfig(updatedConfig)

        if (buildingDao.getChargeRuleForBuilding(remoteBuilding.id) == null) {
            buildingDao.insertOrUpdateChargeRule(
                ChargeRuleEntity(
                    id = "rule_${remoteBuilding.id}",
                    buildingId = remoteBuilding.id,
                    calculationFormula = remoteBuilding.chargeCalculationType.ifBlank { "BY_AREA" },
                    baseAmount = remoteBuilding.baseCharge,
                    ratePerSqm = remoteBuilding.ratePerSqm,
                    ratePerPerson = remoteBuilding.ratePerPerson,
                    billingCycle = "ماهانه",
                    updatedAt = System.currentTimeMillis(),
                    syncStatus = "SYNCED"
                )
            )
        }
        authPreferences?.setBuildingSetupCompleted(true)
    }

    suspend fun discoverAndHydrateUserBuildings(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        authPreferences: AuthPreferences?,
        uid: String
    ): DiscoveredBuildingResult? {
        if (uid.isBlank()) return null
        val localBuildingId = buildingDao.getPrimaryBuilding()?.id.orEmpty()
        val buildingDocs = runCatching {
            firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .whereArrayContains("memberUids", uid)
                .get()
                .awaitTask()
                .documents
        }.getOrDefault(emptyList())

        val selectedDoc: DocumentSnapshot? = if (buildingDocs.isNotEmpty()) {
            buildingDocs.firstOrNull { it.id == localBuildingId } ?: buildingDocs.first()
        } else {
            discoverBuildingDocViaProfile(firestore, uid)
        }

        val doc = selectedDoc ?: return null
        val entity = FirestoreSyncMappers.mapDocToBuilding(doc) ?: return null
        val ownerId = doc.getString("ownerId").orEmpty()
        val managers = (doc.get("managerUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
        val canManage = uid == ownerId || uid in managers

        hydrateLocalBuildingFromRemote(buildingDao, authPreferences, entity)

        var approvedUnitId = ""
        if (!canManage) {
            val req = CloudJoinRequestHelper.checkOwnJoinRequestStatus(firestore, entity.id, uid)
            if (req != null && req.status.equals("APPROVED", ignoreCase = true) && req.unitId.isNotBlank()) {
                approvedUnitId = req.unitId
            }
        }
        return DiscoveredBuildingResult(entity, canManage, approvedUnitId)
    }

    private suspend fun discoverBuildingDocViaProfile(
        firestore: FirebaseFirestore,
        uid: String
    ): DocumentSnapshot? {
        val residentSnap = runCatching {
            firestore.collection("residents").document(uid).get().awaitTask()
        }.getOrNull()
        val resBuildingId = residentSnap?.getString("buildingId").orEmpty()
        if (resBuildingId.isNotBlank()) {
            val bDoc = runCatching {
                firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                    .document(resBuildingId).get().awaitTask()
            }.getOrNull()
            if (bDoc != null && bDoc.exists()) return bDoc
        }
        val managerSnap = runCatching {
            firestore.collection("managers").document(uid).get().awaitTask()
        }.getOrNull()
        val mgrBuildingId = managerSnap?.getString("buildingId").orEmpty()
        if (mgrBuildingId.isNotBlank()) {
            val bDoc = runCatching {
                firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                    .document(mgrBuildingId).get().awaitTask()
            }.getOrNull()
            if (bDoc != null && bDoc.exists()) return bDoc
        }
        return null
    }
}
