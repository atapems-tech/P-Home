package com.example.data.repository

import android.content.Context
import com.example.data.model.AnnouncementEntity
import com.example.data.model.UnitEntity
import com.example.util.AnnouncementCategoryOption
import com.example.util.PersianDateUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * نوع مخاطب هدف برای هر اطلاعیه ساختمان.
 */
enum class AnnouncementAudience(val code: String, val persianLabel: String) {
    ALL("ALL", "همه ساکنان"),
    OWNERS("OWNERS", "فقط مالکان"),
    TENANTS("TENANTS", "فقط مستاجران"),
    DEBTORS("DEBTORS", "واحدهای بدهکار"),
    FLOORS("FLOORS", "طبقات خاص");

    companion object {
        fun fromCode(code: String?): AnnouncementAudience =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ALL
    }
}

/**
 * قالب‌های آماده پرکاربرد برای انتشار سریع اطلاعیه توسط مدیر ساختمان.
 */
data class AnnouncementTemplate(
    val id: String,
    val chipLabel: String,
    val title: String,
    val category: AnnouncementCategoryOption,
    val priority: String,
    val timeRangeSlot: String,
    val content: String
)

object AnnouncementTemplates {
    val presets: List<AnnouncementTemplate> = listOf(
        AnnouncementTemplate(
            id = "water_outage",
            chipLabel = "قطعی آب",
            title = "قطعی موقت آب جهت تعمیر پمپ",
            category = AnnouncementCategoryOption.MAINTENANCE_OUTAGE,
            priority = "CRITICAL",
            timeRangeSlot = "صبح (۸ تا ۱۲)",
            content = "با سلام و احترام، به اطلاع ساکنین گرامی می‌رساند به منظور تعمیر و سرویس پمپ آب ساختمان، جریان آب در بازه زمانی اعلام‌شده موقتاً قطع خواهد شد. لطفاً پیشاپیش ذخیره آب لازم را انجام دهید."
        ),
        AnnouncementTemplate(
            id = "monthly_charge",
            chipLabel = "یادآوری شارژ",
            title = "یادآوری پرداخت شارژ ماهانه",
            category = AnnouncementCategoryOption.FINANCE_CHARGE,
            priority = "IMPORTANT",
            timeRangeSlot = "تمام روز",
            content = "ساکنین محترم، با تشکر از همکاری شما، خواهشمند است شارژ ماه جاری خود را تا پیش از سررسید به حساب ساختمان واریز کرده و رسید پرداخت را از طریق بخش امور مالی برنامه ثبت نمایید."
        ),
        AnnouncementTemplate(
            id = "elevator_service",
            chipLabel = "سرویس آسانسور",
            title = "سرویس دوره‌ای آسانسور",
            category = AnnouncementCategoryOption.MAINTENANCE_OUTAGE,
            priority = "IMPORTANT",
            timeRangeSlot = "ظهر (۱۲ تا ۱۶)",
            content = "به اطلاع می‌رساند تکنسین شرکت پشتیبانی آسانسور جهت انجام سرویس دوره‌ای و ایمنی در ساختمان حضور خواهد یافت. در این بازه ممکن است آسانسور دقایقی خارج از دسترس باشد."
        ),
        AnnouncementTemplate(
            id = "board_meeting",
            chipLabel = "دعوت مجمع",
            title = "دعوت به جلسه و مجمع عمومی ساختمان",
            category = AnnouncementCategoryOption.MEETING_DECISION,
            priority = "IMPORTANT",
            timeRangeSlot = "عصر (۱۶ تا ۲۰)",
            content = "از تمامی مالکین و ساکنین محترم دعوت می‌شود جهت بررسی گزارش مالی، بودجه هزینه‌های پیش‌رو و تصمیم‌گیری درباره امور مشاعات در جلسه ساختمان حضور به‌هم رسانند."
        ),
        AnnouncementTemplate(
            id = "cleaning_notice",
            chipLabel = "نظافت مشاعات",
            title = "برنامه شست‌وشو و نظافت مشاعات",
            category = AnnouncementCategoryOption.GENERAL_NEWS,
            priority = "NORMAL",
            timeRangeSlot = "صبح (۸ تا ۱۲)",
            content = "لطفاً جهت تسهیل در انجام نظافت راه‌پله‌ها و پارکینگ، از قرار دادن وسایل شخصی و کیسه زباله در راهروها خودداری فرمایید. با سپاس از همراهی شما."
        )
    )
}

/**
 * فراداده تکمیلی اطلاعیه‌ها (پین، تاریخ انقضا، مخاطبان، پیوست، لینک و تأیید مطالعه واحدها).
 * در مخزن مکمل ذخیره و همگام‌سازی می‌شود تا نیازی به مهاجرت جدول Room نباشد.
 */
data class AnnouncementExtras(
    val announcementId: String,
    val categoryCode: String = AnnouncementCategoryOption.GENERAL_NEWS.code,
    val isPinned: Boolean = false,
    val expiresAtJalali: String = "",
    val eventDateJalali: String = "",
    val timeRangeSlot: String = "",
    val audienceType: String = AnnouncementAudience.ALL.code,
    val targetFloors: List<Int> = emptyList(),
    val attachmentImageUri: String = "",
    val externalLink: String = "",
    val readByUnitIds: Map<String, Long> = emptyMap(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun audienceEnum(): AnnouncementAudience = AnnouncementAudience.fromCode(audienceType)

    fun isExpired(todayJalali: PersianDateUtil.JalaliDate = PersianDateUtil.currentJalaliDate()): Boolean {
        if (expiresAtJalali.isBlank()) return false
        val expiry = PersianDateUtil.parseJalaliDate(expiresAtJalali) ?: return false
        val expKey = expiry.year * 10000 + expiry.month * 100 + expiry.day
        val todayKey = todayJalali.year * 10000 + todayJalali.month * 100 + todayJalali.day
        return expKey < todayKey
    }

    fun matchesUnit(
        unit: UnitEntity?,
        debtSplits: Map<String, UnitDebtSplit> = emptyMap()
    ): Boolean {
        val aud = audienceEnum()
        if (aud == AnnouncementAudience.ALL) return true
        if (unit == null) return true
        val split = debtSplits[unit.id]
        val occupancy = split?.occupancyType.orEmpty()
        return when (aud) {
            AnnouncementAudience.ALL -> true
            AnnouncementAudience.OWNERS -> occupancy.isBlank() ||
                occupancy.equals("OWNER", ignoreCase = true) ||
                occupancy.equals("OWNER_AND_TENANT", ignoreCase = true) ||
                occupancy.equals("BOTH", ignoreCase = true) ||
                split?.ownerName?.isNotBlank() == true
            AnnouncementAudience.TENANTS -> occupancy.equals("TENANT", ignoreCase = true) ||
                occupancy.equals("RENTED", ignoreCase = true) ||
                split?.tenantName?.isNotBlank() == true
            AnnouncementAudience.DEBTORS -> unit.currentDebt > 0L
            AnnouncementAudience.FLOORS -> targetFloors.isEmpty() || unit.floorNumber in targetFloors
        }
    }

    fun audienceBadgeLabel(): String = when (audienceEnum()) {
        AnnouncementAudience.ALL -> "همه ساکنان"
        AnnouncementAudience.OWNERS -> "فقط مالکان"
        AnnouncementAudience.TENANTS -> "فقط مستاجران"
        AnnouncementAudience.DEBTORS -> "فقط بدهکاران"
        AnnouncementAudience.FLOORS -> {
            if (targetFloors.isEmpty()) "طبقات خاص"
            else "طبقه ${targetFloors.sorted().joinToString("، ") { PersianDateUtil.formatInt(it) }}"
        }
    }

    fun hasRead(unitId: String): Boolean = unitId.isNotBlank() && readByUnitIds.containsKey(unitId)

    fun toJson(): JSONObject = JSONObject().apply {
        put("announcementId", announcementId)
        put("categoryCode", categoryCode)
        put("isPinned", isPinned)
        put("expiresAtJalali", expiresAtJalali)
        put("eventDateJalali", eventDateJalali)
        put("timeRangeSlot", timeRangeSlot)
        put("audienceType", audienceType)
        put("targetFloors", JSONArray().apply { targetFloors.forEach { put(it) } })
        put("attachmentImageUri", attachmentImageUri)
        put("externalLink", externalLink)
        put("readByUnitIds", JSONObject().apply {
            readByUnitIds.forEach { (k, v) -> put(k, v) }
        })
        put("updatedAt", updatedAt)
    }

    companion object {
        fun fromJson(obj: JSONObject): AnnouncementExtras {
            val floorsArr = obj.optJSONArray("targetFloors") ?: JSONArray()
            val floors = buildList {
                for (i in 0 until floorsArr.length()) {
                    add(floorsArr.optInt(i))
                }
            }
            val readObj = obj.optJSONObject("readByUnitIds") ?: JSONObject()
            val readMap = mutableMapOf<String, Long>()
            readObj.keys().forEach { key ->
                readMap[key] = readObj.optLong(key, 0L)
            }
            return AnnouncementExtras(
                announcementId = obj.optString("announcementId"),
                categoryCode = obj.optString("categoryCode", AnnouncementCategoryOption.GENERAL_NEWS.code),
                isPinned = obj.optBoolean("isPinned", false),
                expiresAtJalali = obj.optString("expiresAtJalali"),
                eventDateJalali = obj.optString("eventDateJalali"),
                timeRangeSlot = obj.optString("timeRangeSlot"),
                audienceType = obj.optString("audienceType", AnnouncementAudience.ALL.code),
                targetFloors = floors,
                attachmentImageUri = obj.optString("attachmentImageUri"),
                externalLink = obj.optString("externalLink"),
                readByUnitIds = readMap,
                updatedAt = obj.optLong("updatedAt", 0L)
            )
        }
    }
}

fun buildAnnouncementShareText(
    buildingName: String,
    announcement: AnnouncementEntity,
    extras: AnnouncementExtras?
): String = buildString {
    val safeBuilding = buildingName.ifBlank { "مجتمع مسکونی" }
    val priorityLabel = when {
        announcement.priority.equals("CRITICAL", true) || announcement.priority.equals("URGENT", true) -> "فوری"
        announcement.priority.equals("IMPORTANT", true) -> "مهم"
        else -> "عمومی"
    }
    appendLine("اطلاعیه $priorityLabel — $safeBuilding")
    appendLine("عنوان: ${announcement.title}")
    if (extras != null) {
        val cat = AnnouncementCategoryOption.entries.firstOrNull { it.code == extras.categoryCode }?.persianLabel
        if (!cat.isNullOrBlank()) appendLine("دسته: $cat")
        appendLine("مخاطب: ${extras.audienceBadgeLabel()}")
    }
    if (announcement.displayRange.isNotBlank()) {
        appendLine("زمان / بازه: ${PersianDateUtil.toPersianDigits(announcement.displayRange)}")
    }
    appendLine()
    appendLine(announcement.content)
    if (!extras?.externalLink.isNullOrBlank()) {
        appendLine()
        appendLine("لینک مرجع: ${extras?.externalLink}")
    }
    if (announcement.publishDate.isNotBlank()) {
        appendLine("تاریخ انتشار: ${PersianDateUtil.toPersianDigits(announcement.publishDate)}")
    }
}

/**
 * مخزن آفلاین-محور متاداده تکمیلی اطلاعیه‌ها (پین، انقضا، مخاطبان، پیوست و رسید مطالعه).
 */
class AnnouncementExtrasStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var activeBuildingId: String = ""

    private val _extrasMap = MutableStateFlow<Map<String, AnnouncementExtras>>(emptyMap())
    val extrasMap: StateFlow<Map<String, AnnouncementExtras>> = _extrasMap.asStateFlow()

    fun loadForBuilding(buildingId: String) {
        activeBuildingId = buildingId
        if (buildingId.isBlank()) {
            _extrasMap.value = emptyMap()
            return
        }
        val raw = prefs.getString(keyFor(buildingId), null)
        if (raw.isNullOrBlank()) {
            _extrasMap.value = emptyMap()
            return
        }
        _extrasMap.value = parseMap(raw)
    }

    fun getExtras(announcementId: String): AnnouncementExtras? = _extrasMap.value[announcementId]

    fun saveExtras(buildingId: String, extras: AnnouncementExtras): AnnouncementExtras {
        ensureLoaded(buildingId)
        val updated = extras.copy(updatedAt = System.currentTimeMillis())
        val next = _extrasMap.value.toMutableMap().apply { put(updated.announcementId, updated) }
        persist(buildingId, next)
        return updated
    }

    fun togglePinned(buildingId: String, announcementId: String): AnnouncementExtras {
        ensureLoaded(buildingId)
        val current = _extrasMap.value[announcementId] ?: AnnouncementExtras(announcementId = announcementId)
        val updated = current.copy(isPinned = !current.isPinned, updatedAt = System.currentTimeMillis())
        val next = _extrasMap.value.toMutableMap().apply { put(announcementId, updated) }
        persist(buildingId, next)
        return updated
    }

    fun markUnitRead(buildingId: String, announcementId: String, unitId: String): AnnouncementExtras? {
        if (unitId.isBlank()) return null
        ensureLoaded(buildingId)
        val current = _extrasMap.value[announcementId] ?: AnnouncementExtras(announcementId = announcementId)
        val now = System.currentTimeMillis()
        val nextReads = current.readByUnitIds.toMutableMap().apply { put(unitId, now) }
        val updated = current.copy(readByUnitIds = nextReads, updatedAt = now)
        val next = _extrasMap.value.toMutableMap().apply { put(announcementId, updated) }
        persist(buildingId, next)
        return updated
    }

    fun removeExtras(buildingId: String, announcementId: String) {
        ensureLoaded(buildingId)
        if (!_extrasMap.value.containsKey(announcementId)) return
        val next = _extrasMap.value.toMutableMap().apply { remove(announcementId) }
        persist(buildingId, next)
    }

    fun mergeRemoteExtras(buildingId: String, remote: Map<String, AnnouncementExtras>) {
        if (buildingId.isBlank()) return
        ensureLoaded(buildingId)
        val next = _extrasMap.value.toMutableMap()
        var changed = false
        remote.forEach { (id, remoteItem) ->
            val local = next[id]
            if (local == null) {
                next[id] = remoteItem
                changed = true
            } else {
                val mergedReads = local.readByUnitIds.toMutableMap()
                var readsChanged = false
                remoteItem.readByUnitIds.forEach { (unitId, ts) ->
                    val existingTs = mergedReads[unitId] ?: 0L
                    if (ts > existingTs) {
                        mergedReads[unitId] = ts
                        readsChanged = true
                    }
                }
                val winner = if (remoteItem.updatedAt >= local.updatedAt) remoteItem else local
                val combined = winner.copy(readByUnitIds = mergedReads)
                if (combined != local || readsChanged) {
                    next[id] = combined
                    changed = true
                }
            }
        }
        if (changed) {
            persist(buildingId, next)
        }
    }

    private fun ensureLoaded(buildingId: String) {
        if (buildingId != activeBuildingId) {
            loadForBuilding(buildingId)
        }
    }

    private fun persist(buildingId: String, map: Map<String, AnnouncementExtras>) {
        activeBuildingId = buildingId
        _extrasMap.value = map
        if (buildingId.isBlank()) return
        val root = JSONObject()
        map.forEach { (id, item) ->
            root.put(id, item.toJson())
        }
        prefs.edit().putString(keyFor(buildingId), root.toString()).apply()
    }

    private fun parseMap(raw: String): Map<String, AnnouncementExtras> = try {
        val root = JSONObject(raw)
        val result = mutableMapOf<String, AnnouncementExtras>()
        root.keys().forEach { key ->
            root.optJSONObject(key)?.let { obj ->
                val item = AnnouncementExtras.fromJson(obj)
                if (item.announcementId.isNotBlank()) {
                    result[item.announcementId] = item
                }
            }
        }
        result
    } catch (_: Throwable) {
        emptyMap()
    }

    private fun keyFor(buildingId: String): String = "extras_$buildingId"

    companion object {
        private const val PREFS_NAME = "parmis_announcement_extras"
    }
}
