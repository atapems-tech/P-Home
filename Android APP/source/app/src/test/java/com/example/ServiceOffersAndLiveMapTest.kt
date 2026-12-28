package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingEntity
import com.example.data.model.MaintenanceTicketEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.ScheduledServiceEntity
import com.example.data.model.ServiceOfferEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.repository.ServiceOfferBookingResult
import com.example.data.repository.ServiceOfferDelegate
import com.example.data.security.AuthPreferences
import com.example.data.sync.DefaultCloudBuildingService
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.data.sync.SyncManager
import com.example.ui.viewmodel.BuildingViewModel
import com.example.ui.viewmodel.PresenceMapStateBuilder
import com.example.ui.viewmodel.PresencePinCategory
import com.example.ui.viewmodel.UserRole
import com.example.util.DeviceGeoPoint
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class ServiceOffersAndLiveMapTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var syncScope: CoroutineScope
    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var authPreferences: AuthPreferences
    private lateinit var repository: BuildingRepository
    private val pushedLocations = mutableListOf<TechnicianEntity>()
    private val pushedOffers = mutableListOf<ServiceOfferEntity>()

    private val trackingFirestoreSync = object : RoomFirestoreSyncService {
        override suspend fun performFullSync(buildingId: String): FirestoreSyncSummary =
            FirestoreSyncSummary(buildingId = buildingId)
        override suspend fun syncResidents(buildingId: String): Pair<Int, Int> = 0 to 0
        override suspend fun syncVisitorLogs(buildingId: String): Pair<Int, Int> = 0 to 0
        override suspend fun syncUnits(buildingId: String): Int = 0
        override suspend fun syncPayments(buildingId: String): Int = 0
        override suspend fun syncExpenses(buildingId: String): Int = 0
        override suspend fun syncTickets(buildingId: String): Int = 0
        override suspend fun syncAnnouncements(buildingId: String): Int = 0
        override suspend fun syncBuildingInfo(buildingId: String): Boolean = true
        override fun observeFirestoreResidents(buildingId: String): Flow<List<ResidentInfoEntity>> = emptyFlow()
        override fun observeFirestoreVisitorLogs(buildingId: String): Flow<List<VisitorLogEntity>> = emptyFlow()
        override suspend fun pushLiveTechnicianLocation(buildingId: String, technician: TechnicianEntity) {
            pushedLocations.add(technician)
        }
        override suspend fun pushServiceOffer(buildingId: String, offer: ServiceOfferEntity) {
            pushedOffers.add(offer)
        }
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        syncScope = CoroutineScope(SupervisorJob() + testDispatcher)
        pushedLocations.clear()
        pushedOffers.clear()
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("building_manager_auth_prefs", Context.MODE_PRIVATE).edit().clear().commit()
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
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        authPreferences = AuthPreferences(context)
        val dao = database.buildingDao()
        val relay = StoreAndForwardRelay()
        repository = BuildingRepository(
            dao = dao,
            relay = relay,
            authPreferences = authPreferences,
            syncManager = SyncManager(
                buildingDao = dao,
                residentDao = dao,
                visitorLogDao = dao,
                cloudService = DefaultCloudBuildingService(relay),
                relay = relay,
                scope = syncScope,
                ioDispatcher = testDispatcher
            ),
            firestoreSyncService = trackingFirestoreSync
        )
    }

    @After
    fun tearDown() {
        syncScope.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `presence map builder emits active service home pins and live tech discount badges`() {
        val now = 1_700_000_000_000L
        val building = BuildingEntity(
            id = "bld-1",
            name = "مجتمع باران",
            address = "تهران، ونک",
            totalUnits = 4,
            totalFloors = 2,
            managerPhone = "09120001111",
            latitude = 35.7575,
            longitude = 51.4380
        )
        val units = listOf(
            UnitEntity(id = "u1", buildingId = "bld-1", unitNumber = 1, residentName = "خانم رضایی", residentPhone = "09121", areaSqm = 80.0, personCount = 2, floorNumber = 1),
            UnitEntity(id = "u2", buildingId = "bld-1", unitNumber = 2, residentName = "آقای احمدی", residentPhone = "09122", areaSqm = 95.0, personCount = 3, floorNumber = 2)
        )
        val tech = TechnicianEntity(
            id = "tech-1",
            buildingId = "bld-1",
            fullName = "استاد حسینی",
            phoneNumber = "09123334444",
            specialtiesCsv = RepairServiceCategory.HVAC,
            isOnline = true,
            latitude = 35.7580,
            longitude = 51.4385,
            locationUpdatedAt = now - 20_000L
        )
        val openTicket = MaintenanceTicketEntity(
            id = "tkt-1",
            buildingId = "bld-1",
            unitId = "u2",
            unitNumber = 2,
            residentName = "آقای احمدی",
            title = "سرویس پکیج",
            description = "افت فشار شوفاژ",
            category = "PLUMBING",
            status = "OPEN",
            createdDate = "1405/01/10"
        )
        val commonOrder = RepairOrderEntity(
            id = "ord-c1",
            buildingId = "bld-1",
            orderCode = "CMN-10",
            unitId = "common-area",
            unitNumber = 1,
            requestedByName = "مدیر ساختمان",
            scope = RepairOrderScope.COMMON_AREA,
            serviceCategory = RepairServiceCategory.ELEVATOR,
            title = "بازبینی موتورخانه آسانسور",
            status = RepairOrderStatus.REQUESTED
        )
        val dueService = ScheduledServiceEntity(
            id = "sch-1",
            buildingId = "bld-1",
            title = "هواگیری موتورخانه",
            serviceCategory = RepairServiceCategory.HVAC,
            intervalDays = 30,
            nextDueTimestamp = now - 10_000L,
            isActive = true
        )
        val offer = ServiceOfferEntity(
            id = "off-1",
            buildingId = "bld-1",
            technicianId = "tech-1",
            technicianName = "استاد حسینی",
            title = "سرویس فصلی کولر",
            serviceCategory = RepairServiceCategory.HVAC,
            originalPrice = 1_000_000L,
            discountedPrice = 750_000L,
            discountPercent = 25,
            maxRedemptions = 5,
            redemptionsCount = 1,
            expiresAt = now + 86_400_000L,
            isActive = true
        )

        val snapshot = PresenceMapStateBuilder.buildSnapshot(
            building = building,
            units = units,
            activeInsideVisitors = emptyList(),
            technicians = listOf(tech),
            repairOrders = listOf(commonOrder),
            deviceLocation = DeviceGeoPoint(35.7576, 51.4381, 10f, "gps", now, true),
            tickets = listOf(openTicket),
            scheduledServices = listOf(dueService),
            serviceOffers = listOf(offer),
            now = now
        )

        val homePins = snapshot.pins.filter { it.category == PresencePinCategory.ACTIVE_SERVICE_HOME }
        assertEquals(2, homePins.size)
        assertEquals(2, snapshot.activeServiceHomesCount)
        assertEquals(1, snapshot.activeOffersCount)
        assertTrue(homePins.any { it.id == "active-home-unit-2" && it.unitNumber == 2 })
        assertTrue(homePins.any { it.id == "active-home-common" && it.floorNumber == 0 })

        val techPin = snapshot.pins.first { it.id == "tech-tech-1" }
        assertEquals(25, techPin.bestDiscountPercent)
        assertEquals("25% تخفیف", techPin.badgeText)
        assertTrue(techPin.statusLabel.contains("بروزرسانی زنده"))
        assertTrue(techPin.linkedOfferIds.contains("off-1"))
    }

    @Test
    fun `service offer booking creates quoted order notifies tech increments quota and prevents duplicate unit claim`() = runTest {
        val dao = database.buildingDao()
        val delegate = ServiceOfferDelegate(dao)
        val unit = UnitEntity(
            id = "u-1",
            buildingId = "bld-1",
            unitNumber = 3,
            residentName = "سارا علوی",
            residentPhone = "09125556666",
            areaSqm = 110.0,
            personCount = 3,
            floorNumber = 2
        )

        val saved = delegate.saveServiceOffer(
            ServiceOfferEntity(
                id = "offer-hvac-1",
                buildingId = "bld-1",
                technicianId = "tech-9",
                technicianName = "مهندس باقری",
                technicianPhone = "09128889999",
                companyName = "تهویه نوین",
                title = "سرویس کامل اسپلیت",
                description = "شستشو و تست گاز",
                serviceCategory = RepairServiceCategory.HVAC,
                originalPrice = 2_000_000L,
                discountedPrice = 1_500_000L,
                discountPercent = 25,
                promoCode = "COOL25",
                maxRedemptions = 3,
                expiresAt = System.currentTimeMillis() + 86_400_000L,
                isActive = true
            )
        )
        assertEquals(25, saved.discountPercent)

        val firstBooking = delegate.bookServiceOffer(
            offerId = saved.id,
            buildingId = "bld-1",
            targetUnit = unit,
            requesterName = "سارا علوی",
            requesterRole = "RESIDENT",
            preferredTimeSlot = "صبح (۹ تا ۱۳)",
            note = "تماس قبل از حضور"
        )
        assertTrue(firstBooking is ServiceOfferBookingResult.Success)
        val success = firstBooking as ServiceOfferBookingResult.Success
        assertEquals(RepairOrderStatus.QUOTED, success.order.status)
        assertEquals(1_500_000L, success.order.estimatedCost)
        assertEquals(1, success.updatedOffer.redemptionsCount)
        assertTrue(success.updatedOffer.hasUnitClaimed(3))

        val notifications = database.technicianDao().getAllTechnicianNotificationsFlow().first()
        assertEquals(1, notifications.size)
        assertEquals("tech-9", notifications.first().technicianId)
        assertEquals(success.order.id, notifications.first().orderId)

        val duplicateBooking = delegate.bookServiceOffer(
            offerId = saved.id,
            buildingId = "bld-1",
            targetUnit = unit,
            requesterName = "سارا علوی",
            requesterRole = "RESIDENT",
            preferredTimeSlot = "عصر (۱۷ تا ۲۱)"
        )
        assertTrue(duplicateBooking is ServiceOfferBookingResult.Failed)
    }

    @Test
    fun `viewmodel publishes discounted offer books for resident and throttles live gps broadcasting`() = runTest {
        val dao = database.buildingDao()
        dao.insertOrUpdateBuilding(BuildingEntity(id = "bld-live", name = "ساختمان آفتاب", address = "شیراز", totalUnits = 2, totalFloors = 1, managerPhone = "09170000000"))
        val unit1 = UnitEntity(id = "u-live-1", buildingId = "bld-live", unitNumber = 1, residentName = "رضا", residentPhone = "09171112233", areaSqm = 85.0, personCount = 2)
        dao.insertUnit(unit1)
        val tech = TechnicianEntity(id = "tech-live-1", buildingId = "bld-live", fullName = "استاد نادری", phoneNumber = "09170001122", specialtiesCsv = RepairServiceCategory.ELECTRICAL, isOnline = true)
        dao.insertTechnician(tech)

        authPreferences.setTechnicianPassword("TechLive99!")
        authPreferences.setResidentPassword("u-live-1", "ResLive99!")
        val viewModel = BuildingViewModel(repository, allowUserSwitchingInSession = true)
        backgroundScope.launch(testDispatcher) { viewModel.units.collect {} }
        backgroundScope.launch(testDispatcher) { viewModel.technicians.collect {} }
        backgroundScope.launch(testDispatcher) { viewModel.currentTechnician.collect {} }
        backgroundScope.launch(testDispatcher) { viewModel.currentResidentUnit.collect {} }
        testScheduler.advanceUntilIdle()

        viewModel.selectTechnician(tech.id)
        viewModel.loginLocally(UserRole.TECHNICIAN, "", "TechLive99!")
        testScheduler.advanceUntilIdle()

        viewModel.publishServiceOffer(
            existing = null,
            title = "بازبینی تابلو برق",
            description = "تست کلید نشتی جریان",
            serviceCategory = RepairServiceCategory.ELECTRICAL,
            originalPrice = 800_000L,
            discountedPrice = 600_000L,
            discountPercent = 25,
            promoCode = "ELEC25",
            termsNote = "شامل تست فیوز",
            maxRedemptions = 5,
            validDays = 7
        )
        testScheduler.advanceUntilIdle()

        val storedOffers = database.serviceOfferDao().getAllServiceOffersFlow().first()
        assertEquals(1, storedOffers.size)
        assertEquals(25, storedOffers.first().discountPercent)
        // Without a FirebaseAuth user signed in, cloud push is gated off by BuildingRepository
        assertEquals(0, pushedOffers.size)

        // By default, missionOnlyGps is enabled so idle online technicians do not broadcast GPS without an active mission
        viewModel.toggleLiveGpsSharing(true)
        viewModel.updateLiveDeviceLocation(DeviceGeoPoint(29.5918, 52.5837, 8f, "gps", 102_000L, true))
        testScheduler.advanceUntilIdle()
        assertEquals(null, database.buildingDao().getLiveLocationByTechId(tech.id)?.latitude)
        assertEquals(null, database.buildingDao().getTechnicianById(tech.id)?.latitude)

        // Toggle GPS sharing off then back on with missionOnlyGps disabled to test throttling against separated live_locations table
        viewModel.toggleMissionOnlyGps(false)
        viewModel.toggleLiveGpsSharing(false)
        viewModel.updateLiveDeviceLocation(DeviceGeoPoint(29.5918, 52.5837, 8f, "gps", 100_000L, true))
        testScheduler.advanceUntilIdle()
        assertEquals(null, database.buildingDao().getLiveLocationByTechId(tech.id)?.latitude)

        viewModel.toggleLiveGpsSharing(true)
        viewModel.updateLiveDeviceLocation(DeviceGeoPoint(29.5918, 52.5837, 8f, "gps", 105_000L, true))
        testScheduler.advanceUntilIdle()
        assertEquals(29.5918, database.buildingDao().getLiveLocationByTechId(tech.id)?.latitude ?: 0.0, 0.00001)
        assertEquals(null, database.buildingDao().getTechnicianById(tech.id)?.latitude)

        // Second call too close in time (< 12s) & distance (< 20m) should throttle cleanly
        viewModel.updateLiveDeviceLocation(DeviceGeoPoint(29.59181, 52.58371, 8f, "gps", 106_000L, true))
        testScheduler.advanceUntilIdle()
        assertEquals(29.5918, database.buildingDao().getLiveLocationByTechId(tech.id)?.latitude ?: 0.0, 0.00001)

        // Moving >= 20m bypasses the distance throttle and updates separated live location table
        viewModel.updateLiveDeviceLocation(DeviceGeoPoint(29.5930, 52.5850, 8f, "gps", 107_000L, true))
        testScheduler.advanceUntilIdle()
        assertEquals(29.5930, database.buildingDao().getLiveLocationByTechId(tech.id)?.latitude ?: 0.0, 0.00001)
        assertEquals(null, database.buildingDao().getTechnicianById(tech.id)?.latitude)

        // Switch to resident and claim discounted service offer
        viewModel.switchRole(UserRole.RESIDENT)
        viewModel.selectResidentUnit(unit1.id)
        testScheduler.advanceUntilIdle()

        viewModel.bookServiceOffer(storedOffers.first(), unit1, "صبح (۹ تا ۱۳)", "زنگ واحد ۱")
        testScheduler.advanceUntilIdle()

        val orders = dao.getAllRepairOrdersFlow().first()
        assertEquals(1, orders.size)
        assertEquals(600_000L, orders.first().estimatedCost)
        assertFalse(database.serviceOfferDao().getServiceOfferById(storedOffers.first().id)?.claimedUnitNumbers().isNullOrEmpty())
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
    }
}
