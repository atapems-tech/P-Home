package com.example.data.security

import android.content.Context
import com.example.data.model.RepairOrderEntity
import com.example.data.model.TechnicianEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * سیاست حاکمیت داده و کنترل دسترسی ساختمان (قابل‌تنظیم توسط مدیر)
 */
data class DataGovernancePolicy(
    val requireRegistrationFeeForOffers: Boolean = true,
    val requireRegistrationFeeForTechPhone: Boolean = true,
    val requireActiveOrderForTechPhone: Boolean = true,
    val registrationFeeAmount: Long = 500_000L,
    val postOrderContactGraceHours: Int = 48,
    val hideOtherUnitsPiiFromResidents: Boolean = true,
    val updatedAt: Long = 0L
)

/**
 * مجوز دسترسی واحد/کاربر پس از پرداخت و تأیید هزینه ثبت‌نام اولیه
 */
data class AccessEntitlement(
    val unitId: String,
    val userId: String = "",
    val registrationFeePaid: Boolean = false,
    val approvedAt: Long = 0L,
    val approvedBy: String = "",
    val paymentReceiptId: String = "",
    val updatedAt: Long = 0L
)

/**
 * مجوز موقت تماس با تکنسین بر اساس سفارش تعمیر فعال پذیرفته‌شده
 */
data class ContactGrant(
    val orderId: String,
    val unitId: String,
    val residentUid: String = "",
    val technicianId: String = "",
    val technicianName: String = "",
    val technicianPhone: String = "",
    val isActive: Boolean = false,
    val expiresAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    fun isValidAt(nowMs: Long = System.currentTimeMillis()): Boolean =
        isActive && (expiresAt <= 0L || nowMs <= expiresAt)
}

/**
 * مخزن محلی سیاست حاکمیت داده، مجوزهای ثبت‌نام پرداخت‌شده و مجوزهای موقت تماس به تفکیک هر ساختمان
 */
class DataGovernancePolicyStore(context: Context) {

    private val prefs = context.getSharedPreferences("phome_data_governance_prefs", Context.MODE_PRIVATE)

    private val _policyFlow = MutableStateFlow(DataGovernancePolicy())
    val policyFlow: StateFlow<DataGovernancePolicy> = _policyFlow.asStateFlow()

    private val _entitlementsFlow = MutableStateFlow<Map<String, AccessEntitlement>>(emptyMap())
    val entitlementsFlow: StateFlow<Map<String, AccessEntitlement>> = _entitlementsFlow.asStateFlow()

    private val _contactGrantsFlow = MutableStateFlow<Map<String, ContactGrant>>(emptyMap())
    val contactGrantsFlow: StateFlow<Map<String, ContactGrant>> = _contactGrantsFlow.asStateFlow()

    @Volatile
    private var activeBuildingId: String = DEFAULT_KEY

    fun loadForBuilding(buildingId: String): DataGovernancePolicy {
        val key = normalizeBuildingKey(buildingId)
        activeBuildingId = key
        val policy = readPolicy(key)
        _policyFlow.value = policy
        _entitlementsFlow.value = readEntitlements(key)
        _contactGrantsFlow.value = readContactGrants(key)
        return policy
    }

    fun getPolicy(buildingId: String): DataGovernancePolicy = readPolicy(normalizeBuildingKey(buildingId))

    fun getEntitlements(buildingId: String): Map<String, AccessEntitlement> =
        readEntitlements(normalizeBuildingKey(buildingId))

    fun getContactGrants(buildingId: String): Map<String, ContactGrant> =
        readContactGrants(normalizeBuildingKey(buildingId))

    fun savePolicy(buildingId: String, policy: DataGovernancePolicy): DataGovernancePolicy {
        val key = normalizeBuildingKey(buildingId)
        val clean = policy.copy(
            registrationFeeAmount = policy.registrationFeeAmount.coerceIn(0L, 100_000_000L),
            postOrderContactGraceHours = policy.postOrderContactGraceHours.coerceIn(0, 720),
            updatedAt = if (policy.updatedAt > 0L) policy.updatedAt else System.currentTimeMillis()
        )
        val json = JSONObject().apply {
            put("requireRegistrationFeeForOffers", clean.requireRegistrationFeeForOffers)
            put("requireRegistrationFeeForTechPhone", clean.requireRegistrationFeeForTechPhone)
            put("requireActiveOrderForTechPhone", clean.requireActiveOrderForTechPhone)
            put("registrationFeeAmount", clean.registrationFeeAmount)
            put("postOrderContactGraceHours", clean.postOrderContactGraceHours)
            put("hideOtherUnitsPiiFromResidents", clean.hideOtherUnitsPiiFromResidents)
            put("updatedAt", clean.updatedAt)
        }
        prefs.edit().putString(policyKey(key), json.toString()).apply()
        if (key == activeBuildingId || buildingId.isBlank()) {
            _policyFlow.value = clean
        }
        return clean
    }

    fun applyRemotePolicy(buildingId: String, remote: DataGovernancePolicy): Boolean {
        val local = getPolicy(buildingId)
        if (remote.updatedAt <= local.updatedAt && local.updatedAt > 0L) return false
        savePolicy(buildingId, remote)
        return true
    }

    fun setEntitlement(
        buildingId: String,
        unitId: String,
        registrationFeePaid: Boolean,
        approvedBy: String = "مدیر ساختمان",
        paymentReceiptId: String = "",
        userId: String = ""
    ): AccessEntitlement {
        val now = System.currentTimeMillis()
        val entry = AccessEntitlement(
            unitId = unitId.trim(),
            userId = userId.trim(),
            registrationFeePaid = registrationFeePaid,
            approvedAt = if (registrationFeePaid) now else 0L,
            approvedBy = approvedBy.trim(),
            paymentReceiptId = paymentReceiptId.trim(),
            updatedAt = now
        )
        val key = normalizeBuildingKey(buildingId)
        val map = readEntitlements(key).toMutableMap()
        if (entry.unitId.isNotBlank()) {
            map[entry.unitId] = entry
            writeEntitlements(key, map)
        }
        return entry
    }

    fun applyRemoteEntitlement(buildingId: String, remote: AccessEntitlement): Boolean {
        if (remote.unitId.isBlank()) return false
        val key = normalizeBuildingKey(buildingId)
        val map = readEntitlements(key).toMutableMap()
        val local = map[remote.unitId]
        if (local != null && remote.updatedAt <= local.updatedAt && local.updatedAt > 0L) return false
        map[remote.unitId] = remote
        writeEntitlements(key, map)
        return true
    }

    fun bulkApproveUnits(
        buildingId: String,
        unitIds: List<String>,
        approvedBy: String = "مدیر ساختمان"
    ): List<AccessEntitlement> {
        val key = normalizeBuildingKey(buildingId)
        val now = System.currentTimeMillis()
        val map = readEntitlements(key).toMutableMap()
        val updated = mutableListOf<AccessEntitlement>()
        unitIds.filter { it.isNotBlank() }.distinct().forEach { unitId ->
            val current = map[unitId]
            if (current?.registrationFeePaid != true) {
                val entry = AccessEntitlement(
                    unitId = unitId,
                    userId = current?.userId.orEmpty(),
                    registrationFeePaid = true,
                    approvedAt = now,
                    approvedBy = approvedBy,
                    paymentReceiptId = current?.paymentReceiptId.orEmpty().ifBlank { "BULK_APPROVED" },
                    updatedAt = now
                )
                map[unitId] = entry
                updated.add(entry)
            }
        }
        if (updated.isNotEmpty()) {
            writeEntitlements(key, map)
        }
        return updated
    }

    fun upsertContactGrant(buildingId: String, grant: ContactGrant): ContactGrant {
        val key = normalizeBuildingKey(buildingId)
        val map = readContactGrants(key).toMutableMap()
        if (grant.orderId.isNotBlank()) {
            map[grant.orderId] = grant
            writeContactGrants(key, map)
        }
        return grant
    }

    fun applyRemoteContactGrant(buildingId: String, remote: ContactGrant): Boolean {
        if (remote.orderId.isBlank()) return false
        val key = normalizeBuildingKey(buildingId)
        val map = readContactGrants(key).toMutableMap()
        val local = map[remote.orderId]
        if (local != null && remote.updatedAt <= local.updatedAt && local.updatedAt > 0L) return false
        map[remote.orderId] = remote
        writeContactGrants(key, map)
        return true
    }

    fun syncContactGrantsFromOrders(
        buildingId: String,
        orders: List<RepairOrderEntity>,
        technicians: List<TechnicianEntity>,
        policy: DataGovernancePolicy,
        nowMs: Long = System.currentTimeMillis()
    ): List<ContactGrant> {
        val key = normalizeBuildingKey(buildingId)
        val currentMap = readContactGrants(key).toMutableMap()
        val changed = mutableListOf<ContactGrant>()

        orders.forEach { order ->
            val (eligible, expiresAt) = DataAccessPolicyEngine.evaluateOrderContactGrantWindow(order, policy, nowMs)
            val matchedTech = technicians.firstOrNull {
                DataAccessPolicyEngine.matchesTechnicianAndOrder(it, order)
            }
            val existing = currentMap[order.id]
            val shouldUpdate = existing == null ||
                existing.isActive != eligible ||
                existing.expiresAt != expiresAt ||
                existing.technicianId != (matchedTech?.id ?: existing.technicianId)

            if (shouldUpdate) {
                val updated = ContactGrant(
                    orderId = order.id,
                    unitId = order.unitId,
                    residentUid = existing?.residentUid.orEmpty(),
                    technicianId = matchedTech?.id.orEmpty(),
                    technicianName = order.technicianName.ifBlank { matchedTech?.fullName.orEmpty() },
                    technicianPhone = order.technicianPhone.ifBlank { matchedTech?.phoneNumber.orEmpty() },
                    isActive = eligible,
                    expiresAt = expiresAt,
                    updatedAt = nowMs
                )
                currentMap[order.id] = updated
                changed.add(updated)
            }
        }

        if (changed.isNotEmpty()) {
            writeContactGrants(key, currentMap)
        }
        return changed
    }

    /**
     * پاک‌سازی حافظه موقت مجوزها هنگام خروج از حساب یا تعویض نقش/واحد
     */
    fun clearSessionCache() {
        _entitlementsFlow.value = emptyMap()
        _contactGrantsFlow.value = emptyMap()
    }

    private fun readPolicy(key: String): DataGovernancePolicy {
        val raw = prefs.getString(policyKey(key), null) ?: return DataGovernancePolicy()
        return try {
            val obj = JSONObject(raw)
            DataGovernancePolicy(
                requireRegistrationFeeForOffers = obj.optBoolean("requireRegistrationFeeForOffers", true),
                requireRegistrationFeeForTechPhone = obj.optBoolean("requireRegistrationFeeForTechPhone", true),
                requireActiveOrderForTechPhone = obj.optBoolean("requireActiveOrderForTechPhone", true),
                registrationFeeAmount = obj.optLong("registrationFeeAmount", 500_000L).coerceIn(0L, 100_000_000L),
                postOrderContactGraceHours = obj.optInt("postOrderContactGraceHours", 48).coerceIn(0, 720),
                hideOtherUnitsPiiFromResidents = obj.optBoolean("hideOtherUnitsPiiFromResidents", true),
                updatedAt = obj.optLong("updatedAt", 0L)
            )
        } catch (_: Throwable) {
            DataGovernancePolicy()
        }
    }

    private fun readEntitlements(key: String): Map<String, AccessEntitlement> {
        val raw = prefs.getString(entitlementsKey(key), null) ?: return emptyMap()
        return try {
            val arr = JSONArray(raw)
            val result = linkedMapOf<String, AccessEntitlement>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val unitId = obj.optString("unitId", "")
                if (unitId.isBlank()) continue
                result[unitId] = AccessEntitlement(
                    unitId = unitId,
                    userId = obj.optString("userId", ""),
                    registrationFeePaid = obj.optBoolean("registrationFeePaid", false),
                    approvedAt = obj.optLong("approvedAt", 0L),
                    approvedBy = obj.optString("approvedBy", ""),
                    paymentReceiptId = obj.optString("paymentReceiptId", ""),
                    updatedAt = obj.optLong("updatedAt", 0L)
                )
            }
            result
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private fun writeEntitlements(key: String, map: Map<String, AccessEntitlement>) {
        val arr = JSONArray()
        map.values.forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("unitId", entry.unitId)
                    put("userId", entry.userId)
                    put("registrationFeePaid", entry.registrationFeePaid)
                    put("approvedAt", entry.approvedAt)
                    put("approvedBy", entry.approvedBy)
                    put("paymentReceiptId", entry.paymentReceiptId)
                    put("updatedAt", entry.updatedAt)
                }
            )
        }
        prefs.edit().putString(entitlementsKey(key), arr.toString()).apply()
        if (key == activeBuildingId) {
            _entitlementsFlow.value = map.toMap()
        }
    }

    private fun readContactGrants(key: String): Map<String, ContactGrant> {
        val raw = prefs.getString(grantsKey(key), null) ?: return emptyMap()
        return try {
            val arr = JSONArray(raw)
            val result = linkedMapOf<String, ContactGrant>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val orderId = obj.optString("orderId", "")
                if (orderId.isBlank()) continue
                result[orderId] = ContactGrant(
                    orderId = orderId,
                    unitId = obj.optString("unitId", ""),
                    residentUid = obj.optString("residentUid", ""),
                    technicianId = obj.optString("technicianId", ""),
                    technicianName = obj.optString("technicianName", ""),
                    technicianPhone = obj.optString("technicianPhone", ""),
                    isActive = obj.optBoolean("isActive", false),
                    expiresAt = obj.optLong("expiresAt", 0L),
                    updatedAt = obj.optLong("updatedAt", 0L)
                )
            }
            result
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private fun writeContactGrants(key: String, map: Map<String, ContactGrant>) {
        val arr = JSONArray()
        map.values.forEach { grant ->
            arr.put(
                JSONObject().apply {
                    put("orderId", grant.orderId)
                    put("unitId", grant.unitId)
                    put("residentUid", grant.residentUid)
                    put("technicianId", grant.technicianId)
                    put("technicianName", grant.technicianName)
                    put("technicianPhone", grant.technicianPhone)
                    put("isActive", grant.isActive)
                    put("expiresAt", grant.expiresAt)
                    put("updatedAt", grant.updatedAt)
                }
            )
        }
        prefs.edit().putString(grantsKey(key), arr.toString()).apply()
        if (key == activeBuildingId) {
            _contactGrantsFlow.value = map.toMap()
        }
    }

    private fun normalizeBuildingKey(buildingId: String): String =
        buildingId.trim().ifBlank { DEFAULT_KEY }

    private fun policyKey(key: String): String = "governance_policy_$key"
    private fun entitlementsKey(key: String): String = "access_entitlements_$key"
    private fun grantsKey(key: String): String = "contact_grants_$key"

    companion object {
        private const val DEFAULT_KEY = "default_building"
    }
}
