package com.example.data.sync

import com.example.data.model.AnnouncementEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.PaymentReceiptEntity
import com.example.util.PersianDateUtil
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import java.util.UUID

/**
 * نگاشت‌های همگام‌سازی هزینه‌ها، فیش‌های پرداخت، تیکت‌ها و اطلاعیه‌ها بین Room و Firestore
 */
object FinanceAndTicketsSyncMappers {

    private fun normalizeMap(map: Map<String, Any?>): Map<String, Any> =
        map.filterValues { it != null }.mapValues { it.value!! }

    private fun resolveRemoteUpdatedAt(doc: DocumentSnapshot, fallbackTs: Long? = null): Long =
        (doc.get("updatedTimestamp") as? Number)?.toLong()
            ?: doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: fallbackTs
            ?: System.currentTimeMillis()

    fun normalizePaymentStatus(raw: String): String = when (raw.trim().uppercase()) {
        "APPROVED" -> "Approved"
        "REJECTED" -> "Rejected"
        else -> "Pending"
    }

    fun normalizeTicketStatus(raw: String): String = when (raw.trim().uppercase()) {
        "IN_PROGRESS", "INPROGRESS" -> "InProgress"
        "RESOLVED" -> "Resolved"
        "CLOSED" -> "Closed"
        else -> "Submitted"
    }

    // --- Expenses ---

    fun mapExpenseToCreateMap(
        e: ExpenseEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "title" to e.title.ifBlank { "هزینه ساختمان" },
            "category" to e.category,
            "amount" to e.amount.coerceAtLeast(0L),
            "date" to e.date,
            "invoiceAttachment" to e.invoiceAttachment,
            "recordedBy" to e.recordedBy,
            "description" to e.description,
            "vendorName" to e.vendorName,
            "receiptNumber" to e.receiptNumber,
            "isPublicToResidents" to e.isPublicToResidents,
            "createdTimestamp" to e.createdTimestamp.coerceAtLeast(0L),
            "updatedTimestamp" to e.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapExpenseToUpdateMap(e: ExpenseEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "title" to e.title.ifBlank { "هزینه ساختمان" },
            "category" to e.category,
            "amount" to e.amount.coerceAtLeast(0L),
            "date" to e.date,
            "invoiceAttachment" to e.invoiceAttachment,
            "recordedBy" to e.recordedBy,
            "description" to e.description,
            "vendorName" to e.vendorName,
            "receiptNumber" to e.receiptNumber,
            "isPublicToResidents" to e.isPublicToResidents,
            "updatedTimestamp" to e.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToExpense(doc: DocumentSnapshot): ExpenseEntity? {
        val data = doc.data ?: return null
        return try {
            val createdTs = (data["createdTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            ExpenseEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                title = data["title"] as? String ?: "",
                category = data["category"] as? String ?: "FACILITIES",
                amount = (data["amount"] as? Number)?.toLong() ?: 0L,
                date = data["date"] as? String ?: "",
                invoiceAttachment = data["invoiceAttachment"] as? String ?: "",
                recordedBy = data["recordedBy"] as? String ?: "مدیر ساختمان",
                description = data["description"] as? String ?: "",
                vendorName = data["vendorName"] as? String ?: "",
                receiptNumber = data["receiptNumber"] as? String ?: "",
                isPublicToResidents = data["isPublicToResidents"] as? Boolean ?: true,
                createdTimestamp = createdTs,
                updatedAt = resolveRemoteUpdatedAt(doc, createdTs),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Payments ---

    fun mapPaymentToCreateMap(
        p: PaymentReceiptEntity,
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
            "unitId" to p.unitId.ifBlank { "unit-${p.unitNumber}" },
            "unitNumber" to p.unitNumber.coerceIn(1, 10000),
            "residentName" to p.residentName,
            "amount" to p.amount.coerceAtLeast(1L),
            "trackingNumber" to p.trackingNumber,
            "dateTime" to p.dateTime,
            "receiptImageUrl" to p.receiptImageUrl,
            "status" to normalizePaymentStatus(p.status),
            "managerNote" to p.managerNote,
            "paymentDate" to p.paymentDate,
            "rejectionReason" to p.rejectionReason,
            "note" to p.note,
            "paymentMethod" to p.paymentMethod,
            "idempotencyKey" to p.idempotencyKey,
            "createdTimestamp" to p.createdTimestamp.coerceAtLeast(0L),
            "updatedTimestamp" to p.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapPaymentToUpdateMap(p: PaymentReceiptEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "status" to normalizePaymentStatus(p.status),
            "managerNote" to p.managerNote,
            "rejectionReason" to p.rejectionReason,
            "note" to p.note,
            "updatedTimestamp" to p.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToPayment(doc: DocumentSnapshot): PaymentReceiptEntity? {
        val data = doc.data ?: return null
        return try {
            val dateTimeVal = data["dateTime"] as? String ?: (data["paymentDate"] as? String ?: PersianDateUtil.nowJalaliDateTime())
            val createdTs = (data["createdTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            PaymentReceiptEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                unitId = data["unitId"] as? String ?: "",
                unitNumber = (data["unitNumber"] as? Number)?.toInt() ?: 1,
                residentName = data["residentName"] as? String ?: "ساکن",
                amount = (data["amount"] as? Number)?.toLong() ?: 0L,
                trackingNumber = data["trackingNumber"] as? String ?: "",
                dateTime = dateTimeVal,
                receiptImageUrl = data["receiptImageUrl"] as? String ?: "",
                status = normalizePaymentStatus(data["status"] as? String ?: "Pending"),
                managerNote = data["managerNote"] as? String,
                paymentDate = data["paymentDate"] as? String ?: dateTimeVal,
                rejectionReason = data["rejectionReason"] as? String,
                note = data["note"] as? String ?: "",
                paymentMethod = data["paymentMethod"] as? String ?: "CARD_TO_CARD",
                idempotencyKey = data["idempotencyKey"] as? String ?: UUID.randomUUID().toString(),
                createdTimestamp = createdTs,
                updatedAt = resolveRemoteUpdatedAt(doc, createdTs),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Tickets ---

    fun mapTicketToCreateMap(
        t: MaintenanceTicketEntity,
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
            "title" to t.title.ifBlank { "درخواست پشتیبانی" },
            "category" to t.category,
            "description" to t.description,
            "attachmentImageUrl" to t.attachmentImageUrl.take(480),
            "unitId" to t.unitId.ifBlank { "unit-${t.unitNumber}" },
            "unitNumber" to t.unitNumber.coerceIn(1, 10000),
            "residentName" to t.residentName,
            "priority" to t.priority,
            "status" to normalizeTicketStatus(t.status),
            "managerResponse" to t.managerResponse,
            "createdDate" to t.createdDate,
            "resolvedDate" to t.resolvedDate,
            "supporterUnitsCsv" to t.supporterUnitsCsv.ifBlank { t.unitNumber.toString() }.take(500),
            "supporterCount" to t.supporterCount.coerceIn(1, 500),
            "createdTimestamp" to t.createdTimestamp.coerceAtLeast(0L),
            "updatedTimestamp" to t.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapTicketToUpdateMap(t: MaintenanceTicketEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "status" to normalizeTicketStatus(t.status),
            "managerResponse" to t.managerResponse,
            "resolvedDate" to t.resolvedDate,
            "priority" to t.priority,
            "supporterUnitsCsv" to t.supporterUnitsCsv.ifBlank { t.unitNumber.toString() }.take(500),
            "supporterCount" to t.supporterCount.coerceIn(1, 500),
            "updatedTimestamp" to t.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapTicketToEndorseMap(t: MaintenanceTicketEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "supporterUnitsCsv" to t.supporterUnitsCsv.ifBlank { t.unitNumber.toString() }.take(500),
            "supporterCount" to t.supporterCount.coerceIn(1, 500),
            "updatedTimestamp" to t.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToTicket(doc: DocumentSnapshot): MaintenanceTicketEntity? {
        val data = doc.data ?: return null
        return try {
            val unitNo = (data["unitNumber"] as? Number)?.toInt() ?: 1
            val createdTs = (data["createdTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            val updatedTs = resolveRemoteUpdatedAt(doc, createdTs)
            MaintenanceTicketEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                title = data["title"] as? String ?: "",
                category = data["category"] as? String ?: "FACILITIES",
                description = data["description"] as? String ?: "",
                attachmentImageUrl = data["attachmentImageUrl"] as? String ?: "",
                unitId = data["unitId"] as? String ?: "",
                unitNumber = unitNo,
                residentName = data["residentName"] as? String ?: "ساکن",
                priority = data["priority"] as? String ?: "Normal",
                status = normalizeTicketStatus(data["status"] as? String ?: "Submitted"),
                managerResponse = data["managerResponse"] as? String ?: "",
                createdDate = data["createdDate"] as? String ?: "",
                resolvedDate = data["resolvedDate"] as? String,
                supporterUnitsCsv = data["supporterUnitsCsv"] as? String ?: unitNo.toString(),
                supporterCount = (data["supporterCount"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1,
                createdTimestamp = createdTs,
                updatedAt = updatedTs,
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Announcements ---

    fun mapAnnouncementToCreateMap(
        a: AnnouncementEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "title" to a.title.ifBlank { "اطلاعیه ساختمان" },
            "content" to a.content.ifBlank { a.title.ifBlank { "اطلاعیه" } },
            "priority" to a.priority,
            "publishDate" to a.publishDate,
            "displayRange" to a.displayRange,
            "targetScope" to a.targetScope,
            "createdTimestamp" to a.createdTimestamp.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapAnnouncementToUpdateMap(a: AnnouncementEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "title" to a.title.ifBlank { "اطلاعیه ساختمان" },
            "content" to a.content.ifBlank { a.title.ifBlank { "اطلاعیه" } },
            "priority" to a.priority,
            "publishDate" to a.publishDate,
            "displayRange" to a.displayRange,
            "targetScope" to a.targetScope,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToAnnouncement(doc: DocumentSnapshot): AnnouncementEntity? {
        val data = doc.data ?: return null
        return try {
            val createdTs = (data["createdTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            AnnouncementEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                title = data["title"] as? String ?: "",
                content = data["content"] as? String ?: "",
                priority = data["priority"] as? String ?: "Normal",
                publishDate = data["publishDate"] as? String ?: "",
                displayRange = data["displayRange"] as? String ?: PersianDateUtil.todayJalali(),
                targetScope = data["targetScope"] as? String ?: "ALL",
                createdTimestamp = createdTs,
                updatedAt = resolveRemoteUpdatedAt(doc, createdTs),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }
}
