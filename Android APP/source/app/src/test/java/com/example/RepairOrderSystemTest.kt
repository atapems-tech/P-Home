package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.BuildingDao
import com.example.data.dao.RepairOrderDao
import com.example.data.database.AppDatabase
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class RepairOrderSystemTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var buildingDao: BuildingDao
    private lateinit var repairOrderDao: RepairOrderDao
    private lateinit var repository: BuildingRepository

    private val stubFirestoreSync = object : RoomFirestoreSyncService {
        override suspend fun performFullSync(buildingId: String): FirestoreSyncSummary =
            FirestoreSyncSummary(buildingId = buildingId)

        override suspend fun syncResidents(buildingId: String): Pair<Int, Int> = 0 to 0
        override suspend fun syncVisitorLogs(buildingId: String): Pair<Int, Int> = 0 to 0
        override suspend fun syncUnits(buildingId: String): Int = 0
        override suspend fun syncPayments(buildingId: String): Int = 0
        override suspend fun syncExpenses(buildingId: String): Int = 0
        override suspend fun syncTickets(buildingId: String): Int = 0
        override suspend fun syncAnnouncements(buildingId: String): Int = 0
        override suspend fun syncRepairOrders(buildingId: String): Int = 0
        override suspend fun syncBuildingInfo(buildingId: String): Boolean = true
        override fun observeFirestoreResidents(buildingId: String): Flow<List<ResidentInfoEntity>> = emptyFlow()
        override fun observeFirestoreVisitorLogs(buildingId: String): Flow<List<VisitorLogEntity>> = emptyFlow()
    }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId("parmis-test-project")
                    .setApplicationId("1:123456789:android:abcdef123456")
                    .setApiKey("AIzaSyDummyTestKeyForRobolectric000")
                    .build()
            )
        }
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        buildingDao = database.buildingDao()
        repairOrderDao = database.repairOrderDao()
        repository = BuildingRepository(
            dao = buildingDao,
            relay = StoreAndForwardRelay(),
            authPreferences = AuthPreferences(context),
            firestoreSyncService = stubFirestoreSync
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun testFullRepairOrderLifecycleAndAtomicExpenseSettlement() = runBlocking {
        val order = RepairOrderEntity(
            id = "ord-lifecycle-1",
            buildingId = "bld-nilufar-001",
            orderCode = "ORD-7701",
            unitId = "unit-2",
            unitNumber = 2,
            requestedByName = "سارا احمدی",
            requestedByRole = "RESIDENT",
            scope = RepairOrderScope.COMMON_AREA,
            serviceCategory = RepairServiceCategory.ELEVATOR,
            title = "سرویس برد فرمان آسانسور",
            description = "توقف ناگهانی در طبقه سوم",
            preferredTimeSlot = "صبح (۹ تا ۱۳)",
            urgency = RepairUrgency.EMERGENCY,
            status = RepairOrderStatus.REQUESTED
        )

        repository.createRepairOrder(order)
        val inserted = repairOrderDao.getRepairOrderById(order.id)
        assertNotNull(inserted)
        assertEquals(RepairOrderStatus.REQUESTED, inserted?.status)

        // 1. Manager quotes estimated cost
        repository.updateRepairOrderQuote(
            orderId = order.id,
            estimatedCost = 3_200_000L,
            vendorCompany = "فراپویش آسانسور",
            managerNote = "نیاز به بررسی کنتاکتور"
        )
        val quoted = repairOrderDao.getRepairOrderById(order.id)!!
        assertEquals(RepairOrderStatus.QUOTED, quoted.status)
        assertEquals(3_200_000L, quoted.estimatedCost)

        // 2. Resident approves quote
        repository.approveRepairOrderQuote(order.id, "سارا احمدی")
        assertEquals(RepairOrderStatus.APPROVED, repairOrderDao.getRepairOrderById(order.id)?.status)

        // 3. Manager dispatches technician
        repository.dispatchRepairTechnician(
            orderId = order.id,
            technicianName = "مهندس حیدری",
            technicianPhone = "09120001122",
            vendorCompany = "فراپویش آسانسور",
            scheduledDate = "فردا ساعت ۱۰",
            managerNote = "هماهنگی با سرایدار انجام شد"
        )
        val dispatched = repairOrderDao.getRepairOrderById(order.id)!!
        assertEquals(RepairOrderStatus.DISPATCHED, dispatched.status)
        assertEquals("مهندس حیدری", dispatched.technicianName)

        // 4. Technician completes work with parts summary and final cost
        repository.updateRepairOrderProgress(
            orderId = order.id,
            status = RepairOrderStatus.COMPLETED,
            finalCost = 3_650_000L,
            partsSummary = "تعویض کنتاکتور اصلی و تنظیم سنسور",
            managerNote = "آسانسور با ایمنی کامل تحویل شد"
        )
        val completed = repairOrderDao.getRepairOrderById(order.id)!!
        assertEquals(RepairOrderStatus.COMPLETED, completed.status)
        assertEquals(3_650_000L, completed.finalCost)
        assertNotNull(completed.completedTimestamp)

        // 5. Atomic settlement into Expense ledger (must succeed once, reject duplicate)
        val settledFirst = repository.settleRepairOrderAsExpense(order.id)
        assertTrue(settledFirst)

        val settledSecond = repository.settleRepairOrderAsExpense(order.id)
        assertFalse(settledSecond)

        val paidOrder = repairOrderDao.getRepairOrderById(order.id)!!
        assertEquals(RepairOrderStatus.PAID, paidOrder.status)
        assertTrue(paidOrder.isPaidFromFund)
        assertNotNull(paidOrder.expenseId)

        val expenses = buildingDao.getAllExpenses()
        assertEquals(1, expenses.size)
        assertEquals(3_650_000L, expenses.first().amount)
        assertEquals("ELEVATOR", expenses.first().category)
        assertTrue(expenses.first().isPublicToResidents)

        // 6. Resident submits 5-star feedback
        repository.submitRepairOrderFeedback(order.id, 5, "سرعت اعزام و کیفیت کار عالی بود")
        val rated = repairOrderDao.getRepairOrderById(order.id)!!
        assertEquals(5, rated.residentRating)
        assertEquals("سرعت اعزام و کیفیت کار عالی بود", rated.residentFeedback)
    }

    @Test
    fun testConvertTicketToRepairOrderIdempotencyAndResolutionSync() = runBlocking {
        val ticket = MaintenanceTicketEntity(
            id = "tkt-conv-1",
            buildingId = "bld-nilufar-001",
            unitId = "unit-1",
            unitNumber = 1,
            residentName = "آرش نادری",
            title = "خرابی جک پارکینگ",
            category = "PARKING",
            description = "بازوی راست جک قفل می‌کند",
            createdDate = "۱۴۰۳/۰۷/۲۳",
            status = "Submitted",
            priority = "HIGH"
        )
        buildingDao.insertTicket(ticket)

        // First conversion creates a linked RepairOrder and updates ticket to InProgress
        val firstOrder = repository.convertTicketToRepairOrder(
            ticket = ticket,
            scope = RepairOrderScope.COMMON_AREA,
            preferredTimeSlot = "عصر (۱۴ تا ۱۸)"
        )
        // Second conversion on same ticket returns the existing order idempotently
        val secondOrder = repository.convertTicketToRepairOrder(
            ticket = ticket,
            scope = RepairOrderScope.COMMON_AREA,
            preferredTimeSlot = "صبح (۹ تا ۱۳)"
        )
        assertEquals(firstOrder.id, secondOrder.id)
        assertEquals(RepairServiceCategory.PARKING_GATE, firstOrder.serviceCategory)
        assertEquals(RepairUrgency.HIGH, firstOrder.urgency)

        val allOrders = repairOrderDao.getAllRepairOrdersFlow().first()
        assertEquals(1, allOrders.size)

        val updatedTicketAfterConvert = buildingDao.getAllTickets().first { it.id == ticket.id }
        assertEquals("InProgress", updatedTicketAfterConvert.status)

        // Completing the order automatically marks the linked ticket Resolved
        repository.updateRepairOrderProgress(
            orderId = firstOrder.id,
            status = RepairOrderStatus.COMPLETED,
            finalCost = 950_000L,
            partsSummary = "تعمیر برد جک پارکینگ",
            managerNote = "تکمیل شد"
        )
        val resolvedTicket = buildingDao.getAllTickets().first { it.id == ticket.id }
        assertEquals("Resolved", resolvedTicket.status)
    }

    @Test
    fun testCancelRepairOrderBlockedOncePaidFromFund() = runBlocking {
        val order = RepairOrderEntity(
            id = "ord-cancel-guard",
            buildingId = "bld-nilufar-001",
            orderCode = "ORD-9090",
            unitId = "unit-3",
            unitNumber = 3,
            requestedByName = "علی کریمی",
            title = "نشتی لوله شوفاژ",
            estimatedCost = 500_000L,
            status = RepairOrderStatus.REQUESTED
        )
        repository.createRepairOrder(order)
        assertTrue(repository.settleRepairOrderAsExpense(order.id))

        // Attempt cancellation after settlement must be ignored
        repository.cancelRepairOrder(order.id, "انصراف پس از تسویه", "ساکن")
        val afterAttempt = repairOrderDao.getRepairOrderById(order.id)!!
        assertEquals(RepairOrderStatus.PAID, afterAttempt.status)
        assertTrue(afterAttempt.isPaidFromFund)
    }
}
