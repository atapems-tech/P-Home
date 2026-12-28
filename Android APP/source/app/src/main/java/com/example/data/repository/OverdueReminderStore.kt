package com.example.data.repository

import android.content.Context
import com.example.util.PersianDateUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ReminderChannel(val code: String, val persianLabel: String) {
    IN_APP_MESSAGE("IN_APP_MESSAGE", "پیام درون‌برنامه‌ای"),
    LOCAL_NOTIFICATION("LOCAL_NOTIFICATION", "اعلان گوشی"),
    SMS_INTENT("SMS_INTENT", "پیامک تکی"),
    BULK_SMS("BULK_SMS", "پیامک گروهی");

    companion object {
        fun fromCode(code: String): ReminderChannel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: IN_APP_MESSAGE
    }
}

enum class ReminderTriggerType(val code: String, val persianLabel: String) {
    AUTO("AUTO", "خودکار"),
    MANUAL("MANUAL", "دستی");

    companion object {
        fun fromCode(code: String): ReminderTriggerType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: MANUAL
    }
}

enum class ReminderDispatchStatus(val code: String, val persianLabel: String) {
    SENT("SENT", "ارسال شد"),
    QUEUED_SMS("QUEUED_SMS", "باز شده در پیامک"),
    SKIPPED("SKIPPED", "رد شده");

    companion object {
        fun fromCode(code: String): ReminderDispatchStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SENT
    }
}

data class OverdueReminderRule(
    val enabled: Boolean = true,
    val sendInAppMessage: Boolean = true,
    val sendLocalNotification: Boolean = true,
    val enableSmsQueue: Boolean = true,
    val minDebtThreshold: Long = 100_000L,
    val repeatIntervalDays: Int = 7,
    val startDaysAfterDue: Int = 0,
    val includeLateFeeEstimate: Boolean = true,
    val includeRecentBuildingExpenses: Boolean = true,
    val includeBankInfo: Boolean = true,
    val targetSplitOwnerAndTenant: Boolean = true,
    val customNote: String = "",
    val lastAutoRunTimestamp: Long = 0L,
    val updatedAt: Long = 0L
) {
    val cooldownMillis: Long
        get() = repeatIntervalDays.coerceIn(1, 60).toLong() * 24L * 60L * 60L * 1000L

    val isAnyChannelEnabled: Boolean
        get() = sendInAppMessage || sendLocalNotification || enableSmsQueue

    val isAnyAutoChannelEnabled: Boolean
        get() = sendInAppMessage || sendLocalNotification

    fun normalized(): OverdueReminderRule = copy(
        minDebtThreshold = minDebtThreshold.coerceAtLeast(0L),
        repeatIntervalDays = repeatIntervalDays.coerceIn(1, 60),
        startDaysAfterDue = startDaysAfterDue.coerceIn(0, 20),
        customNote = customNote.trim().take(280)
    )

    companion object {
        val INTERVAL_OPTIONS_DAYS = listOf(3, 5, 7, 14, 30)
        val START_DELAY_OPTIONS_DAYS = listOf(0, 1, 2, 3, 5, 7)
    }
}

data class ReminderLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val unitId: String,
    val unitNumber: Int,
    val recipientName: String,
    val recipientPhone: String = "",
    val channel: ReminderChannel,
    val amountDue: Long,
    val lateFeeAmount: Long = 0L,
    val includedExpensesTotal: Long = 0L,
    val messagePreview: String,
    val triggerType: ReminderTriggerType,
    val status: ReminderDispatchStatus = ReminderDispatchStatus.SENT,
    val jalaliDateTime: String = PersianDateUtil.nowJalaliDateTime(),
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * ذخیره واکنش‌گرا برای قوانین یادآور خودکار بدهی شارژ و هزینه‌های ساختمان و تاریخچه ارسال‌ها
 */
class OverdueReminderStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _rule = MutableStateFlow(OverdueReminderRule())
    val rule: StateFlow<OverdueReminderRule> = _rule.asStateFlow()

    private val _logs = MutableStateFlow<List<ReminderLogEntry>>(emptyList())
    val logs: StateFlow<List<ReminderLogEntry>> = _logs.asStateFlow()

    @Volatile
    private var activeBuildingId: String = DEFAULT_BLD

    fun loadForBuilding(buildingId: String) {
        val key = normalizeKey(buildingId)
        activeBuildingId = key
        _rule.value = readRule(key)
        _logs.value = readLogs(key)
    }

    fun getRule(buildingId: String): OverdueReminderRule = readRule(normalizeKey(buildingId))

    fun saveRule(buildingId: String, rule: OverdueReminderRule): OverdueReminderRule {
        val key = normalizeKey(buildingId)
        val clean = rule.normalized().copy(
            updatedAt = if (rule.updatedAt > 0L) rule.updatedAt else System.currentTimeMillis()
        )
        val obj = JSONObject().apply {
            put("enabled", clean.enabled)
            put("sendInAppMessage", clean.sendInAppMessage)
            put("sendLocalNotification", clean.sendLocalNotification)
            put("enableSmsQueue", clean.enableSmsQueue)
            put("minDebtThreshold", clean.minDebtThreshold)
            put("repeatIntervalDays", clean.repeatIntervalDays)
            put("startDaysAfterDue", clean.startDaysAfterDue)
            put("includeLateFeeEstimate", clean.includeLateFeeEstimate)
            put("includeRecentBuildingExpenses", clean.includeRecentBuildingExpenses)
            put("includeBankInfo", clean.includeBankInfo)
            put("targetSplitOwnerAndTenant", clean.targetSplitOwnerAndTenant)
            put("customNote", clean.customNote)
            put("lastAutoRunTimestamp", clean.lastAutoRunTimestamp)
            put("updatedAt", clean.updatedAt)
        }
        prefs.edit().putString("rule_$key", obj.toString()).apply()
        if (key == activeBuildingId) _rule.value = clean
        return clean
    }

    fun markAutoRunCompleted(buildingId: String, timestamp: Long = System.currentTimeMillis()): OverdueReminderRule {
        val key = normalizeKey(buildingId)
        val updated = readRule(key).copy(
            lastAutoRunTimestamp = timestamp,
            updatedAt = timestamp
        )
        return saveRule(key, updated)
    }

    fun getLogs(buildingId: String): List<ReminderLogEntry> = readLogs(normalizeKey(buildingId))

    fun recordLog(buildingId: String, entry: ReminderLogEntry): ReminderLogEntry {
        recordLogsBatch(buildingId, listOf(entry))
        return entry
    }

    fun recordLogsBatch(buildingId: String, entries: List<ReminderLogEntry>) {
        if (entries.isEmpty()) return
        val key = normalizeKey(buildingId)
        val normalized = entries.map { it.copy(buildingId = key) }
        val updated = (normalized + readLogs(key))
            .sortedByDescending { it.timestamp }
            .take(MAX_LOGS)
        saveLogs(key, updated)
        if (key == activeBuildingId) _logs.value = updated
    }

    fun clearLogs(buildingId: String) {
        val key = normalizeKey(buildingId)
        prefs.edit().remove("logs_$key").apply()
        if (key == activeBuildingId) _logs.value = emptyList()
    }

    fun lastSentTimestampForUnit(
        buildingId: String,
        unitId: String,
        channel: ReminderChannel? = null
    ): Long {
        if (unitId.isBlank()) return 0L
        return readLogs(normalizeKey(buildingId))
            .asSequence()
            .filter { it.unitId == unitId && it.status != ReminderDispatchStatus.SKIPPED }
            .filter { channel == null || it.channel == channel }
            .maxOfOrNull { it.timestamp }
            ?: 0L
    }

    fun isUnitInCooldown(
        buildingId: String,
        unitId: String,
        intervalDays: Int,
        nowMs: Long = System.currentTimeMillis(),
        channel: ReminderChannel? = null
    ): Boolean {
        val last = lastSentTimestampForUnit(buildingId, unitId, channel)
        if (last <= 0L) return false
        val cooldownMs = intervalDays.coerceIn(1, 60).toLong() * 24L * 60L * 60L * 1000L
        return (nowMs - last) < cooldownMs
    }

    private fun readRule(key: String): OverdueReminderRule {
        val raw = prefs.getString("rule_$key", null) ?: return OverdueReminderRule()
        return try {
            val o = JSONObject(raw)
            OverdueReminderRule(
                enabled = o.optBoolean("enabled", true),
                sendInAppMessage = o.optBoolean("sendInAppMessage", true),
                sendLocalNotification = o.optBoolean("sendLocalNotification", true),
                enableSmsQueue = o.optBoolean("enableSmsQueue", true),
                minDebtThreshold = o.optLong("minDebtThreshold", 100_000L),
                repeatIntervalDays = o.optInt("repeatIntervalDays", 7),
                startDaysAfterDue = o.optInt("startDaysAfterDue", 0),
                includeLateFeeEstimate = o.optBoolean("includeLateFeeEstimate", true),
                includeRecentBuildingExpenses = o.optBoolean("includeRecentBuildingExpenses", true),
                includeBankInfo = o.optBoolean("includeBankInfo", true),
                targetSplitOwnerAndTenant = o.optBoolean("targetSplitOwnerAndTenant", true),
                customNote = o.optString("customNote", ""),
                lastAutoRunTimestamp = o.optLong("lastAutoRunTimestamp", 0L),
                updatedAt = o.optLong("updatedAt", 0L)
            ).normalized()
        } catch (_: Throwable) {
            OverdueReminderRule()
        }
    }

    private fun readLogs(key: String): List<ReminderLogEntry> {
        val raw = prefs.getString("logs_$key", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ReminderLogEntry(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            buildingId = o.optString("buildingId", key),
                            unitId = o.optString("unitId", ""),
                            unitNumber = o.optInt("unitNumber", 0),
                            recipientName = o.optString("recipientName", ""),
                            recipientPhone = o.optString("recipientPhone", ""),
                            channel = ReminderChannel.fromCode(o.optString("channel", "")),
                            amountDue = o.optLong("amountDue", 0L),
                            lateFeeAmount = o.optLong("lateFeeAmount", 0L),
                            includedExpensesTotal = o.optLong("includedExpensesTotal", 0L),
                            messagePreview = o.optString("messagePreview", ""),
                            triggerType = ReminderTriggerType.fromCode(o.optString("triggerType", "")),
                            status = ReminderDispatchStatus.fromCode(o.optString("status", "")),
                            jalaliDateTime = o.optString("jalaliDateTime", ""),
                            timestamp = o.optLong("timestamp", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.timestamp }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveLogs(key: String, list: List<ReminderLogEntry>) {
        val arr = JSONArray()
        list.take(MAX_LOGS).forEach { entry ->
            arr.put(JSONObject().apply {
                put("id", entry.id)
                put("buildingId", entry.buildingId)
                put("unitId", entry.unitId)
                put("unitNumber", entry.unitNumber)
                put("recipientName", entry.recipientName)
                put("recipientPhone", entry.recipientPhone)
                put("channel", entry.channel.code)
                put("amountDue", entry.amountDue)
                put("lateFeeAmount", entry.lateFeeAmount)
                put("includedExpensesTotal", entry.includedExpensesTotal)
                put("messagePreview", entry.messagePreview.take(450))
                put("triggerType", entry.triggerType.code)
                put("status", entry.status.code)
                put("jalaliDateTime", entry.jalaliDateTime)
                put("timestamp", entry.timestamp)
            })
        }
        prefs.edit().putString("logs_$key", arr.toString()).apply()
    }

    private fun normalizeKey(buildingId: String): String =
        buildingId.trim().ifBlank { DEFAULT_BLD }

    companion object {
        private const val PREFS_NAME = "parmis_overdue_reminder_prefs"
        private const val DEFAULT_BLD = "default_building"
        private const val MAX_LOGS = 250
    }
}
