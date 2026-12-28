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
 * مدل داده‌ای مشخصات ساختمان و مجتمع در پایگاه داده ابری Firebase Firestore
 * در مسیر مجموعه: /buildings/{buildingId}
 */
@Keep
@IgnoreExtraProperties
data class FirestoreBuilding(
    @DocumentId
    val id: String = UUID.randomUUID().toString(),
    val ownerId: String = "",
    val managerUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val address: String = "",
    val totalUnits: Int = 1,
    val totalFloors: Int = 1,
    val totalAreaSqm: Double = 0.0,
    val managerPhone: String = "",
    val managerName: String = "",
    val baseCharge: Long = 0L,
    val chargeCalculationType: String = "BY_AREA",
    val ratePerSqm: Long = 0L,
    val ratePerPerson: Long = 0L,
    val periodStartDate: String = "",
    val periodEndDate: String = "",
    val rules: String = "",
    val relaySyncToken: String = "",
    val lastSyncTimestamp: Long = System.currentTimeMillis(),
    val latitude: Double = 35.7575,
    val longitude: Double = 51.4380,
    val activeQrPayload: String? = null,
    val qrGeneratedAt: Long = 0L,
    val qrExpiresAt: Long = 0L,
    val qrRelayToken: String = "",
    @ServerTimestamp
    val createdAt: Timestamp? = null,
    @ServerTimestamp
    val updatedAt: Timestamp? = null
) {
    /**
     * تبدیل به Map جهت ایجاد سند جدید (بدون کلید id بخاطر @DocumentId)
     */
    fun toCreateMap(authenticatedUid: String = ownerId): Map<String, Any> {
        val uid = authenticatedUid.ifBlank { ownerId }
        val managers = (managerUids + uid).filter { it.isNotBlank() }.distinct()
        val members = (memberUids + managers).filter { it.isNotBlank() }.distinct()
        return linkedMapOf<String, Any?>(
            "ownerId" to uid,
            "managerUids" to managers,
            "memberUids" to members,
            "name" to name,
            "address" to address,
            "totalUnits" to totalUnits.coerceIn(1, 500),
            "totalFloors" to totalFloors.coerceIn(1, 100),
            "totalAreaSqm" to totalAreaSqm.coerceAtLeast(0.0),
            "managerPhone" to managerPhone,
            "managerName" to managerName,
            "baseCharge" to baseCharge.coerceAtLeast(0L),
            "chargeCalculationType" to chargeCalculationType.ifBlank { "BY_AREA" },
            "ratePerSqm" to ratePerSqm.coerceAtLeast(0L),
            "ratePerPerson" to ratePerPerson.coerceAtLeast(0L),
            "periodStartDate" to periodStartDate,
            "periodEndDate" to periodEndDate,
            "rules" to rules,
            "relaySyncToken" to relaySyncToken,
            "lastSyncTimestamp" to lastSyncTimestamp.coerceAtLeast(0L),
            "latitude" to latitude.coerceIn(-90.0, 90.0),
            "longitude" to longitude.coerceIn(-180.0, 180.0),
            "activeQrPayload" to activeQrPayload?.take(1000),
            "qrGeneratedAt" to qrGeneratedAt.coerceAtLeast(0L),
            "qrExpiresAt" to qrExpiresAt.coerceAtLeast(0L),
            "qrRelayToken" to qrRelayToken.take(128),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    /**
     * تبدیل به Map جهت به‌روزرسانی فیلدهای مجاز بدون تغییر ownerId و createdAt
     */
    fun toUpdateMap(authenticatedUid: String = ownerId): Map<String, Any> {
        val uid = authenticatedUid.ifBlank { ownerId }
        val managers = (managerUids + uid).filter { it.isNotBlank() }.distinct()
        val members = (memberUids + managers).filter { it.isNotBlank() }.distinct()
        return linkedMapOf<String, Any?>(
            "managerUids" to managers,
            "memberUids" to members,
            "name" to name,
            "address" to address,
            "totalUnits" to totalUnits.coerceIn(1, 500),
            "totalFloors" to totalFloors.coerceIn(1, 100),
            "totalAreaSqm" to totalAreaSqm.coerceAtLeast(0.0),
            "managerPhone" to managerPhone,
            "managerName" to managerName,
            "baseCharge" to baseCharge.coerceAtLeast(0L),
            "chargeCalculationType" to chargeCalculationType.ifBlank { "BY_AREA" },
            "ratePerSqm" to ratePerSqm.coerceAtLeast(0L),
            "ratePerPerson" to ratePerPerson.coerceAtLeast(0L),
            "periodStartDate" to periodStartDate,
            "periodEndDate" to periodEndDate,
            "rules" to rules,
            "relaySyncToken" to relaySyncToken,
            "lastSyncTimestamp" to lastSyncTimestamp.coerceAtLeast(0L),
            "latitude" to latitude.coerceIn(-90.0, 90.0),
            "longitude" to longitude.coerceIn(-180.0, 180.0),
            "activeQrPayload" to activeQrPayload?.take(1000),
            "qrGeneratedAt" to qrGeneratedAt.coerceAtLeast(0L),
            "qrExpiresAt" to qrExpiresAt.coerceAtLeast(0L),
            "qrRelayToken" to qrRelayToken.take(128),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    fun toMap(): Map<String, Any> = toCreateMap()

    fun toBuildingEntity(): BuildingEntity {
        return BuildingEntity(
            id = id,
            name = name,
            address = address,
            totalUnits = totalUnits.coerceAtLeast(1),
            totalAreaSqm = totalAreaSqm,
            managerPhone = managerPhone,
            rules = rules,
            relaySyncToken = relaySyncToken,
            totalFloors = totalFloors,
            managerName = managerName,
            baseCharge = baseCharge,
            chargeCalculationType = chargeCalculationType.ifBlank { "BY_AREA" },
            ratePerSqm = ratePerSqm,
            ratePerPerson = ratePerPerson,
            periodStartDate = periodStartDate,
            periodEndDate = periodEndDate,
            lastSyncTimestamp = lastSyncTimestamp,
            activeQrPayload = activeQrPayload,
            qrGeneratedAt = qrGeneratedAt,
            qrExpiresAt = qrExpiresAt,
            qrRelayToken = qrRelayToken,
            latitude = latitude,
            longitude = longitude,
            updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
            syncStatus = "SYNCED"
        )
    }

    companion object {
        fun fromDocument(doc: DocumentSnapshot): FirestoreBuilding {
            val data = doc.data ?: emptyMap<String, Any>()
            val managers = (data["managerUids"] as? List<*>)?.filterIsInstance<String>().orEmpty()
            val members = (data["memberUids"] as? List<*>)?.filterIsInstance<String>().orEmpty()
            return FirestoreBuilding(
                id = doc.id.ifEmpty { UUID.randomUUID().toString() },
                ownerId = data["ownerId"] as? String ?: "",
                managerUids = managers,
                memberUids = members,
                name = data["name"] as? String ?: "",
                address = data["address"] as? String ?: "",
                totalUnits = (data["totalUnits"] as? Number)?.toInt() ?: 1,
                totalFloors = (data["totalFloors"] as? Number)?.toInt() ?: 1,
                totalAreaSqm = (data["totalAreaSqm"] as? Number)?.toDouble() ?: 0.0,
                managerPhone = data["managerPhone"] as? String ?: "",
                managerName = data["managerName"] as? String ?: "",
                baseCharge = (data["baseCharge"] as? Number)?.toLong() ?: 0L,
                chargeCalculationType = data["chargeCalculationType"] as? String ?: "BY_AREA",
                ratePerSqm = (data["ratePerSqm"] as? Number)?.toLong() ?: 0L,
                ratePerPerson = (data["ratePerPerson"] as? Number)?.toLong() ?: 0L,
                periodStartDate = data["periodStartDate"] as? String ?: "",
                periodEndDate = data["periodEndDate"] as? String ?: "",
                rules = data["rules"] as? String ?: "",
                relaySyncToken = data["relaySyncToken"] as? String ?: "",
                lastSyncTimestamp = (data["lastSyncTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                latitude = (data["latitude"] as? Number)?.toDouble() ?: 35.7575,
                longitude = (data["longitude"] as? Number)?.toDouble() ?: 51.4380,
                activeQrPayload = data["activeQrPayload"] as? String,
                qrGeneratedAt = (data["qrGeneratedAt"] as? Number)?.toLong() ?: 0L,
                qrExpiresAt = (data["qrExpiresAt"] as? Number)?.toLong() ?: 0L,
                qrRelayToken = data["qrRelayToken"] as? String ?: "",
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }

        fun fromBuildingEntity(entity: BuildingEntity, ownerUid: String = ""): FirestoreBuilding {
            val managers = if (ownerUid.isNotBlank()) listOf(ownerUid) else emptyList()
            return FirestoreBuilding(
                id = entity.id,
                ownerId = ownerUid,
                managerUids = managers,
                memberUids = managers,
                name = entity.name,
                address = entity.address,
                totalUnits = entity.totalUnits,
                totalFloors = entity.totalFloors,
                totalAreaSqm = entity.totalAreaSqm,
                managerPhone = entity.managerPhone,
                managerName = entity.managerName,
                baseCharge = entity.baseCharge,
                chargeCalculationType = entity.chargeCalculationType,
                ratePerSqm = entity.ratePerSqm,
                ratePerPerson = entity.ratePerPerson,
                periodStartDate = entity.periodStartDate,
                periodEndDate = entity.periodEndDate,
                rules = entity.rules,
                relaySyncToken = entity.relaySyncToken,
                lastSyncTimestamp = entity.lastSyncTimestamp,
                latitude = entity.latitude,
                longitude = entity.longitude,
                activeQrPayload = entity.activeQrPayload,
                qrGeneratedAt = entity.qrGeneratedAt,
                qrExpiresAt = entity.qrExpiresAt,
                qrRelayToken = entity.qrRelayToken
            )
        }
    }
}
