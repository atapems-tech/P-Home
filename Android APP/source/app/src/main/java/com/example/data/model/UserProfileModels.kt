package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

/**
 * مدل پروفایل مدیر ساختمان در مجموعه مجزای /managers/{userId}
 */
@Keep
@IgnoreExtraProperties
data class ManagerProfile(
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val buildingId: String = "",
    val role: String = "MANAGER",
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        return linkedMapOf<String, Any?>(
            "userId" to userId,
            "name" to name,
            "phone" to phone,
            "email" to email,
            "buildingId" to buildingId,
            "role" to "MANAGER",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    fun toUpdateMap(): Map<String, Any> {
        return linkedMapOf<String, Any?>(
            "name" to name,
            "phone" to phone,
            "email" to email,
            "buildingId" to buildingId,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    fun toMap(): Map<String, Any> = toCreateMap()

    companion object {
        fun fromDocument(doc: DocumentSnapshot): ManagerProfile {
            val data = doc.data ?: emptyMap<String, Any>()
            return ManagerProfile(
                userId = (data["userId"] as? String)?.ifBlank { doc.id } ?: doc.id,
                name = data["name"] as? String ?: "",
                phone = data["phone"] as? String ?: "",
                email = data["email"] as? String ?: "",
                buildingId = data["buildingId"] as? String ?: "",
                role = data["role"] as? String ?: "MANAGER",
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }
}

/**
 * مدل پروفایل ساکن ساختمان در مجموعه مجزای /residents/{userId}
 */
@Keep
@IgnoreExtraProperties
data class ResidentProfile(
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val unitId: String = "",
    val unitNumber: Int = 0,
    val buildingId: String = "",
    val managerUids: List<String> = emptyList(),
    val role: String = "RESIDENT",
    val qrAccessCode: String = "",
    val qrGeneratedAt: Long = 0L,
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        return linkedMapOf<String, Any?>(
            "userId" to userId,
            "name" to name,
            "phone" to phone,
            "unitId" to unitId,
            "unitNumber" to unitNumber.coerceIn(0, 10000),
            "buildingId" to buildingId,
            "managerUids" to managerUids.filter { it.isNotBlank() }.distinct(),
            "role" to "RESIDENT",
            "qrAccessCode" to qrAccessCode,
            "qrGeneratedAt" to qrGeneratedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    fun toUpdateMap(): Map<String, Any> {
        return linkedMapOf<String, Any?>(
            "name" to name,
            "phone" to phone,
            "unitId" to unitId,
            "unitNumber" to unitNumber.coerceIn(0, 10000),
            "buildingId" to buildingId,
            "managerUids" to managerUids.filter { it.isNotBlank() }.distinct(),
            "qrAccessCode" to qrAccessCode,
            "qrGeneratedAt" to qrGeneratedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    fun toMap(): Map<String, Any> = toCreateMap()

    companion object {
        fun fromDocument(doc: DocumentSnapshot): ResidentProfile {
            val data = doc.data ?: emptyMap<String, Any>()
            val managers = (data["managerUids"] as? List<*>)?.filterIsInstance<String>().orEmpty()
            return ResidentProfile(
                userId = (data["userId"] as? String)?.ifBlank { doc.id } ?: doc.id,
                name = data["name"] as? String ?: "",
                phone = data["phone"] as? String ?: "",
                unitId = data["unitId"] as? String ?: "",
                unitNumber = (data["unitNumber"] as? Number)?.toInt() ?: 0,
                buildingId = data["buildingId"] as? String ?: "",
                managerUids = managers,
                role = data["role"] as? String ?: "RESIDENT",
                qrAccessCode = data["qrAccessCode"] as? String ?: "",
                qrGeneratedAt = (data["qrGeneratedAt"] as? Number)?.toLong() ?: 0L,
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }
}

/**
 * لاگ‌های اداری و مالی ویژه مدیر ساختمان در مجموعه /manager_records/{recordId}
 */
@Keep
@IgnoreExtraProperties
data class ManagerRecord(
    val recordId: String = UUID.randomUUID().toString(),
    val buildingId: String = "",
    val managerUids: List<String> = emptyList(),
    val type: String = "EXPENSE",
    val title: String = "",
    val amount: Long = 0L,
    val createdBy: String = "",
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(authenticatedUid: String = createdBy): Map<String, Any> {
        val uid = authenticatedUid.ifBlank { createdBy }
        val managers = (managerUids + uid).filter { it.isNotBlank() }.distinct()
        return linkedMapOf<String, Any?>(
            "recordId" to recordId,
            "buildingId" to buildingId,
            "managerUids" to managers,
            "type" to type,
            "title" to title,
            "amount" to amount.coerceAtLeast(0L),
            "createdBy" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    fun toMap(): Map<String, Any> = toCreateMap()
}

/**
 * فعالیت‌ها و لاگ‌های ویژه ساکنان در مجموعه /resident_records/{recordId}
 */
@Keep
@IgnoreExtraProperties
data class ResidentRecord(
    val recordId: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val unitId: String = "",
    val buildingId: String = "",
    val managerUids: List<String> = emptyList(),
    val type: String = "TICKET",
    val details: String = "",
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(authenticatedUid: String = userId): Map<String, Any> {
        val uid = authenticatedUid.ifBlank { userId }
        return linkedMapOf<String, Any?>(
            "recordId" to recordId,
            "userId" to uid,
            "unitId" to unitId,
            "buildingId" to buildingId,
            "managerUids" to managerUids.filter { it.isNotBlank() }.distinct(),
            "type" to type,
            "details" to details,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    fun toMap(): Map<String, Any> = toCreateMap()
}
