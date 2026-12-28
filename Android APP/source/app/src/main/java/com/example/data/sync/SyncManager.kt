package com.example.data.sync

import com.example.data.dao.BuildingDao
import com.example.data.dao.ResidentDao
import com.example.data.dao.VisitorLogDao
import com.example.data.model.AuditLogEntity
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * نتیجه اجرای همگام‌سازی دوطرفه داده‌ها بین پایگاه محلی Room و سرور ابری
 */
data class SyncResult(
    val success: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val residentsDownloaded: Int = 0,
    val residentsUploaded: Int = 0,
    val visitorLogsUploaded: Int = 0,
    val visitorLogsDownloaded: Int = 0,
    val message: String? = null
)

/**
 * وضعیت‌های مختلف ماشین وضعیت همگام‌سازی
 */
sealed class SyncState {
    object Idle : SyncState()
    object Syncing : SyncState()
    data class Success(val result: SyncResult) : SyncState()
    data class Error(val message: String, val timestamp: Long = System.currentTimeMillis()) : SyncState()
}

/**
 * اینترفیس ارتباط با سرور ابری مجتمع (Cloud / Server Backend)
 */
interface CloudBuildingService {
    suspend fun checkServerReachability(): Boolean
    suspend fun fetchServerResidents(buildingId: String): List<ResidentInfoEntity>
    suspend fun fetchServerUnits(buildingId: String): List<UnitEntity>
    suspend fun fetchServerVisitorLogs(buildingId: String): List<VisitorLogEntity>
    suspend fun pushVisitorLogs(buildingId: String, logs: List<VisitorLogEntity>): List<String>
    suspend fun pushResidentUpdates(buildingId: String, residents: List<ResidentInfoEntity>): Boolean
}

/**
 * پیاده‌سازی مرجع سرور ابری مجتمع مبتنی بر رله و شبیه‌سازی اتصال
 */
@Deprecated("Use DefaultRoomFirestoreSyncService in production; retained for legacy unit tests.")
class DefaultCloudBuildingService(
    private val relay: StoreAndForwardRelay
) : CloudBuildingService {

    // حافظه ابری برای ساکنان و ترددها به‌صورت عملیاتی و بدون داده آزمایشی اولیه
    private val cloudResidents = mutableMapOf<String, ResidentInfoEntity>()
    private val cloudVisitorLogs = mutableMapOf<String, VisitorLogEntity>()

    override suspend fun checkServerReachability(): Boolean {
        return relay.isManagerOnline.value
    }

    override suspend fun fetchServerResidents(buildingId: String): List<ResidentInfoEntity> {
        return cloudResidents.values.filter { it.buildingId == buildingId }
    }

    override suspend fun fetchServerUnits(buildingId: String): List<UnitEntity> {
        return emptyList()
    }

    override suspend fun fetchServerVisitorLogs(buildingId: String): List<VisitorLogEntity> {
        return cloudVisitorLogs.values.filter { it.buildingId == buildingId }
    }

    override suspend fun pushVisitorLogs(buildingId: String, logs: List<VisitorLogEntity>): List<String> {
        val acceptedIds = mutableListOf<String>()
        logs.forEach { log ->
            cloudVisitorLogs[log.id] = log.copy(isSyncedWithServer = true)
            acceptedIds.add(log.id)
        }
        return acceptedIds
    }

    override suspend fun pushResidentUpdates(buildingId: String, residents: List<ResidentInfoEntity>): Boolean {
        residents.forEach { res ->
            cloudResidents[res.unitId] = res
        }
        return true
    }

    fun updateServerResidentDirectly(resident: ResidentInfoEntity) {
        cloudResidents[resident.unitId] = resident
    }
}

/**
 * کلاس مدیریت همگام‌سازی دوطرفه داده‌ها (SyncManager)
 * وظیفه:
 * ۱. پایش وضعیت ارتباط شبکه و اتصال گوشی مدیر/سرور.
 * ۲. دریافت تغییرات جدید سرور و به‌روزرسانی آنی کش مشخصات ساکنان (Resident Cache) هنگام برقراری مجدد اتصال.
 * ۳. ارسال لاگ‌های تردد محلی، مراجعان و رکوردهای آفلاین به سرور (Upload Unsynced Logs).
 * ۴. علامت‌گذاری رکوردهای محلی با فلگ همگام‌شده (isSyncedWithServer).
 */
class SyncManager(
    private val buildingDao: BuildingDao,
    private val residentDao: ResidentDao,
    private val visitorLogDao: VisitorLogDao,
    val cloudService: CloudBuildingService,
    private val relay: StoreAndForwardRelay,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _lastSyncTimestamp = MutableStateFlow(relay.lastSyncTimestamp.value)
    val lastSyncTimestamp: StateFlow<Long> = _lastSyncTimestamp.asStateFlow()

    private val _unsyncedRecordsCount = MutableStateFlow(0)
    val unsyncedRecordsCount: StateFlow<Int> = _unsyncedRecordsCount.asStateFlow()

    private var previousOnlineState: Boolean = relay.isManagerOnline.value

    init {
        // ۱. پایش مداوم تعداد رکوردهای آفلاین ثبت‌شده در انتظار ارسال
        scope.launch(ioDispatcher) {
            visitorLogDao.getUnsyncedVisitorLogsFlow().collectLatest { unsynced ->
                _unsyncedRecordsCount.value = unsynced.size
            }
        }

        // ۲. پایش اتصال شبکه؛ به محض برقراری مجدد اتصال، همگام‌سازی خودکار کش ساکنان و مراجعان اجرا می‌شود
        scope.launch(ioDispatcher) {
            relay.isManagerOnline.collect { isOnline ->
                if (isOnline && !previousOnlineState) {
                    performBidirectionalSync()
                }
                previousOnlineState = isOnline
            }
        }
    }

    /**
     * همگام‌سازی دوطرفه کامل (Bidirectional Synchronization):
     * - مرحله ۱: ارسال لاگ‌های محلی همگام‌نشده به سرور (Upload Unsynced Visitor Logs & Resident Updates)
     * - مرحله ۲: دریافت آخرین مشخصات ساکنان از سرور و به‌روزرسانی کش محلی Room با timestamp تازه
     * - مرحله ۳: دریافت لاگ‌های جدید یا به‌روزرسانی‌شده تردد از سرور
     */
    suspend fun performBidirectionalSync(buildingId: String? = null): SyncResult = withContext(ioDispatcher) {
        val targetBuildingId = buildingId?.takeIf { it.isNotBlank() } ?: buildingDao.getPrimaryBuilding()?.id
        if (targetBuildingId.isNullOrBlank()) {
            return@withContext SyncResult(
                success = false,
                message = "ابتدا اطلاعات ساختمان را ثبت کنید تا همگام‌سازی انجام شود."
            )
        }
        val reachable = cloudService.checkServerReachability()
        if (!reachable) {
            val errorMsg = "عدم برقراری ارتباط با سرور ابری؛ همگام‌سازی در حافظه محلی متوقف شد."
            _syncState.value = SyncState.Error(errorMsg)
            return@withContext SyncResult(
                success = false,
                message = errorMsg
            )
        }

        _syncState.value = SyncState.Syncing

        try {
            // ۱. آپلود رکوردهای آفلاین مراجعین به سرور
            val unsyncedVisitorLogs = visitorLogDao.getUnsyncedVisitorLogs()
            var uploadedVisitorsCount = 0
            if (unsyncedVisitorLogs.isNotEmpty()) {
                val acceptedIds = cloudService.pushVisitorLogs(targetBuildingId, unsyncedVisitorLogs)
                if (acceptedIds.isNotEmpty()) {
                    visitorLogDao.markVisitorLogsAsSynced(acceptedIds)
                    uploadedVisitorsCount = acceptedIds.size
                }
            }

            // ۲. دانلود آخرین مشخصات ساکنان از سرور و به‌روزرسانی کش محلی Room
            val remoteResidents = cloudService.fetchServerResidents(targetBuildingId)
            var downloadedResidentsCount = 0
            if (remoteResidents.isNotEmpty()) {
                val updatedCacheEntities = remoteResidents.map { remoteRes ->
                    remoteRes.copy(
                        lastCachedTimestamp = System.currentTimeMillis(),
                        isOfflineAvailable = true
                    )
                }
                residentDao.insertResidentsInfo(updatedCacheEntities)
                downloadedResidentsCount = updatedCacheEntities.size

                // همگام‌سازی نام و مشخصات در جدول واحدهای اصلی
                updatedCacheEntities.forEach { cached ->
                    val targetUnit = buildingDao.getUnitByNumber(cached.unitNumber)
                    if (targetUnit != null) {
                        buildingDao.updateUnit(
                            targetUnit.copy(
                                residentName = cached.fullName,
                                residentPhone = cached.phoneNumber,
                                personCount = cached.occupantCount
                            )
                        )
                    }
                }
            }

            // ۳. دانلود لاگ‌های جدید یا به‌روزرسانی‌شده مراجعین از سرور
            val remoteVisitorLogs = cloudService.fetchServerVisitorLogs(targetBuildingId)
            var downloadedVisitorsCount = 0
            if (remoteVisitorLogs.isNotEmpty()) {
                val localById = visitorLogDao.getAllVisitorLogsFlow().first().associateBy { it.id }
                val logsToUpsert = remoteVisitorLogs.filter { remote ->
                    val local = localById[remote.id]
                    when {
                        local == null -> true
                        !local.isSyncedWithServer -> false
                        remote.updatedAt > local.updatedAt -> true
                        (remote.exitTimestamp ?: 0L) > (local.exitTimestamp ?: 0L) -> true
                        remote.status == "EXITED" && local.status != "EXITED" -> true
                        else -> false
                    }
                }
                if (logsToUpsert.isNotEmpty()) {
                    visitorLogDao.insertVisitorLogs(logsToUpsert.map { it.copy(isSyncedWithServer = true, syncStatus = "SYNCED") })
                    downloadedVisitorsCount = logsToUpsert.size
                }
            }

            val now = System.currentTimeMillis()
            _lastSyncTimestamp.value = now
            relay.triggerManualSync()

            // ثبت لاگ ممیزی همگام‌سازی موفق در پایگاه داده محلی
            buildingDao.insertAuditLog(
                AuditLogEntity(
                    buildingId = targetBuildingId,
                    actionType = "BIDIRECTIONAL_SYNC_COMPLETED",
                    description = "همگام‌سازی دوطرفه با سرور انجام شد. کش $downloadedResidentsCount ساکن به‌روزرسانی شد و $uploadedVisitorsCount لاگ مراجعین ارسال گردید.",
                    performedBy = "سامانه همگام‌سازی خودکار",
                    details = "ساکنان دریافت‌شده: $downloadedResidentsCount | ترددهای ارسالی: $uploadedVisitorsCount | ترددهای دریافتی: $downloadedVisitorsCount"
                )
            )

            val result = SyncResult(
                success = true,
                timestamp = now,
                residentsDownloaded = downloadedResidentsCount,
                residentsUploaded = 0,
                visitorLogsUploaded = uploadedVisitorsCount,
                visitorLogsDownloaded = downloadedVisitorsCount,
                message = "همگام‌سازی دوطرفه با موفقیت انجام شد."
            )

            _syncState.value = SyncState.Success(result)
            return@withContext result

        } catch (e: Exception) {
            val errorMsg = "خطا در حین همگام‌سازی با سرور: ${e.message}"
            _syncState.value = SyncState.Error(errorMsg)
            return@withContext SyncResult(
                success = false,
                message = errorMsg
            )
        }
    }

    /**
     * همگام‌سازی فوری مشخصات ساکنان هنگام بازگشت اتصال
     */
    suspend fun syncCachedResidents(buildingId: String? = null): Int = withContext(ioDispatcher) {
        val targetBuildingId = buildingId?.takeIf { it.isNotBlank() } ?: buildingDao.getPrimaryBuilding()?.id
            ?: return@withContext 0
        if (!cloudService.checkServerReachability()) return@withContext 0

        val remoteResidents = cloudService.fetchServerResidents(targetBuildingId)
        if (remoteResidents.isNotEmpty()) {
            val updated = remoteResidents.map {
                it.copy(
                    lastCachedTimestamp = System.currentTimeMillis(),
                    isOfflineAvailable = true
                )
            }
            residentDao.insertResidentsInfo(updated)
            return@withContext updated.size
        }
        return@withContext 0
    }

    /**
     * تغییر دستی وضعیت اتصال و راه‌اندازی همگام‌سازی در صورت آنلاین شدن
     */
    fun setOnlineStatus(online: Boolean) {
        relay.setManagerOnline(online)
    }
}
