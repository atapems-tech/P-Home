package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.BuildingEntity
import com.example.data.model.RepairOrderEntity
import com.example.data.model.RepairOrderScope
import com.example.data.model.RepairOrderStatus
import com.example.data.model.RepairServiceCategory
import com.example.data.model.ResidentInfoEntity
import com.example.data.model.TechnicianEntity
import com.example.data.model.UnitEntity
import com.example.data.model.VisitorLogEntity
import com.example.data.repository.BuildingRepository
import com.example.data.security.AuthPreferences
import com.example.data.sync.FirestoreSyncSummary
import com.example.data.sync.RoomFirestoreSyncService
import com.example.data.sync.StoreAndForwardRelay
import com.example.ui.viewmodel.PresenceMapStateBuilder
import com.example.ui.viewmodel.PresencePinCategory
import com.example.util.DeviceGeoPoint
import com.example.util.DeviceLocationTracker
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class PresenceMapTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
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
        repository = BuildingRepository(
            dao = database.buildingDao(),
            relay = StoreAndForwardRelay(),
            authPreferences = AuthPreferences(context),
            firestoreSyncService = stubFirestoreSync
        )
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testPresenceMapAggregatesVisitorsTechniciansAndFloors(): Unit = runBlocking {
        val building = BuildingEntity(
            id = "bld-map-1",
            name = "برج نیلوفر",
            address = "تهران، شریعتی",
            totalUnits = 4,
            totalFloors = 2,
            managerPhone = "09120000000",
            latitude = 35.7575,
            longitude = 51.4380
        )
        val units = listOf(
            UnitEntity(id = "u1", buildingId = "bld-map-1", unitNumber = 1, residentName = "علی", residentPhone = "09121", areaSqm = 90.0, personCount = 3, floorNumber = 1),
            UnitEntity(id = "u2", buildingId = "bld-map-1", unitNumber = 2, residentName = "سارا", residentPhone = "09122", areaSqm = 100.0, personCount = 2, floorNumber = 2)
        )
        val visitors = listOf(
            VisitorLogEntity(
                id = "v1",
                buildingId = "bld-map-1",
                unitId = "u2",
                unitNumber = 2,
                visitorName = "مهمان واحد دو",
                hostResidentName = "سارا",
                visitPurpose = "GUEST",
                status = "INSIDE"
            )
        )
        val techs = listOf(
            TechnicianEntity(
                id = "t1",
                buildingId = "bld-map-1",
                fullName = "استاد رضا امیری",
                phoneNumber = "09351111111",
                specialtiesCsv = RepairServiceCategory.PARKING_GATE,
                isOnline = true,
                latitude = 35.7576,
                longitude = 51.4381,
                currentZone = "پارکینگ"
            ),
            TechnicianEntity(
                id = "t2",
                buildingId = "bld-map-1",
                fullName = "مهندس کریمی",
                phoneNumber = "09122222222",
                specialtiesCsv = RepairServiceCategory.ELEVATOR,
                isOnline = true,
                latitude = 35.7590,
                longitude = 51.4395
            ),
            TechnicianEntity(
                id = "t3",
                buildingId = "bld-map-1",
                fullName = "مهندس کاظمی",
                phoneNumber = "09123333333",
                specialtiesCsv = RepairServiceCategory.PLUMBING,
                isOnline = false
            )
        )
        val orders = listOf(
            RepairOrderEntity(
                id = "o1",
                buildingId = "bld-map-1",
                orderCode = "ORD-901",
                unitId = "u1",
                unitNumber = 1,
                requestedByName = "علی",
                requestedByRole = "RESIDENT",
                scope = RepairOrderScope.COMMON_AREA,
                serviceCategory = RepairServiceCategory.PARKING_GATE,
                title = "تعمیر جک پارکینگ",
                description = "گیر مکانیکی",
                status = RepairOrderStatus.DISPATCHED,
                technicianName = "استاد رضا امیری",
                technicianPhone = "09351111111"
            )
        )
        val deviceGps = DeviceGeoPoint(latitude = 35.7580, longitude = 51.4385, accuracyMeters = 12f)

        val snapshot = PresenceMapStateBuilder.buildSnapshot(
            building = building,
            units = units,
            activeInsideVisitors = visitors,
            technicians = techs,
            repairOrders = orders,
            deviceLocation = deviceGps
        )

        assertEquals(1, snapshot.insideVisitorsCount)
        assertEquals(5, snapshot.totalResidentsCount)
        assertEquals(2, snapshot.onlineTechsCount)
        assertEquals(1, snapshot.dispatchedTechsCount)
        assertEquals(2, snapshot.floors.size)
        assertEquals(2, snapshot.floors.first().floorNumber)
        assertEquals(1, snapshot.floors.first().visitorsCount)

        assertTrue(snapshot.pins.any { it.category == PresencePinCategory.BUILDING_ANCHOR })
        assertTrue(snapshot.pins.any { it.category == PresencePinCategory.MY_GPS })
        assertTrue(snapshot.pins.any { it.category == PresencePinCategory.VISITOR_INSIDE && it.unitNumber == 2 })
        assertTrue(snapshot.pins.any { it.category == PresencePinCategory.TECH_DISPATCHED && it.linkedOrderCode == "ORD-901" })
        assertTrue(snapshot.pins.any { it.category == PresencePinCategory.TECH_ONLINE && it.linkedTechnicianId == "t2" })
        assertTrue(snapshot.pins.any { it.category == PresencePinCategory.TECH_OFFLINE && it.linkedTechnicianId == "t3" })

        val parkingZone = snapshot.commonZones.find { it.zoneId == "zone-parking" }
        assertNotNull(parkingZone)
        assertEquals(1, parkingZone!!.technicians.size)
    }

    @Test
    fun testTechnicianLocationUpdateAndHaversineDistance(): Unit = runBlocking {
        val tech = TechnicianEntity(
            id = "tech-loc-01",
            buildingId = "bld-nilufar-001",
            fullName = "تعمیرکار آزمایشی",
            phoneNumber = "09128887766",
            specialtiesCsv = RepairServiceCategory.ELECTRICAL,
            isOnline = true
        )
        repository.registerOrUpdateTechnician(tech)
        repository.updateTechnicianLocation(
            techId = "tech-loc-01",
            latitude = 35.7585,
            longitude = 51.4390,
            currentZone = "موتورخانه"
        )

        val loaded = repository.getTechnicianById("tech-loc-01")
        assertNotNull(loaded)
        assertEquals("موتورخانه", loaded!!.currentZone)
        assertEquals(35.7585, loaded.latitude!!, 0.0001)
        assertEquals(51.4390, loaded.longitude!!, 0.0001)

        val dist = DeviceLocationTracker.haversineDistanceMeters(35.7575, 51.4380, 35.7585, 51.4390)
        assertTrue(dist in 100.0..200.0)
        assertTrue(DeviceLocationTracker.formatDistancePersian(dist).contains("متر"))
        assertEquals("داخل محوطه ساختمان", DeviceLocationTracker.formatDistancePersian(10.0))
        assertTrue(DeviceLocationTracker.estimateEtaMinutes(dist) >= 1)
    }
}
