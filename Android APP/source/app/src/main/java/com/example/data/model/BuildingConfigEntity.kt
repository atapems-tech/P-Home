package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.sync.StoreAndForwardRelay
import java.util.UUID

/**
 * پیکربندی جامع ساختمان و متادیتای کد QR فعال جهت ذخیره‌سازی محلی پایدار در پایگاه داده Room.
 * مقادیر پیش‌فرض کاملاً خنثی و فاقد داده‌های نمایشی هستند تا پس از ثبت عملیاتی پر شوند.
 */
@Entity(tableName = "building_config")
data class BuildingConfigEntity(
    @PrimaryKey val id: String = "primary_building",
    val domainBuildingId: String = "",
    val buildingName: String = "",
    val address: String = "",
    val totalFloors: Int = 0,
    val totalUnits: Int = 0,
    val totalAreaSqm: Double = 0.0,
    val managerName: String = "",
    val managerPhone: String = "",
    val rules: String = "",
    val chargeCalculationType: String = "BY_AREA", // FIXED, BY_AREA, BY_PERSON_COUNT, COMPOSITE
    val baseCharge: Long = 0L,
    val ratePerSqm: Long = 0L,
    val ratePerPerson: Long = 0L,
    val billingCycle: String = "ماهانه",
    val periodStartDate: String = "",
    val periodEndDate: String = "",
    val relaySyncToken: String = "",

    // --- Active QR Code Metadata (Persisted across sessions) ---
    val activeQrPayload: String? = null,
    val qrGeneratedAt: Long = 0L,
    val qrExpiresAt: Long = 0L,
    val qrRelayToken: String = "",
    val qrDescription: String = "",

    // --- Relay, Connectivity & Audit State ---
    val isManagerOnline: Boolean = true,
    val lastSyncTimestamp: Long = 0L,
    val updatedAt: Long = 0L,
    val syncStatus: String = "PENDING_SYNC"
) {
    fun resolvedBuildingId(): String {
        return domainBuildingId.ifBlank { if (id == "primary_building") "" else id }
    }

    fun isQrActive(now: Long = System.currentTimeMillis()): Boolean {
        return !activeQrPayload.isNullOrBlank() && qrExpiresAt > now
    }

    fun qrRemainingMillis(now: Long = System.currentTimeMillis()): Long {
        return (qrExpiresAt - now).coerceAtLeast(0L)
    }

    fun toBuildingEntity(): BuildingEntity {
        val resolvedId = resolvedBuildingId().ifBlank { "bld-${UUID.randomUUID().toString().take(8)}" }
        return BuildingEntity(
            id = resolvedId,
            name = buildingName,
            address = address,
            totalUnits = totalUnits,
            totalAreaSqm = totalAreaSqm,
            managerPhone = managerPhone,
            rules = rules,
            relaySyncToken = relaySyncToken,
            totalFloors = totalFloors.coerceAtLeast(1),
            managerName = managerName,
            baseCharge = baseCharge,
            chargeCalculationType = chargeCalculationType,
            ratePerSqm = ratePerSqm,
            ratePerPerson = ratePerPerson,
            periodStartDate = periodStartDate,
            periodEndDate = periodEndDate,
            lastSyncTimestamp = lastSyncTimestamp,
            activeQrPayload = activeQrPayload,
            qrGeneratedAt = qrGeneratedAt,
            qrExpiresAt = qrExpiresAt,
            qrRelayToken = qrRelayToken,
            qrDescription = qrDescription
        )
    }

    fun toChargeRuleEntity(): ChargeRuleEntity {
        val resolvedId = resolvedBuildingId()
        return ChargeRuleEntity(
            id = if (resolvedId.isNotBlank()) "rule-$resolvedId" else "rule-primary",
            buildingId = resolvedId,
            calculationFormula = chargeCalculationType,
            baseAmount = baseCharge,
            ratePerSqm = ratePerSqm,
            ratePerPerson = ratePerPerson,
            billingCycle = billingCycle
        )
    }

    companion object {
        fun createDefault(
            relay: StoreAndForwardRelay = StoreAndForwardRelay(),
            buildingId: String = "primary_building",
            domainBuildingId: String = "bld-${UUID.randomUUID().toString().take(8)}",
            buildingName: String = "",
            address: String = "",
            managerName: String = "",
            managerPhone: String = ""
        ): BuildingConfigEntity {
            val now = System.currentTimeMillis()
            val token = if (buildingName.isNotBlank()) relay.generateUniqueInviteToken(domainBuildingId) else ""
            val expiresAt = if (buildingName.isNotBlank()) now + StoreAndForwardRelay.ONE_DAY_MILLIS else 0L
            val payload = if (buildingName.isNotBlank()) {
                relay.generateInvitationQr(
                    buildingId = domainBuildingId,
                    buildingName = buildingName,
                    token = token,
                    validDurationMillis = StoreAndForwardRelay.ONE_DAY_MILLIS
                )
            } else {
                null
            }
            return BuildingConfigEntity(
                id = buildingId,
                domainBuildingId = domainBuildingId,
                buildingName = buildingName,
                address = address,
                totalFloors = 0,
                totalUnits = 0,
                totalAreaSqm = 0.0,
                managerName = managerName,
                managerPhone = managerPhone,
                chargeCalculationType = "BY_AREA",
                baseCharge = 0L,
                ratePerSqm = 0L,
                ratePerPerson = 0L,
                billingCycle = "ماهانه",
                relaySyncToken = token,
                activeQrPayload = payload,
                qrGeneratedAt = if (payload != null) now else 0L,
                qrExpiresAt = expiresAt,
                qrRelayToken = token,
                qrDescription = if (payload != null) "کد QR دعوت معتبر ۲۴ ساعته" else "",
                isManagerOnline = true,
                lastSyncTimestamp = now,
                updatedAt = now
            )
        }
    }
}
