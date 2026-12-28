package com.example.data.repository

import com.example.data.dao.BuildingDao
import com.example.data.model.AuditLogEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianLiveLocationEntity
import com.example.data.model.TechnicianNotificationEntity
import com.example.data.model.TechnicianOfferStatus
import com.example.util.PersianDateUtil
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * دستیار مخزن شبکه تعمیرکاران و سامانه هوشمند ارجاع اسنپ‌مانند (بر اساس تخصص و وضعیت آنلاین)
 */
class TechnicianRepositoryDelegate(
    private val dao: BuildingDao,
    private val onOrderCompleted: suspend (orderId: String, orderCode: String, finalCost: Long, completedAt: Long) -> Unit = { _, _, _, _ -> }
) {
    companion object {
        const val DEFAULT_DISPATCH_WAVE_SIZE = 10
        const val DEFAULT_BACKFILL_ORDER_LIMIT = 20
        const val MAX_AUDIT_NAMES = 5
    }

    val allTechnicians: Flow<List<TechnicianEntity>> = dao.getAllTechniciansFlow()
    val allLiveLocations: Flow<List<TechnicianLiveLocationEntity>> = dao.getAllLiveLocationsFlow()
    val allTechnicianNotifications: Flow<List<TechnicianNotificationEntity>> =
        dao.getAllTechnicianNotificationsFlow()

    fun getOffersForTechnician(techId: String): Flow<List<TechnicianNotificationEntity>> =
        dao.getNotificationsForTechnicianFlow(techId)

    fun searchTechniciansPagedFlow(
        query: String,
        statusFilter: String = "ALL",
        category: String = "ALL",
        limit: Int = 25,
        offset: Int = 0
    ): Flow<List<TechnicianEntity>> =
        dao.searchTechniciansPagedFlow(query.trim(), statusFilter, category, limit.coerceAtLeast(1), offset.coerceAtLeast(0))

    suspend fun searchTechniciansPaged(
        query: String,
        statusFilter: String = "ALL",
        category: String = "ALL",
        limit: Int = 25,
        offset: Int = 0
    ): List<TechnicianEntity> =
        dao.searchTechniciansPaged(query.trim(), statusFilter, category, limit.coerceAtLeast(1), offset.coerceAtLeast(0))

    fun countTechniciansFilteredFlow(
        query: String,
        statusFilter: String = "ALL",
        category: String = "ALL"
    ): Flow<Int> = dao.countTechniciansFilteredFlow(query.trim(), statusFilter, category)

    suspend fun countTechnicians(): Int = dao.countTechnicians()

    suspend fun getLiveLocationByTechId(techId: String): TechnicianLiveLocationEntity? =
        dao.getLiveLocationByTechId(techId)

    suspend fun getTechnicianById(techId: String): TechnicianEntity? =
        dao.getTechnicianById(techId)

    suspend fun getTechnicianByUserId(userId: String): TechnicianEntity? =
        dao.getTechnicianByUserId(userId)

    suspend fun registerOrUpdateTechnician(tech: TechnicianEntity): Pair<TechnicianEntity, List<TechnicianNotificationEntity>> {
        val now = System.currentTimeMillis()
        val normalized = tech.copy(
            fullName = tech.fullName.trim(),
            phoneNumber = tech.phoneNumber.trim(),
            companyName = tech.companyName.trim(),
            specialtiesCsv = tech.specialtiesList()
                .ifEmpty { listOf(RepairServiceCategory.GENERAL) }
                .joinToString(","),
            updatedTimestamp = now
        )
        dao.insertTechnician(normalized)
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = normalized.buildingId,
                actionType = "TECHNICIAN_REGISTERED",
                description = "ثبت/به‌روزرسانی پروفایل سرویس‌کار «${normalized.fullName}» در حیطه: ${normalized.specialtiesPersianLabel()}",
                performedBy = normalized.fullName,
                details = "تلفن: ${normalized.phoneNumber} | آنلاین: ${normalized.isOnline}"
            )
        )
        val backfilled = if (normalized.isOnline && normalized.isVerified) {
            backfillOpenOrdersForTechnician(normalized)
        } else {
            emptyList()
        }
        return normalized to backfilled
    }

    suspend fun dispatchSpecialtyNotificationsForOrder(
        order: RepairOrderEntity,
        maxWaveSize: Int = DEFAULT_DISPATCH_WAVE_SIZE
    ): List<Pair<TechnicianEntity, TechnicianNotificationEntity>> {
        if (order.status !in setOf(
                RepairOrderStatus.REQUESTED,
                RepairOrderStatus.QUOTED,
                RepairOrderStatus.APPROVED
            )
        ) {
            return emptyList()
        }
        val waveLimit = maxWaveSize.coerceAtLeast(1)
        val now = System.currentTimeMillis()
        val rankedCandidates = dao.getNextUnnotifiedOnlineTechniciansForOrder(
            orderId = order.id,
            category = order.serviceCategory,
            limit = waveLimit
        )
        if (rankedCandidates.isEmpty()) return emptyList()

        val newlyCreated = rankedCandidates.map { tech ->
            val offer = TechnicianNotificationEntity(
                id = UUID.randomUUID().toString(),
                buildingId = order.buildingId,
                technicianId = tech.id,
                orderId = order.id,
                orderCode = order.orderCode,
                orderTitle = order.title,
                serviceCategory = order.serviceCategory,
                urgency = order.urgency,
                scope = order.scope,
                unitNumber = order.unitNumber,
                estimatedCost = order.estimatedCost,
                preferredTimeSlot = order.preferredTimeSlot,
                status = TechnicianOfferStatus.PENDING,
                isRead = false,
                createdTimestamp = now
            )
            tech to offer
        }
        dao.insertTechnicianNotifications(newlyCreated.map { it.second })

        val sampleNames = newlyCreated.take(MAX_AUDIT_NAMES).joinToString("، ") { it.first.fullName }
        val remainder = newlyCreated.size - MAX_AUDIT_NAMES
        val auditDetails = if (remainder > 0) "$sampleNames و $remainder نفر دیگر" else sampleNames

        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = order.buildingId,
                actionType = "REPAIR_ORDER_BROADCAST",
                description = "ارسال موجی اعلان سفارش ${order.orderCode} («${order.title}») به ${newlyCreated.size} متخصص برتر حیطه ${RepairServiceCategory.persianLabel(order.serviceCategory)}",
                performedBy = "سامانه ارجاع هوشمند",
                details = auditDetails
            )
        )
        return newlyCreated
    }

    suspend fun backfillOpenOrdersForTechnician(
        technician: TechnicianEntity,
        maxOrders: Int = DEFAULT_BACKFILL_ORDER_LIMIT
    ): List<TechnicianNotificationEntity> {
        if (!technician.isOnline || !technician.isVerified) return emptyList()
        val now = System.currentTimeMillis()
        val openOrders = dao.getAllRepairOrders()
            .filter { order ->
                order.status in setOf(
                    RepairOrderStatus.REQUESTED,
                    RepairOrderStatus.QUOTED,
                    RepairOrderStatus.APPROVED
                ) && order.technicianId.isBlank() && order.technicianName.isBlank() && technician.matchesCategory(order.serviceCategory)
            }
            .sortedByDescending { it.updatedTimestamp }
            .take(maxOrders.coerceAtLeast(1))
        val created = mutableListOf<TechnicianNotificationEntity>()
        openOrders.forEach { order ->
            val existing = dao.getNotificationByOrderAndTech(order.id, technician.id)
            if (existing == null) {
                val offer = TechnicianNotificationEntity(
                    id = UUID.randomUUID().toString(),
                    buildingId = order.buildingId,
                    technicianId = technician.id,
                    orderId = order.id,
                    orderCode = order.orderCode,
                    orderTitle = order.title,
                    serviceCategory = order.serviceCategory,
                    urgency = order.urgency,
                    scope = order.scope,
                    unitNumber = order.unitNumber,
                    estimatedCost = order.estimatedCost,
                    preferredTimeSlot = order.preferredTimeSlot,
                    status = TechnicianOfferStatus.PENDING,
                    isRead = false,
                    createdTimestamp = now
                )
                created.add(offer)
            }
        }
        if (created.isNotEmpty()) {
            dao.insertTechnicianNotifications(created)
        }
        return created
    }

    suspend fun acceptRepairOffer(
        offerId: String,
        technicianId: String,
        etaSlot: String = ""
    ): Boolean {
        val offer = dao.getNotificationById(offerId) ?: return false
        if (offer.technicianId != technicianId || offer.status != TechnicianOfferStatus.PENDING) {
            return false
        }
        val technician = dao.getTechnicianById(technicianId) ?: return false
        return dao.claimRepairOrderByTechnicianTransaction(
            offerId = offerId,
            orderId = offer.orderId,
            technician = technician,
            scheduledDate = etaSlot.ifBlank { offer.preferredTimeSlot }
        )
    }

    suspend fun declineRepairOffer(offerId: String, technicianId: String) {
        val offer = dao.getNotificationById(offerId) ?: return
        if (offer.technicianId != technicianId || offer.status != TechnicianOfferStatus.PENDING) return
        val now = System.currentTimeMillis()
        dao.updateTechnicianNotificationStatus(offerId, TechnicianOfferStatus.DECLINED, now)
        val techName = dao.getTechnicianById(technicianId)?.fullName ?: "سرویس‌کار"
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = offer.buildingId,
                actionType = "TECHNICIAN_DECLINED_ORDER",
                description = "پیشنهاد سفارش ${offer.orderCode} توسط «$techName» رد شد.",
                performedBy = techName
            )
        )
    }

    suspend fun toggleTechnicianOnline(techId: String, isOnline: Boolean): List<TechnicianNotificationEntity> {
        val now = System.currentTimeMillis()
        dao.setTechnicianOnlineStatus(techId, isOnline, now)
        val tech = dao.getTechnicianById(techId) ?: return emptyList()
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = tech.buildingId,
                actionType = "TECHNICIAN_ONLINE_CHANGED",
                description = "وضعیت شیفت سرویس‌کار «${tech.fullName}» به ${if (isOnline) "آنلاین" else "آفلاین"} تغییر کرد.",
                performedBy = tech.fullName
            )
        )
        return if (isOnline && tech.isVerified) backfillOpenOrdersForTechnician(tech) else emptyList()
    }

    suspend fun verifyTechnician(techId: String, verified: Boolean) {
        val now = System.currentTimeMillis()
        dao.setTechnicianVerifiedStatus(techId, verified, now)
        val tech = dao.getTechnicianById(techId) ?: return
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = tech.buildingId,
                actionType = "TECHNICIAN_VERIFICATION_UPDATED",
                description = "وضعیت تأیید سرویس‌کار «${tech.fullName}» به ${if (verified) "تأیید شده" else "معلق"} تغییر یافت.",
                performedBy = "مدیر ساختمان"
            )
        )
    }

    suspend fun updateTechnicianLocation(
        techId: String,
        latitude: Double?,
        longitude: Double?,
        currentZone: String
    ): TechnicianLiveLocationEntity? {
        val tech = dao.getTechnicianById(techId) ?: return null
        val now = System.currentTimeMillis()
        val live = TechnicianLiveLocationEntity(
            technicianId = techId,
            buildingId = tech.buildingId,
            latitude = latitude,
            longitude = longitude,
            currentZone = currentZone.trim(),
            updatedAt = now,
            syncStatus = "PENDING_SYNC"
        )
        dao.upsertLiveLocation(live)
        return live
    }

    suspend fun markOrderCompletedByTechnician(
        orderId: String,
        technicianId: String,
        finalCost: Long,
        partsSummary: String,
        note: String
    ) {
        val existing = dao.getRepairOrderById(orderId) ?: return
        val tech = dao.getTechnicianById(technicianId)
        val now = System.currentTimeMillis()
        dao.insertRepairOrder(
            existing.copy(
                status = RepairOrderStatus.COMPLETED,
                finalCost = finalCost.coerceAtLeast(0L),
                partsSummary = partsSummary.trim().ifBlank { existing.partsSummary },
                managerNote = note.trim().ifBlank { existing.managerNote },
                updatedTimestamp = now,
                completedTimestamp = existing.completedTimestamp ?: now
            )
        )
        if (!existing.linkedTicketId.isNullOrBlank()) {
            dao.updateTicketStatus(
                id = existing.linkedTicketId,
                status = "Resolved",
                response = "سفارش تعمیر ${existing.orderCode} توسط ${tech?.fullName ?: existing.technicianName} تکمیل شد.",
                resolvedDate = PersianDateUtil.todayJalali()
            )
        }
        if (tech != null) {
            dao.incrementTechnicianCompletedJobs(tech.id, now)
        }
        dao.insertAuditLog(
            AuditLogEntity(
                buildingId = existing.buildingId,
                actionType = "TECHNICIAN_COMPLETED_ORDER",
                description = "تکمیل عملیات سفارش ${existing.orderCode} توسط ${tech?.fullName ?: existing.technicianName} با مبلغ نهایی $finalCost تومان",
                performedBy = tech?.fullName ?: "سرویس‌کار",
                details = partsSummary
            )
        )
        onOrderCompleted(existing.id, existing.orderCode, finalCost.coerceAtLeast(0L), now)
    }

    suspend fun reBroadcastOpenOrder(
        orderId: String,
        maxWaveSize: Int = DEFAULT_DISPATCH_WAVE_SIZE
    ): List<Pair<TechnicianEntity, TechnicianNotificationEntity>> {
        val order = dao.getRepairOrderById(orderId) ?: return emptyList()
        if (order.status in setOf(
                RepairOrderStatus.COMPLETED,
                RepairOrderStatus.PAID,
                RepairOrderStatus.CANCELLED
            )
        ) {
            return emptyList()
        }
        val waveLimit = maxWaveSize.coerceAtLeast(1)
        val now = System.currentTimeMillis()

        // Prioritize technicians who have NOT yet been notified via indexed SQL NOT EXISTS (Wave 2, Wave 3, ...)
        val unnotifiedWave = dao.getNextUnnotifiedOnlineTechniciansForOrder(
            orderId = order.id,
            category = order.serviceCategory,
            limit = waveLimit
        )

        val result = if (unnotifiedWave.isNotEmpty()) {
            unnotifiedWave.map { tech ->
                val offer = TechnicianNotificationEntity(
                    id = UUID.randomUUID().toString(),
                    buildingId = order.buildingId,
                    technicianId = tech.id,
                    orderId = order.id,
                    orderCode = order.orderCode,
                    orderTitle = order.title,
                    serviceCategory = order.serviceCategory,
                    urgency = order.urgency,
                    scope = order.scope,
                    unitNumber = order.unitNumber,
                    estimatedCost = order.estimatedCost,
                    preferredTimeSlot = order.preferredTimeSlot,
                    status = TechnicianOfferStatus.PENDING,
                    isRead = false,
                    createdTimestamp = now
                )
                tech to offer
            }
        } else {
            // All matching specialists already received at least one offer; refresh up to one wave
            val existingByTechId = dao.getNotificationsForOrder(order.id).associateBy { it.technicianId }
            dao.getOnlineVerifiedTechniciansByCategoryPaged(
                category = order.serviceCategory,
                limit = waveLimit,
                offset = 0
            )
                .mapNotNull { tech ->
                    val existing = existingByTechId[tech.id]
                    if (existing != null &&
                        (existing.status == TechnicianOfferStatus.DECLINED || existing.status == TechnicianOfferStatus.PENDING)
                    ) {
                        tech to existing.copy(
                            status = TechnicianOfferStatus.PENDING,
                            isRead = false,
                            createdTimestamp = now,
                            respondedTimestamp = null
                        )
                    } else {
                        null
                    }
                }
        }
        if (result.isNotEmpty()) {
            dao.insertTechnicianNotifications(result.map { it.second })
        }
        return result
    }
}
