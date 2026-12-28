package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianLiveLocationEntity
import com.example.data.model.TechnicianNotificationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TechnicianDao {

    // --- Technicians ---
    @Query("SELECT * FROM technicians ORDER BY isOnline DESC, completedJobsCount DESC, createdTimestamp DESC")
    fun getAllTechniciansFlow(): Flow<List<TechnicianEntity>>

    @Query("SELECT * FROM technicians ORDER BY isOnline DESC, createdTimestamp DESC")
    suspend fun getAllTechnicians(): List<TechnicianEntity>

    @Query("SELECT * FROM technicians WHERE id = :id LIMIT 1")
    suspend fun getTechnicianById(id: String): TechnicianEntity?

    @Query("SELECT * FROM technicians WHERE userId = :userId LIMIT 1")
    suspend fun getTechnicianByUserId(userId: String): TechnicianEntity?

    @Query("SELECT * FROM technicians WHERE isOnline = 1 AND isVerified = 1")
    suspend fun getOnlineVerifiedTechnicians(): List<TechnicianEntity>

    @Query(
        """
        SELECT * FROM technicians
        WHERE (:statusFilter = 'ALL'
               OR (:statusFilter = 'ONLINE' AND isOnline = 1)
               OR (:statusFilter = 'VERIFIED' AND isVerified = 1)
               OR (:statusFilter = 'PENDING_VERIFY' AND isVerified = 0))
          AND (:category = 'ALL'
               OR (',' || UPPER(REPLACE(specialtiesCsv, ' ', '')) || ',') LIKE '%,' || UPPER(:category) || ',%')
          AND (:query = ''
               OR fullName LIKE '%' || :query || '%'
               OR companyName LIKE '%' || :query || '%'
               OR phoneNumber LIKE '%' || :query || '%'
               OR UPPER(specialtiesCsv) LIKE '%' || UPPER(:query) || '%')
        ORDER BY isOnline DESC, isVerified DESC, completedJobsCount DESC, ratingAverage DESC, createdTimestamp ASC
        LIMIT :limit OFFSET :offset
        """
    )
    fun searchTechniciansPagedFlow(
        query: String,
        statusFilter: String = "ALL",
        category: String = "ALL",
        limit: Int = 25,
        offset: Int = 0
    ): Flow<List<TechnicianEntity>>

    @Query(
        """
        SELECT * FROM technicians
        WHERE (:statusFilter = 'ALL'
               OR (:statusFilter = 'ONLINE' AND isOnline = 1)
               OR (:statusFilter = 'VERIFIED' AND isVerified = 1)
               OR (:statusFilter = 'PENDING_VERIFY' AND isVerified = 0))
          AND (:category = 'ALL'
               OR (',' || UPPER(REPLACE(specialtiesCsv, ' ', '')) || ',') LIKE '%,' || UPPER(:category) || ',%')
          AND (:query = ''
               OR fullName LIKE '%' || :query || '%'
               OR companyName LIKE '%' || :query || '%'
               OR phoneNumber LIKE '%' || :query || '%'
               OR UPPER(specialtiesCsv) LIKE '%' || UPPER(:query) || '%')
        ORDER BY isOnline DESC, isVerified DESC, completedJobsCount DESC, ratingAverage DESC, createdTimestamp ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun searchTechniciansPaged(
        query: String,
        statusFilter: String = "ALL",
        category: String = "ALL",
        limit: Int = 25,
        offset: Int = 0
    ): List<TechnicianEntity>

    @Query(
        """
        SELECT COUNT(*) FROM technicians
        WHERE (:statusFilter = 'ALL'
               OR (:statusFilter = 'ONLINE' AND isOnline = 1)
               OR (:statusFilter = 'VERIFIED' AND isVerified = 1)
               OR (:statusFilter = 'PENDING_VERIFY' AND isVerified = 0))
          AND (:category = 'ALL'
               OR (',' || UPPER(REPLACE(specialtiesCsv, ' ', '')) || ',') LIKE '%,' || UPPER(:category) || ',%')
          AND (:query = ''
               OR fullName LIKE '%' || :query || '%'
               OR companyName LIKE '%' || :query || '%'
               OR phoneNumber LIKE '%' || :query || '%'
               OR UPPER(specialtiesCsv) LIKE '%' || UPPER(:query) || '%')
        """
    )
    fun countTechniciansFilteredFlow(
        query: String,
        statusFilter: String = "ALL",
        category: String = "ALL"
    ): Flow<Int>

    @Query("SELECT COUNT(*) FROM technicians")
    suspend fun countTechnicians(): Int

    @Query(
        """
        SELECT * FROM technicians
        WHERE isOnline = 1 AND isVerified = 1
          AND (',' || UPPER(REPLACE(specialtiesCsv, ' ', '')) || ',') LIKE '%,' || UPPER(:category) || ',%'
        ORDER BY completedJobsCount DESC, ratingAverage DESC, createdTimestamp ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getOnlineVerifiedTechniciansByCategoryPaged(
        category: String,
        limit: Int,
        offset: Int = 0
    ): List<TechnicianEntity>

    @Query(
        """
        SELECT t.* FROM technicians t
        WHERE t.isOnline = 1 AND t.isVerified = 1
          AND (',' || UPPER(REPLACE(t.specialtiesCsv, ' ', '')) || ',') LIKE '%,' || UPPER(:category) || ',%'
          AND NOT EXISTS (
              SELECT 1 FROM technician_notifications n
              WHERE n.orderId = :orderId AND n.technicianId = t.id
          )
        ORDER BY t.completedJobsCount DESC, t.ratingAverage DESC, t.createdTimestamp ASC
        LIMIT :limit
        """
    )
    suspend fun getNextUnnotifiedOnlineTechniciansForOrder(
        orderId: String,
        category: String,
        limit: Int
    ): List<TechnicianEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTechnician(technician: TechnicianEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTechnicians(technicians: List<TechnicianEntity>)

    @Query("UPDATE technicians SET isOnline = :isOnline, updatedTimestamp = :updatedAt WHERE id = :techId")
    suspend fun setTechnicianOnlineStatus(
        techId: String,
        isOnline: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE technicians SET isVerified = :isVerified, updatedTimestamp = :updatedAt WHERE id = :techId")
    suspend fun setTechnicianVerifiedStatus(
        techId: String,
        isVerified: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE technicians SET completedJobsCount = completedJobsCount + 1, updatedTimestamp = :updatedAt WHERE id = :techId")
    suspend fun incrementTechnicianCompletedJobs(
        techId: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE technicians SET latitude = :latitude, longitude = :longitude, currentZone = :currentZone, locationUpdatedAt = :updatedAt, updatedTimestamp = :updatedAt WHERE id = :techId")
    suspend fun updateTechnicianLocation(
        techId: String,
        latitude: Double?,
        longitude: Double?,
        currentZone: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM technicians WHERE id = :techId")
    suspend fun deleteTechnician(techId: String)

    // --- Separated Live Locations (avoids rewriting full profile docs on GPS pings) ---
    @Query("SELECT * FROM technician_live_locations ORDER BY updatedAt DESC")
    fun getAllLiveLocationsFlow(): Flow<List<TechnicianLiveLocationEntity>>

    @Query("SELECT * FROM technician_live_locations WHERE buildingId = :buildingId ORDER BY updatedAt DESC")
    fun getLiveLocationsForBuildingFlow(buildingId: String): Flow<List<TechnicianLiveLocationEntity>>

    @Query("SELECT * FROM technician_live_locations WHERE technicianId = :techId LIMIT 1")
    suspend fun getLiveLocationByTechId(techId: String): TechnicianLiveLocationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveLocation(location: TechnicianLiveLocationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveLocations(locations: List<TechnicianLiveLocationEntity>)

    @Query("DELETE FROM technician_live_locations WHERE technicianId = :techId")
    suspend fun deleteLiveLocation(techId: String)

    // --- Technician Notifications / Dispatch Offers ---
    @Query("SELECT * FROM technician_notifications ORDER BY createdTimestamp DESC")
    fun getAllTechnicianNotificationsFlow(): Flow<List<TechnicianNotificationEntity>>

    @Query("SELECT * FROM technician_notifications ORDER BY createdTimestamp DESC")
    suspend fun getAllTechnicianNotifications(): List<TechnicianNotificationEntity>

    @Query("SELECT * FROM technician_notifications WHERE technicianId = :techId ORDER BY CASE status WHEN 'PENDING' THEN 0 ELSE 1 END, createdTimestamp DESC")
    fun getNotificationsForTechnicianFlow(techId: String): Flow<List<TechnicianNotificationEntity>>

    @Query("SELECT * FROM technician_notifications WHERE technicianId = :techId AND status = 'PENDING' ORDER BY createdTimestamp DESC")
    fun getPendingOffersForTechnicianFlow(techId: String): Flow<List<TechnicianNotificationEntity>>

    @Query("SELECT * FROM technician_notifications WHERE orderId = :orderId AND technicianId = :techId LIMIT 1")
    suspend fun getNotificationByOrderAndTech(orderId: String, techId: String): TechnicianNotificationEntity?

    @Query("SELECT * FROM technician_notifications WHERE id = :offerId LIMIT 1")
    suspend fun getNotificationById(offerId: String): TechnicianNotificationEntity?

    @Query("SELECT * FROM technician_notifications WHERE orderId = :orderId")
    suspend fun getNotificationsForOrder(orderId: String): List<TechnicianNotificationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTechnicianNotification(notification: TechnicianNotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTechnicianNotifications(notifications: List<TechnicianNotificationEntity>)

    @Query("UPDATE technician_notifications SET status = :status, isRead = 1, respondedTimestamp = :respondedAt WHERE id = :offerId")
    suspend fun updateTechnicianNotificationStatus(
        offerId: String,
        status: String,
        respondedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE technician_notifications SET status = 'EXPIRED', isRead = 1, respondedTimestamp = :now WHERE orderId = :orderId AND id != :acceptedOfferId AND status = 'PENDING'")
    suspend fun expireCompetingOffersForOrder(
        orderId: String,
        acceptedOfferId: String,
        now: Long = System.currentTimeMillis()
    )

    @Query("UPDATE technician_notifications SET isRead = 1 WHERE technicianId = :techId")
    suspend fun markTechnicianNotificationsRead(techId: String)
}
