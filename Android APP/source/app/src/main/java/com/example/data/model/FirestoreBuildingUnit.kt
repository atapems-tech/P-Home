package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

/**
 * مدل داده‌ای واحد مسکونی یا آپارتمان برای ذخیره‌سازی و خواندن از Firebase Firestore
 * در مسیر مجموعه: /buildings/{buildingId}/units/{unitId}
 */
@Keep
@IgnoreExtraProperties
data class FirestoreBuildingUnit(
    @DocumentId
    val id: String = UUID.randomUUID().toString(),
    val buildingId: String = "",
    val ownerId: String = "",
    val managerUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val unitNumber: Int = 1,
    val residentName: String = "",
    val residentPhone: String = "",
    val areaSqm: Double = 85.0,
    val personCount: Int = 3,
    val floorNumber: Int = 1,
    val currentDebt: Long = 0L,
    val membershipStatus: String = "Active", // "Active", "Pending", "Suspended", "Vacant"
    val secretAccessKey: String = "",
    val createdBy: String = "Manager",
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
) {
    /**
     * تبدیل شیء به Map جهت ایجاد سند جدید (بدون کلید id بخاطر @DocumentId)
     */
    fun toCreateMap(
        authenticatedUid: String = ownerId,
        extraManagerUids: List<String> = managerUids,
        extraMemberUids: List<String> = memberUids
    ): Map<String, Any> {
        val uid = authenticatedUid.ifBlank { ownerId }
        val managers = (extraManagerUids + uid).filter { it.isNotBlank() }.distinct()
        val members = (extraMemberUids + managers).filter { it.isNotBlank() }.distinct()
        return linkedMapOf<String, Any?>(
            "buildingId" to buildingId,
            "ownerId" to uid,
            "managerUids" to managers,
            "memberUids" to members,
            "unitNumber" to unitNumber.coerceIn(1, 10000),
            "residentName" to residentName.ifBlank { "واحد $unitNumber" },
            "residentPhone" to residentPhone,
            "areaSqm" to areaSqm.coerceAtLeast(1.0),
            "personCount" to personCount.coerceIn(0, 50),
            "floorNumber" to floorNumber.coerceIn(-10, 150),
            "currentDebt" to currentDebt,
            "membershipStatus" to normalizeStatus(membershipStatus),
            "secretAccessKey" to secretAccessKey.ifBlank { id.take(8) },
            "createdBy" to createdBy.ifBlank { uid },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    /**
     * تبدیل به Map جهت به‌روزرسانی فیلدهای مجاز بدون تغییر buildingId، ownerId و createdAt
     */
    fun toUpdateMap(
        authenticatedUid: String = ownerId,
        extraManagerUids: List<String> = managerUids,
        extraMemberUids: List<String> = memberUids
    ): Map<String, Any> {
        val uid = authenticatedUid.ifBlank { ownerId }
        val managers = (extraManagerUids + uid).filter { it.isNotBlank() }.distinct()
        val members = (extraMemberUids + managers).filter { it.isNotBlank() }.distinct()
        return linkedMapOf<String, Any?>(
            "managerUids" to managers,
            "memberUids" to members,
            "unitNumber" to unitNumber.coerceIn(1, 10000),
            "residentName" to residentName.ifBlank { "واحد $unitNumber" },
            "residentPhone" to residentPhone,
            "areaSqm" to areaSqm.coerceAtLeast(1.0),
            "personCount" to personCount.coerceIn(0, 50),
            "floorNumber" to floorNumber.coerceIn(-10, 150),
            "currentDebt" to currentDebt,
            "membershipStatus" to normalizeStatus(membershipStatus),
            "secretAccessKey" to secretAccessKey.ifBlank { id.take(8) },
            "createdBy" to createdBy.ifBlank { uid },
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    fun toMap(): Map<String, Any> = toCreateMap()

    fun toUnitEntity(): UnitEntity {
        return UnitEntity(
            id = id,
            buildingId = buildingId,
            unitNumber = unitNumber,
            residentName = residentName,
            residentPhone = residentPhone,
            areaSqm = areaSqm,
            personCount = personCount,
            membershipStatus = membershipStatus,
            floorNumber = floorNumber,
            currentDebt = currentDebt,
            secretAccessKey = secretAccessKey.ifBlank { id.take(8) }
        )
    }

    companion object {
        private val validStatuses = setOf("Active", "Pending", "Suspended", "Vacant")

        private fun normalizeStatus(status: String): String =
            if (status in validStatuses) status else "Active"

        fun fromDocument(doc: DocumentSnapshot): FirestoreBuildingUnit {
            val data = doc.data ?: emptyMap<String, Any>()
            val managers = (data["managerUids"] as? List<*>)?.filterIsInstance<String>().orEmpty()
            val members = (data["memberUids"] as? List<*>)?.filterIsInstance<String>().orEmpty()
            return FirestoreBuildingUnit(
                id = doc.id.ifEmpty { UUID.randomUUID().toString() },
                buildingId = data["buildingId"] as? String ?: "",
                ownerId = data["ownerId"] as? String ?: "",
                managerUids = managers,
                memberUids = members,
                unitNumber = (data["unitNumber"] as? Number)?.toInt() ?: 1,
                residentName = data["residentName"] as? String ?: "",
                residentPhone = data["residentPhone"] as? String ?: "",
                areaSqm = (data["areaSqm"] as? Number)?.toDouble() ?: 85.0,
                personCount = (data["personCount"] as? Number)?.toInt() ?: 2,
                floorNumber = (data["floorNumber"] as? Number)?.toInt() ?: 1,
                currentDebt = (data["currentDebt"] as? Number)?.toLong() ?: 0L,
                membershipStatus = data["membershipStatus"] as? String ?: "Active",
                secretAccessKey = data["secretAccessKey"] as? String ?: "",
                createdBy = data["createdBy"] as? String ?: "Manager",
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }

        fun fromUnitEntity(
            entity: UnitEntity,
            creatorId: String = "Manager",
            ownerUid: String = ""
        ): FirestoreBuildingUnit {
            val uidList = if (ownerUid.isNotBlank()) listOf(ownerUid) else emptyList()
            return FirestoreBuildingUnit(
                id = entity.id,
                buildingId = entity.buildingId,
                ownerId = ownerUid,
                managerUids = uidList,
                memberUids = uidList,
                unitNumber = entity.unitNumber,
                residentName = entity.residentName,
                residentPhone = entity.residentPhone,
                areaSqm = entity.areaSqm,
                personCount = entity.personCount,
                floorNumber = entity.floorNumber,
                currentDebt = entity.currentDebt,
                membershipStatus = entity.membershipStatus,
                secretAccessKey = entity.secretAccessKey,
                createdBy = creatorId
            )
        }
    }
}
