package com.example.data.repository

import android.content.Context
import com.example.util.PersianDateUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToLong

data class RecurringExpenseTemplate(
    val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val title: String,
    val category: String = "FACILITIES",
    val defaultAmount: Long,
    val vendorName: String = "",
    val note: String = "",
    val lastIssuedJalaliMonth: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun isIssuedForMonth(monthKey: String = PersianDateUtil.currentJalaliMonthKey()): Boolean =
        lastIssuedJalaliMonth.isNotBlank() && lastIssuedJalaliMonth == monthKey
}

data class UnitDebtSplit(
    val unitId: String,
    val ownerDebt: Long = 0L,
    val tenantDebt: Long = 0L,
    val ownerName: String = "",
    val tenantName: String = "",
    val ownerPhone: String = "",
    val ownerNationalId: String = "",
    val ownershipSharePercent: Double = 100.0,
    val tenantPhone: String = "",
    val occupancyType: String = OCCUPANCY_OWNER_RESIDENT,
    val parkingCount: Int = 0,
    val storageUnitNumber: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    val totalSplitDebt: Long get() = (ownerDebt.coerceAtLeast(0L) + tenantDebt.coerceAtLeast(0L))
    fun hasSplit(): Boolean = ownerDebt > 0L || tenantDebt > 0L || ownerName.isNotBlank() || tenantName.isNotBlank()
    fun hasOwnerProfile(): Boolean = ownerName.isNotBlank() ||
        ownerPhone.isNotBlank() ||
        ownerNationalId.isNotBlank() ||
        tenantName.isNotBlank() ||
        tenantPhone.isNotBlank() ||
        parkingCount > 0 ||
        storageUnitNumber.isNotBlank() ||
        notes.isNotBlank() ||
        occupancyType != OCCUPANCY_OWNER_RESIDENT ||
        ownershipSharePercent != 100.0

    companion object {
        const val OCCUPANCY_OWNER_RESIDENT = "OWNER_RESIDENT"
        const val OCCUPANCY_TENANT = "TENANT"
        const val OCCUPANCY_VACANT = "VACANT"
    }
}

data class ReserveFundSettings(
    val allocationPercent: Double = 15.0,
    val targetAmount: Long = 0L,
    val openingReserveBalance: Long = 0L,
    val manualAdjustment: Long = 0L,
    val lastChargeIssuedMonth: String = "",
    val lastLateFeeAppliedMonth: String = "",
    val updatedAt: Long = 0L
) {
    fun computeReserveBalance(totalFundBalance: Long): Long {
        val base = totalFundBalance.coerceAtLeast(0L)
        val allocated = (base * (allocationPercent.coerceIn(0.0, 80.0) / 100.0)).roundToLong()
        return (allocated + openingReserveBalance + manualAdjustment).coerceAtLeast(0L)
    }

    fun computeOperatingBalance(totalFundBalance: Long): Long =
        totalFundBalance - computeReserveBalance(totalFundBalance)

    fun reserveProgress(totalFundBalance: Long): Float {
        if (targetAmount <= 0L) return 0f
        return (computeReserveBalance(totalFundBalance).toFloat() / targetAmount.toFloat()).coerceIn(0f, 1f)
    }

    fun needsMonthlyCharge(monthKey: String = PersianDateUtil.currentJalaliMonthKey()): Boolean =
        lastChargeIssuedMonth != monthKey

    fun needsMonthlyLateFee(monthKey: String = PersianDateUtil.currentJalaliMonthKey()): Boolean =
        lastLateFeeAppliedMonth != monthKey
}

/**
 * ذخیره واکنش‌گرا و قابل همگام‌سازی ابری برای:
 * - الگوهای هزینه‌های ثابت ماهانه
 * - تفکیک بدهی مالک و مستاجر
 * - تنظیمات تفکیک صندوق جاری از صندوق عمرانی و ذخیره ساختمان
 */
class AccountingEnhancementsStore(context: Context) {

    private val prefs = context.getSharedPreferences("parmis_accounting_enhancements_prefs", Context.MODE_PRIVATE)

    private val _templates = MutableStateFlow<List<RecurringExpenseTemplate>>(emptyList())
    val templates: StateFlow<List<RecurringExpenseTemplate>> = _templates.asStateFlow()

    private val _debtSplits = MutableStateFlow<Map<String, UnitDebtSplit>>(emptyMap())
    val debtSplits: StateFlow<Map<String, UnitDebtSplit>> = _debtSplits.asStateFlow()

    private val _reserveFund = MutableStateFlow(ReserveFundSettings())
    val reserveFund: StateFlow<ReserveFundSettings> = _reserveFund.asStateFlow()

    @Volatile
    private var activeBuildingId: String = DEFAULT_BLD

    fun loadForBuilding(buildingId: String) {
        val key = buildingId.trim().ifBlank { DEFAULT_BLD }
        activeBuildingId = key
        _templates.value = readTemplates(key)
        _debtSplits.value = readDebtSplits(key)
        _reserveFund.value = readReserveFund(key)
    }

    // --- Recurring Expense Templates ---
    fun addTemplate(
        buildingId: String,
        title: String,
        category: String,
        defaultAmount: Long,
        vendorName: String = "",
        note: String = ""
    ): RecurringExpenseTemplate? {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank() || defaultAmount <= 0L) return null
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val template = RecurringExpenseTemplate(
            buildingId = key,
            title = cleanTitle.take(120),
            category = category.ifBlank { "FACILITIES" },
            defaultAmount = defaultAmount,
            vendorName = vendorName.trim().take(80),
            note = note.trim().take(300),
            updatedAt = System.currentTimeMillis()
        )
        val updated = listOf(template) + readTemplates(key)
        saveTemplates(key, updated)
        if (key == activeBuildingId) _templates.value = updated
        return template
    }

    fun deleteTemplate(buildingId: String, templateId: String) {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val updated = readTemplates(key).filterNot { it.id == templateId }
        saveTemplates(key, updated)
        if (key == activeBuildingId) _templates.value = updated
    }

    fun markTemplateIssued(
        buildingId: String,
        templateId: String,
        jalaliMonthKey: String = PersianDateUtil.currentJalaliMonthKey()
    ): RecurringExpenseTemplate? {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        var issued: RecurringExpenseTemplate? = null
        val now = System.currentTimeMillis()
        val updated = readTemplates(key).map { item ->
            if (item.id == templateId) {
                item.copy(lastIssuedJalaliMonth = jalaliMonthKey, updatedAt = now).also { issued = it }
            } else item
        }
        saveTemplates(key, updated)
        if (key == activeBuildingId) _templates.value = updated
        return issued
    }

    fun mergeRemoteTemplates(buildingId: String, remoteTemplates: List<RecurringExpenseTemplate>) {
        if (remoteTemplates.isEmpty()) return
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val map = readTemplates(key).associateBy { it.id }.toMutableMap()
        remoteTemplates.forEach { remote ->
            val existing = map[remote.id]
            if (existing == null || remote.updatedAt >= existing.updatedAt) {
                map[remote.id] = remote
            }
        }
        val merged = map.values.sortedByDescending { it.updatedAt }
        saveTemplates(key, merged)
        if (key == activeBuildingId) _templates.value = merged
    }

    // --- Owner / Tenant Debt Split ---
    fun saveDebtSplit(buildingId: String, split: UnitDebtSplit): UnitDebtSplit {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val allowedOccupancy = when (split.occupancyType) {
            UnitDebtSplit.OCCUPANCY_TENANT, UnitDebtSplit.OCCUPANCY_VACANT -> split.occupancyType
            else -> UnitDebtSplit.OCCUPANCY_OWNER_RESIDENT
        }
        val clean = split.copy(
            ownerDebt = split.ownerDebt.coerceAtLeast(0L),
            tenantDebt = split.tenantDebt.coerceAtLeast(0L),
            ownerName = split.ownerName.trim().take(80),
            tenantName = split.tenantName.trim().take(80),
            ownerPhone = split.ownerPhone.trim().take(24),
            ownerNationalId = split.ownerNationalId.trim().take(16),
            ownershipSharePercent = split.ownershipSharePercent.coerceIn(0.0, 100.0),
            tenantPhone = split.tenantPhone.trim().take(24),
            occupancyType = allowedOccupancy,
            parkingCount = split.parkingCount.coerceIn(0, 20),
            storageUnitNumber = split.storageUnitNumber.trim().take(32),
            notes = split.notes.trim().take(400),
            updatedAt = if (split.updatedAt > 0L) split.updatedAt else System.currentTimeMillis()
        )
        val map = readDebtSplits(key).toMutableMap()
        map[clean.unitId] = clean
        saveDebtSplits(key, map)
        if (key == activeBuildingId) _debtSplits.value = map
        return clean
    }

    fun getDebtSplit(buildingId: String, unitId: String): UnitDebtSplit? {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        return readDebtSplits(key)[unitId]
    }

    fun mergeRemoteDebtSplits(buildingId: String, remoteSplits: Map<String, UnitDebtSplit>) {
        if (remoteSplits.isEmpty()) return
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val map = readDebtSplits(key).toMutableMap()
        remoteSplits.forEach { (unitId, remote) ->
            val existing = map[unitId]
            if (existing == null || remote.updatedAt >= existing.updatedAt) {
                map[unitId] = remote
            }
        }
        saveDebtSplits(key, map)
        if (key == activeBuildingId) _debtSplits.value = map
    }

    // --- Reserve / Capital Fund & Monthly Automation Tracking ---
    fun saveReserveFund(buildingId: String, settings: ReserveFundSettings): ReserveFundSettings {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val clean = settings.copy(
            allocationPercent = settings.allocationPercent.coerceIn(0.0, 80.0),
            targetAmount = settings.targetAmount.coerceAtLeast(0L),
            openingReserveBalance = settings.openingReserveBalance.coerceAtLeast(0L),
            updatedAt = if (settings.updatedAt > 0L) settings.updatedAt else System.currentTimeMillis()
        )
        val obj = JSONObject().apply {
            put("allocationPercent", clean.allocationPercent)
            put("targetAmount", clean.targetAmount)
            put("openingReserveBalance", clean.openingReserveBalance)
            put("manualAdjustment", clean.manualAdjustment)
            put("lastChargeIssuedMonth", clean.lastChargeIssuedMonth)
            put("lastLateFeeAppliedMonth", clean.lastLateFeeAppliedMonth)
            put("updatedAt", clean.updatedAt)
        }
        prefs.edit().putString("reserve_$key", obj.toString()).apply()
        if (key == activeBuildingId) _reserveFund.value = clean
        return clean
    }

    fun getReserveFund(buildingId: String): ReserveFundSettings =
        readReserveFund(buildingId.trim().ifBlank { activeBuildingId })

    fun applyRemoteReserveFund(buildingId: String, remote: ReserveFundSettings): Boolean {
        val local = getReserveFund(buildingId)
        if (remote.updatedAt <= local.updatedAt && local.updatedAt > 0L) return false
        saveReserveFund(buildingId, remote)
        return true
    }

    fun markMonthlyChargeIssued(
        buildingId: String,
        monthKey: String = PersianDateUtil.currentJalaliMonthKey()
    ): ReserveFundSettings {
        val current = getReserveFund(buildingId)
        return saveReserveFund(
            buildingId,
            current.copy(lastChargeIssuedMonth = monthKey, updatedAt = System.currentTimeMillis())
        )
    }

    fun markLateFeesApplied(
        buildingId: String,
        monthKey: String = PersianDateUtil.currentJalaliMonthKey()
    ): ReserveFundSettings {
        val current = getReserveFund(buildingId)
        return saveReserveFund(
            buildingId,
            current.copy(lastLateFeeAppliedMonth = monthKey, updatedAt = System.currentTimeMillis())
        )
    }

    private fun readReserveFund(key: String): ReserveFundSettings {
        val raw = prefs.getString("reserve_$key", null) ?: return ReserveFundSettings()
        return try {
            val o = JSONObject(raw)
            ReserveFundSettings(
                allocationPercent = o.optDouble("allocationPercent", 15.0).coerceIn(0.0, 80.0),
                targetAmount = o.optLong("targetAmount", 0L).coerceAtLeast(0L),
                openingReserveBalance = o.optLong("openingReserveBalance", 0L).coerceAtLeast(0L),
                manualAdjustment = o.optLong("manualAdjustment", 0L),
                lastChargeIssuedMonth = o.optString("lastChargeIssuedMonth", ""),
                lastLateFeeAppliedMonth = o.optString("lastLateFeeAppliedMonth", ""),
                updatedAt = o.optLong("updatedAt", 0L)
            )
        } catch (_: Throwable) {
            ReserveFundSettings()
        }
    }

    private fun readTemplates(key: String): List<RecurringExpenseTemplate> {
        val raw = prefs.getString("templates_$key", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        RecurringExpenseTemplate(
                            id = o.getString("id"),
                            buildingId = o.optString("buildingId", key),
                            title = o.getString("title"),
                            category = o.optString("category", "FACILITIES"),
                            defaultAmount = o.optLong("defaultAmount", 0L),
                            vendorName = o.optString("vendorName", ""),
                            note = o.optString("note", ""),
                            lastIssuedJalaliMonth = o.optString("lastIssuedJalaliMonth", ""),
                            updatedAt = o.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveTemplates(key: String, list: List<RecurringExpenseTemplate>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("buildingId", t.buildingId)
                put("title", t.title)
                put("category", t.category)
                put("defaultAmount", t.defaultAmount)
                put("vendorName", t.vendorName)
                put("note", t.note)
                put("lastIssuedJalaliMonth", t.lastIssuedJalaliMonth)
                put("updatedAt", t.updatedAt)
            })
        }
        prefs.edit().putString("templates_$key", arr.toString()).apply()
    }

    private fun readDebtSplits(key: String): Map<String, UnitDebtSplit> {
        val raw = prefs.getString("splits_$key", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val unitId = keys.next()
                    val o = obj.getJSONObject(unitId)
                    put(
                        unitId,
                        UnitDebtSplit(
                            unitId = unitId,
                            ownerDebt = o.optLong("ownerDebt", 0L),
                            tenantDebt = o.optLong("tenantDebt", 0L),
                            ownerName = o.optString("ownerName", ""),
                            tenantName = o.optString("tenantName", ""),
                            ownerPhone = o.optString("ownerPhone", ""),
                            ownerNationalId = o.optString("ownerNationalId", ""),
                            ownershipSharePercent = o.optDouble("ownershipSharePercent", 100.0).coerceIn(0.0, 100.0),
                            tenantPhone = o.optString("tenantPhone", ""),
                            occupancyType = o.optString("occupancyType", UnitDebtSplit.OCCUPANCY_OWNER_RESIDENT),
                            parkingCount = o.optInt("parkingCount", 0).coerceIn(0, 20),
                            storageUnitNumber = o.optString("storageUnitNumber", ""),
                            notes = o.optString("notes", ""),
                            updatedAt = o.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private fun saveDebtSplits(key: String, map: Map<String, UnitDebtSplit>) {
        val obj = JSONObject()
        map.forEach { (unitId, split) ->
            obj.put(unitId, JSONObject().apply {
                put("ownerDebt", split.ownerDebt)
                put("tenantDebt", split.tenantDebt)
                put("ownerName", split.ownerName)
                put("tenantName", split.tenantName)
                put("ownerPhone", split.ownerPhone)
                put("ownerNationalId", split.ownerNationalId)
                put("ownershipSharePercent", split.ownershipSharePercent)
                put("tenantPhone", split.tenantPhone)
                put("occupancyType", split.occupancyType)
                put("parkingCount", split.parkingCount)
                put("storageUnitNumber", split.storageUnitNumber)
                put("notes", split.notes)
                put("updatedAt", split.updatedAt)
            })
        }
        prefs.edit().putString("splits_$key", obj.toString()).apply()
    }

    companion object {
        private const val DEFAULT_BLD = "default_building"
    }
}
