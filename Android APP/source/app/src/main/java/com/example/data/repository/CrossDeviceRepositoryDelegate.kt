package com.example.data.repository

import com.example.data.dao.BuildingDao
import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.FirestoreBuilding
import com.example.data.model.UnitEntity
import com.example.data.security.FirebaseAuthManager
import com.example.data.sync.CloudInviteResolutionResult
import com.example.data.sync.CloudJoinRequestItem
import com.example.data.sync.DiscoveredBuildingResult
import com.example.data.sync.RoomFirestoreSyncService

/**
 * دستیار عملیات بین‌دستگاهی مخزن ساختمان: ذخیره محلی ساختمان/واحد پیوسته بدون بازنویسی ابری مدیر،
 * کشف ابری، استعلام کد دعوت و هماهنگی درخواست‌های عضویت.
 */
class CrossDeviceRepositoryDelegate(
    private val dao: BuildingDao,
    private val firestoreSyncService: RoomFirestoreSyncService,
    private val firestoreBuildingRepo: FirestoreBuildingRepository,
    private val firebaseAuthManager: FirebaseAuthManager
) {
    suspend fun saveJoinedBuildingLocalOnly(config: BuildingConfigEntity) {
        val existingBld = dao.getPrimaryBuilding()
        val resolvedBuilding = config.toBuildingEntity().copy(
            latitude = existingBld?.latitude ?: 35.7575,
            longitude = existingBld?.longitude ?: 51.4380
        )
        dao.insertOrUpdateBuildingConfig(config)
        dao.insertOrUpdateBuilding(resolvedBuilding)
        dao.insertOrUpdateChargeRule(config.toChargeRuleEntity())
    }

    suspend fun upsertJoinedUnitLocalOnly(unit: UnitEntity) {
        val existing = dao.getUnitById(unit.id)
        if (existing != null) dao.updateUnit(unit) else dao.insertUnit(unit)
    }

    suspend fun publishQrToCloudIfSignedIn(
        updated: BuildingEntity,
        payload: String,
        expiresAt: Long,
        relayToken: String
    ) {
        if (firebaseAuthManager.currentUser == null) return
        runCatching {
            firestoreBuildingRepo.saveBuilding(FirestoreBuilding.fromBuildingEntity(updated))
        }
        runCatching {
            firestoreSyncService.publishBuildingInviteToCloud(updated, payload, expiresAt, relayToken)
        }
    }

    suspend fun discoverUserBuildingFromCloud(): DiscoveredBuildingResult? =
        firestoreSyncService.discoverUserBuildingFromCloud()

    suspend fun lookupCloudInviteCode(code: String): CloudInviteResolutionResult =
        firestoreSyncService.lookupCloudInviteCode(code)

    suspend fun submitCloudJoinRequest(
        buildingId: String,
        inviteToken: String,
        residentName: String,
        residentPhone: String,
        unitNumber: Int,
        requestedRole: String = "RESIDENT"
    ): Result<Unit> = firestoreSyncService.submitCloudJoinRequest(
        buildingId = buildingId,
        inviteToken = inviteToken,
        residentName = residentName,
        residentPhone = residentPhone,
        unitNumber = unitNumber,
        requestedRole = requestedRole
    )

    suspend fun syncPendingJoinRequests(buildingId: String): Int =
        firestoreSyncService.syncPendingJoinRequests(buildingId)

    fun observeFirestoreJoinRequests(buildingId: String): kotlinx.coroutines.flow.Flow<List<CloudJoinRequestItem>> =
        firestoreSyncService.observeFirestoreJoinRequests(buildingId)

    suspend fun applyRemoteJoinRequests(buildingId: String, requests: List<CloudJoinRequestItem>): Int =
        firestoreSyncService.applyRemoteJoinRequests(buildingId, requests)

    suspend fun approveMemberInCloud(buildingId: String, unitId: String, unitNumber: Int) =
        firestoreSyncService.approveMemberInCloud(buildingId, unitId, unitNumber)

    suspend fun rejectMemberInCloud(buildingId: String, unitId: String, unitNumber: Int) =
        firestoreSyncService.rejectMemberInCloud(buildingId, unitId, unitNumber)

    suspend fun checkJoinRequestApprovalInCloud(buildingId: String): CloudJoinRequestItem? =
        firestoreSyncService.checkJoinRequestApprovalInCloud(buildingId)
}
