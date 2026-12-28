package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.ScheduledServiceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduledServiceDao {

    @Query("SELECT * FROM scheduled_services WHERE isActive = 1 ORDER BY nextDueTimestamp ASC")
    fun getAllScheduledServicesFlow(): Flow<List<ScheduledServiceEntity>>

    @Query("SELECT * FROM scheduled_services ORDER BY nextDueTimestamp ASC")
    suspend fun getAllScheduledServices(): List<ScheduledServiceEntity>

    @Query("SELECT * FROM scheduled_services WHERE id = :id LIMIT 1")
    suspend fun getScheduledServiceById(id: String): ScheduledServiceEntity?

    @Query("SELECT * FROM scheduled_services WHERE activeOrderId = :orderId LIMIT 1")
    suspend fun getScheduledServiceByActiveOrderId(orderId: String): ScheduledServiceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduledService(service: ScheduledServiceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduledServices(services: List<ScheduledServiceEntity>)

    @Query("DELETE FROM scheduled_services WHERE id = :id")
    suspend fun deleteScheduledServiceById(id: String)
}
