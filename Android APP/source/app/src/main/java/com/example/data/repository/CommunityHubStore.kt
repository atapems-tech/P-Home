package com.example.data.repository

import android.content.Context
import com.example.util.PersianDateUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class PollOptionItem(
    val id: String,
    val text: String
)

data class BuildingPoll(
    val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val title: String,
    val description: String = "",
    val options: List<PollOptionItem>,
    val votesByUnitId: Map<String, String> = emptyMap(),
    val deadlineDate: String = "",
    val isClosed: Boolean = false,
    val createdDate: String = PersianDateUtil.todayJalali(),
    val createdTimestamp: Long = System.currentTimeMillis()
) {
    val totalVotes: Int get() = votesByUnitId.size

    fun voteCountForOption(optionId: String): Int =
        votesByUnitId.values.count { it == optionId }

    fun votePercentForOption(optionId: String): Float {
        if (totalVotes == 0) return 0f
        return (voteCountForOption(optionId).toFloat() / totalVotes.toFloat()).coerceIn(0f, 1f)
    }

    fun selectedOptionForUnit(unitId: String): String? = votesByUnitId[unitId]
}

data class DirectMessageItem(
    val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val unitId: String,
    val unitNumber: Int,
    val residentName: String,
    val senderRole: String, // "MANAGER" or "RESIDENT"
    val body: String,
    val timestampLabel: String = PersianDateUtil.nowJalaliDateTime(),
    val createdTimestamp: Long = System.currentTimeMillis(),
    val isReadByManager: Boolean = senderRole == "MANAGER",
    val isReadByResident: Boolean = senderRole == "RESIDENT"
)

data class DirectMessageThreadSummary(
    val unitId: String,
    val unitNumber: Int,
    val residentName: String,
    val lastMessage: DirectMessageItem,
    val unreadForManager: Int,
    val unreadForResident: Int
)

/**
 * مخزن محلی واکنش‌گرا برای نظرسنجی/رای‌گیری مصوبات ساختمان و گفتگوی مستقیم مدیر و ساکنان
 */
class CommunityHubStore(context: Context) {

    private val prefs = context.getSharedPreferences("parmis_community_hub_prefs", Context.MODE_PRIVATE)

    private val _polls = MutableStateFlow<List<BuildingPoll>>(emptyList())
    val polls: StateFlow<List<BuildingPoll>> = _polls.asStateFlow()

    private val _messages = MutableStateFlow<List<DirectMessageItem>>(emptyList())
    val messages: StateFlow<List<DirectMessageItem>> = _messages.asStateFlow()

    @Volatile
    private var activeBuildingId: String = DEFAULT_BLD

    fun loadForBuilding(buildingId: String) {
        val key = buildingId.trim().ifBlank { DEFAULT_BLD }
        activeBuildingId = key
        _polls.value = readPolls(key)
        _messages.value = readMessages(key)
    }

    // --- Polls ---
    fun createPoll(
        buildingId: String,
        title: String,
        description: String,
        optionLabels: List<String>,
        deadlineDate: String
    ): BuildingPoll {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val cleanOptions = optionLabels.map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(5)
            .mapIndexed { idx, label -> PollOptionItem(id = "opt_${idx + 1}_${UUID.randomUUID().toString().take(4)}", text = label) }

        val poll = BuildingPoll(
            buildingId = key,
            title = title.trim(),
            description = description.trim(),
            options = cleanOptions,
            deadlineDate = deadlineDate.trim()
        )
        val updated = listOf(poll) + readPolls(key)
        savePolls(key, updated)
        if (key == activeBuildingId) _polls.value = updated
        return poll
    }

    fun castVote(buildingId: String, pollId: String, unitId: String, optionId: String): Boolean {
        if (unitId.isBlank()) return false
        val key = buildingId.trim().ifBlank { activeBuildingId }
        var changed = false
        val updated = readPolls(key).map { poll ->
            if (poll.id == pollId && !poll.isClosed && poll.options.any { it.id == optionId }) {
                changed = true
                poll.copy(votesByUnitId = poll.votesByUnitId + (unitId to optionId))
            } else {
                poll
            }
        }
        if (changed) {
            savePolls(key, updated)
            if (key == activeBuildingId) _polls.value = updated
        }
        return changed
    }

    fun setPollClosed(buildingId: String, pollId: String, closed: Boolean) {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val updated = readPolls(key).map { poll ->
            if (poll.id == pollId) poll.copy(isClosed = closed) else poll
        }
        savePolls(key, updated)
        if (key == activeBuildingId) _polls.value = updated
    }

    fun deletePoll(buildingId: String, pollId: String) {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val updated = readPolls(key).filterNot { it.id == pollId }
        savePolls(key, updated)
        if (key == activeBuildingId) _polls.value = updated
    }

    fun mergeRemotePolls(buildingId: String, remotePolls: List<BuildingPoll>) {
        if (remotePolls.isEmpty()) return
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val localById = readPolls(key).associateBy { it.id }.toMutableMap()
        remotePolls.forEach { remote ->
            val existing = localById[remote.id]
            if (existing == null) {
                localById[remote.id] = remote
            } else {
                // Keep union of votes preferring remote for matching unit keys when remote is newer or closed
                val mergedVotes = existing.votesByUnitId + remote.votesByUnitId
                localById[remote.id] = remote.copy(
                    votesByUnitId = mergedVotes,
                    isClosed = remote.isClosed || existing.isClosed
                )
            }
        }
        val merged = localById.values.sortedByDescending { it.createdTimestamp }
        savePolls(key, merged)
        if (key == activeBuildingId) _polls.value = merged
    }

    fun mergeRemoteMessages(buildingId: String, remoteMessages: List<DirectMessageItem>) {
        if (remoteMessages.isEmpty()) return
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val localById = readMessages(key).associateBy { it.id }.toMutableMap()
        remoteMessages.forEach { remote ->
            val existing = localById[remote.id]
            if (existing == null) {
                localById[remote.id] = remote
            } else {
                localById[remote.id] = remote.copy(
                    isReadByManager = existing.isReadByManager || remote.isReadByManager,
                    isReadByResident = existing.isReadByResident || remote.isReadByResident
                )
            }
        }
        val merged = localById.values.sortedBy { it.createdTimestamp }
        saveMessages(key, merged)
        if (key == activeBuildingId) _messages.value = merged
    }

    // --- Direct Messages ---
    fun sendMessage(
        buildingId: String,
        unitId: String,
        unitNumber: Int,
        residentName: String,
        senderRole: String,
        body: String
    ): DirectMessageItem? {
        val cleanBody = body.trim()
        if (cleanBody.isBlank() || unitId.isBlank()) return null
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val normalizedRole = if (senderRole.equals("MANAGER", true)) "MANAGER" else "RESIDENT"
        val item = DirectMessageItem(
            buildingId = key,
            unitId = unitId,
            unitNumber = unitNumber,
            residentName = residentName.ifBlank { "واحد $unitNumber" },
            senderRole = normalizedRole,
            body = cleanBody
        )
        val updated = readMessages(key) + item
        saveMessages(key, updated)
        if (key == activeBuildingId) _messages.value = updated
        return item
    }

    fun markThreadRead(buildingId: String, unitId: String, readerRole: String) {
        val key = buildingId.trim().ifBlank { activeBuildingId }
        val isManager = readerRole.equals("MANAGER", true)
        var changed = false
        val updated = readMessages(key).map { msg ->
            if (msg.unitId == unitId) {
                if (isManager && !msg.isReadByManager) {
                    changed = true
                    msg.copy(isReadByManager = true)
                } else if (!isManager && !msg.isReadByResident) {
                    changed = true
                    msg.copy(isReadByResident = true)
                } else {
                    msg
                }
            } else {
                msg
            }
        }
        if (changed) {
            saveMessages(key, updated)
            if (key == activeBuildingId) _messages.value = updated
        }
    }

    fun buildThreadSummaries(items: List<DirectMessageItem>): List<DirectMessageThreadSummary> {
        return items.groupBy { it.unitId }
            .mapNotNull { (unitId, thread) ->
                val latest = thread.maxByOrNull { it.createdTimestamp } ?: return@mapNotNull null
                DirectMessageThreadSummary(
                    unitId = unitId,
                    unitNumber = latest.unitNumber,
                    residentName = latest.residentName,
                    lastMessage = latest,
                    unreadForManager = thread.count { !it.isReadByManager },
                    unreadForResident = thread.count { !it.isReadByResident }
                )
            }
            .sortedByDescending { it.lastMessage.createdTimestamp }
    }

    private fun readPolls(key: String): List<BuildingPoll> {
        val raw = prefs.getString("polls_$key", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val optArr = o.optJSONArray("options") ?: JSONArray()
                    val options = buildList {
                        for (j in 0 until optArr.length()) {
                            val opt = optArr.getJSONObject(j)
                            add(PollOptionItem(id = opt.getString("id"), text = opt.getString("text")))
                        }
                    }
                    val votesObj = o.optJSONObject("votes") ?: JSONObject()
                    val votes = buildMap {
                        val keys = votesObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            put(k, votesObj.getString(k))
                        }
                    }
                    add(
                        BuildingPoll(
                            id = o.getString("id"),
                            buildingId = o.optString("buildingId", key),
                            title = o.getString("title"),
                            description = o.optString("description", ""),
                            options = options,
                            votesByUnitId = votes,
                            deadlineDate = o.optString("deadlineDate", ""),
                            isClosed = o.optBoolean("isClosed", false),
                            createdDate = o.optString("createdDate", ""),
                            createdTimestamp = o.optLong("createdTimestamp", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.createdTimestamp }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun savePolls(key: String, list: List<BuildingPoll>) {
        val arr = JSONArray()
        list.forEach { poll ->
            val optArr = JSONArray()
            poll.options.forEach { opt ->
                optArr.put(JSONObject().apply {
                    put("id", opt.id)
                    put("text", opt.text)
                })
            }
            val votesObj = JSONObject()
            poll.votesByUnitId.forEach { (unitId, optId) ->
                votesObj.put(unitId, optId)
            }
            arr.put(JSONObject().apply {
                put("id", poll.id)
                put("buildingId", poll.buildingId)
                put("title", poll.title)
                put("description", poll.description)
                put("options", optArr)
                put("votes", votesObj)
                put("deadlineDate", poll.deadlineDate)
                put("isClosed", poll.isClosed)
                put("createdDate", poll.createdDate)
                put("createdTimestamp", poll.createdTimestamp)
            })
        }
        prefs.edit().putString("polls_$key", arr.toString()).apply()
    }

    private fun readMessages(key: String): List<DirectMessageItem> {
        val raw = prefs.getString("messages_$key", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        DirectMessageItem(
                            id = o.getString("id"),
                            buildingId = o.optString("buildingId", key),
                            unitId = o.getString("unitId"),
                            unitNumber = o.optInt("unitNumber", 1),
                            residentName = o.optString("residentName", ""),
                            senderRole = o.optString("senderRole", "RESIDENT"),
                            body = o.optString("body", ""),
                            timestampLabel = o.optString("timestampLabel", ""),
                            createdTimestamp = o.optLong("createdTimestamp", 0L),
                            isReadByManager = o.optBoolean("isReadByManager", false),
                            isReadByResident = o.optBoolean("isReadByResident", false)
                        )
                    )
                }
            }.sortedBy { it.createdTimestamp }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveMessages(key: String, list: List<DirectMessageItem>) {
        val arr = JSONArray()
        list.takeLast(300).forEach { msg ->
            arr.put(JSONObject().apply {
                put("id", msg.id)
                put("buildingId", msg.buildingId)
                put("unitId", msg.unitId)
                put("unitNumber", msg.unitNumber)
                put("residentName", msg.residentName)
                put("senderRole", msg.senderRole)
                put("body", msg.body)
                put("timestampLabel", msg.timestampLabel)
                put("createdTimestamp", msg.createdTimestamp)
                put("isReadByManager", msg.isReadByManager)
                put("isReadByResident", msg.isReadByResident)
            })
        }
        prefs.edit().putString("messages_$key", arr.toString()).apply()
    }

    companion object {
        private const val DEFAULT_BLD = "default_building"
    }
}
