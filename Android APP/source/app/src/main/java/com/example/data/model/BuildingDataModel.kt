package com.example.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.util.UUID

/**
 * Typealiases برای دسترسی یکپارچه به موجودیت‌های پایه مدل داده ساختمان (Building, Unit, Resident, Manager)
 */
typealias Building = BuildingEntity
typealias Manager = ManagerEntity

/**
 * موجودیت مدیر ساختمان در پایگاه داده محلی Room.
 * پایه مدیریت اطلاعات مدیران (مدیر اصلی، اعضای هیئت مدیره و مدیران دارای دسترسی ابری/محلی)
 * با ارتباط مستقیم به ساختمان از طریق [buildingId].
 */
@Entity(
    tableName = "managers",
    indices = [
        Index(value = ["buildingId"]),
        Index(value = ["phoneNumber"])
    ]
)
data class ManagerEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val userId: String = "",
    val fullName: String,
    val phoneNumber: String,
    val email: String = "",
    val nationalId: String = "",
    val roleTitle: String = "مدیر ساختمان",
    val isPrimaryManager: Boolean = true,
    val isActive: Boolean = true,
    val assignedDate: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
)

/**
 * مدل رابطه‌ای واحد مسکونی به همراه فهرست ساکنان ثبت‌شده در آن واحد (رابطه یک‌به‌چند Room).
 */
data class UnitWithResidents(
    @Embedded val unit: UnitEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "unitId"
    )
    val residents: List<ResidentInfoEntity>
) {
    val primaryResident: ResidentInfoEntity?
        get() = residents.firstOrNull { it.isPrimaryContact && it.isAccessActive }
            ?: residents.firstOrNull { it.isAccessActive }
            ?: residents.firstOrNull()

    val activeResidentCount: Int
        get() = residents.count { it.isAccessActive }
}

/**
 * مدل رابطه‌ای تجمیعی ساختمان شامل مشخصات ساختمان، مدیران و واحدها به همراه ساکنان آن‌ها.
 */
data class BuildingWithDetails(
    @Embedded val building: BuildingEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "buildingId"
    )
    val managers: List<ManagerEntity>,
    @Relation(
        entity = UnitEntity::class,
        parentColumn = "id",
        entityColumn = "buildingId"
    )
    val units: List<UnitWithResidents>
) {
    val primaryManager: ManagerEntity?
        get() = managers.firstOrNull { it.isPrimaryManager && it.isActive }
            ?: managers.firstOrNull { it.isActive }
            ?: managers.firstOrNull()

    val allResidents: List<ResidentInfoEntity>
        get() = units.flatMap { it.residents }

    val occupiedUnitCount: Int
        get() = units.count { it.residents.isNotEmpty() || it.unit.residentName.isNotBlank() }
}
