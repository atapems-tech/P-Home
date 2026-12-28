package com.example.data.security

import android.content.Context
import com.example.util.PersianDateUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import kotlin.math.roundToLong

data class BuildingFinancePolicy(
    val bankName: String = "",
    val accountHolderName: String = "",
    val cardNumber: String = "",
    val iban: String = "",
    val paymentDueDayOfMonth: Int = 10,
    val lateFeeEnabled: Boolean = false,
    val lateFeePercent: Double = 2.0,
    val lateFeeGraceDays: Int = 3,
    val updatedAt: Long = 0L
) {
    fun hasBankInfo(): Boolean =
        cardNumber.isNotBlank() || iban.isNotBlank()

    fun normalizedCardDigits(): String =
        cardNumber.filter { it.isDigit() }.take(16)

    fun formattedCardNumber(): String {
        val digits = normalizedCardDigits()
        if (digits.isEmpty()) return ""
        return digits.chunked(4).joinToString("-")
    }

    fun normalizedIban(): String {
        val cleaned = iban.trim().uppercase().replace(" ", "").replace("-", "")
        if (cleaned.isEmpty()) return ""
        return if (cleaned.startsWith("IR")) cleaned else "IR$cleaned"
    }

    fun formattedIban(): String {
        val raw = normalizedIban()
        if (raw.isEmpty()) return ""
        return raw.chunked(4).joinToString(" ")
    }

    fun effectiveDeadlineDay(): Int = (paymentDueDayOfMonth.coerceIn(1, 29) + lateFeeGraceDays.coerceIn(0, 15)).coerceAtMost(30)

    fun isPastDue(currentJalaliDay: Int = PersianDateUtil.currentJalaliDate().day): Boolean =
        currentJalaliDay > paymentDueDayOfMonth.coerceIn(1, 29)

    fun isLateFeeTriggered(currentJalaliDay: Int = PersianDateUtil.currentJalaliDate().day): Boolean =
        lateFeeEnabled && lateFeePercent > 0.0 && currentJalaliDay > effectiveDeadlineDay()

    fun calculateLateFee(
        debtAmount: Long,
        currentJalaliDay: Int = PersianDateUtil.currentJalaliDate().day
    ): Long {
        if (debtAmount <= 0L || !isLateFeeTriggered(currentJalaliDay)) return 0L
        return (debtAmount * (lateFeePercent.coerceIn(0.0, 25.0) / 100.0)).roundToLong()
    }

    fun daysUntilDue(currentJalaliDay: Int = PersianDateUtil.currentJalaliDate().day): Int =
        paymentDueDayOfMonth.coerceIn(1, 29) - currentJalaliDay
}

/**
 * ذخیره محلی اطلاعات بانکی مدیر (شماره کارت و شبا)، مهلت پرداخت ماهانه و سیاست جریمه دیرکرد به تفکیک هر ساختمان
 */
class BuildingFinancePolicyStore(context: Context) {

    private val prefs = context.getSharedPreferences("parmis_finance_policy_prefs", Context.MODE_PRIVATE)
    private val _policyFlow = MutableStateFlow(BuildingFinancePolicy())
    val policyFlow: StateFlow<BuildingFinancePolicy> = _policyFlow.asStateFlow()

    @Volatile
    private var activeBuildingId: String = DEFAULT_KEY

    fun loadForBuilding(buildingId: String): BuildingFinancePolicy {
        val key = storageKey(buildingId)
        activeBuildingId = key
        val loaded = readPolicy(key)
        _policyFlow.value = loaded
        return loaded
    }

    fun getPolicy(buildingId: String): BuildingFinancePolicy = readPolicy(storageKey(buildingId))

    fun savePolicy(buildingId: String, policy: BuildingFinancePolicy): BuildingFinancePolicy {
        val clean = policy.copy(
            bankName = policy.bankName.trim().take(60),
            accountHolderName = policy.accountHolderName.trim().take(80),
            cardNumber = policy.normalizedCardDigits(),
            iban = policy.normalizedIban().take(26),
            paymentDueDayOfMonth = policy.paymentDueDayOfMonth.coerceIn(1, 29),
            lateFeePercent = policy.lateFeePercent.coerceIn(0.0, 25.0),
            lateFeeGraceDays = policy.lateFeeGraceDays.coerceIn(0, 15),
            updatedAt = if (policy.updatedAt > 0L) policy.updatedAt else System.currentTimeMillis()
        )
        val key = storageKey(buildingId)
        val json = JSONObject().apply {
            put("bankName", clean.bankName)
            put("accountHolderName", clean.accountHolderName)
            put("cardNumber", clean.cardNumber)
            put("iban", clean.iban)
            put("paymentDueDayOfMonth", clean.paymentDueDayOfMonth)
            put("lateFeeEnabled", clean.lateFeeEnabled)
            put("lateFeePercent", clean.lateFeePercent)
            put("lateFeeGraceDays", clean.lateFeeGraceDays)
            put("updatedAt", clean.updatedAt)
        }
        prefs.edit().putString(key, json.toString()).apply()
        if (key == activeBuildingId || buildingId.isBlank()) {
            _policyFlow.value = clean
        }
        return clean
    }

    fun applyRemotePolicy(buildingId: String, remote: BuildingFinancePolicy): Boolean {
        val local = getPolicy(buildingId)
        if (remote.updatedAt <= local.updatedAt && local.hasBankInfo()) return false
        savePolicy(buildingId, remote)
        return true
    }

    private fun readPolicy(key: String): BuildingFinancePolicy {
        val raw = prefs.getString(key, null) ?: return BuildingFinancePolicy()
        return try {
            val obj = JSONObject(raw)
            BuildingFinancePolicy(
                bankName = obj.optString("bankName", ""),
                accountHolderName = obj.optString("accountHolderName", ""),
                cardNumber = obj.optString("cardNumber", ""),
                iban = obj.optString("iban", ""),
                paymentDueDayOfMonth = obj.optInt("paymentDueDayOfMonth", 10).coerceIn(1, 29),
                lateFeeEnabled = obj.optBoolean("lateFeeEnabled", false),
                lateFeePercent = obj.optDouble("lateFeePercent", 2.0).coerceIn(0.0, 25.0),
                lateFeeGraceDays = obj.optInt("lateFeeGraceDays", 3).coerceIn(0, 15),
                updatedAt = obj.optLong("updatedAt", 0L)
            )
        } catch (_: Throwable) {
            BuildingFinancePolicy()
        }
    }

    private fun storageKey(buildingId: String): String =
        "policy_${buildingId.trim().ifBlank { DEFAULT_KEY }}"

    companion object {
        private const val DEFAULT_KEY = "default_building"
    }
}
