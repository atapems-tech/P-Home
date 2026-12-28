package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.VisitorLogEntity
import kotlinx.coroutines.flow.Flow

/**
 * رابط دسترسی داده (DAO) برای لاگ تردد و مراجعین مجتمع با پشتیبانی از صف آفلاین و همگام‌سازی.
 */
@Dao
interface VisitorLogDao {

    @Query("SELECT * FROM visitor_logs ORDER BY entryTimestamp DESC")
    fun getAllVisitorLogsFlow(): Flow<List<VisitorLogEntity>>

    @Query("SELECT * FROM visitor_logs ORDER BY entryTimestamp DESC")
    suspend fun getAllVisitorLogs(): List<VisitorLogEntity>

    @Query("SELECT * FROM visitor_logs WHERE status = 'INSIDE' ORDER BY entryTimestamp DESC")
    fun getActiveInsideVisitorsFlow(): Flow<List<VisitorLogEntity>>

    @Query("SELECT * FROM visitor_logs WHERE unitId = :unitId ORDER BY entryTimestamp DESC")
    fun getVisitorLogsByUnitFlow(unitId: String): Flow<List<VisitorLogEntity>>

    @Query("SELECT * FROM visitor_logs WHERE id = :id LIMIT 1")
    suspend fun getVisitorLogById(id: String): VisitorLogEntity?

    @Query("SELECT * FROM visitor_logs WHERE visitorPassCode = :passCode LIMIT 1")
    suspend fun getVisitorLogByPassCode(passCode: String): VisitorLogEntity?

    @Query("SELECT * FROM visitor_logs WHERE isSyncedWithServer = 0 ORDER BY createdTimestamp ASC")
    fun getUnsyncedVisitorLogsFlow(): Flow<List<VisitorLogEntity>>

    @Query("SELECT * FROM visitor_logs WHERE isSyncedWithServer = 0")
    suspend fun getUnsyncedVisitorLogs(): List<VisitorLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisitorLog(log: VisitorLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVisitorLogs(logs: List<VisitorLogEntity>)

    @Update
    suspend fun updateVisitorLog(log: VisitorLogEntity)

    @Query("UPDATE visitor_logs SET exitTimestamp = :exitTime, status = 'EXITED', isSyncedWithServer = 0, updatedAt = :exitTime, syncStatus = 'PENDING_SYNC' WHERE id = :id")
    suspend fun recordVisitorExit(id: String, exitTime: Long = System.currentTimeMillis())

    @Query("UPDATE visitor_logs SET isSyncedWithServer = 1, syncStatus = 'SYNCED' WHERE isSyncedWithServer = 0")
    suspend fun markAllVisitorLogsAsSynced()

    @Query("UPDATE visitor_logs SET isSyncedWithServer = 1, syncStatus = 'SYNCED' WHERE id IN (:ids)")
    suspend fun markVisitorLogsAsSynced(ids: List<String>)

    @Delete
    suspend fun deleteVisitorLogEntity(log: VisitorLogEntity)

    @Query("DELETE FROM visitor_logs WHERE id = :id")
    suspend fun deleteVisitorLog(id: String)
}
