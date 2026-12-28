package com.example.data.database

import com.example.data.dao.BuildingDao

/**
 * داده‌های اولیه سامانه باید کاملاً تمیز و بدون رکوردهای آزمایشی یا ساختگی باشد.
 * راه‌اندازی ساختمان، واحدها و کاربرها به‌صورت عملیاتی توسط مدیر و ساکنان انجام می‌شود.
 */
object AppDatabaseSeeder {

    @Suppress("UNUSED_PARAMETER")
    suspend fun populateInitialBuildingData(dao: BuildingDao) {
        // Intentionally empty: clean operational startup with zero dummy seed data.
    }
}
