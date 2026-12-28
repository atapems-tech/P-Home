package com.example.data.repository

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * پیام گفتگوی کنترل‌شده داخل سفارش تعمیر میان ساکن، تکنسین و مدیر ساختمان
 */
data class OrderChatMessage(
    val id: String,
    val buildingId: String,
    val orderId: String,
    val senderRole: String, // "RESIDENT" | "TECHNICIAN" | "MANAGER"
    val senderName: String,
    val senderUid: String = "",
    val body: String,
    val timestamp: Long = System.currentTimeMillis(),
    val containsRedactedPhone: Boolean = false
)

/**
 * مخزن محلی پیام‌های گفتگوی داخل سفارش تعمیر به تفکیک هر ساختمان
 * همراه با فیلتر خودکار برای جلوگیری از افشای شماره تماس در پیام‌ها
 */
class OrderChatStore(context: Context) {

    private val prefs = context.getSharedPreferences("phome_order_chat_prefs", Context.MODE_PRIVATE)

    private val _messagesFlow = MutableStateFlow<List<OrderChatMessage>>(emptyList())
    val messagesFlow: StateFlow<List<OrderChatMessage>> = _messagesFlow.asStateFlow()

    private val _readTimestampsFlow = MutableStateFlow<Map<String, Long>>(emptyMap())
    val readTimestampsFlow: StateFlow<Map<String, Long>> = _readTimestampsFlow.asStateFlow()

    @Volatile
    private var activeBuildingId: String = DEFAULT_KEY

    fun loadForBuilding(buildingId: String): List<OrderChatMessage> {
        val key = normalizeBuildingKey(buildingId)
        activeBuildingId = key
        val messages = readMessages(key)
        _messagesFlow.value = messages
        _readTimestampsFlow.value = readOrderReadTimestamps(key)
        return messages
    }

    fun getAllMessages(buildingId: String): List<OrderChatMessage> =
        readMessages(normalizeBuildingKey(buildingId))

    fun messagesForOrder(buildingId: String, orderId: String): List<OrderChatMessage> {
        if (orderId.isBlank()) return emptyList()
        return readMessages(normalizeBuildingKey(buildingId))
            .filter { it.orderId == orderId }
            .sortedBy { it.timestamp }
    }

    fun messageCountForOrder(orderId: String): Int {
        if (orderId.isBlank()) return 0
        return _messagesFlow.value.count { it.orderId == orderId }
    }

    fun unreadCountForOrder(orderId: String, role: String): Int {
        if (orderId.isBlank()) return 0
        val counts = computeUnreadCounts(_messagesFlow.value, role, _readTimestampsFlow.value)
        return counts[orderId] ?: 0
    }

    fun markOrderRead(
        buildingId: String,
        orderId: String,
        role: String,
        upToTimestamp: Long = System.currentTimeMillis()
    ) {
        if (orderId.isBlank()) return
        val key = normalizeBuildingKey(buildingId)
        val entryKey = readEntryKey(role, orderId)
        val currentMap = readOrderReadTimestamps(key).toMutableMap()
        val prev = currentMap[entryKey] ?: 0L
        val next = maxOf(prev, upToTimestamp)
        if (next == prev && currentMap.containsKey(entryKey)) return
        currentMap[entryKey] = next
        writeOrderReadTimestamps(key, currentMap)
    }

    fun sendMessage(
        buildingId: String,
        orderId: String,
        senderRole: String,
        senderName: String,
        senderUid: String = "",
        rawBody: String,
        timestamp: Long = System.currentTimeMillis()
    ): OrderChatMessage? {
        val trimmed = rawBody.trim()
        if (orderId.isBlank() || trimmed.isEmpty()) return null
        val safeText = trimmed.take(MAX_BODY_LENGTH)
        val (maskedBody, wasRedacted) = detectAndMaskPhoneNumbers(safeText)
        val key = normalizeBuildingKey(buildingId)
        val message = OrderChatMessage(
            id = "om_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            buildingId = buildingId.ifBlank { DEFAULT_KEY },
            orderId = orderId.trim(),
            senderRole = senderRole.uppercase().ifBlank { "RESIDENT" },
            senderName = senderName.trim().ifBlank { defaultSenderLabel(senderRole) },
            senderUid = senderUid.trim(),
            body = maskedBody,
            timestamp = timestamp,
            containsRedactedPhone = wasRedacted
        )
        val list = readMessages(key).toMutableList()
        list.add(message)
        writeMessages(key, list.takeLast(MAX_STORED_MESSAGES))
        markOrderRead(buildingId, orderId, message.senderRole, timestamp)
        return message
    }

    fun mergeRemoteMessages(buildingId: String, remoteMessages: List<OrderChatMessage>) {
        if (remoteMessages.isEmpty()) return
        val key = normalizeBuildingKey(buildingId)
        val byId = LinkedHashMap<String, OrderChatMessage>()
        readMessages(key).forEach { byId[it.id] = it }
        var changed = false
        remoteMessages.forEach { remote ->
            if (remote.id.isBlank() || remote.orderId.isBlank()) return@forEach
            val existing = byId[remote.id]
            if (existing == null || remote.timestamp >= existing.timestamp) {
                if (existing != remote) {
                    byId[remote.id] = remote
                    changed = true
                }
            }
        }
        if (changed) {
            val sorted = byId.values.sortedBy { it.timestamp }.takeLast(MAX_STORED_MESSAGES)
            writeMessages(key, sorted)
        }
    }

    fun clearSessionCache() {
        _messagesFlow.value = emptyList()
        _readTimestampsFlow.value = emptyMap()
    }

    private fun readMessages(key: String): List<OrderChatMessage> {
        val raw = prefs.getString(messagesKey(key), null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<OrderChatMessage>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                val orderId = obj.optString("orderId", "")
                if (id.isBlank() || orderId.isBlank()) continue
                result.add(
                    OrderChatMessage(
                        id = id,
                        buildingId = obj.optString("buildingId", key),
                        orderId = orderId,
                        senderRole = obj.optString("senderRole", "RESIDENT"),
                        senderName = obj.optString("senderName", ""),
                        senderUid = obj.optString("senderUid", ""),
                        body = obj.optString("body", ""),
                        timestamp = obj.optLong("timestamp", 0L),
                        containsRedactedPhone = obj.optBoolean("containsRedactedPhone", false)
                    )
                )
            }
            result.sortedBy { it.timestamp }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun writeMessages(key: String, messages: List<OrderChatMessage>) {
        val arr = JSONArray()
        messages.forEach { msg ->
            arr.put(
                JSONObject().apply {
                    put("id", msg.id)
                    put("buildingId", msg.buildingId)
                    put("orderId", msg.orderId)
                    put("senderRole", msg.senderRole)
                    put("senderName", msg.senderName)
                    put("senderUid", msg.senderUid)
                    put("body", msg.body)
                    put("timestamp", msg.timestamp)
                    put("containsRedactedPhone", msg.containsRedactedPhone)
                }
            )
        }
        prefs.edit().putString(messagesKey(key), arr.toString()).apply()
        if (key == activeBuildingId) {
            _messagesFlow.value = messages.toList()
        }
    }

    private fun readOrderReadTimestamps(key: String): Map<String, Long> {
        val raw = prefs.getString(readTimestampsKey(key), null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val entryKey = keys.next()
                result[entryKey] = obj.optLong(entryKey, 0L)
            }
            result
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private fun writeOrderReadTimestamps(key: String, map: Map<String, Long>) {
        val obj = JSONObject()
        map.forEach { (entryKey, ts) -> obj.put(entryKey, ts) }
        prefs.edit().putString(readTimestampsKey(key), obj.toString()).apply()
        if (key == activeBuildingId) {
            _readTimestampsFlow.value = map.toMap()
        }
    }

    private fun normalizeBuildingKey(buildingId: String): String =
        buildingId.trim().ifBlank { DEFAULT_KEY }

    private fun messagesKey(key: String): String = "order_messages_$key"

    private fun readTimestampsKey(key: String): String = "order_read_ts_$key"

    private fun defaultSenderLabel(role: String): String = when (role.uppercase()) {
        "MANAGER" -> "مدیر ساختمان"
        "TECHNICIAN" -> "تکنسین اعزامی"
        else -> "ساکن واحد"
    }

    companion object {
        private const val DEFAULT_KEY = "default_building"
        private const val MAX_BODY_LENGTH = 600
        private const val MAX_STORED_MESSAGES = 500
        const val REDACTED_PHONE_PLACEHOLDER = "[شماره تماس پنهان شد]"

        fun readEntryKey(role: String, orderId: String): String =
            "${role.trim().uppercase()}:${orderId.trim()}"

        /**
         * محاسبه تعداد پیام‌های خوانده‌نشده برای نقش فعلی در هر سفارش تعمیر
         * پیام‌های ارسالی توسط خود همان نقش جزو پیام خوانده‌نشده محسوب نمی‌شوند.
         */
        fun computeUnreadCounts(
            messages: List<OrderChatMessage>,
            role: String,
            readTimestamps: Map<String, Long>
        ): Map<String, Int> {
            if (messages.isEmpty()) return emptyMap()
            val normalizedRole = role.trim().uppercase()
            val counts = mutableMapOf<String, Int>()
            for (msg in messages) {
                if (msg.orderId.isBlank()) continue
                if (msg.senderRole.equals(normalizedRole, ignoreCase = true)) continue
                val lastRead = readTimestamps[readEntryKey(normalizedRole, msg.orderId)] ?: 0L
                if (msg.timestamp > lastRead) {
                    counts[msg.orderId] = (counts[msg.orderId] ?: 0) + 1
                }
            }
            return counts
        }

        /**
         * نقش آخرین ارسال‌کننده پیام در هر سفارش برای نمایش وضعیت «در انتظار پاسخ»
         */
        fun computeLastSenderRoleByOrder(messages: List<OrderChatMessage>): Map<String, String> {
            if (messages.isEmpty()) return emptyMap()
            val latestByOrder = mutableMapOf<String, Pair<Long, String>>()
            for (msg in messages) {
                if (msg.orderId.isBlank()) continue
                val existing = latestByOrder[msg.orderId]
                if (existing == null || msg.timestamp >= existing.first) {
                    latestByOrder[msg.orderId] = msg.timestamp to msg.senderRole.trim().uppercase()
                }
            }
            return latestByOrder.mapValues { it.value.second }
        }

        private val PHONE_PATTERN = Regex(
            """(?<!\d)(?:\+?\s*9\s*8[\s\-]?)?0?\s*9(?:[\s\-]?\d){9}(?!\d)|(?<!\d)0[1-8]\d[\s\-]?\d{3,4}[\s\-]?\d{4}(?!\d)"""
        )

        /**
         * تبدیل ارقام فارسی و عربی به لاتین فقط برای تشخیص الگوی شماره تلفن
         */
        private fun toLatinDigitsForScan(input: String): String {
            val sb = StringBuilder(input.length)
            for (ch in input) {
                when (ch) {
                    in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                    in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        /**
         * تشخیص و پنهان‌سازی خودکار شماره تلفن در متن گفتگوی داخل سفارش
         * تا سیاست قفل شماره تماس تکنسین دور زده نشود.
         */
        fun detectAndMaskPhoneNumbers(rawText: String): Pair<String, Boolean> {
            val normalized = toLatinDigitsForScan(rawText)
            val matches = PHONE_PATTERN.findAll(normalized).toList()
            if (matches.isEmpty()) return rawText to false
            val sb = StringBuilder()
            var lastIndex = 0
            for (match in matches) {
                if (match.range.first > lastIndex) {
                    sb.append(rawText, lastIndex, match.range.first)
                }
                sb.append(REDACTED_PHONE_PLACEHOLDER)
                lastIndex = match.range.last + 1
            }
            if (lastIndex < rawText.length) {
                sb.append(rawText, lastIndex, rawText.length)
            }
            return sb.toString() to true
        }
    }
}
