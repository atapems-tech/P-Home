package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface SyncOutboxDao {
    @Query("SELECT * FROM sync_outbox ORDER BY clientUpdatedAt ASC")
    suspend fun getAll(): List<SyncOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(ops: List<SyncOutboxEntity>)

    @Query("DELETE FROM sync_outbox")
    suspend fun clear()

    @Query("DELETE FROM sync_outbox WHERE id = :id")
    suspend fun deleteById(id: String)
}
