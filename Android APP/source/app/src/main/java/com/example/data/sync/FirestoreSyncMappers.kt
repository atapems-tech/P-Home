package com.example.data.sync

import com.example.data.model.AnnouncementEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.util.PersianDateUtil
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue

/**
 * توابع کمکی نگاشت ایمن و هم‌تراز با قوانین امنیتی Firestore بین موجودیت‌های Room و اسناد ابری.
 */
object FirestoreSyncMappers {

    private fun normalizeMap(map: Map<String, Any?>): Map<String, Any> =
        map.filterValues { it != null }.mapValues { it.value!! }

    private fun resolveRemoteUpdatedAt(doc: DocumentSnapshot, fallbackTs: Long? = null): Long =
        (doc.get("updatedTimestamp") as? Number)?.toLong()
            ?: doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: fallbackTs
            ?: System.currentTimeMillis()

    fun normalizePaymentStatus(raw: String): String =
        FinanceAndTicketsSyncMappers.normalizePaymentStatus(raw)

    fun normalizeTicketStatus(raw: String): String =
        FinanceAndTicketsSyncMappers.normalizeTicketStatus(raw)

    // --- Building ---

    fun mapBuildingToCreateMap(b: BuildingEntity, uid: String): Map<String, Any> = normalizeMap(
        mapOf(
            "ownerId" to uid,
            "managerUids" to listOf(uid),
            "memberUids" to listOf(uid),
            "name" to b.name.ifBlank { "ساختمان مسکونی" },
            "address" to b.address,
            "totalUnits" to b.totalUnits.coerceIn(1, 500),
            "totalAreaSqm" to b.totalAreaSqm.coerceAtLeast(0.0),
            "managerPhone" to b.managerPhone,
            "rules" to b.rules,
            "relaySyncToken" to b.relaySyncToken,
            "totalFloors" to b.totalFloors.coerceIn(1, 100),
            "managerName" to b.managerName,
            "baseCharge" to b.baseCharge.coerceAtLeast(0L),
            "chargeCalculationType" to b.chargeCalculationType.ifBlank { "BY_AREA" },
            "ratePerSqm" to b.ratePerSqm.coerceAtLeast(0L),
            "ratePerPerson" to b.ratePerPerson.coerceAtLeast(0L),
            "periodStartDate" to b.periodStartDate,
            "periodEndDate" to b.periodEndDate,
            "lastSyncTimestamp" to b.lastSyncTimestamp.coerceAtLeast(0L),
            "latitude" to b.latitude.coerceIn(-90.0, 90.0),
            "longitude" to b.longitude.coerceIn(-180.0, 180.0),
            "activeQrPayload" to b.activeQrPayload?.take(1000),
            "qrGeneratedAt" to b.qrGeneratedAt.coerceAtLeast(0L),
            "qrExpiresAt" to b.qrExpiresAt.coerceAtLeast(0L),
            "qrRelayToken" to b.qrRelayToken.take(128),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapBuildingToUpdateMap(
        b: BuildingEntity,
        uid: String,
        existingManagers: List<String>,
        existingMembers: List<String>
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "managerUids" to (existingManagers + uid).distinct(),
            "memberUids" to (existingMembers + uid).distinct(),
            "name" to b.name.ifBlank { "ساختمان مسکونی" },
            "address" to b.address,
            "totalUnits" to b.totalUnits.coerceIn(1, 500),
            "totalAreaSqm" to b.totalAreaSqm.coerceAtLeast(0.0),
            "managerPhone" to b.managerPhone,
            "rules" to b.rules,
            "relaySyncToken" to b.relaySyncToken,
            "totalFloors" to b.totalFloors.coerceIn(1, 100),
            "managerName" to b.managerName,
            "baseCharge" to b.baseCharge.coerceAtLeast(0L),
            "chargeCalculationType" to b.chargeCalculationType.ifBlank { "BY_AREA" },
            "ratePerSqm" to b.ratePerSqm.coerceAtLeast(0L),
            "ratePerPerson" to b.ratePerPerson.coerceAtLeast(0L),
            "periodStartDate" to b.periodStartDate,
            "periodEndDate" to b.periodEndDate,
            "lastSyncTimestamp" to b.lastSyncTimestamp.coerceAtLeast(0L),
            "latitude" to b.latitude.coerceIn(-90.0, 90.0),
            "longitude" to b.longitude.coerceIn(-180.0, 180.0),
            "activeQrPayload" to b.activeQrPayload?.take(1000),
            "qrGeneratedAt" to b.qrGeneratedAt.coerceAtLeast(0L),
            "qrExpiresAt" to b.qrExpiresAt.coerceAtLeast(0L),
            "qrRelayToken" to b.qrRelayToken.take(128),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToBuilding(doc: DocumentSnapshot): BuildingEntity? {
        val data = doc.data ?: return null
        return try {
            BuildingEntity(
                id = doc.id,
                name = data["name"] as? String ?: "",
                address = data["address"] as? String ?: "",
                totalUnits = (data["totalUnits"] as? Number)?.toInt() ?: 1,
                totalAreaSqm = (data["totalAreaSqm"] as? Number)?.toDouble() ?: 0.0,
                managerPhone = data["managerPhone"] as? String ?: "",
                rules = data["rules"] as? String ?: "",
                relaySyncToken = data["relaySyncToken"] as? String ?: "",
                totalFloors = (data["totalFloors"] as? Number)?.toInt() ?: 1,
                managerName = data["managerName"] as? String ?: "",
                baseCharge = (data["baseCharge"] as? Number)?.toLong() ?: 0L,
                chargeCalculationType = data["chargeCalculationType"] as? String ?: "BY_AREA",
                ratePerSqm = (data["ratePerSqm"] as? Number)?.toLong() ?: 0L,
                ratePerPerson = (data["ratePerPerson"] as? Number)?.toLong() ?: 0L,
                periodStartDate = data["periodStartDate"] as? String ?: "",
                periodEndDate = data["periodEndDate"] as? String ?: "",
                lastSyncTimestamp = (data["lastSyncTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                latitude = (data["latitude"] as? Number)?.toDouble() ?: 35.7575,
                longitude = (data["longitude"] as? Number)?.toDouble() ?: 51.4380,
                activeQrPayload = data["activeQrPayload"] as? String,
                qrGeneratedAt = (data["qrGeneratedAt"] as? Number)?.toLong() ?: 0L,
                qrExpiresAt = (data["qrExpiresAt"] as? Number)?.toLong() ?: 0L,
                qrRelayToken = data["qrRelayToken"] as? String ?: "",
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
                    ?: System.currentTimeMillis(),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Unit ---

    fun mapUnitToCreateMap(
        u: UnitEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "unitNumber" to u.unitNumber.coerceIn(1, 10000),
            "residentName" to u.residentName.ifBlank { "واحد ${u.unitNumber}" },
            "residentPhone" to u.residentPhone,
            "areaSqm" to u.areaSqm.coerceAtLeast(1.0),
            "personCount" to u.personCount.coerceIn(0, 50),
            "membershipStatus" to if (u.membershipStatus in setOf("Active", "Pending", "Suspended", "Vacant")) u.membershipStatus else "Active",
            "floorNumber" to u.floorNumber.coerceIn(-10, 150),
            "currentDebt" to u.currentDebt,
            "secretAccessKey" to u.secretAccessKey,
            "updatedTimestamp" to u.updatedAt.coerceAtLeast(0L),
            "createdBy" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapUnitToUpdateMap(u: UnitEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "unitNumber" to u.unitNumber.coerceIn(1, 10000),
            "residentName" to u.residentName.ifBlank { "واحد ${u.unitNumber}" },
            "residentPhone" to u.residentPhone,
            "areaSqm" to u.areaSqm.coerceAtLeast(1.0),
            "personCount" to u.personCount.coerceIn(0, 50),
            "membershipStatus" to if (u.membershipStatus in setOf("Active", "Pending", "Suspended", "Vacant")) u.membershipStatus else "Active",
            "floorNumber" to u.floorNumber.coerceIn(-10, 150),
            "currentDebt" to u.currentDebt,
            "secretAccessKey" to u.secretAccessKey,
            "updatedTimestamp" to u.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToUnit(doc: DocumentSnapshot): UnitEntity? {
        val data = doc.data ?: return null
        return try {
            UnitEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                unitNumber = (data["unitNumber"] as? Number)?.toInt() ?: 1,
                residentName = data["residentName"] as? String ?: "",
                residentPhone = data["residentPhone"] as? String ?: "",
                areaSqm = (data["areaSqm"] as? Number)?.toDouble() ?: 90.0,
                personCount = (data["personCount"] as? Number)?.toInt() ?: 2,
                membershipStatus = data["membershipStatus"] as? String ?: "Active",
                floorNumber = (data["floorNumber"] as? Number)?.toInt() ?: 1,
                currentDebt = (data["currentDebt"] as? Number)?.toLong() ?: 0L,
                secretAccessKey = data["secretAccessKey"] as? String ?: "",
                updatedAt = resolveRemoteUpdatedAt(doc),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Resident Cache ---

    fun mapResidentToCreateMap(
        r: ResidentInfoEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "unitId" to r.unitId.ifBlank { "unit-${r.unitNumber}" },
            "unitNumber" to r.unitNumber.coerceIn(1, 10000),
            "fullName" to r.fullName.ifBlank { "ساکن واحد ${r.unitNumber}" },
            "phoneNumber" to r.phoneNumber,
            "nationalId" to r.nationalId,
            "emergencyContact" to r.emergencyContact,
            "vehiclePlate" to r.vehiclePlate,
            "residencyType" to r.residencyType,
            "occupantCount" to r.occupantCount.coerceIn(0, 50),
            "isPrimaryContact" to r.isPrimaryContact,
            "isAccessActive" to r.isAccessActive,
            "moveInDate" to r.moveInDate,
            "lastCachedTimestamp" to r.lastCachedTimestamp.coerceAtLeast(0L),
            "isOfflineAvailable" to r.isOfflineAvailable,
            "updatedTimestamp" to r.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapResidentToUpdateMap(r: ResidentInfoEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "unitId" to r.unitId.ifBlank { "unit-${r.unitNumber}" },
            "unitNumber" to r.unitNumber.coerceIn(1, 10000),
            "fullName" to r.fullName.ifBlank { "ساکن واحد ${r.unitNumber}" },
            "phoneNumber" to r.phoneNumber,
            "nationalId" to r.nationalId,
            "emergencyContact" to r.emergencyContact,
            "vehiclePlate" to r.vehiclePlate,
            "residencyType" to r.residencyType,
            "occupantCount" to r.occupantCount.coerceIn(0, 50),
            "isPrimaryContact" to r.isPrimaryContact,
            "isAccessActive" to r.isAccessActive,
            "moveInDate" to r.moveInDate,
            "lastCachedTimestamp" to r.lastCachedTimestamp.coerceAtLeast(0L),
            "isOfflineAvailable" to r.isOfflineAvailable,
            "updatedTimestamp" to r.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToResident(doc: DocumentSnapshot): ResidentInfoEntity? {
        val data = doc.data ?: return null
        return try {
            val cachedTs = (data["lastCachedTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            ResidentInfoEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                unitId = data["unitId"] as? String ?: "",
                unitNumber = (data["unitNumber"] as? Number)?.toInt() ?: 1,
                fullName = data["fullName"] as? String ?: "",
                phoneNumber = data["phoneNumber"] as? String ?: "",
                nationalId = data["nationalId"] as? String ?: "",
                emergencyContact = data["emergencyContact"] as? String ?: "",
                vehiclePlate = data["vehiclePlate"] as? String ?: "",
                residencyType = data["residencyType"] as? String ?: "OWNER",
                occupantCount = (data["occupantCount"] as? Number)?.toInt() ?: 3,
                isPrimaryContact = data["isPrimaryContact"] as? Boolean ?: true,
                isAccessActive = data["isAccessActive"] as? Boolean ?: true,
                moveInDate = data["moveInDate"] as? String ?: PersianDateUtil.todayJalali(),
                lastCachedTimestamp = cachedTs,
                isOfflineAvailable = true,
                updatedAt = resolveRemoteUpdatedAt(doc, cachedTs),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Visitor Logs ---

    fun mapVisitorLogToCreateMap(
        v: VisitorLogEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "userId" to uid,
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "unitId" to v.unitId.ifBlank { "unit-${v.unitNumber}" },
            "unitNumber" to v.unitNumber.coerceIn(1, 10000),
            "visitorName" to v.visitorName.ifBlank { "مراجع" },
            "visitorPhone" to v.visitorPhone,
            "vehiclePlate" to v.vehiclePlate,
            "visitPurpose" to v.visitPurpose,
            "entryTimestamp" to v.entryTimestamp.coerceAtLeast(0L),
            "exitTimestamp" to v.exitTimestamp?.coerceAtLeast(0L),
            "hostResidentName" to v.hostResidentName,
            "entryMethod" to v.entryMethod,
            "visitorPassCode" to v.visitorPassCode,
            "status" to if (v.status in setOf("EXPECTED", "INSIDE", "EXITED")) v.status else "INSIDE",
            "notes" to v.notes,
            "isLocallyCached" to true,
            "isSyncedWithServer" to true,
            "createdTimestamp" to v.createdTimestamp.coerceAtLeast(0L),
            "updatedTimestamp" to v.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapVisitorLogToUpdateMap(v: VisitorLogEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "visitorName" to v.visitorName.ifBlank { "مراجع" },
            "visitorPhone" to v.visitorPhone,
            "vehiclePlate" to v.vehiclePlate,
            "visitPurpose" to v.visitPurpose,
            "entryTimestamp" to v.entryTimestamp.coerceAtLeast(0L),
            "exitTimestamp" to v.exitTimestamp?.coerceAtLeast(0L),
            "hostResidentName" to v.hostResidentName,
            "entryMethod" to v.entryMethod,
            "visitorPassCode" to v.visitorPassCode,
            "status" to if (v.status in setOf("EXPECTED", "INSIDE", "EXITED")) v.status else "INSIDE",
            "notes" to v.notes,
            "isLocallyCached" to true,
            "isSyncedWithServer" to true,
            "updatedTimestamp" to v.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToVisitorLog(doc: DocumentSnapshot): VisitorLogEntity? {
        val data = doc.data ?: return null
        return try {
            val createdTs = (data["createdTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            val exitTs = (data["exitTimestamp"] as? Number)?.toLong()
            val resolvedUpdated = resolveRemoteUpdatedAt(doc, exitTs ?: createdTs)
            VisitorLogEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                unitId = data["unitId"] as? String ?: "",
                unitNumber = (data["unitNumber"] as? Number)?.toInt() ?: 1,
                visitorName = data["visitorName"] as? String ?: "",
                visitorPhone = data["visitorPhone"] as? String ?: "",
                vehiclePlate = data["vehiclePlate"] as? String ?: "",
                visitPurpose = data["visitPurpose"] as? String ?: "GUEST",
                entryTimestamp = (data["entryTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                exitTimestamp = exitTs,
                hostResidentName = data["hostResidentName"] as? String ?: "",
                entryMethod = data["entryMethod"] as? String ?: "QR_CODE",
                visitorPassCode = data["visitorPassCode"] as? String ?: "",
                status = data["status"] as? String ?: "INSIDE",
                notes = data["notes"] as? String ?: "",
                isLocallyCached = true,
                isSyncedWithServer = true,
                createdTimestamp = createdTs,
                updatedAt = resolvedUpdated,
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Expenses, Payments, Tickets & Announcements (Delegated) ---
    fun mapExpenseToCreateMap(e: ExpenseEntity, buildingId: String, uid: String, acl: BuildingAclScope = BuildingAclScope.single(uid)) =
        FinanceAndTicketsSyncMappers.mapExpenseToCreateMap(e, buildingId, uid, acl)
    fun mapExpenseToUpdateMap(e: ExpenseEntity) =
        FinanceAndTicketsSyncMappers.mapExpenseToUpdateMap(e)
    fun mapDocToExpense(doc: DocumentSnapshot) =
        FinanceAndTicketsSyncMappers.mapDocToExpense(doc)

    fun mapPaymentToCreateMap(p: PaymentReceiptEntity, buildingId: String, uid: String, acl: BuildingAclScope = BuildingAclScope.single(uid)) =
        FinanceAndTicketsSyncMappers.mapPaymentToCreateMap(p, buildingId, uid, acl)
    fun mapPaymentToUpdateMap(p: PaymentReceiptEntity) =
        FinanceAndTicketsSyncMappers.mapPaymentToUpdateMap(p)
    fun mapDocToPayment(doc: DocumentSnapshot) =
        FinanceAndTicketsSyncMappers.mapDocToPayment(doc)

    fun mapTicketToCreateMap(t: MaintenanceTicketEntity, buildingId: String, uid: String, acl: BuildingAclScope = BuildingAclScope.single(uid)) =
        FinanceAndTicketsSyncMappers.mapTicketToCreateMap(t, buildingId, uid, acl)
    fun mapTicketToUpdateMap(t: MaintenanceTicketEntity) =
        FinanceAndTicketsSyncMappers.mapTicketToUpdateMap(t)
    fun mapDocToTicket(doc: DocumentSnapshot) =
        FinanceAndTicketsSyncMappers.mapDocToTicket(doc)

    fun mapAnnouncementToCreateMap(a: AnnouncementEntity, buildingId: String, uid: String, acl: BuildingAclScope = BuildingAclScope.single(uid)) =
        FinanceAndTicketsSyncMappers.mapAnnouncementToCreateMap(a, buildingId, uid, acl)
    fun mapAnnouncementToUpdateMap(a: AnnouncementEntity) =
        FinanceAndTicketsSyncMappers.mapAnnouncementToUpdateMap(a)
    fun mapDocToAnnouncement(doc: DocumentSnapshot) =
        FinanceAndTicketsSyncMappers.mapDocToAnnouncement(doc)

    // --- Repair Orders & Technicians (Delegated) ---
    fun mapRepairOrderToCreateMap(o: RepairOrderEntity, buildingId: String, uid: String, acl: BuildingAclScope = BuildingAclScope.single(uid)) =
        RepairFirestoreSyncMappers.mapRepairOrderToCreateMap(o, buildingId, uid, acl)
    fun mapRepairOrderToUpdateMap(o: RepairOrderEntity) =
        RepairFirestoreSyncMappers.mapRepairOrderToUpdateMap(o)
    fun mapDocToRepairOrder(doc: DocumentSnapshot) =
        RepairFirestoreSyncMappers.mapDocToRepairOrder(doc)
    fun mapTechnicianToCreateMap(t: TechnicianEntity, buildingId: String, uid: String, acl: BuildingAclScope = BuildingAclScope.single(uid)) =
        RepairFirestoreSyncMappers.mapTechnicianToCreateMap(t, buildingId, uid, acl)
    fun mapTechnicianToUpdateMap(t: TechnicianEntity) =
        RepairFirestoreSyncMappers.mapTechnicianToUpdateMap(t)
    fun mapTechnicianToSelfUpdateMap(t: TechnicianEntity) =
        RepairFirestoreSyncMappers.mapTechnicianToSelfUpdateMap(t)
    fun mapDocToTechnician(doc: DocumentSnapshot) =
        RepairFirestoreSyncMappers.mapDocToTechnician(doc)
}
