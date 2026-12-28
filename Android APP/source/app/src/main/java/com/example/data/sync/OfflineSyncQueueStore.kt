package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.data.database.AppDatabase
import com.example.data.database.SyncOutboxEntity
import com.example.data.sync.FirestoreSubcollectionSyncHelper.awaitTask
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class QueuedSyncOpType {
    MERGE_SET,
    DELETE
}

data class PendingSyncOperation(
    val id: String,
    val buildingId: String,
    val domain: String,
    val relativeDocPath: String,
    val opType: QueuedSyncOpType,
    val payloadJson: String,
    val clientUpdatedAt: Long,
    val retryCount: Int = 0
)

data class SyncFlushResult(
    val flushedCount: Int = 0,
    val remainingCount: Int = 0,
    val failedCount: Int = 0,
    val lastError: String? = null
)

/**
 * صف ماندگار آفلاین (Last-Write-Wins) برای همگام‌سازی خودکار همه استورها و تنظیمات ابری ساختمان.
 * - فقط داده‌های ابری مجتمع را صف‌بندی می‌کند؛ تنظیمات نمای کاربری و تصویر پس‌زمینه هرگز وارد این صف نمی‌شوند.
 * - اگر برای یک سند واحد چند تغییر آفلاین ثبت شود، جدیدترین تغییر بر اساس clientUpdatedAt جایگزین می‌شود.
 */
object OfflineSyncQueueStore {

    private const val TAG = "OfflineSyncQueue"
    private const val PREFS_NAME = "phome_offline_sync_queue_prefs"
    private const val KEY_QUEUE_JSON = "pending_ops_v1"
    private const val MAX_QUEUE_SIZE = 250
    private const val MAX_RETRY_ATTEMPTS = 8

    private val lock = Any()
    private val flushMutex = Mutex()

    private val _pendingCount = MutableStateFlow(0)
    val pendingCount: StateFlow<Int> = _pendingCount.asStateFlow()

    private val _activeSyncError = MutableStateFlow<String?>(null)
    val activeSyncError: StateFlow<String?> = _activeSyncError.asStateFlow()

    private val _isFlushing = MutableStateFlow(false)
    val isFlushing: StateFlow<Boolean> = _isFlushing.asStateFlow()

    private val _lastFlushResult = MutableStateFlow<SyncFlushResult?>(null)
    val lastFlushResult: StateFlow<SyncFlushResult?> = _lastFlushResult.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            val appCtx = context.applicationContext
            var ops = readOpsLocked(appCtx)
            if (ops.isEmpty()) {
                val legacyOps = readLegacyOpsLocked(appCtx)
                if (legacyOps.isNotEmpty()) {
                    writeOpsLocked(appCtx, legacyOps)
                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
                    ops = readOpsLocked(appCtx)
                }
            }
            _pendingCount.value = ops.size
            initialized = true
        }
    }

    fun reportRealtimeError(domainLabel: String, rawMessage: String?) {
        val clean = sanitizeErrorMessage(domainLabel, rawMessage)
        if (clean != null) {
            _activeSyncError.value = clean
        }
    }

    fun clearSyncError() {
        _activeSyncError.value = null
    }

    fun enqueue(
        context: Context,
        buildingId: String,
        domain: String,
        relativeDocPath: String,
        opType: QueuedSyncOpType,
        payload: Map<String, Any?> = emptyMap(),
        clientUpdatedAt: Long = System.currentTimeMillis()
    ) {
        if (buildingId.isBlank() || relativeDocPath.isBlank()) return
        val appCtx = context.applicationContext
        val payloadStr = if (opType == QueuedSyncOpType.MERGE_SET) mapToJsonObject(payload).toString() else "{}"
        synchronized(lock) {
            val ops = readOpsLocked(appCtx).toMutableList()
            val existingIdx = ops.indexOfFirst {
                it.buildingId == buildingId && it.relativeDocPath == relativeDocPath
            }
            val nextOp = PendingSyncOperation(
                id = if (existingIdx >= 0) ops[existingIdx].id else UUID.randomUUID().toString(),
                buildingId = buildingId,
                domain = domain,
                relativeDocPath = relativeDocPath,
                opType = opType,
                payloadJson = payloadStr,
                clientUpdatedAt = clientUpdatedAt,
                retryCount = 0
            )
            if (existingIdx >= 0) {
                // استراتژی آخرین تغییر برنده (Last-Write-Wins)
                if (clientUpdatedAt >= ops[existingIdx].clientUpdatedAt) {
                    ops[existingIdx] = nextOp
                }
            } else {
                ops.add(nextOp)
            }
            while (ops.size > MAX_QUEUE_SIZE) {
                ops.removeAt(0)
            }
            writeOpsLocked(appCtx, ops)
            _pendingCount.value = ops.size
            initialized = true
        }
    }

    fun getPendingOps(context: Context, buildingId: String? = null): List<PendingSyncOperation> {
        val appCtx = context.applicationContext
        return synchronized(lock) {
            val all = readOpsLocked(appCtx)
            if (buildingId.isNullOrBlank()) all else all.filter { it.buildingId == buildingId }
        }
    }

    /**
     * ابتدا ارسال مستقیم به Firestore انجام می‌شود؛ در صورت آفلاین بودن یا بروز خطا،
     * تغییر به‌صورت ماندگار در صف محلی ذخیره می‌شود تا با برقراری اتصال مجدد ارسال گردد.
     */
    fun pushOrEnqueue(
        context: Context,
        firestore: FirebaseFirestore?,
        buildingId: String,
        domain: String,
        relativeDocPath: String,
        payload: Map<String, Any?>,
        clientUpdatedAt: Long = System.currentTimeMillis()
    ) {
        if (buildingId.isBlank() || relativeDocPath.isBlank()) return
        if (firestore == null) {
            enqueue(context, buildingId, domain, relativeDocPath, QueuedSyncOpType.MERGE_SET, payload, clientUpdatedAt)
            return
        }
        val docRef = firestore.document("${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/$relativeDocPath")
        runCatching {
            docRef.set(payload, SetOptions.merge())
                .addOnSuccessListener {
                    removeMatchingQueuedOp(context, buildingId, relativeDocPath, clientUpdatedAt)
                }
                .addOnFailureListener { err ->
                    Log.w(TAG, "Direct push failed [$domain]: ${err.message}; queuing for retry.")
                    enqueue(context, buildingId, domain, relativeDocPath, QueuedSyncOpType.MERGE_SET, payload, clientUpdatedAt)
                    reportRealtimeError(domain, err.message)
                }
        }.onFailure { err ->
            Log.w(TAG, "Direct push exception [$domain]: ${err.message}; queuing for retry.")
            enqueue(context, buildingId, domain, relativeDocPath, QueuedSyncOpType.MERGE_SET, payload, clientUpdatedAt)
            reportRealtimeError(domain, err.message)
        }
    }

    fun deleteOrEnqueue(
        context: Context,
        firestore: FirebaseFirestore?,
        buildingId: String,
        domain: String,
        relativeDocPath: String,
        clientUpdatedAt: Long = System.currentTimeMillis()
    ) {
        if (buildingId.isBlank() || relativeDocPath.isBlank()) return
        if (firestore == null) {
            enqueue(context, buildingId, domain, relativeDocPath, QueuedSyncOpType.DELETE, emptyMap(), clientUpdatedAt)
            return
        }
        val docRef = firestore.document("${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/$buildingId/$relativeDocPath")
        runCatching {
            docRef.delete()
                .addOnSuccessListener {
                    removeMatchingQueuedOp(context, buildingId, relativeDocPath, clientUpdatedAt)
                }
                .addOnFailureListener { err ->
                    Log.w(TAG, "Direct delete failed [$domain]: ${err.message}; queuing for retry.")
                    enqueue(context, buildingId, domain, relativeDocPath, QueuedSyncOpType.DELETE, emptyMap(), clientUpdatedAt)
                    reportRealtimeError(domain, err.message)
                }
        }.onFailure { err ->
            enqueue(context, buildingId, domain, relativeDocPath, QueuedSyncOpType.DELETE, emptyMap(), clientUpdatedAt)
            reportRealtimeError(domain, err.message)
        }
    }

    suspend fun flushQueue(
        context: Context,
        buildingId: String? = null,
        customFirestore: FirebaseFirestore? = null
    ): SyncFlushResult = withContext(Dispatchers.IO) {
        flushMutex.withLock {
            _isFlushing.value = true
            try {
                val appCtx = context.applicationContext
                val fs = customFirestore ?: CommunityAndFinanceCloudSync.resolveFirestore(appCtx)
                val ops = getPendingOps(appCtx)
                if (ops.isEmpty()) {
                    _pendingCount.value = 0
                    val emptyRes = SyncFlushResult(flushedCount = 0, remainingCount = 0)
                    _lastFlushResult.value = emptyRes
                    return@withLock emptyRes
                }
                if (fs == null) {
                    val offlineRes = SyncFlushResult(
                        flushedCount = 0,
                        remainingCount = ops.size,
                        failedCount = 0,
                        lastError = null
                    )
                    _lastFlushResult.value = offlineRes
                    return@withLock offlineRes
                }

                var flushed = 0
                var failed = 0
                var lastError: String? = null
                val remaining = mutableListOf<PendingSyncOperation>()

                val ordered = ops.sortedBy { it.clientUpdatedAt }
                for (op in ordered) {
                    if (!buildingId.isNullOrBlank() && op.buildingId != buildingId) {
                        remaining.add(op)
                        continue
                    }
                    try {
                        val docRef = fs.document(
                            "${DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS}/${op.buildingId}/${op.relativeDocPath}"
                        )
                        when (op.opType) {
                            QueuedSyncOpType.MERGE_SET -> {
                                val map = jsonObjectToMap(JSONObject(op.payloadJson))
                                docRef.set(map, SetOptions.merge()).awaitTask()
                            }
                            QueuedSyncOpType.DELETE -> {
                                docRef.delete().awaitTask()
                            }
                        }
                        flushed++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failed++
                        val cleanErr = sanitizeErrorMessage(op.domain, e.message)
                        if (cleanErr != null) lastError = cleanErr
                        if (op.retryCount + 1 < MAX_RETRY_ATTEMPTS) {
                            remaining.add(op.copy(retryCount = op.retryCount + 1))
                        } else {
                            Log.e(TAG, "Dropping op ${op.relativeDocPath} after $MAX_RETRY_ATTEMPTS retries: ${e.message}")
                        }
                    }
                }

                synchronized(lock) {
                    writeOpsLocked(appCtx, remaining)
                    _pendingCount.value = remaining.size
                }
                if (failed == 0 && flushed > 0) {
                    _activeSyncError.value = null
                } else if (lastError != null) {
                    _activeSyncError.value = lastError
                }
                val result = SyncFlushResult(
                    flushedCount = flushed,
                    remainingCount = remaining.size,
                    failedCount = failed,
                    lastError = lastError
                )
                _lastFlushResult.value = result
                result
            } finally {
                _isFlushing.value = false
            }
        }
    }

    fun clearAllForTest(context: Context) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            runBlocking { AppDatabase.getDatabase(appCtx, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob())).syncOutboxDao().clear() }
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
            _pendingCount.value = 0
            _activeSyncError.value = null
            _isFlushing.value = false
            _lastFlushResult.value = null
            initialized = true
        }
    }

    private fun removeMatchingQueuedOp(
        context: Context,
        buildingId: String,
        relativeDocPath: String,
        appliedAt: Long
    ) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            val ops = readOpsLocked(appCtx)
            val filtered = ops.filterNot {
                it.buildingId == buildingId &&
                    it.relativeDocPath == relativeDocPath &&
                    it.clientUpdatedAt <= appliedAt
            }
            if (filtered.size != ops.size) {
                writeOpsLocked(appCtx, filtered)
                _pendingCount.value = filtered.size
            }
        }
    }

    private fun readOpsLocked(appCtx: Context): List<PendingSyncOperation> {
        return runBlocking {
            AppDatabase.getDatabase(appCtx, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob()))
                .syncOutboxDao()
                .getAll()
                .map { entity ->
                    PendingSyncOperation(
                        id = entity.id,
                        buildingId = entity.buildingId,
                        domain = entity.domain,
                        relativeDocPath = entity.relativeDocPath,
                        opType = runCatching { QueuedSyncOpType.valueOf(entity.opType) }
                            .getOrDefault(QueuedSyncOpType.MERGE_SET),
                        payloadJson = entity.payloadJson,
                        clientUpdatedAt = entity.clientUpdatedAt,
                        retryCount = entity.retryCount
                    )
                }
        }
    }

    private fun readLegacyOpsLocked(appCtx: Context): List<PendingSyncOperation> {
        val raw = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_QUEUE_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val opType = runCatching {
                        QueuedSyncOpType.valueOf(obj.optString("opType", QueuedSyncOpType.MERGE_SET.name))
                    }.getOrDefault(QueuedSyncOpType.MERGE_SET)
                    add(
                        PendingSyncOperation(
                            id = obj.optString("id"),
                            buildingId = obj.optString("buildingId"),
                            domain = obj.optString("domain"),
                            relativeDocPath = obj.optString("relativeDocPath"),
                            opType = opType,
                            payloadJson = obj.optString("payloadJson", "{}"),
                            clientUpdatedAt = obj.optLong("clientUpdatedAt", 0L),
                            retryCount = obj.optInt("retryCount", 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeOpsLocked(appCtx: Context, ops: List<PendingSyncOperation>) {
        runBlocking {
            val dao = AppDatabase.getDatabase(appCtx, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob())).syncOutboxDao()
            dao.clear()
            dao.insertAll(ops.map { op ->
                SyncOutboxEntity(
                    id = op.id,
                    buildingId = op.buildingId,
                    domain = op.domain,
                    relativeDocPath = op.relativeDocPath,
                    opType = op.opType.name,
                    payloadJson = op.payloadJson,
                    clientUpdatedAt = op.clientUpdatedAt,
                    retryCount = op.retryCount
                )
            })
        }
    }

    private fun sanitizeErrorMessage(domain: String, raw: String?): String? {
        val msg = raw?.trim().orEmpty()
        if (msg.contains("UNAUTHENTICATED", ignoreCase = true)) return null
        val shortReason = when {
            msg.contains("PERMISSION_DENIED", ignoreCase = true) -> "عدم مجوز دسترسی در سرور"
            msg.contains("UNAVAILABLE", ignoreCase = true) || msg.contains("network", ignoreCase = true) ->
                "اختلال ارتباط با سرور ابری"
            msg.contains("DEADLINE_EXCEEDED", ignoreCase = true) || msg.contains("timeout", ignoreCase = true) ->
                "زمان انتظار ارتباط با سرور تمام شد"
            msg.isNotBlank() -> msg.take(70)
            else -> "خطا در همگام‌سازی"
        }
        return if (domain.isNotBlank()) "خطای همگام‌سازی $domain: $shortReason" else shortReason
    }

    internal fun mapToJsonObject(map: Map<String, Any?>): JSONObject {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, toJsonValue(v)) }
        return obj
    }

    private fun toJsonValue(value: Any?): Any? = when (value) {
        null -> JSONObject.NULL
        is Map<*, *> -> {
            val nested = JSONObject()
            value.forEach { (k, v) -> if (k != null) nested.put(k.toString(), toJsonValue(v)) }
            nested
        }
        is List<*> -> {
            val arr = JSONArray()
            value.forEach { arr.put(toJsonValue(it)) }
            arr
        }
        is Number, is Boolean, is String -> value
        else -> value.toString()
    }

    internal fun jsonObjectToMap(obj: JSONObject): Map<String, Any?> {
        val result = linkedMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            result[key] = fromJsonValue(obj.opt(key))
        }
        return result
    }

    private fun fromJsonValue(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> jsonObjectToMap(value)
        is JSONArray -> buildList {
            for (i in 0 until value.length()) {
                add(fromJsonValue(value.opt(i)))
            }
        }
        else -> value
    }
}
