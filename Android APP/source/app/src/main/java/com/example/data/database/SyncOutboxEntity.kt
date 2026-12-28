package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sync_outbox")
data class SyncOutboxEntity(
    @PrimaryKey val id: String,
    val buildingId: String,
    val domain: String,
    val relativeDocPath: String,
    val opType: String,
    val payloadJson: String,
    val clientUpdatedAt: Long,
    val retryCount: Int
)
