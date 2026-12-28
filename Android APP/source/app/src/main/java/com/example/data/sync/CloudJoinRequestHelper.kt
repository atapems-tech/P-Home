package com.example.data.sync

import android.util.Log
import com.example.data.dao.BuildingDao
import com.example.data.model.BuildingEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.UnitEntity
import com.example.data.security.AuthPreferences
import com.example.data.sync.FirestoreSubcollectionSyncHelper.awaitTask
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.Locale

/**
 * دستیار مدیریت کدهای دعوت ابری (/building_invites) و درخواست‌های عضویت بین دو گوشی (/join_requests)
 */
object CloudJoinRequestHelper {

    const val COLLECTION_BUILDING_INVITES = "building_invites"
    const val SUBCOLLECTION_JOIN_REQUESTS = "join_requests"

    suspend fun publishBuildingInviteCode(
        firestore: FirebaseFirestore,
        building: BuildingEntity,
        qrPayload: String,
        expiresAt: Long,
        relayToken: String,
        uid: String
    ) {
        if (building.id.isBlank() || relayToken.length < 8 || uid.isBlank()) return
        val inviteCode = InviteQrSecurityCodec.buildInviteCode(building.id, relayToken)
        if (inviteCode.isBlank()) return
        val docRef = firestore.collection(COLLECTION_BUILDING_INVITES).document(inviteCode)
        val existingSnap = runCatching { docRef.get().awaitTask() }.getOrNull()
        if (existingSnap != null && existingSnap.exists()) {
            docRef.update(
                mapOf(
                    "buildingName" to building.name.ifBlank { "ساختمان مسکونی" }.take(120),
                    "address" to building.address.take(300),
                    "inviteToken" to relayToken.take(128),
                    "qrPayload" to qrPayload.take(1000),
                    "expiresAt" to expiresAt.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitTask()
        } else {
            val owner = runCatching {
                firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                    .document(building.id).get().awaitTask().getString("ownerId")
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: uid
            docRef.set(
                mapOf(
                    "inviteCode" to inviteCode,
                    "buildingId" to building.id,
                    "ownerId" to owner,
                    "buildingName" to building.name.ifBlank { "ساختمان مسکونی" }.take(120),
                    "address" to building.address.take(300),
                    "inviteToken" to relayToken.take(128),
                    "qrPayload" to qrPayload.take(1000),
                    "expiresAt" to expiresAt.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitTask()
        }
    }

    suspend fun lookupInviteCodeFromCloud(
        firestore: FirebaseFirestore,
        rawCode: String
    ): CloudInviteResolutionResult {
        val normalized = rawCode.trim().uppercase(Locale.US)
        if (normalized.isBlank()) {
            return CloudInviteResolutionResult(false, errorMessage = "کد دعوت خالی است.")
        }
        return try {
            val snap = firestore.collection(COLLECTION_BUILDING_INVITES).document(normalized).get().awaitTask()
            if (!snap.exists()) {
                return CloudInviteResolutionResult(
                    found = false,
                    errorMessage = "کد دعوت «$normalized» در سرور یافت نشد. از مدیر بخواهید روی گوشی خود دکمه همگام‌سازی ابری را بزند یا کد QR جدید بسازد."
                )
            }
            val qrPayload = snap.getString("qrPayload").orEmpty()
            val buildingId = snap.getString("buildingId").orEmpty()
            val buildingName = snap.getString("buildingName").orEmpty().ifBlank { "مجتمع مسکونی" }
            val token = snap.getString("inviteToken").orEmpty()
            val expiresAt = snap.getLong("expiresAt") ?: 0L
            val parsed = if (qrPayload.isNotBlank()) {
                InviteQrSecurityCodec.parseInvitationQr(qrPayload)
            } else {
                val now = System.currentTimeMillis()
                val isExpired = expiresAt <= 0L || now > expiresAt
                QrInvitationData(
                    buildingId = buildingId,
                    buildingName = buildingName,
                    securityToken = token,
                    generatedAt = 0L,
                    expiresAt = expiresAt,
                    isValid = !isExpired && buildingId.isNotBlank() && token.isNotBlank(),
                    isExpired = isExpired,
                    errorMessage = if (isExpired) "مهلت اعتبار این کد دعوت به پایان رسیده است." else null,
                    inviteCode = normalized,
                    inviteLink = InviteQrSecurityCodec.buildInviteDeepLink(buildingId, buildingName, token, now, expiresAt),
                    webInviteLink = InviteQrSecurityCodec.buildShareableInviteUrl(buildingId, buildingName, token, now, expiresAt),
                    rawPayload = InviteQrSecurityCodec.generateInvitationQr(buildingId, buildingName, token, (expiresAt - now).coerceAtLeast(60_000L))
                )
            }
            if (!parsed.isValid) {
                CloudInviteResolutionResult(false, parsed, parsed.errorMessage ?: "کد دعوت منقضی یا نامعتبر است.")
            } else {
                CloudInviteResolutionResult(true, parsed, null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CloudInviteResolutionResult(
                found = false,
                errorMessage = "خطا در استعلام ابری کد دعوت: ${e.localizedMessage ?: "اتصال اینترنت و ورود با حساب گوگل را بررسی کنید."}"
            )
        }
    }

    suspend fun submitCloudJoinRequest(
        firestore: FirebaseFirestore,
        uid: String,
        buildingId: String,
        inviteToken: String,
        residentName: String,
        residentPhone: String,
        unitNumber: Int,
        requestedRole: String = "RESIDENT"
    ): Result<Unit> {
        if (uid.isBlank() || buildingId.isBlank() || inviteToken.isBlank()) {
            return Result.failure(IllegalArgumentException("شناسه کاربری یا توکن دعوت نامعتبر است."))
        }
        return try {
            val docRef = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_JOIN_REQUESTS)
                .document(uid)
            val existing = docRef.get().awaitTask()
            val cleanRole = if (requestedRole == "TECHNICIAN") "TECHNICIAN" else "RESIDENT"
            if (existing.exists()) {
                val status = existing.getString("status").orEmpty()
                if (status == "APPROVED") return Result.success(Unit)
                docRef.update(
                    mapOf(
                        "inviteToken" to inviteToken.take(128),
                        "residentName" to residentName.trim().ifBlank { "عضو جدید" }.take(120),
                        "residentPhone" to residentPhone.trim().take(30),
                        "unitNumber" to unitNumber.coerceIn(1, 10000),
                        "requestedRole" to cleanRole,
                        "status" to "PENDING",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            } else {
                docRef.set(
                    mapOf(
                        "buildingId" to buildingId,
                        "userId" to uid,
                        "inviteToken" to inviteToken.take(128),
                        "residentName" to residentName.trim().ifBlank { "عضو جدید" }.take(120),
                        "residentPhone" to residentPhone.trim().take(30),
                        "unitNumber" to unitNumber.coerceIn(1, 10000),
                        "requestedRole" to cleanRole,
                        "status" to "PENDING",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun mapDocToJoinRequestItem(
        doc: DocumentSnapshot,
        fallbackBuildingId: String = ""
    ): CloudJoinRequestItem? {
        if (!doc.exists()) return null
        val updatedAtMs = doc.getTimestamp("updatedAt")?.toDate()?.time
            ?: (doc.get("updatedAt") as? Number)?.toLong()
            ?: 0L
        return CloudJoinRequestItem(
            userId = doc.getString("userId").orEmpty().ifBlank { doc.id },
            buildingId = doc.getString("buildingId").orEmpty().ifBlank { fallbackBuildingId },
            inviteToken = doc.getString("inviteToken").orEmpty(),
            residentName = doc.getString("residentName").orEmpty(),
            residentPhone = doc.getString("residentPhone").orEmpty(),
            unitNumber = ((doc.get("unitNumber") as? Number)?.toInt() ?: 1).coerceIn(1, 10000),
            requestedRole = doc.getString("requestedRole").orEmpty().ifBlank { "RESIDENT" },
            status = doc.getString("status").orEmpty().ifBlank { "PENDING" },
            unitId = doc.getString("unitId").orEmpty(),
            updatedAtMs = updatedAtMs
        )
    }

    suspend fun applyJoinRequestsToLocalUnits(
        buildingDao: BuildingDao,
        authPreferences: AuthPreferences?,
        buildingId: String,
        requests: List<CloudJoinRequestItem>
    ): Int {
        if (buildingId.isBlank() || requests.isEmpty()) return 0
        val unitsById = buildingDao.getAllUnits().associateBy { it.id }.toMutableMap()
        var pendingCount = 0

        for (req in requests.sortedBy { it.updatedAtMs }) {
            val unitNumber = req.unitNumber.coerceIn(1, 10000)
            val existingUnit = (if (req.unitId.isNotBlank()) unitsById[req.unitId] else null)
                ?: unitsById.values.find { it.unitNumber == unitNumber }
            val targetUnitId = existingUnit?.id ?: "${buildingId}_unit_$unitNumber"
            val savedApplicantUid = authPreferences?.getJoinRequestApplicantUid(targetUnitId).orEmpty()

            if (req.status.equals("PENDING", ignoreCase = true)) {
                val isPlaceholder = existingUnit == null ||
                    existingUnit.residentName.isBlank() ||
                    existingUnit.residentName.contains("ثبت نشده")
                val isAlreadyApprovedActive = existingUnit != null && !isPlaceholder &&
                    (existingUnit.membershipStatus.equals("Active", ignoreCase = true) ||
                        existingUnit.membershipStatus.equals("Approved", ignoreCase = true))
                val wasSameApplicantApproved = isAlreadyApprovedActive &&
                    savedApplicantUid.isNotBlank() &&
                    savedApplicantUid == req.userId &&
                    (req.updatedAtMs <= 0L || existingUnit!!.updatedAt >= req.updatedAtMs)
                val hasNewerLocalDecision = isAlreadyApprovedActive &&
                    req.updatedAtMs > 0L &&
                    existingUnit!!.updatedAt > req.updatedAtMs

                if (wasSameApplicantApproved || hasNewerLocalDecision) {
                    continue
                }

                pendingCount++
                val residentName = req.residentName.trim().ifBlank { "درخواست واحد $unitNumber" }
                val residentPhone = req.residentPhone.trim()
                authPreferences?.saveJoinRequestApplicantUid(targetUnitId, req.userId)

                val alreadyMatchingPending = existingUnit != null &&
                    existingUnit.membershipStatus.equals("Pending", ignoreCase = true) &&
                    existingUnit.buildingId == buildingId &&
                    existingUnit.residentName == residentName &&
                    existingUnit.residentPhone == residentPhone
                if (alreadyMatchingPending) {
                    continue
                }

                val resolvedUpdatedAt = maxOf(System.currentTimeMillis(), req.updatedAtMs)
                val unitToSave = (existingUnit ?: UnitEntity(
                    id = targetUnitId,
                    buildingId = buildingId,
                    unitNumber = unitNumber,
                    residentName = residentName,
                    residentPhone = residentPhone,
                    floorNumber = (unitNumber + 1) / 2,
                    areaSqm = 100.0
                )).copy(
                    buildingId = buildingId,
                    residentName = residentName,
                    residentPhone = residentPhone,
                    membershipStatus = "Pending",
                    updatedAt = resolvedUpdatedAt,
                    syncStatus = "PENDING_SYNC"
                )
                buildingDao.insertUnit(unitToSave)
                unitsById[unitToSave.id] = unitToSave
                buildingDao.insertResidentInfo(
                    ResidentInfoEntity(
                        id = "res-$targetUnitId",
                        buildingId = buildingId,
                        unitId = targetUnitId,
                        unitNumber = unitNumber,
                        fullName = residentName,
                        phoneNumber = residentPhone,
                        residencyType = "RESIDENT",
                        occupantCount = unitToSave.personCount,
                        isPrimaryContact = true,
                        isOfflineAvailable = true,
                        lastCachedTimestamp = resolvedUpdatedAt,
                        updatedAt = resolvedUpdatedAt,
                        syncStatus = "PENDING_SYNC"
                    )
                )
            } else if (req.status.equals("REJECTED", ignoreCase = true)) {
                if (existingUnit != null &&
                    existingUnit.membershipStatus.equals("Pending", ignoreCase = true) &&
                    (savedApplicantUid.isBlank() || savedApplicantUid == req.userId)
                ) {
                    val resolvedUpdatedAt = maxOf(System.currentTimeMillis(), req.updatedAtMs)
                    val suspended = existingUnit.copy(
                        membershipStatus = "Suspended",
                        updatedAt = resolvedUpdatedAt,
                        syncStatus = "SYNCED"
                    )
                    buildingDao.insertUnit(suspended)
                    unitsById[suspended.id] = suspended
                    authPreferences?.removeNotifiedPendingUnitKeysForUnit(existingUnit.id)
                }
            }
        }
        return pendingCount
    }

    suspend fun syncJoinRequestsIntoLocalPendingUnits(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        authPreferences: AuthPreferences?,
        buildingId: String
    ): Int {
        if (buildingId.isBlank()) return 0
        val path = "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/$SUBCOLLECTION_JOIN_REQUESTS"
        return try {
            val snap = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_JOIN_REQUESTS)
                .get()
                .awaitTask()
            val items = snap.documents.mapNotNull { mapDocToJoinRequestItem(it, buildingId) }
            applyJoinRequestsToLocalUnits(buildingDao, authPreferences, buildingId, items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CloudJoinRequest", handleFirestoreError(e, OperationType.LIST, path))
            0
        } catch (t: Throwable) {
            Log.w("CloudJoinRequest", "Join request sync failed at $path: ${t.message}")
            0
        }
    }

    suspend fun approveMemberAcrossBuilding(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        authPreferences: AuthPreferences?,
        buildingId: String,
        unitId: String,
        unitNumber: Int,
        uid: String
    ) {
        if (buildingId.isBlank() || uid.isBlank()) return
        val applicantFromPrefs = authPreferences?.getJoinRequestApplicantUid(unitId).orEmpty()
        val joinReqDocs = runCatching {
            firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_JOIN_REQUESTS)
                .get()
                .awaitTask()
                .documents
        }.getOrDefault(emptyList())

        val matchedReqDoc = joinReqDocs.firstOrNull { it.id == applicantFromPrefs || it.getString("userId") == applicantFromPrefs }
            ?: joinReqDocs.firstOrNull { (it.getLong("unitNumber") ?: -1L).toInt() == unitNumber && it.getString("status").equals("PENDING", ignoreCase = true) }
        val applicantUid = applicantFromPrefs.ifBlank { matchedReqDoc?.getString("userId") ?: matchedReqDoc?.id.orEmpty() }
        authPreferences?.removeNotifiedPendingUnitKeysForUnit(unitId)
        if (applicantUid.isBlank()) return

        val bldRef = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS).document(buildingId)
        bldRef.update(
            mapOf(
                "memberUids" to FieldValue.arrayUnion(applicantUid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).awaitTask()

        matchedReqDoc?.reference?.update(
            mapOf(
                "status" to "APPROVED",
                "unitId" to unitId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )?.awaitTask()

        buildingDao.getUnitById(unitId)?.let { localUnit ->
            val unitRef = bldRef.collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_UNITS).document(unitId)
            val existingUnitSnap = runCatching { unitRef.get().awaitTask() }.getOrNull()
            val acl = CloudBuildingDiscoveryHelper.resolveBuildingAcl(firestore, buildingId, uid)
            if (existingUnitSnap != null && existingUnitSnap.exists()) {
                unitRef.update(
                    mapOf(
                        "membershipStatus" to "Active",
                        "memberUids" to FieldValue.arrayUnion(applicantUid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            } else {
                unitRef.set(FirestoreSyncMappers.mapUnitToCreateMap(localUnit.copy(membershipStatus = "Active"), buildingId, uid, acl)).awaitTask()
            }
        }

        val sharedCollections = listOf(
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_UNITS,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_RESIDENTS,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_VISITOR_LOGS,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_EXPENSES,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_TICKETS,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_ANNOUNCEMENTS,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_REPAIR_ORDERS,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_TECHNICIANS,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_MANAGERS,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_CHARGE_RULES,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_FINANCIAL_PERIODS,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_TECH_NOTIFICATIONS,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_SCHEDULED_SERVICES,
            DefaultRoomFirestoreSyncService.SUBCOLLECTION_SERVICE_OFFERS
        )
        coroutineScope {
            sharedCollections.map { subColName ->
                async {
                    try {
                        val snap = bldRef.collection(subColName)
                            .whereArrayContains("managerUids", uid)
                            .get()
                            .awaitTask()
                        snap.documents.chunked(400).forEach { chunk ->
                            val batch = firestore.batch()
                            chunk.forEach { d ->
                                batch.update(
                                    d.reference,
                                    mapOf(
                                        "memberUids" to FieldValue.arrayUnion(applicantUid),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            batch.commit().awaitTask()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w(
                            "CloudJoinRequest",
                            handleFirestoreError(e, OperationType.WRITE, "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/$subColName")
                        )
                    }
                }
            }.awaitAll()
        }
    }

    suspend fun rejectMemberAcrossBuilding(
        firestore: FirebaseFirestore,
        buildingDao: BuildingDao,
        authPreferences: AuthPreferences?,
        buildingId: String,
        unitId: String,
        unitNumber: Int,
        uid: String
    ) {
        if (buildingId.isBlank() || uid.isBlank()) return
        authPreferences?.removeNotifiedPendingUnitKeysForUnit(unitId)
        val applicantFromPrefs = authPreferences?.getJoinRequestApplicantUid(unitId).orEmpty()
        val bldRef = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS).document(buildingId)
        val joinReqDocs = runCatching {
            bldRef.collection(SUBCOLLECTION_JOIN_REQUESTS).get().awaitTask().documents
        }.getOrDefault(emptyList())

        val matchedReqDoc = joinReqDocs.firstOrNull {
            (it.id == applicantFromPrefs || it.getString("userId") == applicantFromPrefs) &&
                it.getString("status").equals("PENDING", ignoreCase = true)
        } ?: joinReqDocs.firstOrNull {
            (it.getLong("unitNumber") ?: -1L).toInt() == unitNumber &&
                it.getString("status").equals("PENDING", ignoreCase = true)
        }

        matchedReqDoc?.reference?.update(
            mapOf(
                "status" to "REJECTED",
                "unitId" to unitId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )?.awaitTask()

        val unitRef = bldRef.collection(DefaultRoomFirestoreSyncService.SUBCOLLECTION_UNITS).document(unitId)
        val existingUnitSnap = runCatching { unitRef.get().awaitTask() }.getOrNull()
        if (existingUnitSnap != null && existingUnitSnap.exists()) {
            runCatching {
                unitRef.update(
                    mapOf(
                        "membershipStatus" to "Suspended",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            }
        }
    }

    suspend fun checkOwnJoinRequestStatus(
        firestore: FirebaseFirestore,
        buildingId: String,
        uid: String
    ): CloudJoinRequestItem? {
        if (buildingId.isBlank() || uid.isBlank()) return null
        return try {
            val doc = firestore.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS)
                .document(buildingId)
                .collection(SUBCOLLECTION_JOIN_REQUESTS)
                .document(uid)
                .get()
                .awaitTask()
            mapDocToJoinRequestItem(doc, buildingId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }
}
