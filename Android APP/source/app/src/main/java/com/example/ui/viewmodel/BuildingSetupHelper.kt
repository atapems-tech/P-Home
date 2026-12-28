package com.example.ui.viewmodel

import com.example.data.model.BuildingConfigEntity
import com.example.data.model.BuildingEntity
import com.example.data.model.ChargeRuleEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.UnitEntity
import com.example.data.repository.BuildingRepository
import com.example.data.sync.StoreAndForwardRelay
import com.example.util.PersianDateUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * داده‌های ثبت اولیه ساختمان در زمان ورود نخست مدیر
 */
data class InitialBuildingSetupInput(
    val buildingName: String,
    val managerName: String,
    val managerPhone: String,
    val address: String,
    val totalFloors: Int,
    val totalUnits: Int,
    val totalAreaSqm: Double,
    val latitude: Double,
    val longitude: Double,
    val calculationFormula: String,
    val baseAmount: Long,
    val ratePerSqm: Long,
    val ratePerPerson: Long,
    val billingCycle: String,
    val periodName: String,
    val rules: String,
    val autoCreateMissingUnits: Boolean = true
)

/**
 * دستیار راه‌اندازی اولیه ساختمان، موقعیت مکانی ساختمان، ویرایش/حذف واحدها و صدور شارژ دوره‌ای
 */
class BuildingSetupHelper(
    private val repository: BuildingRepository,
    private val scope: CoroutineScope,
    private val onSetupStateChange: (Boolean) -> Unit,
    private val onMessage: (String) -> Unit
) {
    fun completeInitialBuildingSetup(
        currentBld: BuildingEntity?,
        currentConfig: BuildingConfigEntity?,
        currentRule: ChargeRuleEntity?,
        currentPeriod: FinancialPeriodEntity?,
        qrToPreserve: ManagerQrState?,
        input: InitialBuildingSetupInput
    ) {
        scope.launch {
            val resolvedBld = currentBld ?: repository.getPrimaryBuildingSnapshot()
            val resolvedConfig = currentConfig ?: repository.getBuildingConfig()
            val bldId = resolvedBld?.id?.takeIf { it.isNotBlank() }
                ?: resolvedConfig?.resolvedBuildingId()?.takeIf { it.isNotBlank() }
                ?: "bld-${UUID.randomUUID().toString().take(8)}"
            val resolvedRule = currentRule ?: repository.getChargeRuleSnapshot(bldId)
            val now = System.currentTimeMillis()
            val safeUnits = input.totalUnits.coerceIn(1, 200)
            val safeFloors = input.totalFloors.coerceIn(1, 60)
            val safeArea = input.totalAreaSqm.coerceAtLeast(20.0)
            val resolvedRules = input.rules.trim().ifBlank { resolvedBld?.rules.orEmpty() }
            val resolvedRelayToken = resolvedBld?.relaySyncToken?.takeIf { it.isNotBlank() }
                ?: resolvedConfig?.qrRelayToken?.takeIf { it.isNotBlank() }
                ?: repository.relay.generateUniqueInviteToken(bldId)
            val hasActiveQr = qrToPreserve != null ||
                (!resolvedConfig?.activeQrPayload.isNullOrBlank() && (resolvedConfig?.qrExpiresAt ?: 0L) > now) ||
                (!resolvedBld?.activeQrPayload.isNullOrBlank() && (resolvedBld?.qrExpiresAt ?: 0L) > now)
            val qrGen = when {
                qrToPreserve != null -> qrToPreserve.generatedAt
                hasActiveQr -> resolvedConfig?.qrGeneratedAt?.takeIf { it > 0L } ?: resolvedBld?.qrGeneratedAt ?: now
                else -> now
            }
            val qrExp = when {
                qrToPreserve != null -> qrToPreserve.expiresAt
                hasActiveQr -> resolvedConfig?.qrExpiresAt?.takeIf { it > 0L } ?: resolvedBld?.qrExpiresAt ?: (now + StoreAndForwardRelay.ONE_DAY_MILLIS)
                else -> now + StoreAndForwardRelay.ONE_DAY_MILLIS
            }
            val qrPayload = when {
                qrToPreserve != null -> qrToPreserve.payload
                hasActiveQr -> resolvedConfig?.activeQrPayload?.takeIf { it.isNotBlank() } ?: resolvedBld?.activeQrPayload
                else -> repository.relay.generateInvitationQr(
                    buildingId = bldId,
                    buildingName = input.buildingName.trim(),
                    token = resolvedRelayToken,
                    validDurationMillis = StoreAndForwardRelay.ONE_DAY_MILLIS
                )
            }
            val qrRelay = qrToPreserve?.relayToken?.takeIf { it.isNotBlank() } ?: resolvedRelayToken

            val updatedBld = (resolvedBld ?: BuildingEntity(
                id = bldId,
                name = input.buildingName.trim(),
                address = input.address.trim(),
                totalUnits = safeUnits,
                managerPhone = input.managerPhone.trim()
            )).copy(
                id = bldId,
                name = input.buildingName.trim(),
                address = input.address.trim(),
                totalUnits = safeUnits,
                totalFloors = safeFloors,
                totalAreaSqm = safeArea,
                managerName = input.managerName.trim(),
                managerPhone = input.managerPhone.trim(),
                rules = resolvedRules,
                chargeCalculationType = input.calculationFormula,
                baseCharge = input.baseAmount,
                ratePerSqm = input.ratePerSqm,
                ratePerPerson = input.ratePerPerson,
                relaySyncToken = resolvedRelayToken,
                activeQrPayload = qrPayload,
                qrGeneratedAt = qrGen,
                qrExpiresAt = qrExp,
                qrRelayToken = qrRelay,
                qrDescription = "کد QR دعوت معتبر ۲۴ ساعته",
                latitude = input.latitude,
                longitude = input.longitude,
                lastSyncTimestamp = now
            )
            repository.updateBuilding(updatedBld)

            val updatedConfig = BuildingConfigEntity(
                id = resolvedConfig?.id ?: "primary_building",
                domainBuildingId = bldId,
                buildingName = updatedBld.name,
                address = updatedBld.address,
                totalFloors = safeFloors,
                totalUnits = safeUnits,
                totalAreaSqm = safeArea,
                managerName = updatedBld.managerName,
                managerPhone = updatedBld.managerPhone,
                rules = resolvedRules,
                chargeCalculationType = input.calculationFormula,
                baseCharge = input.baseAmount,
                ratePerSqm = input.ratePerSqm,
                ratePerPerson = input.ratePerPerson,
                billingCycle = input.billingCycle,
                periodStartDate = updatedBld.periodStartDate,
                periodEndDate = updatedBld.periodEndDate,
                relaySyncToken = resolvedRelayToken,
                activeQrPayload = qrPayload,
                qrGeneratedAt = qrGen,
                qrExpiresAt = qrExp,
                qrRelayToken = qrRelay,
                qrDescription = "کد QR دعوت معتبر ۲۴ ساعته",
                isManagerOnline = repository.relay.isManagerOnline.value,
                lastSyncTimestamp = repository.relay.lastSyncTimestamp.value,
                updatedAt = now
            )
            repository.saveBuildingConfig(updatedConfig, updatedBld.latitude, updatedBld.longitude)

            val updatedRule = (resolvedRule ?: ChargeRuleEntity(buildingId = bldId)).copy(
                buildingId = bldId,
                calculationFormula = input.calculationFormula,
                baseAmount = input.baseAmount,
                ratePerSqm = input.ratePerSqm,
                ratePerPerson = input.ratePerPerson,
                billingCycle = input.billingCycle
            )
            repository.updateChargeRule(updatedRule)

            if (input.periodName.isNotBlank()) {
                if (currentPeriod != null) {
                    repository.updateFinancialPeriod(currentPeriod.copy(periodName = input.periodName.trim()))
                } else {
                    repository.createFinancialPeriod(
                        FinancialPeriodEntity(
                            buildingId = bldId,
                            periodName = input.periodName.trim(),
                            startDate = PersianDateUtil.todayJalali(),
                            endDate = updatedBld.periodEndDate,
                            status = "Open"
                        )
                    )
                }
            }

            val createdUnitsCount = if (input.autoCreateMissingUnits) {
                repository.ensureUnitsUpToCount(bldId, safeUnits, safeFloors, safeArea)
            } else {
                0
            }

            repository.recordAuditLog(
                buildingId = bldId,
                actionType = "BUILDING_INITIAL_SETUP_COMPLETED",
                description = "ثبت اولیه اطلاعات ساختمان «${updatedBld.name}» تکمیل شد ($safeUnits واحد، $safeFloors طبقه).",
                performedBy = updatedBld.managerName.ifBlank { "مدیر ساختمان" },
                details = "فرمول شارژ: ${input.calculationFormula} | واحدهای ایجادشده: $createdUnitsCount"
            )

            repository.authPreferences.setBuildingSetupCompleted(true)
            onSetupStateChange(true)
            onMessage(
                if (createdUnitsCount > 0) {
                    "اطلاعات «${updatedBld.name}» ثبت و $createdUnitsCount واحد جدید ایجاد شد."
                } else {
                    "اطلاعات اولیه ساختمان «${updatedBld.name}» با موفقیت ثبت شد."
                }
            )
        }
    }

    fun updateBuildingGpsLocation(currentBld: BuildingEntity?, latitude: Double, longitude: Double) {
        scope.launch {
            val bld = currentBld ?: repository.getPrimaryBuildingSnapshot() ?: return@launch
            repository.updateBuilding(bld.copy(latitude = latitude, longitude = longitude))
            onMessage("موقعیت مکانی ساختمان روی نقشه به‌روزرسانی شد.")
        }
    }

    fun updateUnitDetails(unit: UnitEntity) {
        scope.launch {
            repository.updateUnitAndSync(unit)
            onMessage("اطلاعات واحد ${unit.unitNumber} ذخیره و همگام شد.")
        }
    }

    fun deleteUnit(buildingId: String, unit: UnitEntity) {
        scope.launch {
            repository.deleteUnitLocalAndFirestore(buildingId, unit.id, unit.unitNumber)
            onMessage("واحد شماره ${unit.unitNumber} از سامانه حذف شد.")
        }
    }

    fun issueCycleCharges(buildingId: String, periodLabel: String) {
        scope.launch {
            val (count, total) = repository.issueCycleChargesForBuilding(buildingId, periodLabel)
            onMessage(
                if (count > 0) {
                    "شارژ دوره برای $count واحد فعال به مجموع %,d تومان صادر و به بدهی واحدها اضافه شد.".format(total)
                } else {
                    "هیچ واحد فعالی برای صدور شارژ دوره یافت نشد."
                }
            )
        }
    }
}
