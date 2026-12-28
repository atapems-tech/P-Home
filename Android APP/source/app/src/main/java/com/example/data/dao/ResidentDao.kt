package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ResidentInfoEntity
import kotlinx.coroutines.flow.Flow

/**
 * رابط دسترسی داده (DAO) برای کش مشخصات ساکنان با پشتیبانی از استراتژی کارکرد آفلاین.
 */
@Dao
interface ResidentDao {

    @Query("SELECT * FROM resident_cache ORDER BY unitNumber ASC, isPrimaryContact DESC")
    fun getAllCachedResidentsFlow(): Flow<List<ResidentInfoEntity>>

    @Query("SELECT * FROM resident_cache ORDER BY unitNumber ASC, isPrimaryContact DESC")
    suspend fun getAllCachedResidents(): List<ResidentInfoEntity>

    @Query("SELECT * FROM resident_cache WHERE unitId = :unitId ORDER BY isPrimaryContact DESC")
    fun getCachedResidentsByUnitFlow(unitId: String): Flow<List<ResidentInfoEntity>>

    @Query("SELECT * FROM resident_cache WHERE unitNumber = :unitNumber LIMIT 1")
    suspend fun getCachedResidentByUnitNumber(unitNumber: Int): ResidentInfoEntity?

    @Query("SELECT * FROM resident_cache WHERE id = :id LIMIT 1")
    suspend fun getResidentById(id: String): ResidentInfoEntity?

    @Query("SELECT * FROM resident_cache WHERE fullName LIKE '%' || :query || '%' OR phoneNumber LIKE '%' || :query || '%' OR vehiclePlate LIKE '%' || :query || '%' ORDER BY unitNumber ASC")
    fun searchCachedResidentsFlow(query: String): Flow<List<ResidentInfoEntity>>

    @Query("SELECT * FROM resident_cache WHERE isOfflineAvailable = 1 ORDER BY unitNumber ASC")
    fun getOfflineAvailableResidentsFlow(): Flow<List<ResidentInfoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResidentInfo(resident: ResidentInfoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResidentsInfo(residents: List<ResidentInfoEntity>)

    @Update
    suspend fun updateResidentInfo(resident: ResidentInfoEntity)

    @Delete
    suspend fun deleteResident(resident: ResidentInfoEntity)

    @Query("DELETE FROM resident_cache WHERE id = :id")
    suspend fun deleteResidentInfo(id: String)

    @Query("DELETE FROM resident_cache")
    suspend fun clearResidentCache()
}
