package com.example.data.sync

import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianLiveLocationEntity
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue

/**
 * نگاشت‌های همگام‌سازی سفارش‌های تعمیر و پروفایل/موقعیت جغرافیایی تعمیرکاران با Firestore
 */
object RepairFirestoreSyncMappers {

    private fun normalizeMap(map: Map<String, Any?>): Map<String, Any> =
        map.filterValues { it != null }.mapValues { it.value!! }

    private fun safeOrderStatus(raw: String): String =
        if (raw in RepairOrderStatus.ALL) raw else RepairOrderStatus.REQUESTED

    private fun safeOrderScope(raw: String): String =
        if (raw == RepairOrderScope.PRIVATE_UNIT) RepairOrderScope.PRIVATE_UNIT else RepairOrderScope.COMMON_AREA

    private fun safeOrderCategory(raw: String): String =
        if (RepairServiceCategory.OPTIONS.any { it.first == raw }) raw else RepairServiceCategory.GENERAL

    private fun safeOrderUrgency(raw: String): String =
        if (raw in setOf(RepairUrgency.NORMAL, RepairUrgency.HIGH, RepairUrgency.EMERGENCY)) raw else RepairUrgency.NORMAL

    fun mapRepairOrderToCreateMap(
        o: RepairOrderEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "userId" to uid,
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "orderCode" to o.orderCode.ifBlank { "ORD-1000" },
            "linkedTicketId" to o.linkedTicketId,
            "unitId" to o.unitId.ifBlank { "unit-${o.unitNumber}" },
            "unitNumber" to o.unitNumber.coerceIn(1, 10000),
            "requestedByName" to o.requestedByName.ifBlank { "ساکن" },
            "requestedByRole" to if (o.requestedByRole == "MANAGER") "MANAGER" else "RESIDENT",
            "scope" to safeOrderScope(o.scope),
            "serviceCategory" to safeOrderCategory(o.serviceCategory),
            "title" to o.title.ifBlank { "سفارش تعمیر" },
            "description" to o.description,
            "preferredTimeSlot" to o.preferredTimeSlot,
            "urgency" to safeOrderUrgency(o.urgency),
            "status" to safeOrderStatus(o.status),
            "technicianId" to o.technicianId,
            "technicianName" to o.technicianName,
            "technicianPhone" to o.technicianPhone,
            "vendorCompany" to o.vendorCompany,
            "scheduledDate" to o.scheduledDate,
            "estimatedCost" to o.estimatedCost.coerceAtLeast(0L),
            "finalCost" to o.finalCost.coerceAtLeast(0L),
            "partsSummary" to o.partsSummary,
            "managerNote" to o.managerNote,
            "residentRating" to o.residentRating.coerceIn(0, 5),
            "residentFeedback" to o.residentFeedback,
            "expenseId" to o.expenseId,
            "isPaidFromFund" to o.isPaidFromFund,
            "createdTimestamp" to o.createdTimestamp.coerceAtLeast(0L),
            "updatedTimestamp" to o.updatedTimestamp.coerceAtLeast(0L),
            "completedTimestamp" to o.completedTimestamp?.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapRepairOrderToUpdateMap(o: RepairOrderEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "scope" to safeOrderScope(o.scope),
            "serviceCategory" to safeOrderCategory(o.serviceCategory),
            "urgency" to safeOrderUrgency(o.urgency),
            "status" to safeOrderStatus(o.status),
            "technicianId" to o.technicianId,
            "technicianName" to o.technicianName,
            "technicianPhone" to o.technicianPhone,
            "vendorCompany" to o.vendorCompany,
            "scheduledDate" to o.scheduledDate,
            "estimatedCost" to o.estimatedCost.coerceAtLeast(0L),
            "finalCost" to o.finalCost.coerceAtLeast(0L),
            "partsSummary" to o.partsSummary,
            "managerNote" to o.managerNote,
            "expenseId" to o.expenseId,
            "isPaidFromFund" to o.isPaidFromFund,
            "completedTimestamp" to o.completedTimestamp?.coerceAtLeast(0L),
            "updatedTimestamp" to o.updatedTimestamp.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToRepairOrder(doc: DocumentSnapshot): RepairOrderEntity? {
        val data = doc.data ?: return null
        return try {
            RepairOrderEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                orderCode = data["orderCode"] as? String ?: "ORD-${doc.id.take(4)}",
                linkedTicketId = data["linkedTicketId"] as? String,
                unitId = data["unitId"] as? String ?: "",
                unitNumber = (data["unitNumber"] as? Number)?.toInt() ?: 1,
                requestedByName = data["requestedByName"] as? String ?: "ساکن",
                requestedByRole = data["requestedByRole"] as? String ?: "RESIDENT",
                scope = safeOrderScope(data["scope"] as? String ?: RepairOrderScope.COMMON_AREA),
                serviceCategory = safeOrderCategory(data["serviceCategory"] as? String ?: RepairServiceCategory.GENERAL),
                title = data["title"] as? String ?: "",
                description = data["description"] as? String ?: "",
                preferredTimeSlot = data["preferredTimeSlot"] as? String ?: "صبح (۹ تا ۱۳)",
                urgency = safeOrderUrgency(data["urgency"] as? String ?: RepairUrgency.NORMAL),
                status = safeOrderStatus(data["status"] as? String ?: RepairOrderStatus.REQUESTED),
                technicianId = data["technicianId"] as? String ?: "",
                technicianName = data["technicianName"] as? String ?: "",
                technicianPhone = data["technicianPhone"] as? String ?: "",
                vendorCompany = data["vendorCompany"] as? String ?: "",
                scheduledDate = data["scheduledDate"] as? String ?: "",
                estimatedCost = (data["estimatedCost"] as? Number)?.toLong() ?: 0L,
                finalCost = (data["finalCost"] as? Number)?.toLong() ?: 0L,
                partsSummary = data["partsSummary"] as? String ?: "",
                managerNote = data["managerNote"] as? String ?: "",
                residentRating = ((data["residentRating"] as? Number)?.toInt() ?: 0).coerceIn(0, 5),
                residentFeedback = data["residentFeedback"] as? String ?: "",
                expenseId = data["expenseId"] as? String,
                isPaidFromFund = data["isPaidFromFund"] as? Boolean ?: false,
                createdTimestamp = (data["createdTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                updatedTimestamp = (data["updatedTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                completedTimestamp = (data["completedTimestamp"] as? Number)?.toLong(),
                updatedAt = (data["updatedTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun mapTechnicianToCreateMap(
        t: TechnicianEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "userId" to t.userId.ifBlank { uid },
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "fullName" to t.fullName.ifBlank { "سرویس‌کار متخصص" },
            "phoneNumber" to t.phoneNumber,
            "companyName" to t.companyName,
            "specialties" to t.specialtiesList().ifEmpty { listOf(RepairServiceCategory.GENERAL) },
            "isOnline" to t.isOnline,
            "isVerified" to t.isVerified,
            "ratingAverage" to t.ratingAverage.coerceIn(0.0, 5.0),
            "completedJobsCount" to t.completedJobsCount.coerceAtLeast(0),
            "latitude" to t.latitude,
            "longitude" to t.longitude,
            "currentZone" to t.currentZone,
            "locationUpdatedAt" to t.locationUpdatedAt.coerceAtLeast(0L),
            "createdTimestamp" to t.createdTimestamp.coerceAtLeast(0L),
            "updatedTimestamp" to t.updatedTimestamp.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapTechnicianToUpdateMap(t: TechnicianEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "fullName" to t.fullName.ifBlank { "سرویس‌کار متخصص" },
            "phoneNumber" to t.phoneNumber,
            "companyName" to t.companyName,
            "specialties" to t.specialtiesList().ifEmpty { listOf(RepairServiceCategory.GENERAL) },
            "isOnline" to t.isOnline,
            "isVerified" to t.isVerified,
            "ratingAverage" to t.ratingAverage.coerceIn(0.0, 5.0),
            "completedJobsCount" to t.completedJobsCount.coerceAtLeast(0),
            "updatedTimestamp" to t.updatedTimestamp.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    /**
     * بروزرسانی محدود فیلدهای مجاز توسط خود تکنسین مطابق با قوانین Firestore
     * (موقعیت مکانی زنده به سند جداگانه live/location منتقل شده است)
     */
    fun mapTechnicianToSelfUpdateMap(t: TechnicianEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "fullName" to t.fullName.ifBlank { "سرویس‌کار متخصص" },
            "phoneNumber" to t.phoneNumber,
            "companyName" to t.companyName,
            "specialties" to t.specialtiesList().ifEmpty { listOf(RepairServiceCategory.GENERAL) },
            "isOnline" to t.isOnline,
            "updatedTimestamp" to t.updatedTimestamp.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapLiveLocationToMap(
        loc: TechnicianLiveLocationEntity,
        buildingId: String,
        uid: String
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "technicianId" to loc.technicianId,
            "buildingId" to buildingId,
            "userId" to uid,
            "latitude" to loc.latitude?.coerceIn(-90.0, 90.0),
            "longitude" to loc.longitude?.coerceIn(-180.0, 180.0),
            "currentZone" to loc.currentZone.take(120),
            "locationUpdatedAt" to loc.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToLiveLocation(
        technicianId: String,
        buildingId: String,
        doc: DocumentSnapshot
    ): TechnicianLiveLocationEntity? {
        val data = doc.data ?: return null
        return try {
            TechnicianLiveLocationEntity(
                technicianId = data["technicianId"] as? String ?: technicianId,
                buildingId = data["buildingId"] as? String ?: buildingId,
                latitude = (data["latitude"] as? Number)?.toDouble(),
                longitude = (data["longitude"] as? Number)?.toDouble(),
                currentZone = data["currentZone"] as? String ?: "",
                updatedAt = (data["locationUpdatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun mapDocToTechnician(doc: DocumentSnapshot): TechnicianEntity? {
        val data = doc.data ?: return null
        return try {
            val specialties = (data["specialties"] as? List<*>)
                ?.filterIsInstance<String>()
                ?.filter { it.isNotBlank() }
                ?.joinToString(",")
                ?.ifBlank { RepairServiceCategory.GENERAL }
                ?: RepairServiceCategory.GENERAL
            TechnicianEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                userId = data["userId"] as? String ?: "",
                fullName = data["fullName"] as? String ?: "",
                phoneNumber = data["phoneNumber"] as? String ?: "",
                companyName = data["companyName"] as? String ?: "",
                specialtiesCsv = specialties,
                isOnline = data["isOnline"] as? Boolean ?: true,
                isVerified = data["isVerified"] as? Boolean ?: true,
                ratingAverage = (data["ratingAverage"] as? Number)?.toDouble() ?: 5.0,
                completedJobsCount = (data["completedJobsCount"] as? Number)?.toInt() ?: 0,
                latitude = (data["latitude"] as? Number)?.toDouble(),
                longitude = (data["longitude"] as? Number)?.toDouble(),
                currentZone = data["currentZone"] as? String ?: "",
                locationUpdatedAt = (data["locationUpdatedAt"] as? Number)?.toLong() ?: 0L,
                createdTimestamp = (data["createdTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                updatedTimestamp = (data["updatedTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                updatedAt = (data["updatedTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }
}
