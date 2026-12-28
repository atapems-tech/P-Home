package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.database.converters.EntryMethod
import com.example.data.database.converters.ResidencyType
import com.example.data.database.converters.SyncStatus
import com.example.data.database.converters.VisitorStatus
import com.example.data.database.converters.VisitPurpose
import java.util.UUID

/**
 * Typealiases برای دسترسی آسان و استاندارد به موجودیت‌های Resident و VisitorLog
 */
typealias Resident = ResidentInfoEntity
typealias ResidentEntity = ResidentInfoEntity
typealias VisitorLog = VisitorLogEntity

/**
 * مشخصات کش‌شده ساکنان جهت دسترسی پایدار آفلاین در زمان قطعی شبکه.
 * شامل نام، شماره تماس، کد ملی، پلاک خودرو، وضعیت سکونت و متادیتای کش محلی.
 */
@Entity(
    tableName = "resident_cache",
    indices = [
        Index(value = ["buildingId"]),
        Index(value = ["unitId"])
    ]
)
data class ResidentInfoEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val unitId: String,
    val unitNumber: Int,
    val fullName: String,
    val phoneNumber: String,
    val nationalId: String = "",
    val emergencyContact: String = "",
    val vehiclePlate: String = "",
    val residencyType: String = "OWNER", // OWNER (مالک), TENANT (مستأجر)
    val occupantCount: Int = 3,
    val isPrimaryContact: Boolean = true,
    val isAccessActive: Boolean = true,
    val moveInDate: String = "۱۴۰۱/۰۱/۱۵",
    val lastCachedTimestamp: Long = System.currentTimeMillis(),
    val isOfflineAvailable: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_SYNC"
) {
    val residencyTypeEnum: ResidencyType
        get() = ResidencyType.fromString(residencyType)

    val syncStatusEnum: SyncStatus
        get() = if (isOfflineAvailable) SyncStatus.SYNCED else SyncStatus.PENDING_SYNC

    fun getFormattedPlate(): String {
        return if (vehiclePlate.isNotBlank()) vehiclePlate else "فاقد پلاک خودرو"
    }

    fun getResidencyTypePersian(): String {
        return residencyTypeEnum.titlePersian
    }
}

/**
 * لاگ تردد و مراجعین/مهمانان ساختمان جهت ثبت و نظارت محلی آفلاین
 * ثبت ورود و خروج مراجعان، پیک، تکنسین‌ها و مهمانان بدون وابستگی به اینترنت
 */
@Entity(tableName = "visitor_logs")
data class VisitorLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val buildingId: String,
    val unitId: String,
    val unitNumber: Int,
    val visitorName: String, // نام مراجع یا مهمان
    val visitorPhone: String = "", // شماره تماس
    val vehiclePlate: String = "", // پلاک خودرو
    val visitPurpose: String = "GUEST", // GUEST (مهمان), DELIVERY (پیک/تحویل), SERVICE (خدمات فنی/تعمیرات), INSPECTION (بازرسی), OTHER (سایر)
    val entryTimestamp: Long = System.currentTimeMillis(),
    val exitTimestamp: Long? = null,
    val hostResidentName: String, // میزبان
    val entryMethod: String = "QR_CODE", // QR_CODE, MANUAL_LOG, PRE_REGISTERED, RFID
    val visitorPassCode: String = "", // کد تردد یکتا
    val status: String = "INSIDE", // EXPECTED (در انتظار), INSIDE (در ساختمان), EXITED (خارج شده), CANCELLED (لغو شده)
    val notes: String = "",
    val isLocallyCached: Boolean = true, // ذخیره‌شده در دیتابیس محلی دستگاه
    val isSyncedWithServer: Boolean = false, // وضعیت همگام‌سازی با سرور/رله
    val createdTimestamp: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = if (isSyncedWithServer) "SYNCED" else "PENDING_SYNC"
) {
    val visitorStatusEnum: VisitorStatus
        get() = VisitorStatus.fromString(status)

    val visitPurposeEnum: VisitPurpose
        get() = VisitPurpose.fromString(visitPurpose)

    val entryMethodEnum: EntryMethod
        get() = EntryMethod.fromString(entryMethod)

    val syncStatusEnum: SyncStatus
        get() = if (isSyncedWithServer) SyncStatus.SYNCED else SyncStatus.PENDING_SYNC

    fun isInside(): Boolean {
        return status.equals("INSIDE", ignoreCase = true)
    }

    fun getPurposePersian(): String {
        return visitPurposeEnum.titlePersian
    }

    fun getStatusPersian(): String {
        return visitorStatusEnum.titlePersian
    }

    fun getEntryMethodPersian(): String {
        return entryMethodEnum.titlePersian
    }
}
