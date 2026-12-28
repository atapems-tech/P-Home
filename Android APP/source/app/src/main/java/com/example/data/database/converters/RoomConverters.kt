package com.example.data.database.converters

import androidx.room.TypeConverter
import java.util.Date

/**
 * وضعیت سکونت در مجتمع مسکونی
 */
enum class ResidencyType(val code: String, val titlePersian: String) {
    OWNER("OWNER", "مالک"),
    TENANT("TENANT", "مستأجر"),
    FAMILY_MEMBER("FAMILY_MEMBER", "عضو خانواده"),
    OTHER("OTHER", "سایر");

    companion object {
        fun fromString(value: String?): ResidencyType {
            return when (value?.uppercase()) {
                "OWNER" -> OWNER
                "TENANT" -> TENANT
                "FAMILY_MEMBER" -> FAMILY_MEMBER
                else -> OTHER
            }
        }
    }
}

/**
 * وضعیت حضور و اعتبار تردد مراجع/مهمان در ساختمان
 */
enum class VisitorStatus(val code: String, val titlePersian: String) {
    EXPECTED("EXPECTED", "در انتظار ورود"),
    INSIDE("INSIDE", "در ساختمان"),
    EXITED("EXITED", "خارج شده"),
    CANCELLED("CANCELLED", "لغو شده");

    companion object {
        fun fromString(value: String?): VisitorStatus {
            return when (value?.uppercase()) {
                "EXPECTED" -> EXPECTED
                "INSIDE" -> INSIDE
                "EXITED" -> EXITED
                "CANCELLED" -> CANCELLED
                else -> INSIDE
            }
        }
    }
}

/**
 * هدف مراجعه به مجتمع (جهت دسته‌بندی و نظارت آفلاین)
 */
enum class VisitPurpose(val code: String, val titlePersian: String) {
    GUEST("GUEST", "مهمان"),
    DELIVERY("DELIVERY", "پیک و مرسوله"),
    SERVICE("SERVICE", "تعمیرات و خدمات فنی"),
    INSPECTION("INSPECTION", "بازرسی و کنترل"),
    OTHER("OTHER", "سایر");

    companion object {
        fun fromString(value: String?): VisitPurpose {
            return when (value?.uppercase()) {
                "GUEST" -> GUEST
                "DELIVERY" -> DELIVERY
                "SERVICE" -> SERVICE
                "INSPECTION" -> INSPECTION
                else -> OTHER
            }
        }
    }
}

/**
 * روش ثبت و ورود مراجع
 */
enum class EntryMethod(val code: String, val titlePersian: String) {
    QR_CODE("QR_CODE", "کد QR تردد"),
    MANUAL_LOG("MANUAL_LOG", "ثبت دستی لابی"),
    PRE_REGISTERED("PRE_REGISTERED", "پیش‌ثبت ساکن"),
    RFID("RFID", "کارت و شناسه تگ");

    companion object {
        fun fromString(value: String?): EntryMethod {
            return when (value?.uppercase()) {
                "QR_CODE" -> QR_CODE
                "MANUAL_LOG" -> MANUAL_LOG
                "PRE_REGISTERED" -> PRE_REGISTERED
                "RFID" -> RFID
                else -> MANUAL_LOG
            }
        }
    }
}

/**
 * وضعیت همگام‌سازی رکوردهای کش محلی با سرور مرکزی / رله Store-and-Forward
 */
enum class SyncStatus(val code: String, val titlePersian: String) {
    SYNCED("SYNCED", "همگام‌شده"),
    PENDING_SYNC("PENDING_SYNC", "در انتظار همگام‌سازی"),
    SYNC_FAILED("SYNC_FAILED", "خطای همگام‌سازی");

    companion object {
        fun fromString(value: String?): SyncStatus {
            return when (value?.uppercase()) {
                "SYNCED" -> SYNCED
                "PENDING_SYNC" -> PENDING_SYNC
                "SYNC_FAILED" -> SYNC_FAILED
                else -> PENDING_SYNC
            }
        }
    }
}

/**
 * TypeConverters جهت پشتیبانی از انواع داده غنی در پایگاه داده محلی Room
 * و استراتژی کش آفلاین (Offline Caching Strategy).
 */
class RoomConverters {

    @TypeConverter
    fun fromResidencyType(type: ResidencyType?): String? {
        return type?.code
    }

    @TypeConverter
    fun toResidencyType(value: String?): ResidencyType? {
        return value?.let { ResidencyType.fromString(it) }
    }

    @TypeConverter
    fun fromVisitorStatus(status: VisitorStatus?): String? {
        return status?.code
    }

    @TypeConverter
    fun toVisitorStatus(value: String?): VisitorStatus? {
        return value?.let { VisitorStatus.fromString(it) }
    }

    @TypeConverter
    fun fromVisitPurpose(purpose: VisitPurpose?): String? {
        return purpose?.code
    }

    @TypeConverter
    fun toVisitPurpose(value: String?): VisitPurpose? {
        return value?.let { VisitPurpose.fromString(it) }
    }

    @TypeConverter
    fun fromEntryMethod(method: EntryMethod?): String? {
        return method?.code
    }

    @TypeConverter
    fun toEntryMethod(value: String?): EntryMethod? {
        return value?.let { EntryMethod.fromString(it) }
    }

    @TypeConverter
    fun fromSyncStatus(status: SyncStatus?): String? {
        return status?.code
    }

    @TypeConverter
    fun toSyncStatus(value: String?): SyncStatus? {
        return value?.let { SyncStatus.fromString(it) }
    }

    @TypeConverter
    fun fromDate(date: Date?): Long? {
        return date?.time
    }

    @TypeConverter
    fun toDate(timestamp: Long?): Date? {
        return timestamp?.let { Date(it) }
    }

    @TypeConverter
    fun fromStringList(list: List<String>?): String? {
        return list?.joinToString(separator = "|||")
    }

    @TypeConverter
    fun toStringList(value: String?): List<String>? {
        return if (value.isNullOrEmpty()) {
            emptyList()
        } else {
            value.split("|||").filter { it.isNotBlank() }
        }
    }
}
