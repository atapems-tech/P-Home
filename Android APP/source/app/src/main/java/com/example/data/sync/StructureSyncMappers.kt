package com.example.data.sync

import com.example.data.model.ChargeRuleEntity
import com.example.data.model.FinancialPeriodEntity
import com.example.data.model.ManagerEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.model.TechnicianOfferStatus
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue

/**
 * نگاشت‌های همگام‌سازی برای موجودیت‌های ساختاری و تکمیلی (مدیران، قواعد شارژ، دوره‌های مالی و اعلان‌های تکنسین)
 */
object StructureSyncMappers {

    private fun normalizeMap(map: Map<String, Any?>): Map<String, Any> =
        map.filterValues { it != null }.mapValues { it.value!! }

    private fun resolveRemoteUpdatedAt(doc: DocumentSnapshot, fallbackTs: Long?): Long {
        return doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: fallbackTs
            ?: System.currentTimeMillis()
    }

    // --- Managers (/buildings/{buildingId}/managers/{managerId}) ---

    fun mapManagerToCreateMap(
        m: ManagerEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "userId" to m.userId.ifBlank { uid },
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "fullName" to m.fullName.ifBlank { "مدیر ساختمان" },
            "phoneNumber" to m.phoneNumber,
            "email" to m.email,
            "nationalId" to m.nationalId,
            "roleTitle" to m.roleTitle.ifBlank { "مدیر ساختمان" },
            "isPrimaryManager" to m.isPrimaryManager,
            "isActive" to m.isActive,
            "assignedDate" to m.assignedDate,
            "createdTimestamp" to m.createdAt.coerceAtLeast(0L),
            "updatedTimestamp" to m.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapManagerToUpdateMap(m: ManagerEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "fullName" to m.fullName.ifBlank { "مدیر ساختمان" },
            "phoneNumber" to m.phoneNumber,
            "email" to m.email,
            "nationalId" to m.nationalId,
            "roleTitle" to m.roleTitle.ifBlank { "مدیر ساختمان" },
            "isPrimaryManager" to m.isPrimaryManager,
            "isActive" to m.isActive,
            "assignedDate" to m.assignedDate,
            "updatedTimestamp" to m.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToManager(doc: DocumentSnapshot): ManagerEntity? {
        val data = doc.data ?: return null
        return try {
            val updatedTs = resolveRemoteUpdatedAt(doc, (data["updatedTimestamp"] as? Number)?.toLong())
            ManagerEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                userId = data["userId"] as? String ?: "",
                fullName = data["fullName"] as? String ?: "",
                phoneNumber = data["phoneNumber"] as? String ?: "",
                email = data["email"] as? String ?: "",
                nationalId = data["nationalId"] as? String ?: "",
                roleTitle = data["roleTitle"] as? String ?: "مدیر ساختمان",
                isPrimaryManager = data["isPrimaryManager"] as? Boolean ?: true,
                isActive = data["isActive"] as? Boolean ?: true,
                assignedDate = data["assignedDate"] as? String ?: "",
                createdAt = (data["createdTimestamp"] as? Number)?.toLong() ?: updatedTs,
                updatedAt = updatedTs,
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Charge Rules (/buildings/{buildingId}/charge_rules/{ruleId}) ---

    private fun safeFormula(raw: String): String =
        if (raw in setOf("FIXED", "BY_AREA", "BY_PERSON_COUNT", "COMPOSITE")) raw else "BY_AREA"

    fun mapChargeRuleToCreateMap(
        r: ChargeRuleEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "calculationFormula" to safeFormula(r.calculationFormula),
            "baseAmount" to r.baseAmount.coerceAtLeast(0L),
            "ratePerSqm" to r.ratePerSqm.coerceAtLeast(0L),
            "ratePerPerson" to r.ratePerPerson.coerceAtLeast(0L),
            "billingCycle" to r.billingCycle.ifBlank { "ماهانه" },
            "updatedTimestamp" to r.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapChargeRuleToUpdateMap(r: ChargeRuleEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "calculationFormula" to safeFormula(r.calculationFormula),
            "baseAmount" to r.baseAmount.coerceAtLeast(0L),
            "ratePerSqm" to r.ratePerSqm.coerceAtLeast(0L),
            "ratePerPerson" to r.ratePerPerson.coerceAtLeast(0L),
            "billingCycle" to r.billingCycle.ifBlank { "ماهانه" },
            "updatedTimestamp" to r.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToChargeRule(doc: DocumentSnapshot): ChargeRuleEntity? {
        val data = doc.data ?: return null
        return try {
            ChargeRuleEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                calculationFormula = safeFormula(data["calculationFormula"] as? String ?: "BY_AREA"),
                baseAmount = (data["baseAmount"] as? Number)?.toLong() ?: 0L,
                ratePerSqm = (data["ratePerSqm"] as? Number)?.toLong() ?: 0L,
                ratePerPerson = (data["ratePerPerson"] as? Number)?.toLong() ?: 0L,
                billingCycle = data["billingCycle"] as? String ?: "ماهانه",
                updatedAt = resolveRemoteUpdatedAt(doc, (data["updatedTimestamp"] as? Number)?.toLong()),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Financial Periods (/buildings/{buildingId}/financial_periods/{periodId}) ---

    private fun safePeriodStatus(raw: String): String =
        if (raw.equals("Closed", ignoreCase = true)) "Closed" else "Open"

    fun mapFinancialPeriodToCreateMap(
        p: FinancialPeriodEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "periodName" to p.periodName.ifBlank { "دوره مالی" },
            "startDate" to p.startDate,
            "endDate" to p.endDate,
            "status" to safePeriodStatus(p.status),
            "totalIncome" to p.totalIncome.coerceAtLeast(0L),
            "totalExpense" to p.totalExpense.coerceAtLeast(0L),
            "updatedTimestamp" to p.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapFinancialPeriodToUpdateMap(p: FinancialPeriodEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "periodName" to p.periodName.ifBlank { "دوره مالی" },
            "startDate" to p.startDate,
            "endDate" to p.endDate,
            "status" to safePeriodStatus(p.status),
            "totalIncome" to p.totalIncome.coerceAtLeast(0L),
            "totalExpense" to p.totalExpense.coerceAtLeast(0L),
            "updatedTimestamp" to p.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToFinancialPeriod(doc: DocumentSnapshot): FinancialPeriodEntity? {
        val data = doc.data ?: return null
        return try {
            FinancialPeriodEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                periodName = data["periodName"] as? String ?: "",
                startDate = data["startDate"] as? String ?: "",
                endDate = data["endDate"] as? String ?: "",
                status = safePeriodStatus(data["status"] as? String ?: "Open"),
                totalIncome = (data["totalIncome"] as? Number)?.toLong() ?: 0L,
                totalExpense = (data["totalExpense"] as? Number)?.toLong() ?: 0L,
                updatedAt = resolveRemoteUpdatedAt(doc, (data["updatedTimestamp"] as? Number)?.toLong()),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Technician Notifications (/buildings/{buildingId}/technician_notifications/{notificationId}) ---

    private fun safeOfferStatus(raw: String): String =
        if (raw in setOf(TechnicianOfferStatus.PENDING, TechnicianOfferStatus.ACCEPTED, TechnicianOfferStatus.DECLINED, TechnicianOfferStatus.EXPIRED)) {
            raw
        } else {
            TechnicianOfferStatus.PENDING
        }

    fun mapNotificationToCreateMap(
        n: TechnicianNotificationEntity,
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
            "technicianId" to n.technicianId,
            "orderId" to n.orderId,
            "orderCode" to n.orderCode.ifBlank { "ORD-1000" },
            "orderTitle" to n.orderTitle.ifBlank { "سفارش تعمیر" },
            "serviceCategory" to if (RepairServiceCategory.OPTIONS.any { it.first == n.serviceCategory }) n.serviceCategory else RepairServiceCategory.GENERAL,
            "urgency" to if (n.urgency in setOf(RepairUrgency.NORMAL, RepairUrgency.HIGH, RepairUrgency.EMERGENCY)) n.urgency else RepairUrgency.NORMAL,
            "scope" to if (n.scope == RepairOrderScope.PRIVATE_UNIT) RepairOrderScope.PRIVATE_UNIT else RepairOrderScope.COMMON_AREA,
            "unitNumber" to n.unitNumber.coerceIn(1, 10000),
            "estimatedCost" to n.estimatedCost.coerceAtLeast(0L),
            "preferredTimeSlot" to n.preferredTimeSlot,
            "status" to safeOfferStatus(n.status),
            "isRead" to n.isRead,
            "createdTimestamp" to n.createdTimestamp.coerceAtLeast(0L),
            "respondedTimestamp" to n.respondedTimestamp?.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapNotificationToUpdateMap(n: TechnicianNotificationEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "status" to safeOfferStatus(n.status),
            "isRead" to n.isRead,
            "respondedTimestamp" to n.respondedTimestamp?.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToTechnicianNotification(doc: DocumentSnapshot): TechnicianNotificationEntity? {
        val data = doc.data ?: return null
        return try {
            TechnicianNotificationEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                technicianId = data["technicianId"] as? String ?: "",
                orderId = data["orderId"] as? String ?: "",
                orderCode = data["orderCode"] as? String ?: "",
                orderTitle = data["orderTitle"] as? String ?: "",
                serviceCategory = data["serviceCategory"] as? String ?: RepairServiceCategory.GENERAL,
                urgency = data["urgency"] as? String ?: RepairUrgency.NORMAL,
                scope = data["scope"] as? String ?: RepairOrderScope.COMMON_AREA,
                unitNumber = (data["unitNumber"] as? Number)?.toInt() ?: 1,
                estimatedCost = (data["estimatedCost"] as? Number)?.toLong() ?: 0L,
                preferredTimeSlot = data["preferredTimeSlot"] as? String ?: "صبح (۹ تا ۱۳)",
                status = safeOfferStatus(data["status"] as? String ?: TechnicianOfferStatus.PENDING),
                isRead = data["isRead"] as? Boolean ?: false,
                createdTimestamp = (data["createdTimestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                respondedTimestamp = (data["respondedTimestamp"] as? Number)?.toLong(),
                updatedAt = resolveRemoteUpdatedAt(doc, (data["respondedTimestamp"] as? Number)?.toLong()),
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- Scheduled Services (/buildings/{buildingId}/scheduled_services/{serviceId}) ---

    private fun safeServiceCategory(raw: String): String =
        if (RepairServiceCategory.OPTIONS.any { it.first == raw }) raw else RepairServiceCategory.GENERAL

    fun mapScheduledServiceToCreateMap(
        s: ScheduledServiceEntity,
        buildingId: String,
        uid: String,
        acl: BuildingAclScope = BuildingAclScope.single(uid)
    ): Map<String, Any> = normalizeMap(
        mapOf(
            "buildingId" to buildingId,
            "ownerId" to acl.ownerId,
            "managerUids" to acl.managerUids,
            "memberUids" to acl.memberUids,
            "title" to s.title.ifBlank { "سرویس دوره‌ای ساختمان" },
            "serviceCategory" to safeServiceCategory(s.serviceCategory),
            "intervalDays" to s.intervalDays.coerceIn(1, 730),
            "lastCompletedTimestamp" to s.lastCompletedTimestamp.coerceAtLeast(0L),
            "nextDueTimestamp" to s.nextDueTimestamp.coerceAtLeast(0L),
            "vendorName" to s.vendorName,
            "vendorPhone" to s.vendorPhone,
            "estimatedBudget" to s.estimatedBudget.coerceAtLeast(0L),
            "notes" to s.notes,
            "activeOrderId" to s.activeOrderId,
            "lastCompletedOrderCode" to s.lastCompletedOrderCode,
            "isActive" to s.isActive,
            "updatedTimestamp" to s.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapScheduledServiceToUpdateMap(s: ScheduledServiceEntity): Map<String, Any> = normalizeMap(
        mapOf(
            "title" to s.title.ifBlank { "سرویس دوره‌ای ساختمان" },
            "serviceCategory" to safeServiceCategory(s.serviceCategory),
            "intervalDays" to s.intervalDays.coerceIn(1, 730),
            "lastCompletedTimestamp" to s.lastCompletedTimestamp.coerceAtLeast(0L),
            "nextDueTimestamp" to s.nextDueTimestamp.coerceAtLeast(0L),
            "vendorName" to s.vendorName,
            "vendorPhone" to s.vendorPhone,
            "estimatedBudget" to s.estimatedBudget.coerceAtLeast(0L),
            "notes" to s.notes,
            "activeOrderId" to s.activeOrderId,
            "lastCompletedOrderCode" to s.lastCompletedOrderCode,
            "isActive" to s.isActive,
            "updatedTimestamp" to s.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun mapDocToScheduledService(doc: DocumentSnapshot): ScheduledServiceEntity? {
        val data = doc.data ?: return null
        return try {
            val updatedTs = resolveRemoteUpdatedAt(doc, (data["updatedTimestamp"] as? Number)?.toLong())
            ScheduledServiceEntity(
                id = doc.id,
                buildingId = data["buildingId"] as? String ?: "",
                title = data["title"] as? String ?: "",
                serviceCategory = safeServiceCategory(data["serviceCategory"] as? String ?: RepairServiceCategory.GENERAL),
                intervalDays = (data["intervalDays"] as? Number)?.toInt()?.coerceIn(1, 730) ?: 30,
                lastCompletedTimestamp = (data["lastCompletedTimestamp"] as? Number)?.toLong() ?: 0L,
                nextDueTimestamp = (data["nextDueTimestamp"] as? Number)?.toLong() ?: updatedTs,
                vendorName = data["vendorName"] as? String ?: "",
                vendorPhone = data["vendorPhone"] as? String ?: "",
                estimatedBudget = (data["estimatedBudget"] as? Number)?.toLong() ?: 0L,
                notes = data["notes"] as? String ?: "",
                activeOrderId = data["activeOrderId"] as? String,
                lastCompletedOrderCode = data["lastCompletedOrderCode"] as? String ?: "",
                isActive = data["isActive"] as? Boolean ?: true,
                updatedAt = updatedTs,
                syncStatus = "SYNCED"
            )
        } catch (_: Throwable) {
            null
        }
    }
}
