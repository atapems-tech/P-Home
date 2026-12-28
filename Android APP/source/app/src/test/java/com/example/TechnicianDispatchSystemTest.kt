package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.dao.BuildingDao
import com.example.data.database.AppDatabase
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.RepairUrgency
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.TechnicianOfferStatus
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.util.RepairNotificationHelper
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
class TechnicianDispatchSystemTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var buildingDao: BuildingDao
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
        override suspend fun syncTechnicians(buildingId: String): Int = 0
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
    fun testSpecialtyMatchingAndSnappAtomicClaimFlow(): Unit = runBlocking {
        val elevatorTech1 = TechnicianEntity(
            id = "t-elev-1",
            buildingId = "bld-nilufar-001",
            fullName = "مهندس علی آسانسور",
            phoneNumber = "09121110001",
            companyName = "فراز آسانبر",
            specialtiesCsv = "${RepairServiceCategory.ELEVATOR},${RepairServiceCategory.ELECTRICAL}",
            isOnline = true,
            isVerified = true
        )
        val elevatorTech2 = TechnicianEntity(
            id = "t-elev-2",
            buildingId = "bld-nilufar-001",
            fullName = "مهندس بهرام آسانسور",
            phoneNumber = "09121110002",
            companyName = "اوج صعود",
            specialtiesCsv = RepairServiceCategory.ELEVATOR,
            isOnline = true,
            isVerified = true
        )
        val plumbingTech = TechnicianEntity(
            id = "t-plumb-1",
            buildingId = "bld-nilufar-001",
            fullName = "استاد کاظم لوله‌کش",
            phoneNumber = "09121110003",
            specialtiesCsv = RepairServiceCategory.PLUMBING,
            isOnline = true,
            isVerified = true
        )
        val offlineElevatorTech = TechnicianEntity(
            id = "t-elev-off",
            buildingId = "bld-nilufar-001",
            fullName = "تعمیرکار آفلاین",
            phoneNumber = "09121110004",
            specialtiesCsv = RepairServiceCategory.ELEVATOR,
            isOnline = false,
            isVerified = true
        )

        repository.registerOrUpdateTechnician(elevatorTech1)
        repository.registerOrUpdateTechnician(elevatorTech2)
        repository.registerOrUpdateTechnician(plumbingTech)
        repository.registerOrUpdateTechnician(offlineElevatorTech)

        val order = RepairOrderEntity(
            id = "ord-snapp-1",
            buildingId = "bld-nilufar-001",
            orderCode = "ORD-9101",
            unitId = "unit-1",
            unitNumber = 1,
            requestedByName = "مدیر ساختمان",
            requestedByRole = "MANAGER",
            scope = RepairOrderScope.COMMON_AREA,
            serviceCategory = RepairServiceCategory.ELEVATOR,
            title = "تعمیر سنسور درب کابین",
            description = "درب آسانسور در طبقه دوم بسته نمی‌شود",
            preferredTimeSlot = "فوری",
            urgency = RepairUrgency.EMERGENCY,
            status = RepairOrderStatus.REQUESTED
        )
        repository.createRepairOrder(order)

        val allOffers = repository.allTechnicianNotifications.first().filter { it.orderId == order.id }
        assertEquals(2, allOffers.size)
        assertTrue(allOffers.any { it.technicianId == "t-elev-1" && it.status == TechnicianOfferStatus.PENDING })
        assertTrue(allOffers.any { it.technicianId == "t-elev-2" && it.status == TechnicianOfferStatus.PENDING })
        assertFalse(allOffers.any { it.technicianId == "t-plumb-1" })
        assertFalse(allOffers.any { it.technicianId == "t-elev-off" })

        // First technician claims the offer -> Snapp atomic win
        val offer1 = allOffers.first { it.technicianId == "t-elev-1" }
        val offer2 = allOffers.first { it.technicianId == "t-elev-2" }

        val claimedByTech1 = repository.acceptRepairOffer(offer1.id, "t-elev-1", "فوری (تا ۳۰ دقیقه)")
        assertTrue(claimedByTech1)

        // Second technician tries to claim -> rejected atomically
        val claimedByTech2 = repository.acceptRepairOffer(offer2.id, "t-elev-2", "عصر")
        assertFalse(claimedByTech2)

        val updatedOrder = repository.getRepairOrderById(order.id)
        assertNotNull(updatedOrder)
        assertEquals(RepairOrderStatus.DISPATCHED, updatedOrder?.status)
        assertEquals("مهندس علی آسانسور", updatedOrder?.technicianName)
        assertEquals("09121110001", updatedOrder?.technicianPhone)

        val afterOffers = repository.allTechnicianNotifications.first().filter { it.orderId == order.id }
        assertEquals(TechnicianOfferStatus.ACCEPTED, afterOffers.first { it.id == offer1.id }.status)
        assertEquals(TechnicianOfferStatus.EXPIRED, afterOffers.first { it.id == offer2.id }.status)

        // Technician completes job -> COMPLETED & completedJobsCount incremented
        repository.markOrderCompletedByTechnician(
            orderId = order.id,
            technicianId = "t-elev-1",
            finalCost = 1_450_000L,
            partsSummary = "تعویض چشمی فتوسل درب",
            note = "تست ایمنی انجام شد"
        )
        val completedOrder = repository.getRepairOrderById(order.id)
        assertEquals(RepairOrderStatus.COMPLETED, completedOrder?.status)
        assertEquals(1_450_000L, completedOrder?.finalCost)

        val updatedTech1 = repository.getTechnicianById("t-elev-1")
        assertEquals(1, updatedTech1?.completedJobsCount)
    }

    @Test
    fun testTechnicianBackfillWhenGoingOnlineAndNotificationHelperSafety(): Unit = runBlocking {
        // Create an open HVAC order first
        val hvacOrder = RepairOrderEntity(
            id = "ord-hvac-backfill",
            buildingId = "bld-nilufar-001",
            orderCode = "ORD-9202",
            unitId = "common-area",
            unitNumber = 1,
            requestedByName = "مدیر ساختمان",
            requestedByRole = "MANAGER",
            scope = RepairOrderScope.COMMON_AREA,
            serviceCategory = RepairServiceCategory.HVAC,
            title = "سرویس پمپ برگشت موتورخانه",
            description = "افت فشار آب گرم",
            urgency = RepairUrgency.HIGH,
            status = RepairOrderStatus.REQUESTED
        )
        repository.createRepairOrder(hvacOrder)

        // Register offline HVAC technician -> should NOT backfill while offline
        val offlineHvacTech = TechnicianEntity(
            id = "t-hvac-1",
            buildingId = "bld-nilufar-001",
            fullName = "مهندس کیوان تأسیسات",
            phoneNumber = "09129998877",
            specialtiesCsv = RepairServiceCategory.HVAC,
            isOnline = false,
            isVerified = true
        )
        val (_, initialBackfill) = repository.registerOrUpdateTechnician(offlineHvacTech)
        assertTrue(initialBackfill.isEmpty())

        // Toggle online -> automatically receives open HVAC offer!
        val onlineBackfill = repository.toggleTechnicianOnline("t-hvac-1", true)
        assertTrue(onlineBackfill.any { it.orderId == hvacOrder.id && it.status == TechnicianOfferStatus.PENDING })

        // Decline offer
        val offer = onlineBackfill.first { it.orderId == hvacOrder.id }
        repository.declineRepairOffer(offer.id, "t-hvac-1")
        val afterDecline = repository.allTechnicianNotifications.first().first { it.id == offer.id }
        assertEquals(TechnicianOfferStatus.DECLINED, afterDecline.status)

        // Safe execution of RepairNotificationHelper under Robolectric
        RepairNotificationHelper.ensureChannel(context)
        RepairNotificationHelper.showRepairOfferNotification(context, hvacOrder, offlineHvacTech.copy(isOnline = true))
        Unit
    }
}
