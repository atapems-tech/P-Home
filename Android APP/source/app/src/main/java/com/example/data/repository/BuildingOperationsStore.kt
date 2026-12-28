package com.example.data.repository

import android.content.Context
import com.example.util.PersianDateUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class EmergencyContactItem(
    val id: String = UUID.randomUUID().toString(),
    val buildingId: String = "",
    val title: String,
    val category: String, // "EMERGENCY", "UTILITY", "TECHNICIAN", "BUILDING"
    val phoneNumber: String,
    val note: String = "",
    val isBuiltIn: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

data class HandoverChecklistItem(
    val id: String,
    val label: String,
    val isChecked: Boolean = false,
    val note: String = ""
)

data class UnitHandoverRecord(
    val unitId: String,
    val handoverType: String = TYPE_MOVE_IN, // MOVE_IN or MOVE_OUT
    val dateJalali: String = PersianDateUtil.todayJalali(),
    val waterMeter: String = "",
    val electricityMeter: String = "",
    val gasMeter: String = "",
    val keysCount: Int = 2,
    val remotesCount: Int = 1,
    val debtCleared: Boolean = false,
    val notes: String = "",
    val items: List<HandoverChecklistItem> = defaultChecklistItems(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_MOVE_IN = "MOVE_IN"
        const val TYPE_MOVE_OUT = "MOVE_OUT"

        fun defaultChecklistItems(): List<HandoverChecklistItem> = listOf(
            HandoverChecklistItem("meter_water", "قرائت و ثبت کنتور آب"),
            HandoverChecklistItem("meter_elec", "قرائت و ثبت کنتور برق"),
            HandoverChecklistItem("meter_gas", "قرائت و ثبت کنتور گاز"),
            HandoverChecklistItem("keys", "تحویل کلیدهای واحد، ورودی و انباری"),
            HandoverChecklistItem("remote", "تحویل ریموت پارکینگ و آیفون تصویری"),
            HandoverChecklistItem("damage", "بررسی سلامت مشاعات، آسانسور و راهرو هنگام جابه‌جایی"),
            HandoverChecklistItem("debt", "تسویه شارژ معوقه و هزینه‌های دوره قبل")
        )
    }
}

data class BuildingDocumentItem(
    val id: String = UUID.randomUUID().toString(),
    val buildingId: String = "",
    val title: String,
    val category: String = CAT_MINUTES, // BYLAWS, MINUTES, RULE, OTHER
    val dateJalali: String = PersianDateUtil.todayJalali(),
    val summary: String = "",
    val content: String,
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val CAT_BYLAWS = "BYLAWS"
        const val CAT_MINUTES = "MINUTES"
        const val CAT_RULE = "RULE"
        const val CAT_OTHER = "OTHER"

        fun categoryLabel(category: String): String = when (category.uppercase()) {
            CAT_BYLAWS -> "اساسنامه"
            CAT_MINUTES -> "صورت‌جلسه"
            CAT_RULE -> "آیین‌نامه و مصوبات"
            else -> "سایر اسناد"
        }
    }
}

/**
 * مخزن واکنش‌گرا و قابل همگام‌سازی ابری برای:
 * - دفترچه تلفن اضطراری و تعمیرکاران ساختمان
 * - چک‌لیست تحویل واحد در اسباب‌کشی
 * - آرشیو اساسنامه و صورت‌جلسات هیئت‌مدیره ساختمان
 */
class BuildingOperationsStore(context: Context) {

    private val prefs = context.getSharedPreferences("parmis_operations_prefs", Context.MODE_PRIVATE)

    private val _contacts = MutableStateFlow<List<EmergencyContactItem>>(defaultIranEmergencyContacts())
    val contacts: StateFlow<List<EmergencyContactItem>> = _contacts.asStateFlow()

    private val _handovers = MutableStateFlow<Map<String, UnitHandoverRecord>>(emptyMap())
    val handovers: StateFlow<Map<String, UnitHandoverRecord>> = _handovers.asStateFlow()

    private val _documents = MutableStateFlow<List<BuildingDocumentItem>>(emptyList())
    val documents: StateFlow<List<BuildingDocumentItem>> = _documents.asStateFlow()

    @Volatile
    private var activeBuildingId: String = DEFAULT_BLD

    fun loadForBuilding(buildingId: String) {
        val key = buildingId.trim().ifBlank { DEFAULT_BLD }
        activeBuildingId = key
        _contacts.value = defaultIranEmergencyContacts() + readCustomContacts(key)
        _handovers.value = readHandovers(key)
        _documents.value = readDocuments(key)
    }

    // --- Contacts ---
    fun addCustomContact(
        buildingId: String,
        title: String,
        category: String,
        phoneNumber: String,
        note: String = ""
    ): EmergencyContactItem? {
        val cleanTitle = title.trim()
        val cleanPhone = phoneNumber.trim()
        if (cleanTitle.isBlank() || cleanPhone.isBlank()) return null
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val item = EmergencyContactItem(
            buildingId = key,
            title = cleanTitle.take(80),
            category = category.ifBlank { "TECHNICIAN" },
            phoneNumber = cleanPhone.take(25),
            note = note.trim().take(160),
            isBuiltIn = false,
            updatedAt = System.currentTimeMillis()
        )
        val custom = readCustomContacts(key) + item
        saveCustomContacts(key, custom)
        if (key == activeBuildingId) _contacts.value = defaultIranEmergencyContacts() + custom
        return item
    }

    fun deleteCustomContact(buildingId: String, contactId: String) {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val custom = readCustomContacts(key).filterNot { it.id == contactId }
        saveCustomContacts(key, custom)
        if (key == activeBuildingId) _contacts.value = defaultIranEmergencyContacts() + custom
    }

    fun mergeRemoteCustomContacts(buildingId: String, remoteContacts: List<EmergencyContactItem>) {
        if (remoteContacts.isEmpty()) return
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val map = readCustomContacts(key).associateBy { it.id }.toMutableMap()
        remoteContacts.filterNot { it.isBuiltIn }.forEach { remote ->
            val existing = map[remote.id]
            if (existing == null || remote.updatedAt >= existing.updatedAt) {
                map[remote.id] = remote.copy(isBuiltIn = false)
            }
        }
        val merged = map.values.sortedByDescending { it.updatedAt }
        saveCustomContacts(key, merged)
        if (key == activeBuildingId) _contacts.value = defaultIranEmergencyContacts() + merged
    }

    // --- Handovers ---
    fun saveHandover(buildingId: String, record: UnitHandoverRecord): UnitHandoverRecord {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val clean = record.copy(
            dateJalali = record.dateJalali.ifBlank { PersianDateUtil.todayJalali() },
            keysCount = record.keysCount.coerceIn(0, 30),
            remotesCount = record.remotesCount.coerceIn(0, 20),
            notes = record.notes.trim().take(600),
            updatedAt = if (record.updatedAt > 0L) record.updatedAt else System.currentTimeMillis()
        )
        val map = readHandovers(key).toMutableMap()
        map[clean.unitId] = clean
        saveHandovers(key, map)
        if (key == activeBuildingId) _handovers.value = map
        return clean
    }

    fun getHandover(buildingId: String, unitId: String): UnitHandoverRecord {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        return readHandovers(key)[unitId] ?: UnitHandoverRecord(unitId = unitId)
    }

    fun mergeRemoteHandovers(buildingId: String, remoteHandovers: Map<String, UnitHandoverRecord>) {
        if (remoteHandovers.isEmpty()) return
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val map = readHandovers(key).toMutableMap()
        remoteHandovers.forEach { (unitId, remote) ->
            val existing = map[unitId]
            if (existing == null || remote.updatedAt >= existing.updatedAt) {
                map[unitId] = remote
            }
        }
        saveHandovers(key, map)
        if (key == activeBuildingId) _handovers.value = map
    }

    fun buildHandoverSummaryText(unitNumber: Int, residentName: String, record: UnitHandoverRecord): String {
        val typeLabel = if (record.handoverType == UnitHandoverRecord.TYPE_MOVE_OUT) "تخلیه / خروج واحد" else "تحویل / ورود واحد"
        return buildString {
            appendLine("صورت‌جلسه $typeLabel (واحد ${PersianDateUtil.formatInt(unitNumber)})")
            if (residentName.isNotBlank()) appendLine("مالک/ساکن: $residentName")
            appendLine("تاریخ: ${record.dateJalali}")
            appendLine("────────────────────")
            appendLine("کنتور آب: ${record.waterMeter.ifBlank { "-" }}")
            appendLine("کنتور برق: ${record.electricityMeter.ifBlank { "-" }}")
            appendLine("کنتور گاز: ${record.gasMeter.ifBlank { "-" }}")
            appendLine("تعداد کلید: ${PersianDateUtil.formatInt(record.keysCount)} | تعداد ریموت: ${PersianDateUtil.formatInt(record.remotesCount)}")
            appendLine("وضعیت تسویه شارژ: ${if (record.debtCleared) "تسویه شده" else "در انتظار تسویه"}")
            appendLine("────────────────────")
            record.items.forEach { item ->
                appendLine("${if (item.isChecked) "☑" else "☐"} ${item.label}")
            }
            if (record.notes.isNotBlank()) {
                appendLine("────────────────────")
                appendLine("توضیحات: ${record.notes}")
            }
        }.trimEnd()
    }

    // --- Building Bylaws & Meeting Minutes Archive ---
    fun addOrUpdateDocument(
        buildingId: String,
        title: String,
        category: String,
        dateJalali: String,
        summary: String,
        content: String,
        isPinned: Boolean = false,
        existingId: String? = null
    ): BuildingDocumentItem? {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        if (cleanTitle.isBlank() || cleanContent.isBlank()) return null
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val doc = BuildingDocumentItem(
            id = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
            buildingId = key,
            title = cleanTitle.take(140),
            category = category.ifBlank { BuildingDocumentItem.CAT_MINUTES },
            dateJalali = dateJalali.trim().ifBlank { PersianDateUtil.todayJalali() },
            summary = summary.trim().take(240),
            content = cleanContent.take(4000),
            isPinned = isPinned,
            updatedAt = System.currentTimeMillis()
        )
        val current = readDocuments(key).filterNot { it.id == doc.id }
        val updated = (listOf(doc) + current).sortedWith(
            compareByDescending<BuildingDocumentItem> { it.isPinned }.thenByDescending { it.updatedAt }
        )
        saveDocuments(key, updated)
        if (key == activeBuildingId) _documents.value = updated
        return doc
    }

    fun deleteDocument(buildingId: String, documentId: String) {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val updated = readDocuments(key).filterNot { it.id == documentId }
        saveDocuments(key, updated)
        if (key == activeBuildingId) _documents.value = updated
    }

    fun mergeRemoteDocuments(buildingId: String, remoteDocs: List<BuildingDocumentItem>) {
        if (remoteDocs.isEmpty()) return
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val map = readDocuments(key).associateBy { it.id }.toMutableMap()
        remoteDocs.forEach { remote ->
            val existing = map[remote.id]
            if (existing == null || remote.updatedAt >= existing.updatedAt) {
                map[remote.id] = remote
            }
        }
        val merged = map.values.sortedWith(
            compareByDescending<BuildingDocumentItem> { it.isPinned }.thenByDescending { it.updatedAt }
        )
        saveDocuments(key, merged)
        if (key == activeBuildingId) _documents.value = merged
    }

    fun buildDocumentShareText(buildingName: String, doc: BuildingDocumentItem): String = buildString {
        appendLine("${BuildingDocumentItem.categoryLabel(doc.category)} ساختمان ${buildingName.ifBlank { "" }}".trim())
        appendLine("عنوان: ${doc.title}")
        appendLine("تاریخ: ${doc.dateJalali}")
        if (doc.summary.isNotBlank()) appendLine("خلاصه: ${doc.summary}")
        appendLine("────────────────────")
        appendLine(doc.content)
    }.trimEnd()

    private fun readCustomContacts(key: String): List<EmergencyContactItem> {
        val raw = prefs.getString("contacts_$key", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        EmergencyContactItem(
                            id = o.getString("id"),
                            buildingId = o.optString("buildingId", key),
                            title = o.getString("title"),
                            category = o.optString("category", "TECHNICIAN"),
                            phoneNumber = o.optString("phoneNumber", ""),
                            note = o.optString("note", ""),
                            isBuiltIn = false,
                            updatedAt = o.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveCustomContacts(key: String, list: List<EmergencyContactItem>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("buildingId", c.buildingId)
                put("title", c.title)
                put("category", c.category)
                put("phoneNumber", c.phoneNumber)
                put("note", c.note)
                put("updatedAt", c.updatedAt)
            })
        }
        prefs.edit().putString("contacts_$key", arr.toString()).apply()
    }

    private fun readHandovers(key: String): Map<String, UnitHandoverRecord> {
        val raw = prefs.getString("handovers_$key", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val unitId = keys.next()
                    val o = obj.getJSONObject(unitId)
                    val itemsArr = o.optJSONArray("items") ?: JSONArray()
                    val items = if (itemsArr.length() == 0) {
                        UnitHandoverRecord.defaultChecklistItems()
                    } else {
                        buildList {
                            for (i in 0 until itemsArr.length()) {
                                val io = itemsArr.getJSONObject(i)
                                add(
                                    HandoverChecklistItem(
                                        id = io.getString("id"),
                                        label = io.getString("label"),
                                        isChecked = io.optBoolean("isChecked", false),
                                        note = io.optString("note", "")
                                    )
                                )
                            }
                        }
                    }
                    put(
                        unitId,
                        UnitHandoverRecord(
                            unitId = unitId,
                            handoverType = o.optString("handoverType", UnitHandoverRecord.TYPE_MOVE_IN),
                            dateJalali = o.optString("dateJalali", PersianDateUtil.todayJalali()),
                            waterMeter = o.optString("waterMeter", ""),
                            electricityMeter = o.optString("electricityMeter", ""),
                            gasMeter = o.optString("gasMeter", ""),
                            keysCount = o.optInt("keysCount", 2),
                            remotesCount = o.optInt("remotesCount", 1),
                            debtCleared = o.optBoolean("debtCleared", false),
                            notes = o.optString("notes", ""),
                            items = items,
                            updatedAt = o.optLong("updatedAt", 0L)
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private fun saveHandovers(key: String, map: Map<String, UnitHandoverRecord>) {
        val obj = JSONObject()
        map.forEach { (unitId, rec) ->
            val itemsArr = JSONArray()
            rec.items.forEach { item ->
                itemsArr.put(JSONObject().apply {
                    put("id", item.id)
                    put("label", item.label)
                    put("isChecked", item.isChecked)
                    put("note", item.note)
                })
            }
            obj.put(unitId, JSONObject().apply {
                put("handoverType", rec.handoverType)
                put("dateJalali", rec.dateJalali)
                put("waterMeter", rec.waterMeter)
                put("electricityMeter", rec.electricityMeter)
                put("gasMeter", rec.gasMeter)
                put("keysCount", rec.keysCount)
                put("remotesCount", rec.remotesCount)
                put("debtCleared", rec.debtCleared)
                put("notes", rec.notes)
                put("items", itemsArr)
                put("updatedAt", rec.updatedAt)
            })
        }
        prefs.edit().putString("handovers_$key", obj.toString()).apply()
    }

    private fun readDocuments(key: String): List<BuildingDocumentItem> {
        val raw = prefs.getString("documents_$key", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        BuildingDocumentItem(
                            id = o.getString("id"),
                            buildingId = o.optString("buildingId", key),
                            title = o.getString("title"),
                            category = o.optString("category", BuildingDocumentItem.CAT_MINUTES),
                            dateJalali = o.optString("dateJalali", PersianDateUtil.todayJalali()),
                            summary = o.optString("summary", ""),
                            content = o.optString("content", ""),
                            isPinned = o.optBoolean("isPinned", false),
                            updatedAt = o.optLong("updatedAt", 0L)
                        )
                    )
                }
            }.sortedWith(compareByDescending<BuildingDocumentItem> { it.isPinned }.thenByDescending { it.updatedAt })
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveDocuments(key: String, list: List<BuildingDocumentItem>) {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("buildingId", d.buildingId)
                put("title", d.title)
                put("category", d.category)
                put("dateJalali", d.dateJalali)
                put("summary", d.summary)
                put("content", d.content)
                put("isPinned", d.isPinned)
                put("updatedAt", d.updatedAt)
            })
        }
        prefs.edit().putString("documents_$key", arr.toString()).apply()
    }

    companion object {
        private const val DEFAULT_BLD = "default_building"

        fun defaultIranEmergencyContacts(): List<EmergencyContactItem> = listOf(
            EmergencyContactItem(id = "sys_110", title = "پلیس (فوریت‌های پلیسی)", category = "EMERGENCY", phoneNumber = "110", note = "۲۴ ساعته", isBuiltIn = true),
            EmergencyContactItem(id = "sys_115", title = "اورژانس پزشکی", category = "EMERGENCY", phoneNumber = "115", note = "امداد فوری درمانی", isBuiltIn = true),
            EmergencyContactItem(id = "sys_125", title = "آتش‌نشانی و امداد", category = "EMERGENCY", phoneNumber = "125", note = "حریق، آسانسور و حوادث", isBuiltIn = true),
            EmergencyContactItem(id = "sys_122", title = "حوادث و اتفاقات آب", category = "UTILITY", phoneNumber = "122", note = "ترکیدگی لوله و قطعی آب", isBuiltIn = true),
            EmergencyContactItem(id = "sys_121", title = "حوادث و اتفاقات برق", category = "UTILITY", phoneNumber = "121", note = "قطعی برق و اتصالی", isBuiltIn = true),
            EmergencyContactItem(id = "sys_194", title = "امداد گاز", category = "UTILITY", phoneNumber = "194", note = "نشت گاز و حوادث", isBuiltIn = true)
        )
    }
}
