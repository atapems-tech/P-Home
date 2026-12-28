package com.example.data.repository

import com.example.data.dao.BuildingDao
import com.example.data.model.AuditLogEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.sync.StoreAndForwardRelay
import kotlinx.coroutines.flow.Flow

/**
 * دستیار مخزن اطلاعات کش‌شده ساکنان و تردد مراجعان (Offline-First)
 */
class VisitorAndResidentDelegate(
    private val dao: BuildingDao,
    private val relay: StoreAndForwardRelay
) {
    val allCachedResidents: Flow<List<ResidentInfoEntity>> = dao.getAllCachedResidentsFlow()
    val allVisitorLogs: Flow<List<VisitorLogEntity>> = dao.getAllVisitorLogsFlow()
    val activeInsideVisitors: Flow<List<VisitorLogEntity>> = dao.getActiveInsideVisitorsFlow()

    fun getCachedResidentsForUnit(unitId: String): Flow<List<ResidentInfoEntity>> =
        dao.getCachedResidentsByUnitFlow(unitId)

    fun searchCachedResidents(query: String): Flow<List<ResidentInfoEntity>> =
        dao.searchCachedResidentsFlow(query)

    fun getVisitorLogsForUnit(unitId: String): Flow<List<VisitorLogEntity>> =
        dao.getVisitorLogsByUnitFlow(unitId)

    suspend fun saveResidentInfo(resident: ResidentInfoEntity) {
        dao.insertResidentInfo(resident)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = resident.buildingId,
                actionType = "RESIDENT_CACHE_UPDATED",
                description = "اطلاعات ساکن «${resident.fullName}» در واحد ${resident.unitNumber} در کش محلی ذخیره شد.",
                performedBy = "سیستم محلی Room",
                details = "وضعیت سکونت: ${resident.residencyType} | پلاک: ${resident.vehiclePlate}"
            )
        )
    }

    suspend fun deleteResidentInfo(id: String) {
        dao.deleteResidentInfo(id)
    }

    suspend fun logVisitorEntry(
        buildingId: String,
        unitId: String,
        unitNumber: Int,
        visitorName: String,
        visitorPhone: String,
        vehiclePlate: String,
        visitPurpose: String,
        hostResidentName: String,
        entryMethod: String = "MANUAL_LOG",
        notes: String = ""
    ): VisitorLogEntity {
        val passCode = "PASS-${(1000..9999).random()}"
        val log = VisitorLogEntity(
            buildingId = buildingId,
            unitId = unitId,
            unitNumber = unitNumber,
            visitorName = visitorName,
            visitorPhone = visitorPhone,
            vehiclePlate = vehiclePlate,
            visitPurpose = visitPurpose,
            entryTimestamp = System.currentTimeMillis(),
            exitTimestamp = null,
            hostResidentName = hostResidentName,
            entryMethod = entryMethod,
            visitorPassCode = passCode,
            status = "INSIDE",
            notes = notes,
            isLocallyCached = true,
            isSyncedWithServer = false
        )
        dao.insertVisitorLog(log)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = buildingId,
                actionType = "VISITOR_ENTRY_LOGGED",
                description = "ورود مراجع «$visitorName» به مقصد واحد $unitNumber ($hostResidentName) در پایگاه داده محلی ثبت گردید.",
                performedBy = "ثبت تردد لابی/نگهبان",
                details = "کد تردد: $passCode | هدف: $visitPurpose | پلاک: $vehiclePlate"
            )
        )
        return log
    }

    suspend fun recordVisitorExit(logId: String) {
        val existingLog = dao.getVisitorLogById(logId)
        val now = System.currentTimeMillis()
        dao.recordVisitorExit(logId, now)
        if (existingLog != null) {
            dao.insertAuditLog(
                AuditLogEntity(
                    buildingId = existingLog.buildingId,
                    actionType = "VISITOR_EXIT_LOGGED",
                    description = "خروج مراجع «${existingLog.visitorName}» مربوط به واحد ${existingLog.unitNumber} ثبت شد.",
                    performedBy = "ثبت تردد لابی/نگهبان",
                    details = "شناسه تردد: $logId"
                )
            )
        }
    }

    suspend fun preRegisterVisitor(
        buildingId: String,
        unitId: String,
        unitNumber: Int,
        visitorName: String,
        visitorPhone: String,
        vehiclePlate: String,
        visitPurpose: String,
        hostResidentName: String,
        notes: String = "",
        validHours: Int = 12
    ): VisitorLogEntity {
        val passCode = "EXP-${(1000..9999).random()}"
        val now = System.currentTimeMillis()
        val validUntil = now + (validHours * 60 * 60 * 1000L)
        val qrPayload = relay.generateVisitorPassQr(
            buildingId = buildingId,
            passCode = passCode,
            unitNumber = unitNumber,
            visitorName = visitorName,
            purpose = visitPurpose,
            validUntilTimestamp = validUntil
        )
        val fullNotes = if (notes.isNotBlank()) "$notes | QR: $qrPayload" else "QR: $qrPayload"

        val log = VisitorLogEntity(
            buildingId = buildingId,
            unitId = unitId,
            unitNumber = unitNumber,
            visitorName = visitorName,
            visitorPhone = visitorPhone,
            vehiclePlate = vehiclePlate,
            visitPurpose = visitPurpose,
            entryTimestamp = now,
            exitTimestamp = null,
            hostResidentName = hostResidentName,
            entryMethod = "QR_PASS",
            visitorPassCode = passCode,
            status = "EXPECTED",
            notes = fullNotes,
            isLocallyCached = true,
            isSyncedWithServer = false
        )
        dao.insertVisitorLog(log)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = buildingId,
                actionType = "VISITOR_PASS_GENERATED",
                description = "صدور کد QR دسترسی تردد مهمان «$visitorName» توسط واحد $unitNumber با کد $passCode و مهلت $validHours ساعت",
                performedBy = hostResidentName,
                details = "هدف: $visitPurpose | اعتبار تا: ${relay.formatPersianTimestamp(validUntil)}"
            )
        )
        return log
    }
}
