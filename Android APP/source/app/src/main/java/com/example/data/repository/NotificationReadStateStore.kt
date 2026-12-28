package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * ذخیره وضعیت خوانده‌شدن اعلان‌های مرکز اعلان‌های یکپارچه برای هر ساختمان و نقش کاربری.
 * هر اعلان با یک «اثر انگشت» (fingerprint) ذخیره می‌شود؛ اگر تعداد موارد یا متن اعلان تغییر کند،
 * آن اعلان به‌صورت خودکار دوباره به حالت «خوانده‌نشده» برمی‌گردد تا هیچ هشداری از قلم نیفتد.
 */
class NotificationReadStateStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _readFingerprints = MutableStateFlow<Map<String, String>>(emptyMap())
    val readFingerprints: StateFlow<Map<String, String>> = _readFingerprints.asStateFlow()

    private var activeScopeKey: String = ""

    fun loadForScope(buildingId: String, roleKey: String, unitId: String = "") {
        val nextKey = buildScopeKey(buildingId, roleKey, unitId)
        activeScopeKey = nextKey
        _readFingerprints.value = readMapFromPrefs(nextKey)
    }

    fun markRead(itemId: String, fingerprint: String) {
        if (activeScopeKey.isBlank() || itemId.isBlank()) return
        val updated = _readFingerprints.value.toMutableMap().apply {
            put(itemId, fingerprint)
        }
        persist(activeScopeKey, updated)
    }

    fun markAllRead(items: List<Pair<String, String>>) {
        if (activeScopeKey.isBlank() || items.isEmpty()) return
        val updated = _readFingerprints.value.toMutableMap()
        items.forEach { (id, fingerprint) ->
            if (id.isNotBlank()) updated[id] = fingerprint
        }
        persist(activeScopeKey, updated)
    }

    fun isRead(itemId: String, fingerprint: String): Boolean {
        return _readFingerprints.value[itemId] == fingerprint
    }

    fun clearAllRead() {
        if (activeScopeKey.isBlank()) return
        persist(activeScopeKey, emptyMap())
    }

    private fun persist(scopeKey: String, map: Map<String, String>) {
        val json = JSONObject()
        map.forEach { (k, v) -> json.put(k, v) }
        prefs.edit().putString(scopeKey, json.toString()).apply()
        _readFingerprints.value = map
    }

    private fun readMapFromPrefs(scopeKey: String): Map<String, String> {
        val raw = prefs.getString(scopeKey, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    put(key, obj.optString(key))
                }
            }
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val PREFS_NAME = "parmis_notification_center_state"

        fun buildScopeKey(buildingId: String, roleKey: String, unitId: String = ""): String {
            val bld = buildingId.ifBlank { "default" }
            val role = roleKey.ifBlank { "USER" }
            return if (unitId.isNotBlank()) "read_${bld}_${role}_${unitId}" else "read_${bld}_${role}"
        }
    }
}
