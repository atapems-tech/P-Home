package com.example.data.sync

import android.content.Context
import com.example.data.dao.BuildingDao
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * هماهنگ‌کننده شنود لحظه‌ای (Realtime Snapshot Listeners) برای تمام بخش‌های اصلی ساختمان و سفارش‌ها:
 * واحدها، پرداخت‌ها، هزینه‌ها، تیکت‌ها، اطلاعیه‌ها، سفارش‌های تعمیر، ساکنان، تردد مراجعین،
 * سرویس‌های دوره‌ای، اعلان‌های تکنسین، قوانین شارژ و دوره‌های مالی.
 * از استراتژی آخرین تغییر برنده (Last-Write-Wins بر اساس updatedAt) برای جلوگیری از بازنویسی تغییرات جدیدتر استفاده می‌کند.
 */
object CoreRealtimeSyncCoordinator {

    class SyncSubscriptionHandle(private val registrations: List<ListenerRegistration>) {
        fun removeAll() {
            registrations.forEach { reg -> runCatching { reg.remove() } }
        }
    }

    fun start(
        context: Context,
        buildingId: String,
        dao: BuildingDao,
        scope: CoroutineScope,
        onError: (domainLabel: String, message: String) -> Unit = { domain, msg ->
            OfflineSyncQueueStore.reportRealtimeError(domain, msg)
        }
    ): SyncSubscriptionHandle {
        if (buildingId.isBlank()) return SyncSubscriptionHandle(emptyList())
        val fs = CommunityAndFinanceCloudSync.resolveFirestore(context)
            ?: return SyncSubscriptionHandle(emptyList())
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        if (uid.isBlank()) return SyncSubscriptionHandle(emptyList())

        val bldRef = fs.collection(DefaultRoomFirestoreSyncService.COLLECTION_BUILDINGS).document(buildingId)
        val regs = mutableListOf<ListenerRegistration>()

        fun <T> attach(
            subcollection: String,
            domainLabel: String,
            mapper: (DocumentSnapshot) -> T?,
            applyBatch: suspend (List<T>) -> Unit
        ) {
            runCatching {
                val reg = bldRef.collection(subcollection)
                    .whereArrayContains("memberUids", uid)
                    .addSnapshotListener { snap, error ->
                        if (error != null) {
                            onError(domainLabel, "${error.code}: ${error.message.orEmpty()}")
                            return@addSnapshotListener
                        }
                        if (snap == null || snap.isEmpty) return@addSnapshotListener
                        val mapped = snap.documents.mapNotNull(mapper)
                        if (mapped.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                runCatching { applyBatch(mapped) }
                                    .onFailure { onError(domainLabel, it.message.orEmpty()) }
                            }
                        }
                    }
                regs.add(reg)
            }.onFailure { err ->
                onError(domainLabel, err.message.orEmpty())
            }
        }

        // واحدها (LWW بر اساس updatedAt)
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_UNITS,
            domainLabel = "واحدها",
            mapper = FirestoreSyncMappers::mapDocToUnit
        ) { remote ->
            val localById = dao.getAllUnits().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertUnits(toUpsert)
        }

        // پرداخت‌ها و فیش‌های شارژ
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_PAYMENTS,
            domainLabel = "پرداخت‌ها",
            mapper = FinanceAndTicketsSyncMappers::mapDocToPayment
        ) { remote ->
            val localById = dao.getAllPayments().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertPayments(toUpsert)
        }

        // هزینه‌های ساختمان
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_EXPENSES,
            domainLabel = "هزینه‌ها",
            mapper = FinanceAndTicketsSyncMappers::mapDocToExpense
        ) { remote ->
            val localById = dao.getAllExpenses().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertExpenses(toUpsert)
        }

        // تیکت‌ها و درخواست‌ها
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_TICKETS,
            domainLabel = "تیکت‌ها",
            mapper = FinanceAndTicketsSyncMappers::mapDocToTicket
        ) { remote ->
            val localById = dao.getAllTickets().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertTickets(toUpsert)
        }

        // اطلاعیه‌ها
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_ANNOUNCEMENTS,
            domainLabel = "اطلاعیه‌ها",
            mapper = FinanceAndTicketsSyncMappers::mapDocToAnnouncement
        ) { remote ->
            val localById = dao.getAllAnnouncements().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertAnnouncements(toUpsert)
        }

        // سفارش‌های تعمیر و خدمات فنی
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_REPAIR_ORDERS,
            domainLabel = "سفارش‌های تعمیر",
            mapper = RepairFirestoreSyncMappers::mapDocToRepairOrder
        ) { remote ->
            val localById = dao.getAllRepairOrders().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertRepairOrders(toUpsert)
        }

        // کش ساکنان
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_RESIDENTS,
            domainLabel = "ساکنان",
            mapper = FirestoreSyncMappers::mapDocToResident
        ) { remote ->
            val localById = dao.getAllCachedResidents().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertResidentsInfo(toUpsert)
        }

        // تردد مراجعین (حفظ رکوردهای محلی همگام‌نشده)
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_VISITOR_LOGS,
            domainLabel = "تردد مراجعین",
            mapper = FirestoreSyncMappers::mapDocToVisitorLog
        ) { remote ->
            val localById = dao.getAllVisitorLogs().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                when {
                    local == null -> true
                    !local.isSyncedWithServer -> false
                    item.updatedAt >= local.updatedAt -> true
                    else -> false
                }
            }.map { it.copy(isSyncedWithServer = true, syncStatus = "SYNCED") }
            if (toUpsert.isNotEmpty()) dao.insertVisitorLogs(toUpsert)
        }

        // سرویس‌های دوره‌ای ساختمان
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_SCHEDULED_SERVICES,
            domainLabel = "سرویس‌های دوره‌ای",
            mapper = StructureSyncMappers::mapDocToScheduledService
        ) { remote ->
            val localById = dao.getAllScheduledServices().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertScheduledServices(toUpsert)
        }

        // اعلان‌ها و پیشنهادهای تکنسین‌ها
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_TECH_NOTIFICATIONS,
            domainLabel = "اعلان‌های تکنسین",
            mapper = StructureSyncMappers::mapDocToTechnicianNotification
        ) { remote ->
            val localById = dao.getAllTechnicianNotifications().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertTechnicianNotifications(toUpsert)
        }

        // قوانین شارژ
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_CHARGE_RULES,
            domainLabel = "قوانین شارژ",
            mapper = StructureSyncMappers::mapDocToChargeRule
        ) { remote ->
            val localById = dao.getAllChargeRules().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertChargeRules(toUpsert)
        }

        // دوره‌های مالی
        attach(
            subcollection = DefaultRoomFirestoreSyncService.SUBCOLLECTION_FINANCIAL_PERIODS,
            domainLabel = "دوره‌های مالی",
            mapper = StructureSyncMappers::mapDocToFinancialPeriod
        ) { remote ->
            val localById = dao.getAllFinancialPeriods().associateBy { it.id }
            val toUpsert = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAt >= local.updatedAt
            }
            if (toUpsert.isNotEmpty()) dao.insertFinancialPeriods(toUpsert)
        }

        return SyncSubscriptionHandle(regs)
    }
}
