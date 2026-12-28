package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.RepairOrderEntity
import kotlinx.coroutines.flow.Flow

/**
 * رابط دسترسی داده (DAO) برای سفارش‌های تعمیر و دستور کارهای نگهداری ساختمان.
 */
@Dao
interface RepairOrderDao {

    @Query(
        """
        SELECT * FROM repair_orders
        ORDER BY CASE status
            WHEN 'REQUESTED' THEN 1
            WHEN 'QUOTED' THEN 2
            WHEN 'APPROVED' THEN 3
            WHEN 'DISPATCHED' THEN 4
            WHEN 'IN_PROGRESS' THEN 5
            WHEN 'COMPLETED' THEN 6
            WHEN 'PAID' THEN 7
            ELSE 8
        END, createdTimestamp DESC
        """
    )
    fun getAllRepairOrdersFlow(): Flow<List<RepairOrderEntity>>

    @Query("SELECT * FROM repair_orders ORDER BY createdTimestamp DESC")
    suspend fun getAllRepairOrders(): List<RepairOrderEntity>

    @Query("SELECT * FROM repair_orders WHERE unitId = :unitId ORDER BY createdTimestamp DESC")
    fun getRepairOrdersByUnitFlow(unitId: String): Flow<List<RepairOrderEntity>>

    @Query("SELECT * FROM repair_orders WHERE id = :id LIMIT 1")
    suspend fun getRepairOrderById(id: String): RepairOrderEntity?

    @Query("SELECT * FROM repair_orders WHERE linkedTicketId = :ticketId LIMIT 1")
    suspend fun getRepairOrderByTicketId(ticketId: String): RepairOrderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRepairOrder(order: RepairOrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRepairOrders(orders: List<RepairOrderEntity>)

    @Query("DELETE FROM repair_orders WHERE id = :id")
    suspend fun deleteRepairOrder(id: String)
}
