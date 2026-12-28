package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * سرویس‌های دوره‌ای و نگهداری پیشگیرانه ساختمان
 * شامل سرویس ماهانه آسانسور، سرویس فصلی موتورخانه، شست‌وشوی مخزن آب، شارژ کپسول آتش‌نشانی و ...
 */
@Entity(
    tableName = "scheduled_services",
    indices = [
        Index(value = ["buildingId"]),
        Index(value = ["activeOrderId"])
    ]
)
data class ScheduledServiceEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val title: String,
    val serviceCategory: String = RepairServiceCategory.GENERAL, // ELEVATOR, PLUMBING, ELECTRICAL, HVAC, PARKING_GATE, GENERAL
    val intervalDays: Int = 30,
    val lastCompletedTimestamp: Long = 0L,
    val nextDueTimestamp: Long = System.currentTimeMillis(),
    val vendorName: String = "",
    val vendorPhone: String = "",
    val estimatedBudget: Long = 0L,
    val notes: String = "",
    val activeOrderId: String? = null,
    val lastCompletedOrderCode: String = "",
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)
