package com.example.data.repository

import com.example.data.dao.BuildingDao
import com.example.data.model.AuditLogEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.BuildingWithDetails
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.FirestoreBuildingUnit
import com.example.data.model.ManagerEntity
import com.example.data.model.UnitEntity
import com.example.data.model.UnitWithResidents
import com.example.util.PersianDateUtil
import kotlinx.coroutines.flow.Flow
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.round

/**
 * نماینده مدیریت داده‌های ساختاری ساختمان (مدیران، واحدها و ساکنان مرتبط) در Room.
 */
class ManagerAndStructureDelegate(
    private val dao: BuildingDao
) {
    val allManagers: Flow<List<ManagerEntity>> = dao.getAllManagersFlow()
    val primaryBuildingWithDetails: Flow<BuildingWithDetails?> = dao.getPrimaryBuildingWithDetailsFlow()

    fun getManagersForBuilding(buildingId: String): Flow<List<ManagerEntity>> =
        dao.getManagersByBuildingFlow(buildingId)

    fun getBuildingWithDetails(buildingId: String): Flow<BuildingWithDetails?> =
        dao.getBuildingWithDetailsFlow(buildingId)

    fun getUnitsWithResidents(buildingId: String): Flow<List<UnitWithResidents>> =
        dao.getUnitsWithResidentsFlow(buildingId)

    suspend fun getPrimaryManager(buildingId: String): ManagerEntity? =
        dao.getPrimaryManagerForBuilding(buildingId)

    suspend fun insertManager(manager: ManagerEntity) {
        if (manager.isPrimaryManager) {
            dao.setPrimaryManager(manager)
        } else {
            dao.insertManager(manager)
        }
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = manager.buildingId,
                actionType = "MANAGER_SAVED",
                description = "مشخصات مدیر «${manager.fullName}» در پایگاه محلی ثبت شد.",
                performedBy = manager.fullName.ifBlank { "مدیر ساختمان" },
                details = "شماره تماس: ${manager.phoneNumber} | نقش: ${manager.roleTitle}"
            )
        )
    }

    suspend fun updateManager(manager: ManagerEntity) {
        dao.updateManager(manager.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteManagerById(managerId: String) {
        dao.deleteManagerById(managerId)
    }

    suspend fun syncConfigFromBuilding(building: BuildingEntity) {
        dao.getBuildingConfig()?.let { cfg ->
            dao.insertOrUpdateBuildingConfig(
                cfg.copy(
                    buildingName = building.name, address = building.address, totalFloors = building.totalFloors,
                    totalUnits = building.totalUnits, totalAreaSqm = building.totalAreaSqm, managerName = building.managerName,
                    managerPhone = building.managerPhone, rules = building.rules, chargeCalculationType = building.chargeCalculationType,
                    baseCharge = building.baseCharge, ratePerSqm = building.ratePerSqm, ratePerPerson = building.ratePerPerson,
                    relaySyncToken = building.relaySyncToken,
                    activeQrPayload = building.activeQrPayload ?: cfg.activeQrPayload,
                    qrGeneratedAt = if (building.qrGeneratedAt > 0) building.qrGeneratedAt else cfg.qrGeneratedAt,
                    qrExpiresAt = if (building.qrExpiresAt > 0) building.qrExpiresAt else cfg.qrExpiresAt,
                    qrRelayToken = building.qrRelayToken.ifBlank { cfg.qrRelayToken },
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun syncPrimaryManagerRecord(
        buildingId: String,
        fullName: String,
        phoneNumber: String,
        email: String = "",
        userId: String = ""
    ): ManagerEntity? {
        if (buildingId.isBlank() || (fullName.isBlank() && phoneNumber.isBlank())) return null
        val existing = dao.getPrimaryManagerForBuilding(buildingId)
            ?: dao.getManagersByBuilding(buildingId).firstOrNull()
        val now = System.currentTimeMillis()
        val updated = existing?.copy(
            userId = userId.ifBlank { existing.userId },
            fullName = fullName.trim().ifBlank { existing.fullName },
            phoneNumber = phoneNumber.trim().ifBlank { existing.phoneNumber },
            email = email.trim().ifBlank { existing.email },
            isPrimaryManager = true,
            isActive = true,
            updatedAt = now
        ) ?: ManagerEntity(
            id = "mgr-$buildingId",
            buildingId = buildingId,
            userId = userId,
            fullName = fullName.trim().ifBlank { "مدیر ساختمان" },
            phoneNumber = phoneNumber.trim(),
            email = email.trim(),
            roleTitle = "مدیر ساختمان",
            isPrimaryManager = true,
            isActive = true,
            assignedDate = PersianDateUtil.todayJalali(),
            createdAt = now,
            updatedAt = now
        )
        dao.setPrimaryManager(updated)
        return updated
    }

    suspend fun ensureUnitsUpToCount(
        buildingId: String,
        targetUnits: Int,
        totalFloors: Int,
        totalAreaSqm: Double,
        onUnitsCreated: suspend (List<UnitEntity>) -> Unit = {}
    ): Int {
        val existingNumbers = dao.getAllUnits().map { it.unitNumber }.toSet()
        val safeFloors = totalFloors.coerceAtLeast(1)
        val safeTarget = targetUnits.coerceIn(1, 200)
        val avgArea = (totalAreaSqm / safeTarget).coerceIn(35.0, 600.0)
        val unitsPerFloor = max(1, ceil(safeTarget.toDouble() / safeFloors).toInt())
        val createdUnits = (1..safeTarget).filter { it !in existingNumbers }.map { num ->
            val floorNum = ((num - 1) / unitsPerFloor + 1).coerceAtMost(safeFloors)
            UnitEntity(
                id = "${buildingId}_unit_$num",
                buildingId = buildingId,
                unitNumber = num,
                residentName = "واحد $num (ثبت نشده)",
                residentPhone = "-",
                areaSqm = round(avgArea).coerceAtLeast(35.0),
                personCount = 1,
                membershipStatus = "Active",
                floorNumber = floorNum,
                currentDebt = 0L
            )
        }
        if (createdUnits.isNotEmpty()) {
            dao.insertUnits(createdUnits)
            onUnitsCreated(createdUnits)
        }
        return createdUnits.size
    }

    fun calculateUnitMonthlyCharge(building: BuildingEntity?, unit: UnitEntity, chargeRule: ChargeRuleEntity? = null): Long {
        if (chargeRule != null) {
            return when (chargeRule.calculationFormula) {
                "FIXED" -> chargeRule.baseAmount
                "BY_AREA" -> (unit.areaSqm * chargeRule.ratePerSqm).toLong()
                "BY_PERSON_COUNT" -> (unit.personCount * chargeRule.ratePerPerson)
                "COMPOSITE" -> chargeRule.baseAmount + (unit.areaSqm * (chargeRule.ratePerSqm / 2)).toLong()
                else -> chargeRule.baseAmount
            }
        }
        if (building == null) return unit.currentDebt
        return when (building.chargeCalculationType) {
            "FIXED" -> building.baseCharge
            "BY_AREA" -> (unit.areaSqm * building.ratePerSqm).toLong()
            "BY_PERSON_COUNT" -> (unit.personCount * building.ratePerPerson)
            "COMPOSITE" -> building.baseCharge + (unit.areaSqm * (building.ratePerSqm / 2)).toLong()
            else -> building.baseCharge
        }
    }

    suspend fun issueCycleChargesForBuilding(
        buildingId: String,
        periodLabel: String,
        onUnitUpdated: suspend (UnitEntity) -> Unit = {}
    ): Pair<Int, Long> {
        val building = dao.getPrimaryBuilding()
        val rule = dao.getChargeRuleForBuilding(buildingId) ?: building?.let {
            ChargeRuleEntity(
                buildingId = it.id,
                calculationFormula = it.chargeCalculationType,
                baseAmount = it.baseCharge,
                ratePerSqm = it.ratePerSqm,
                ratePerPerson = it.ratePerPerson
            )
        }
        val activeUnits = dao.getAllUnits().filter {
            it.membershipStatus.equals("Active", ignoreCase = true) ||
                it.membershipStatus.equals("Approved", ignoreCase = true)
        }
        if (activeUnits.isEmpty()) return 0 to 0L
        var totalCharged = 0L
        activeUnits.forEach { unit ->
            val charge = calculateUnitMonthlyCharge(building, unit, rule).coerceAtLeast(0L)
            if (charge > 0L) {
                dao.adjustUnitDebt(unit.id, charge)
                totalCharged += charge
                onUnitUpdated(unit.copy(currentDebt = unit.currentDebt + charge))
            }
        }
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = buildingId,
                actionType = "CYCLE_CHARGE_ISSUED",
                description = "شارژ دوره ($periodLabel) برای ${activeUnits.size} واحد فعال به مجموع $totalCharged تومان صادر شد.",
                performedBy = "مدیر ساختمان",
                details = "فرمول: ${rule?.calculationFormula ?: building?.chargeCalculationType ?: "BY_AREA"}"
            )
        )
        return activeUnits.size to totalCharged
    }
}
