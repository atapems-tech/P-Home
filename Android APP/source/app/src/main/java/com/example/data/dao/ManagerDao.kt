package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.ManagerEntity
import kotlinx.coroutines.flow.Flow

/**
 * رابط دسترسی داده (DAO) برای مدیریت موجودیت مدیران ساختمان در Room.
 */
@Dao
interface ManagerDao {

    @Query("SELECT * FROM managers ORDER BY isPrimaryManager DESC, isActive DESC, createdAt ASC")
    fun getAllManagersFlow(): Flow<List<ManagerEntity>>

    @Query("SELECT * FROM managers ORDER BY isPrimaryManager DESC, isActive DESC, createdAt ASC")
    suspend fun getAllManagers(): List<ManagerEntity>

    @Query("SELECT * FROM managers WHERE buildingId = :buildingId ORDER BY isPrimaryManager DESC, isActive DESC, createdAt ASC")
    fun getManagersByBuildingFlow(buildingId: String): Flow<List<ManagerEntity>>

    @Query("SELECT * FROM managers WHERE buildingId = :buildingId ORDER BY isPrimaryManager DESC, isActive DESC, createdAt ASC")
    suspend fun getManagersByBuilding(buildingId: String): List<ManagerEntity>

    @Query("SELECT * FROM managers WHERE buildingId = :buildingId AND isPrimaryManager = 1 AND isActive = 1 LIMIT 1")
    fun getPrimaryManagerForBuildingFlow(buildingId: String): Flow<ManagerEntity?>

    @Query("SELECT * FROM managers WHERE buildingId = :buildingId AND isPrimaryManager = 1 AND isActive = 1 LIMIT 1")
    suspend fun getPrimaryManagerForBuilding(buildingId: String): ManagerEntity?

    @Query("SELECT * FROM managers WHERE id = :managerId LIMIT 1")
    suspend fun getManagerById(managerId: String): ManagerEntity?

    @Query("SELECT * FROM managers WHERE userId = :userId AND userId != '' LIMIT 1")
    suspend fun getManagerByUserId(userId: String): ManagerEntity?

    @Query("SELECT * FROM managers WHERE fullName LIKE '%' || :query || '%' OR phoneNumber LIKE '%' || :query || '%' ORDER BY isPrimaryManager DESC")
    fun searchManagersFlow(query: String): Flow<List<ManagerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertManager(manager: ManagerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertManagers(managers: List<ManagerEntity>)

    @Update
    suspend fun updateManager(manager: ManagerEntity)

    @Delete
    suspend fun deleteManager(manager: ManagerEntity)

    @Query("DELETE FROM managers WHERE id = :managerId")
    suspend fun deleteManagerById(managerId: String)

    @Query("UPDATE managers SET isPrimaryManager = 0, updatedAt = :updatedAt WHERE buildingId = :buildingId AND id != :activeManagerId")
    suspend fun deactivateOtherPrimaryManagers(
        buildingId: String,
        activeManagerId: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Transaction
    suspend fun setPrimaryManager(manager: ManagerEntity) {
        val now = System.currentTimeMillis()
        deactivateOtherPrimaryManagers(manager.buildingId, manager.id, now)
        insertManager(manager.copy(isPrimaryManager = true, isActive = true, updatedAt = now))
    }
}
